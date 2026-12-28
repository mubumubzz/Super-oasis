package com.example.cloud

import android.content.Context
import com.example.R
import com.example.local.LocalAccount
import com.example.local.LocalAlert
import com.example.local.LocalCashMovement
import com.example.local.LocalJob
import com.example.local.LocalLeaveRecord
import com.example.local.LocalLedgerEntry
import com.example.local.LocalService
import com.example.local.SalonConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class ShopCloudMeta(
    val shopId: String = CloudSyncRepository.MAIN_SHOP_ID,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberEmails: List<String> = emptyList(),
    val isShopOwner: Boolean = false
)

sealed interface ShopAccessState {
    data object Loading : ShopAccessState
    data class Connected(val meta: ShopCloudMeta) : ShopAccessState
    data class PendingApproval(val email: String, val message: String) : ShopAccessState
    data class Error(val message: String) : ShopAccessState
}

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    val shopId: String = MAIN_SHOP_ID
) {
    constructor(context: Context, shopId: String = MAIN_SHOP_ID) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        shopId
    )

    private val auth = Firebase.auth
    private fun shopRef() = db.collection(COL_SHOPS).document(shopId)
    private fun subCol(name: String) = shopRef().collection(name)

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentEmailLower(): String =
        auth.currentUser?.email?.trim()?.lowercase(Locale.US).orEmpty()

    private fun isBootstrappedAdmin(): Boolean {
        val u = auth.currentUser ?: return false
        return u.isEmailVerified && u.email?.trim()?.lowercase(Locale.US) == BOOTSTRAPPED_ADMIN_EMAIL
    }

    /**
     * Checks membership in the main shop (`shops/super_oasis_main`).
     * - If shop does not exist and caller is bootstrapped admin: creates & seeds it from local state.
     * - If caller is already in `memberUids` or is owner/admin: returns Connected.
     * - If caller's verified email is in `memberEmails`: joins by atomically adding their UID.
     * - Otherwise: returns PendingApproval (does NOT attach any unauthorized snapshot listeners).
     */
    suspend fun ensureConnectedToMainShop(
        initialConfig: SalonConfig,
        initialAccounts: List<LocalAccount>,
        initialServices: List<LocalService>,
        initialJobs: List<LocalJob>,
        initialLedger: List<LocalLedgerEntry>,
        initialAlerts: List<LocalAlert>,
        initialLeaves: List<LocalLeaveRecord>,
        initialOpeningCash: Map<String, Long>,
        initialCashMovements: List<LocalCashMovement>
    ): ShopAccessState {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return ShopAccessState.Error(e.message ?: "Not signed in")
        }
        val email = currentEmailLower()
        val path = "$COL_SHOPS/$shopId"

        return try {
            val snap = shopRef().get().await()
            if (!snap.exists()) {
                if (isBootstrappedAdmin()) {
                    val members = listOf(uid)
                    val emails = listOf(email).filter { it.isNotBlank() }
                    val shopPayload = CloudSyncMappers.shopToMap(
                        config = initialConfig,
                        ownerUid = uid,
                        memberUids = members,
                        memberEmails = emails,
                        includeCreatedAt = true
                    )
                    shopRef().set(shopPayload).await()
                    val meta = ShopCloudMeta(
                        shopId = shopId,
                        ownerUid = uid,
                        memberUids = members,
                        memberEmails = emails,
                        isShopOwner = true
                    )
                    pushFullSnapshot(
                        meta = meta,
                        config = initialConfig,
                        accounts = initialAccounts,
                        services = initialServices,
                        jobs = initialJobs,
                        ledger = initialLedger,
                        alerts = initialAlerts,
                        leaves = initialLeaves,
                        openingCash = initialOpeningCash,
                        cashMovements = initialCashMovements,
                        includeShopConfig = false
                    )
                    ShopAccessState.Connected(meta)
                } else {
                    ShopAccessState.PendingApproval(
                        email = email,
                        message = "Main shop is not initialized yet. Ask Admin ($BOOTSTRAPPED_ADMIN_EMAIL) to sign in first."
                    )
                }
            } else {
                val meta = extractMeta(snap, uid)
                if (meta.ownerUid == uid || isBootstrappedAdmin() || uid in meta.memberUids) {
                    val ensuredMembers = if (uid !in meta.memberUids && isBootstrappedAdmin()) {
                        val merged = (meta.memberUids + uid).distinct().take(30)
                        shopRef().update(
                            mapOf("memberUids" to merged, "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                        meta.copy(memberUids = merged)
                    } else meta
                    ShopAccessState.Connected(ensuredMembers)
                } else if (auth.currentUser?.isEmailVerified == true && email.isNotBlank() && email in meta.memberEmails) {
                    val merged = (meta.memberUids + uid).distinct().take(30)
                    shopRef().update(
                        mapOf("memberUids" to merged, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    ShopAccessState.Connected(meta.copy(memberUids = merged))
                } else {
                    ShopAccessState.PendingApproval(
                        email = email,
                        message = "Email not yet approved by Admin for shop sync."
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                ShopAccessState.PendingApproval(
                    email = email,
                    message = "Ask Admin to approve your Google email in Cloud Sync settings."
                )
            } else {
                handleFirestoreError(e, OperationType.GET, path)
                ShopAccessState.Error(e.message ?: "Cloud connection failed")
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            ShopAccessState.Error(e.localizedMessage ?: "Cloud connection failed")
        }
    }

    private fun extractMeta(snap: DocumentSnapshot, uid: String): ShopCloudMeta {
        val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: emptyMap()
        val ownerUid = (data["ownerUid"] as? String).orEmpty()
        @Suppress("UNCHECKED_CAST")
        val memberUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val memberEmails = (data["memberEmails"] as? List<*>)?.mapNotNull { (it as? String)?.lowercase(Locale.US) } ?: emptyList()
        return ShopCloudMeta(
            shopId = snap.id,
            ownerUid = ownerUid,
            memberUids = memberUids,
            memberEmails = memberEmails,
            isShopOwner = ownerUid == uid || isBootstrappedAdmin()
        )
    }

    // --- REAL-TIME OBSERVERS ---

    fun observeShopDoc(currentConfig: () -> SalonConfig): Flow<Pair<SalonConfig, ShopCloudMeta>> = flow {
        val uid = requireUserId()
        val path = "$COL_SHOPS/$shopId"
        emitAll(
            shopRef().snapshots()
                .map { snap ->
                    val cfg = CloudSyncMappers.shopDocToConfig(snap, currentConfig())
                    val meta = extractMeta(snap, uid)
                    cfg to meta
                }
                .catch { error -> handleFlowError(error, uid, OperationType.GET, path) }
        )
    }

    fun observeAccounts(): Flow<List<LocalAccount>> = observeSubCollection(
        colName = COL_ACCOUNTS,
        mapper = { CloudSyncMappers.docToAccount(it) }
    )

    fun observeServices(): Flow<List<LocalService>> = observeSubCollection(
        colName = COL_SERVICES,
        mapper = { CloudSyncMappers.docToService(it) }
    )

    fun observeJobs(): Flow<List<LocalJob>> = observeSubCollection(
        colName = COL_JOBS,
        mapper = { CloudSyncMappers.docToJob(it) }
    )

    fun observeLedger(): Flow<List<LocalLedgerEntry>> = observeSubCollection(
        colName = COL_LEDGER,
        mapper = { CloudSyncMappers.docToLedger(it) }
    )

    fun observeAlerts(): Flow<List<LocalAlert>> = observeSubCollection(
        colName = COL_ALERTS,
        mapper = { CloudSyncMappers.docToAlert(it) }
    )

    fun observeLeaves(): Flow<List<LocalLeaveRecord>> = observeSubCollection(
        colName = COL_LEAVES,
        mapper = { CloudSyncMappers.docToLeave(it) }
    )

    fun observeCashMovements(): Flow<List<LocalCashMovement>> = observeSubCollection(
        colName = COL_CASH_MOVEMENTS,
        mapper = { CloudSyncMappers.docToCashMovement(it) }
    )

    fun observeOpeningCash(): Flow<Map<String, Long>> = flow {
        val uid = requireUserId()
        val path = "$COL_SHOPS/$shopId/$COL_OPENING_CASH"
        emitAll(
            subCol(COL_OPENING_CASH)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    val out = linkedMapOf<String, Long>()
                    snap.documents.forEach { d ->
                        CloudSyncMappers.docToOpeningCash(d)?.let { (k, v) -> out[k] = v }
                    }
                    out
                }
                .catch { error -> handleFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    private fun <T> observeSubCollection(
        colName: String,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "$COL_SHOPS/$shopId/$colName"
        emitAll(
            subCol(colName)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull(mapper) }
                .catch { error -> handleFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    private fun handleFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
        throw error
    }

    // --- WRITES ---

    suspend fun upsertShopConfig(meta: ShopCloudMeta, config: SalonConfig): Result<Unit> {
        val path = "$COL_SHOPS/$shopId"
        return runWrite(OperationType.UPDATE, path) {
            val payload = CloudSyncMappers.shopToMap(
                config = config,
                ownerUid = meta.ownerUid.ifBlank { requireUserId() },
                memberUids = meta.memberUids,
                memberEmails = meta.memberEmails,
                includeCreatedAt = false
            )
            shopRef().update(payload).await()
        }
    }

    suspend fun updateNextInvoiceNo(nextInvoiceNo: Int): Result<Unit> {
        val path = "$COL_SHOPS/$shopId"
        return runWrite(OperationType.UPDATE, path) {
            requireUserId()
            shopRef().update(
                mapOf(
                    "nextInvoiceNo" to nextInvoiceNo.coerceAtLeast(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun addApprovedMemberEmail(
        meta: ShopCloudMeta,
        rawEmail: String
    ): Result<ShopCloudMeta> {
        val cleanEmail = rawEmail.trim().lowercase(Locale.US)
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".") || cleanEmail.length > 100) {
            return Result.failure(IllegalArgumentException("Enter a valid Google email"))
        }
        val path = "$COL_SHOPS/$shopId"
        return try {
            requireUserId()
            val updatedEmails = (meta.memberEmails + cleanEmail).distinct().take(30)
            shopRef().update(
                mapOf(
                    "memberEmails" to updatedEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(meta.copy(memberEmails = updatedEmails))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeApprovedMemberEmail(
        meta: ShopCloudMeta,
        emailToRemove: String
    ): Result<ShopCloudMeta> {
        val clean = emailToRemove.trim().lowercase(Locale.US)
        val path = "$COL_SHOPS/$shopId"
        return try {
            requireUserId()
            val updatedEmails = meta.memberEmails.filterNot { it == clean }
            shopRef().update(
                mapOf(
                    "memberEmails" to updatedEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(meta.copy(memberEmails = updatedEmails))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAccount(meta: ShopCloudMeta, acc: LocalAccount): Result<Unit> =
        upsertDoc(COL_ACCOUNTS, acc.id) { includeCreated ->
            CloudSyncMappers.accountToMap(acc, meta.ownerUid, meta.memberUids, includeCreated)
        }

    suspend fun deleteAccount(id: String): Result<Unit> = deleteDoc(COL_ACCOUNTS, id)

    suspend fun upsertService(meta: ShopCloudMeta, svc: LocalService): Result<Unit> =
        upsertDoc(COL_SERVICES, svc.id) { includeCreated ->
            CloudSyncMappers.serviceToMap(svc, meta.ownerUid, meta.memberUids, includeCreated)
        }

    suspend fun deleteService(id: String): Result<Unit> = deleteDoc(COL_SERVICES, id)

    suspend fun upsertJob(meta: ShopCloudMeta, job: LocalJob): Result<Unit> =
        upsertDoc(COL_JOBS, job.id) { includeCreated ->
            CloudSyncMappers.jobToMap(job, meta.ownerUid, meta.memberUids, includeCreated)
        }

    suspend fun upsertLedger(meta: ShopCloudMeta, entry: LocalLedgerEntry): Result<Unit> =
        upsertDoc(COL_LEDGER, entry.id) { includeCreated ->
            CloudSyncMappers.ledgerToMap(entry, meta.ownerUid, meta.memberUids, includeCreated)
        }

    suspend fun deleteLedger(id: String): Result<Unit> = deleteDoc(COL_LEDGER, id)

    suspend fun upsertAlert(meta: ShopCloudMeta, alert: LocalAlert): Result<Unit> =
        upsertDoc(COL_ALERTS, alert.id) { includeCreated ->
            CloudSyncMappers.alertToMap(alert, meta.ownerUid, meta.memberUids, includeCreated)
        }

    suspend fun upsertLeave(meta: ShopCloudMeta, leave: LocalLeaveRecord): Result<Unit> =
        upsertDoc(COL_LEAVES, leave.id) { includeCreated ->
            CloudSyncMappers.leaveToMap(leave, meta.ownerUid, meta.memberUids, includeCreated)
        }

    suspend fun deleteLeave(id: String): Result<Unit> = deleteDoc(COL_LEAVES, id)

    suspend fun upsertCashMovement(meta: ShopCloudMeta, mv: LocalCashMovement): Result<Unit> =
        upsertDoc(COL_CASH_MOVEMENTS, mv.id) { includeCreated ->
            CloudSyncMappers.cashMovementToMap(mv, meta.ownerUid, meta.memberUids, includeCreated)
        }

    suspend fun deleteCashMovement(id: String): Result<Unit> = deleteDoc(COL_CASH_MOVEMENTS, id)

    suspend fun upsertOpeningCash(meta: ShopCloudMeta, dateKey: String, amount: Long): Result<Unit> =
        upsertDoc(COL_OPENING_CASH, dateKey) { includeCreated ->
            CloudSyncMappers.openingCashToMap(dateKey, amount, meta.ownerUid, meta.memberUids, includeCreated)
        }

    /**
     * Propagates the latest shop `memberUids` across all existing subcollection docs so newly joined
     * staff phones can immediately query and observe every collection without parent `get()` reads.
     */
    suspend fun pushFullSnapshot(
        meta: ShopCloudMeta,
        config: SalonConfig,
        accounts: List<LocalAccount>,
        services: List<LocalService>,
        jobs: List<LocalJob>,
        ledger: List<LocalLedgerEntry>,
        alerts: List<LocalAlert>,
        leaves: List<LocalLeaveRecord>,
        openingCash: Map<String, Long>,
        cashMovements: List<LocalCashMovement>,
        includeShopConfig: Boolean = true
    ): Result<Unit> {
        val path = "$COL_SHOPS/$shopId"
        return runWrite(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ownerUid = meta.ownerUid.ifBlank { uid }
            val members = (meta.memberUids + ownerUid + uid).distinct().take(30)
            if (includeShopConfig) {
                val cfgPayload = CloudSyncMappers.shopToMap(
                    config = config,
                    ownerUid = ownerUid,
                    memberUids = members,
                    memberEmails = meta.memberEmails,
                    includeCreatedAt = false
                )
                shopRef().update(cfgPayload).await()
            }
            suspend fun existingIds(colName: String): Set<String> {
                return try {
                    subCol(colName)
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                        .documents
                        .mapTo(mutableSetOf()) { it.id }
                } catch (_: Exception) {
                    emptySet()
                }
            }

            val accIds = existingIds(COL_ACCOUNTS)
            val svcIds = existingIds(COL_SERVICES)
            val jobIds = existingIds(COL_JOBS)
            val ledIds = existingIds(COL_LEDGER)
            val alertIds = existingIds(COL_ALERTS)
            val leaveIds = existingIds(COL_LEAVES)
            val cashIds = existingIds(COL_OPENING_CASH)
            val mvIds = existingIds(COL_CASH_MOVEMENTS)

            val ops = mutableListOf<Triple<com.google.firebase.firestore.DocumentReference, Map<String, Any>, Boolean>>()
            accounts.forEach {
                val exists = it.id in accIds
                ops += Triple(subCol(COL_ACCOUNTS).document(it.id), CloudSyncMappers.accountToMap(it, ownerUid, members, !exists), exists)
            }
            services.forEach {
                val exists = it.id in svcIds
                ops += Triple(subCol(COL_SERVICES).document(it.id), CloudSyncMappers.serviceToMap(it, ownerUid, members, !exists), exists)
            }
            jobs.forEach {
                val exists = it.id in jobIds
                ops += Triple(subCol(COL_JOBS).document(it.id), CloudSyncMappers.jobToMap(it, ownerUid, members, !exists), exists)
            }
            ledger.forEach {
                val exists = it.id in ledIds
                ops += Triple(subCol(COL_LEDGER).document(it.id), CloudSyncMappers.ledgerToMap(it, ownerUid, members, !exists), exists)
            }
            alerts.take(50).forEach {
                val exists = it.id in alertIds
                ops += Triple(subCol(COL_ALERTS).document(it.id), CloudSyncMappers.alertToMap(it, ownerUid, members, !exists), exists)
            }
            leaves.forEach {
                val exists = it.id in leaveIds
                ops += Triple(subCol(COL_LEAVES).document(it.id), CloudSyncMappers.leaveToMap(it, ownerUid, members, !exists), exists)
            }
            openingCash.forEach { (k, v) ->
                val exists = k in cashIds
                ops += Triple(subCol(COL_OPENING_CASH).document(k), CloudSyncMappers.openingCashToMap(k, v, ownerUid, members, !exists), exists)
            }
            cashMovements.forEach {
                val exists = it.id in mvIds
                ops += Triple(subCol(COL_CASH_MOVEMENTS).document(it.id), CloudSyncMappers.cashMovementToMap(it, ownerUid, members, !exists), exists)
            }

            ops.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, map, exists) ->
                    if (exists) {
                        batch.update(ref, map)
                    } else {
                        batch.set(ref, map)
                    }
                }
                batch.commit().await()
            }
        }
    }

    private suspend fun upsertDoc(
        colName: String,
        docId: String,
        buildPayload: (includeCreatedAt: Boolean) -> Map<String, Any>
    ): Result<Unit> {
        val cleanId = docId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Blank document ID"))
        val path = "$COL_SHOPS/$shopId/$colName/$cleanId"
        return runWrite(OperationType.WRITE, path) {
            requireUserId()
            val ref = subCol(colName).document(cleanId)
            val existing = try { ref.get().await() } catch (_: Exception) { null }
            if (existing != null && existing.exists()) {
                val payload = buildPayload(false)
                ref.update(payload).await()
            } else {
                val payload = buildPayload(true)
                ref.set(payload).await()
            }
        }
    }

    private suspend fun deleteDoc(colName: String, docId: String): Result<Unit> {
        val cleanId = docId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "$COL_SHOPS/$shopId/$colName/$cleanId"
        return runWrite(OperationType.DELETE, path) {
            requireUserId()
            subCol(colName).document(cleanId).delete().await()
        }
    }

    private suspend fun runWrite(
        op: OperationType,
        path: String,
        block: suspend () -> Unit
    ): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    companion object {
        const val MAIN_SHOP_ID = "super_oasis_main"
        const val BOOTSTRAPPED_ADMIN_EMAIL = "mubachuballa@gmail.com"
        const val COL_SHOPS = "shops"
        const val COL_ACCOUNTS = "accounts"
        const val COL_SERVICES = "services"
        const val COL_JOBS = "jobs"
        const val COL_LEDGER = "ledger"
        const val COL_ALERTS = "alerts"
        const val COL_LEAVES = "leaves"
        const val COL_CASH_MOVEMENTS = "cash_movements"
        const val COL_OPENING_CASH = "opening_cash"
    }
}
