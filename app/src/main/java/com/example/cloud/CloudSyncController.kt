package com.example.cloud

import android.content.Context
import com.example.local.CloudSyncListener
import com.example.local.LocalAccount
import com.example.local.LocalAlert
import com.example.local.LocalCashMovement
import com.example.local.LocalJob
import com.example.local.LocalLeaveRecord
import com.example.local.LocalLedgerEntry
import com.example.local.LocalSalonStore
import com.example.local.LocalService
import com.example.local.SalonConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates real-time Firestore sync for the main shared Super Oasis shop.
 * Listeners are ONLY attached after Google Sign-In and verified shop membership.
 */
class CloudSyncController(
    context: Context,
    private val store: LocalSalonStore
) {
    private val repo = CloudSyncRepository(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val listenerJobs = mutableListOf<Job>()

    private val _accessState = MutableStateFlow<ShopAccessState>(ShopAccessState.Loading)
    val accessState: StateFlow<ShopAccessState> = _accessState.asStateFlow()

    private val _cloudMeta = MutableStateFlow<ShopCloudMeta?>(null)
    val cloudMeta: StateFlow<ShopCloudMeta?> = _cloudMeta.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncedAtMs = MutableStateFlow(0L)
    val lastSyncedAtMs: StateFlow<Long> = _lastSyncedAtMs.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val syncListener = object : CloudSyncListener {
        override fun onConfigChanged(config: SalonConfig) {
            val meta = _cloudMeta.value ?: return
            if (!meta.isShopOwner) return
            launchWrite { repo.upsertShopConfig(meta, config) }
        }

        override fun onInvoiceNoIncremented(nextInvoiceNo: Int) {
            val meta = _cloudMeta.value ?: return
            if (meta.isShopOwner) {
                launchWrite { repo.upsertShopConfig(meta, store.config.value) }
            } else {
                launchWrite { repo.updateNextInvoiceNo(nextInvoiceNo) }
            }
        }

        override fun onAccountUpserted(account: LocalAccount) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertAccount(meta, account) }
        }

        override fun onAccountDeleted(accountId: String) {
            val meta = _cloudMeta.value ?: return
            if (!meta.isShopOwner) return
            launchWrite { repo.deleteAccount(accountId) }
        }

        override fun onServiceUpserted(service: LocalService) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertService(meta, service) }
        }

        override fun onServiceDeleted(serviceId: String) {
            val meta = _cloudMeta.value ?: return
            if (!meta.isShopOwner) return
            launchWrite { repo.deleteService(serviceId) }
        }

        override fun onJobUpserted(job: LocalJob) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertJob(meta, job) }
        }

        override fun onLedgerUpserted(entry: LocalLedgerEntry) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertLedger(meta, entry) }
        }

        override fun onLedgerDeleted(entryId: String) {
            val meta = _cloudMeta.value ?: return
            if (!meta.isShopOwner) return
            launchWrite { repo.deleteLedger(entryId) }
        }

        override fun onAlertUpserted(alert: LocalAlert) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertAlert(meta, alert) }
        }

        override fun onLeaveUpserted(leave: LocalLeaveRecord) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertLeave(meta, leave) }
        }

        override fun onLeaveDeleted(leaveId: String) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.deleteLeave(leaveId) }
        }

        override fun onOpeningCashChanged(dateKey: String, amount: Long) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertOpeningCash(meta, dateKey, amount) }
        }

        override fun onCashMovementUpserted(movement: LocalCashMovement) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.upsertCashMovement(meta, movement) }
        }

        override fun onCashMovementDeleted(movementId: String) {
            val meta = _cloudMeta.value ?: return
            launchWrite { repo.deleteCashMovement(movementId) }
        }

        override fun onFullSyncNeeded() {
            pushLocalDataToCloud()
        }
    }

    fun connectAndStartSync() {
        stopListeners()
        _accessState.value = ShopAccessState.Loading
        _syncError.value = null
        scope.launch {
            val result = repo.ensureConnectedToMainShop(
                initialConfig = store.config.value,
                initialAccounts = store.accounts.value,
                initialServices = store.services.value,
                initialJobs = store.jobs.value,
                initialLedger = store.ledger.value,
                initialAlerts = store.alerts.value,
                initialLeaves = store.leaves.value,
                initialOpeningCash = store.openingCashMap.value,
                initialCashMovements = store.cashMovements.value
            )
            _accessState.value = result
            if (result is ShopAccessState.Connected) {
                _cloudMeta.value = result.meta
                store.cloudSyncListener = syncListener
                _lastSyncedAtMs.value = System.currentTimeMillis()
                startRealtimeListeners()
            }
        }
    }

    private fun startRealtimeListeners() {
        stopListeners()
        listenerJobs += scope.launch {
            repo.observeShopDoc { store.config.value }.collect { (cfg, meta) ->
                _cloudMeta.value = meta
                _accessState.value = ShopAccessState.Connected(meta)
                store.applyRemoteConfig(cfg)
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
        }
        listenerJobs += scope.launch {
            repo.observeAccounts().collect { list ->
                if (list.isNotEmpty()) {
                    store.applyRemoteAccounts(list)
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                }
            }
        }
        listenerJobs += scope.launch {
            repo.observeServices().collect { list ->
                if (list.isNotEmpty()) {
                    store.applyRemoteServices(list)
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                }
            }
        }
        listenerJobs += scope.launch {
            repo.observeJobs().collect { list ->
                store.applyRemoteJobs(list)
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
        }
        listenerJobs += scope.launch {
            repo.observeLedger().collect { list ->
                store.applyRemoteLedger(list)
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
        }
        listenerJobs += scope.launch {
            repo.observeAlerts().collect { list ->
                store.applyRemoteAlerts(list)
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
        }
        listenerJobs += scope.launch {
            repo.observeLeaves().collect { list ->
                store.applyRemoteLeaves(list)
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
        }
        listenerJobs += scope.launch {
            repo.observeOpeningCash().collect { map ->
                store.applyRemoteOpeningCash(map)
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
        }
        listenerJobs += scope.launch {
            repo.observeCashMovements().collect { list ->
                store.applyRemoteCashMovements(list)
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
        }
    }

    fun pushLocalDataToCloud() {
        val meta = _cloudMeta.value ?: return
        scope.launch {
            _isSyncing.value = true
            _syncError.value = null
            val res = repo.pushFullSnapshot(
                meta = meta,
                config = store.config.value,
                accounts = store.accounts.value,
                services = store.services.value,
                jobs = store.jobs.value,
                ledger = store.ledger.value,
                alerts = store.alerts.value,
                leaves = store.leaves.value,
                openingCash = store.openingCashMap.value,
                cashMovements = store.cashMovements.value,
                includeShopConfig = meta.isShopOwner
            )
            res.onSuccess {
                _lastSyncedAtMs.value = System.currentTimeMillis()
                store.showToast(if (store.config.value.language != "en") "ക്ലൗഡ് സിങ്ക് പൂർത്തിയായി ✓" else "Cloud sync complete ✓")
            }.onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Sync failed"
                store.showToast(if (store.config.value.language != "en") "സിങ്ക് പിശക്: ${err.localizedMessage}" else "Sync error: ${err.localizedMessage}")
            }
            _isSyncing.value = false
        }
    }

    fun addApprovedEmail(email: String, onDone: (Result<Unit>) -> Unit) {
        val meta = _cloudMeta.value ?: run {
            onDone(Result.failure(IllegalStateException("Not connected")))
            return
        }
        scope.launch {
            _isSyncing.value = true
            val res = repo.addApprovedMemberEmail(meta, email)
            res.onSuccess { updatedMeta ->
                _cloudMeta.value = updatedMeta
                _accessState.value = ShopAccessState.Connected(updatedMeta)
                onDone(Result.success(Unit))
            }.onFailure { err ->
                onDone(Result.failure(err))
            }
            _isSyncing.value = false
        }
    }

    fun removeApprovedEmail(email: String) {
        val meta = _cloudMeta.value ?: return
        scope.launch {
            _isSyncing.value = true
            repo.removeApprovedMemberEmail(meta, email).onSuccess { updatedMeta ->
                _cloudMeta.value = updatedMeta
                _accessState.value = ShopAccessState.Connected(updatedMeta)
            }
            _isSyncing.value = false
        }
    }

    private fun launchWrite(block: suspend () -> Result<Unit>) {
        scope.launch {
            _isSyncing.value = true
            val res = block()
            res.onSuccess {
                _lastSyncedAtMs.value = System.currentTimeMillis()
                _syncError.value = null
            }.onFailure { err ->
                _syncError.value = err.localizedMessage
            }
            _isSyncing.value = false
        }
    }

    fun stopListeners() {
        store.cloudSyncListener = null
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
    }

    fun dispose() {
        stopListeners()
        scope.cancel()
    }
}
