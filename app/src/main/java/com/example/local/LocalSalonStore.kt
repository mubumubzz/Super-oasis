package com.example.local

import android.content.Context
import android.content.SharedPreferences
import com.example.auth.BiometricAuthHelper
import com.example.notifications.TurnNotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

interface CloudSyncListener {
    fun onConfigChanged(config: SalonConfig)
    fun onInvoiceNoIncremented(nextInvoiceNo: Int)
    fun onAccountUpserted(account: LocalAccount)
    fun onAccountDeleted(accountId: String)
    fun onServiceUpserted(service: LocalService)
    fun onServiceDeleted(serviceId: String)
    fun onJobUpserted(job: LocalJob)
    fun onLedgerUpserted(entry: LocalLedgerEntry)
    fun onLedgerDeleted(entryId: String)
    fun onAlertUpserted(alert: LocalAlert)
    fun onLeaveUpserted(leave: LocalLeaveRecord)
    fun onLeaveDeleted(leaveId: String)
    fun onOpeningCashChanged(dateKey: String, amount: Long)
    fun onCashMovementUpserted(movement: LocalCashMovement)
    fun onCashMovementDeleted(movementId: String)
    fun onFullSyncNeeded()
}

class LocalSalonStore(context: Context) {
    var cloudSyncListener: CloudSyncListener? = null
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("salon_turn_local_db", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(SalonConfig())
    val config: StateFlow<SalonConfig> = _config.asStateFlow()

    private val _accounts = MutableStateFlow<List<LocalAccount>>(emptyList())
    val accounts: StateFlow<List<LocalAccount>> = _accounts.asStateFlow()

    private val _currentUser = MutableStateFlow<LocalAccount?>(null)
    val currentUser: StateFlow<LocalAccount?> = _currentUser.asStateFlow()

    private val _services = MutableStateFlow<List<LocalService>>(emptyList())
    val services: StateFlow<List<LocalService>> = _services.asStateFlow()

    private val _jobs = MutableStateFlow<List<LocalJob>>(emptyList())
    val jobs: StateFlow<List<LocalJob>> = _jobs.asStateFlow()

    private val _ledger = MutableStateFlow<List<LocalLedgerEntry>>(emptyList())
    val ledger: StateFlow<List<LocalLedgerEntry>> = _ledger.asStateFlow()

    private val _alerts = MutableStateFlow<List<LocalAlert>>(emptyList())
    val alerts: StateFlow<List<LocalAlert>> = _alerts.asStateFlow()

    private val _leaves = MutableStateFlow<List<LocalLeaveRecord>>(emptyList())
    val leaves: StateFlow<List<LocalLeaveRecord>> = _leaves.asStateFlow()

    private val _openingCashMap = MutableStateFlow<Map<String, Long>>(emptyMap())
    val openingCashMap: StateFlow<Map<String, Long>> = _openingCashMap.asStateFlow()

    private val _cashMovements = MutableStateFlow<List<LocalCashMovement>>(emptyList())
    val cashMovements: StateFlow<List<LocalCashMovement>> = _cashMovements.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _savedLoginUser = MutableStateFlow<LocalAccount?>(null)
    val savedLoginUser: StateFlow<LocalAccount?> = _savedLoginUser.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(true)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _rememberLoginEnabled = MutableStateFlow(true)
    val rememberLoginEnabled: StateFlow<Boolean> = _rememberLoginEnabled.asStateFlow()

    init {
        if (!loadFromPrefs()) {
            seedInitialData()
            saveAll()
        } else {
            // One-time upgrade: replace old sample staff (arjun..praveen) with real Super Oasis 9-member list
            val staffMigrated = prefs.getBoolean(KEY_STAFF_LIST_OASIS_V1, false)
            if (!staffMigrated && _accounts.value.any { it.id == "u_arjun" }) {
                val prevCfg = _config.value
                seedInitialData(lang = prevCfg.language, darkTheme = prevCfg.darkTheme)
                _config.value = prevCfg
                saveAll()
            } else if (!staffMigrated) {
                prefs.edit().putBoolean(KEY_STAFF_LIST_OASIS_V1, true).apply()
            }
            // Restore previous session if still valid
            val savedUid = prefs.getString(KEY_SESSION_UID, null)
            _currentUser.value = _accounts.value.firstOrNull { it.id == savedUid }
        }
        _biometricEnabled.value = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, true)
        _rememberLoginEnabled.value = prefs.getBoolean(KEY_REMEMBER_ENABLED, true)
        refreshSavedLoginUser()
    }

    fun clearToast() { _toast.value = null }
    fun showToast(msg: String) { _toast.value = msg }

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun priorityQueue(): List<LocalAccount> =
        _accounts.value
            .filter { it.attendance == AttendanceState.PRESENT && it.chair == ChairState.FREE }
            .sortedBy { it.queueOrderMs }

    fun activeJobs(): List<LocalJob> =
        _jobs.value.filter { it.status == JobStatus.IN_PROGRESS }
            .sortedBy { it.startedAtMs }

    fun waitingJobs(): List<LocalJob> =
        _jobs.value.filter { it.status == JobStatus.WAITING && it.type != JobType.APPOINTMENT }
            .sortedBy { it.createdAtMs }

    fun appointments(): List<LocalJob> =
        _jobs.value.filter { it.status == JobStatus.WAITING && it.type == JobType.APPOINTMENT }
            .sortedWith(compareBy<LocalJob> { it.scheduledDateKey.ifBlank { "9999-99-99" } }.thenBy { it.scheduledTimeLabel }.thenBy { it.createdAtMs })

    // --- AUTH & SAVED BIOMETRIC LOGIN ---

    fun login(rawUsername: String, rawPassword: String, rememberLogin: Boolean = _rememberLoginEnabled.value): Result<LocalAccount> {
        val uname = rawUsername.trim().lowercase(Locale.US)
        val pwd = rawPassword.trim()
        val acc = _accounts.value.firstOrNull { it.username.lowercase(Locale.US) == uname }
            ?: return Result.failure(IllegalArgumentException(if (isMl()) "യൂസർനെയിം കണ്ടില്ല" else "Username not found"))
        if (!PasswordHasher.verify(pwd, acc.passwordSalt, acc.passwordHash)) {
            return Result.failure(IllegalArgumentException(if (isMl()) "പാസ്‌വേഡ് തെറ്റാണ്" else "Incorrect password"))
        }
        _currentUser.value = acc
        prefs.edit()
            .putString(KEY_SESSION_UID, acc.id)
            .putBoolean(KEY_REMEMBER_ENABLED, rememberLogin)
            .apply()
        _rememberLoginEnabled.value = rememberLogin
        if (rememberLogin) {
            saveLoginToken(acc.id)
        } else {
            clearSavedLogin()
        }
        return Result.success(acc)
    }

    fun unlockWithSavedLogin(): Result<LocalAccount> {
        val savedUid = prefs.getString(KEY_SAVED_LOGIN_UID, null)
            ?: return Result.failure(IllegalStateException(if (isMl()) "സേവ് ചെയ്ത ലോഗിൻ ഇല്ല" else "No saved login found"))
        val cipherBlob = prefs.getString(KEY_SAVED_TOKEN_BLOB, null)
        val salt = prefs.getString(KEY_SAVED_TOKEN_SALT, null)
        val hash = prefs.getString(KEY_SAVED_TOKEN_HASH, null)
        if (cipherBlob.isNullOrBlank() || salt.isNullOrBlank() || hash.isNullOrBlank()) {
            return Result.failure(IllegalStateException(if (isMl()) "പാസ്‌വേഡ് വീണ്ടും നൽകുക" else "Please enter password again"))
        }
        val rawToken = BiometricAuthHelper.decryptToken(cipherBlob)
        if (rawToken.isNullOrBlank() || !PasswordHasher.verify(rawToken, salt, hash)) {
            clearSavedLogin()
            return Result.failure(IllegalStateException(if (isMl()) "സുരക്ഷാ ടോക്കൺ മാറി. പാസ്‌വേഡ് നൽകുക" else "Saved login expired. Enter password."))
        }
        val acc = _accounts.value.firstOrNull { it.id == savedUid }
            ?: run {
                clearSavedLogin()
                return Result.failure(IllegalStateException(if (isMl()) "അക്കൗണ്ട് കണ്ടെത്താനായില്ല" else "Saved account no longer exists"))
            }
        _currentUser.value = acc
        prefs.edit().putString(KEY_SESSION_UID, acc.id).apply()
        return Result.success(acc)
    }

    private fun saveLoginToken(userId: String) {
        val pair = BiometricAuthHelper.generateAndEncryptToken() ?: return
        val (rawToken, cipherBlob) = pair
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(rawToken, salt)
        prefs.edit()
            .putString(KEY_SAVED_LOGIN_UID, userId)
            .putString(KEY_SAVED_TOKEN_BLOB, cipherBlob)
            .putString(KEY_SAVED_TOKEN_SALT, salt)
            .putString(KEY_SAVED_TOKEN_HASH, hash)
            .apply()
        refreshSavedLoginUser()
    }

    fun clearSavedLogin() {
        prefs.edit()
            .remove(KEY_SAVED_LOGIN_UID)
            .remove(KEY_SAVED_TOKEN_BLOB)
            .remove(KEY_SAVED_TOKEN_SALT)
            .remove(KEY_SAVED_TOKEN_HASH)
            .apply()
        _savedLoginUser.value = null
    }

    fun setBiometricEnabled(enabled: Boolean) {
        _biometricEnabled.value = enabled
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun setRememberLoginEnabled(enabled: Boolean) {
        _rememberLoginEnabled.value = enabled
        prefs.edit().putBoolean(KEY_REMEMBER_ENABLED, enabled).apply()
        if (!enabled) clearSavedLogin()
    }

    fun logout() {
        _currentUser.value = null
        prefs.edit().remove(KEY_SESSION_UID).apply()
        refreshSavedLoginUser()
    }

    private fun refreshSavedLoginUser() {
        val savedUid = prefs.getString(KEY_SAVED_LOGIN_UID, null)
        val hasToken = !prefs.getString(KEY_SAVED_TOKEN_BLOB, null).isNullOrBlank()
        _savedLoginUser.value = if (savedUid != null && hasToken) {
            _accounts.value.firstOrNull { it.id == savedUid }
        } else null
    }

    private fun refreshCurrentUser() {
        val uid = _currentUser.value?.id ?: return
        _currentUser.value = _accounts.value.firstOrNull { it.id == uid }
        refreshSavedLoginUser()
    }

    // --- REMOTE CLOUD APPLY (no echo writes) ---

    fun applyRemoteConfig(remote: SalonConfig) {
        val keepLang = _config.value.language
        val keepDark = _config.value.darkTheme
        _config.value = remote.copy(language = keepLang, darkTheme = keepDark)
        saveConfig()
    }

    fun applyRemoteAccounts(remote: List<LocalAccount>) {
        if (remote.isEmpty()) return
        _accounts.value = remote
        saveAccounts()
        refreshCurrentUser()
    }

    fun applyRemoteServices(remote: List<LocalService>) {
        _services.value = remote.sortedBy { it.price }
        saveServices()
    }

    fun applyRemoteJobs(remote: List<LocalJob>) {
        _jobs.value = remote.sortedByDescending { it.createdAtMs }
        saveJobs()
    }

    fun applyRemoteLedger(remote: List<LocalLedgerEntry>) {
        _ledger.value = remote.sortedByDescending { it.createdAtMs }
        saveLedger()
    }

    fun applyRemoteAlerts(remote: List<LocalAlert>) {
        _alerts.value = remote.sortedByDescending { it.createdAtMs }.take(50)
        saveAlerts()
    }

    fun applyRemoteLeaves(remote: List<LocalLeaveRecord>) {
        _leaves.value = remote.sortedByDescending { it.createdAtMs }
        saveLeaves()
    }

    fun applyRemoteOpeningCash(remote: Map<String, Long>) {
        _openingCashMap.value = remote
        saveCashDrawer()
    }

    fun applyRemoteCashMovements(remote: List<LocalCashMovement>) {
        _cashMovements.value = remote.sortedByDescending { it.createdAtMs }
        saveCashDrawer()
    }

    private fun isMl(): Boolean = _config.value.language != "en"

    // --- SETTINGS ---

    fun toggleLanguage() {
        val next = if (_config.value.language == "en") "ml" else "en"
        _config.value = _config.value.copy(language = next)
        saveConfig()
    }

    fun toggleDarkTheme() {
        _config.value = _config.value.copy(darkTheme = !_config.value.darkTheme)
        saveConfig()
    }

    fun updateSalonSettings(salonName: String, defaultCommPct: Int, notifyAllForAdmin: Boolean) {
        _config.value = _config.value.copy(
            salonName = salonName.trim().ifBlank { "Super Oasis Group" }.take(60),
            defaultCommissionPct = defaultCommPct.coerceIn(0, 100),
            notifyAllTurnsForAdmin = notifyAllForAdmin
        )
        saveConfig()
        prefs.edit().putBoolean(KEY_BRAND_OASIS_APPLIED, true).apply()
        cloudSyncListener?.onConfigChanged(_config.value)
        _toast.value = if (isMl()) "സെറ്റിംഗുകൾ സേവ് ചെയ്തു" else "Settings saved"
    }

    fun updateBillingSettings(
        salonName: String,
        salonNameAr: String,
        salonPhone: String,
        salonAddressEn: String,
        salonAddressAr: String,
        vatNumber: String,
        vatPct: Int,
        vatInclusive: Boolean,
        currencySymbol: String
    ) {
        _config.value = _config.value.copy(
            salonName = salonName.trim().ifBlank { "Super Oasis Group" }.take(60),
            salonNameAr = salonNameAr.trim().ifBlank { "مجموعة سوبر اوايسيس" }.take(60),
            salonPhone = salonPhone.trim().take(30),
            salonAddressEn = salonAddressEn.trim().take(80),
            salonAddressAr = salonAddressAr.trim().take(80),
            vatNumber = vatNumber.trim().take(30),
            vatPct = vatPct.coerceIn(0, 30),
            vatInclusive = vatInclusive,
            currencySymbol = currencySymbol.ifBlank { "AED " }.take(6)
        )
        saveConfig()
        prefs.edit()
            .putBoolean(KEY_UAE_DEFAULTS_APPLIED, true)
            .putBoolean(KEY_BRAND_OASIS_APPLIED, true)
            .putBoolean(KEY_VAT_EXCL_DEFAULT_V1, true)
            .apply()
        cloudSyncListener?.onConfigChanged(_config.value)
        _toast.value = if (isMl()) "ബില്ലിംഗ് സെറ്റിംഗുകൾ സേവ് ചെയ്തു" else "Billing settings saved"
    }

    fun updateGeofenceSettings(
        enabled: Boolean,
        latitude: Double,
        longitude: Double,
        radiusMeters: Int
    ) {
        val cleanRadius = radiusMeters.coerceIn(5, 500)
        val hasCoords = latitude != 0.0 || longitude != 0.0
        _config.value = _config.value.copy(
            geofenceEnabled = enabled && hasCoords,
            shopLatitude = latitude,
            shopLongitude = longitude,
            geofenceRadiusMeters = cleanRadius
        )
        saveConfig()
        cloudSyncListener?.onConfigChanged(_config.value)
        _toast.value = if (isMl()) {
            if (enabled && hasCoords) "ഷോപ്പ് GPS ലൊക്കേഷൻ സേവ് ചെയ്തു (${cleanRadius}m പരിധി)" else "GPS ചെക്ക്-ഇൻ ലോക്ക് ഓഫ് ചെയ്തു"
        } else {
            if (enabled && hasCoords) "Shop GPS location saved (${cleanRadius}m radius)" else "GPS check-in lock turned off"
        }
    }

    fun resetToSampleData() {
        val lang = _config.value.language
        val isDark = _config.value.darkTheme
        val currentId = _currentUser.value?.id
        seedInitialData(lang, isDark)
        _currentUser.value = _accounts.value.firstOrNull { it.id == currentId }
            ?: _accounts.value.firstOrNull { it.role == UserRole.ADMIN }
        prefs.edit().putString(KEY_SESSION_UID, _currentUser.value?.id).apply()
        saveAll()
        cloudSyncListener?.onFullSyncNeeded()
        _toast.value = if (isMl()) "ഡാറ്റ റീസെറ്റ് ചെയ്തു" else "Sample data reset"
    }

    // --- ADMIN: ACCOUNT / USER MANAGEMENT ---

    fun createUserAccount(
        username: String,
        password: String,
        displayName: String,
        specialty: String,
        cabinNumber: String,
        role: UserRole,
        commissionPct: Int,
        startPresent: Boolean
    ): Result<Unit> {
        val cleanUname = username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_.]"), "")
        if (cleanUname.length < 3) {
            return Result.failure(IllegalArgumentException(if (isMl()) "യൂസർനെയിമിൽ കുറഞ്ഞത് 3 അക്ഷരങ്ങൾ വേണം" else "Username must be at least 3 characters"))
        }
        if (password.trim().length < 4) {
            return Result.failure(IllegalArgumentException(if (isMl()) "പാസ്‌വേഡിൽ കുറഞ്ഞത് 4 അക്ഷരങ്ങൾ വേണം" else "Password must be at least 4 characters"))
        }
        if (_accounts.value.any { it.username.lowercase(Locale.US) == cleanUname }) {
            return Result.failure(IllegalArgumentException(if (isMl()) "ഈ യൂസർനെയിം ഇതിനകം ഉണ്ട്" else "Username already exists"))
        }
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(password.trim(), salt)
        val nowMs = System.currentTimeMillis()
        val newAcc = LocalAccount(
            id = "u_${UUID.randomUUID().toString().take(8)}",
            username = cleanUname,
            passwordSalt = salt,
            passwordHash = hash,
            role = role,
            displayName = displayName.trim().ifBlank { cleanUname }.take(60),
            specialty = specialty.trim().take(60),
            cabinNumber = cabinNumber.trim().take(12),
            commissionPct = commissionPct.coerceIn(0, 100),
            attendance = if (startPresent) AttendanceState.PRESENT else AttendanceState.ABSENT,
            chair = if (startPresent) ChairState.FREE else ChairState.OFF_DUTY,
            queueOrderMs = nowMs,
            checkedInAtMs = if (startPresent) nowMs else 0L
        )
        _accounts.value = _accounts.value + newAcc
        saveAccounts()
        cloudSyncListener?.onAccountUpserted(newAcc)
        _toast.value = if (isMl()) "${newAcc.displayName} (@${newAcc.username}) ചേർത്തു" else "Created @${newAcc.username}"
        return Result.success(Unit)
    }

    fun updateUserAccount(
        userId: String,
        username: String,
        displayName: String,
        specialty: String,
        cabinNumber: String,
        role: UserRole,
        commissionPct: Int,
        newPassword: String?
    ): Result<Unit> {
        val existing = _accounts.value.firstOrNull { it.id == userId }
            ?: return Result.failure(IllegalArgumentException("User not found"))
        val cleanUname = username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_.]"), "")
        if (cleanUname.length < 3) {
            return Result.failure(IllegalArgumentException(if (isMl()) "യൂസർനെയിമിൽ കുറഞ്ഞത് 3 അക്ഷരങ്ങൾ വേണം" else "Username must be at least 3 characters"))
        }
        if (_accounts.value.any { it.id != userId && it.username.lowercase(Locale.US) == cleanUname }) {
            return Result.failure(IllegalArgumentException(if (isMl()) "ഈ യൂസർനെയിം മറ്റൊരാൾ ഉപയോഗിക്കുന്നുണ്ട്" else "Username already in use"))
        }
        val cleanCabin = cabinNumber.trim().take(12)
        val updated = if (!newPassword.isNullOrBlank()) {
            if (newPassword.trim().length < 4) {
                return Result.failure(IllegalArgumentException(if (isMl()) "പാസ്‌വേഡിൽ കുറഞ്ഞത് 4 അക്ഷരങ്ങൾ വേണം" else "Password must be at least 4 characters"))
            }
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(newPassword.trim(), salt)
            existing.copy(
                username = cleanUname,
                displayName = displayName.trim().ifBlank { existing.displayName }.take(60),
                specialty = specialty.trim().take(60),
                cabinNumber = cleanCabin,
                role = role,
                commissionPct = commissionPct.coerceIn(0, 100),
                passwordSalt = salt,
                passwordHash = hash
            )
        } else {
            existing.copy(
                username = cleanUname,
                displayName = displayName.trim().ifBlank { existing.displayName }.take(60),
                specialty = specialty.trim().take(60),
                cabinNumber = cleanCabin,
                role = role,
                commissionPct = commissionPct.coerceIn(0, 100)
            )
        }
        _accounts.value = _accounts.value.map { if (it.id == userId) updated else it }
        refreshCurrentUser()
        saveAccounts()
        cloudSyncListener?.onAccountUpserted(updated)
        val msg = if (!newPassword.isNullOrBlank()) {
            if (isMl()) "@${updated.username} അക്കൗണ്ടും പാസ്‌വേഡും അപ്ഡേറ്റ് ചെയ്തു" else "Updated @${updated.username} & password"
        } else {
            if (isMl()) "@${updated.username} അക്കൗണ്ട് അപ്ഡേറ്റ് ചെയ്തു" else "Updated @${updated.username}"
        }
        _toast.value = msg
        return Result.success(Unit)
    }

    fun deleteUserAccount(userId: String): Result<Unit> {
        val target = _accounts.value.firstOrNull { it.id == userId } ?: return Result.success(Unit)
        if (target.id == _currentUser.value?.id) {
            return Result.failure(IllegalArgumentException(if (isMl()) "നിലവിൽ ലോഗിൻ ചെയ്ത അഡ്മിൻ അക്കൗണ്ട് ഡിലീറ്റ് ചെയ്യാനാവില്ല" else "Cannot delete the currently signed-in admin"))
        }
        val adminsCount = _accounts.value.count { it.role == UserRole.ADMIN }
        if (target.role == UserRole.ADMIN && adminsCount <= 1) {
            return Result.failure(IllegalArgumentException(if (isMl()) "കുറഞ്ഞത് ഒരു അഡ്മിൻ വേണം" else "At least one admin is required"))
        }
        _accounts.value = _accounts.value.filterNot { it.id == userId }
        saveAccounts()
        cloudSyncListener?.onAccountDeleted(userId)
        _toast.value = if (isMl()) "${target.displayName} നീക്കം ചെയ്തു" else "Removed ${target.displayName}"
        return Result.success(Unit)
    }

    // --- ATTENDANCE & PRIORITY QUEUE ---

    fun setAttendance(staffId: String, state: AttendanceState) {
        val nowMs = System.currentTimeMillis()
        val prevQueue = priorityQueue()
        val wasFirst = prevQueue.firstOrNull()?.id == staffId
        val wasOnlyFree = prevQueue.isEmpty()
        val prevAccount = _accounts.value.firstOrNull { it.id == staffId }
        val wasOnVacation = prevAccount?.attendance == AttendanceState.VACATION
        val targetName = prevAccount?.displayName.orEmpty()
        _accounts.value = _accounts.value.map { acc ->
            if (acc.id != staffId) acc
            else {
                val wasOffDay = acc.attendance == AttendanceState.ABSENT || acc.attendance == AttendanceState.VACATION
                val wasAway = acc.attendance != AttendanceState.PRESENT
                // Taking a break OR arriving / returning always rotates priority to the back right from now
                val rotateToBack = (state == AttendanceState.BREAK) || (state == AttendanceState.PRESENT && wasAway)
                val newCheckedIn = when {
                    state == AttendanceState.ABSENT || state == AttendanceState.VACATION -> 0L
                    state == AttendanceState.PRESENT && (wasOffDay || acc.checkedInAtMs <= 0L) -> nowMs
                    else -> acc.checkedInAtMs
                }
                val newVacationStarted = when (state) {
                    AttendanceState.VACATION -> if (acc.vacationStartedAtMs > 0L) acc.vacationStartedAtMs else nowMs
                    else -> 0L
                }
                acc.copy(
                    attendance = state,
                    chair = when (state) {
                        AttendanceState.PRESENT -> if (acc.chair == ChairState.BUSY) ChairState.BUSY else ChairState.FREE
                        AttendanceState.BREAK, AttendanceState.ABSENT, AttendanceState.VACATION -> if (acc.chair == ChairState.BUSY) ChairState.BUSY else ChairState.OFF_DUTY
                    },
                    checkedInAtMs = newCheckedIn,
                    breakStartedAtMs = if (state == AttendanceState.BREAK) nowMs else 0L,
                    vacationStartedAtMs = newVacationStarted,
                    queueOrderMs = if (rotateToBack) nowMs else acc.queueOrderMs
                )
            }
        }
        refreshCurrentUser()
        saveAccounts()

        val timeLabel = java.text.SimpleDateFormat("h:mm a", Locale.US).format(Date(nowMs))
        val updatedStaff = _accounts.value.firstOrNull { it.id == staffId }
        if (updatedStaff != null) cloudSyncListener?.onAccountUpserted(updatedStaff)
        when (state) {
            AttendanceState.BREAK -> {
                _toast.value = if (isMl()) {
                    "$targetName ബ്രേക്ക് എടുത്തു ($timeLabel) • പ്രയോറിറ്റി പിന്നിലേക്ക് മാറ്റി"
                } else {
                    "$targetName on break ($timeLabel) • priority rotated"
                }
                if (wasFirst) {
                    priorityQueue().firstOrNull { it.id != staffId }?.let { nextUp ->
                        emitAlert(
                            target = nextUp,
                            kind = AlertKind.YOUR_TURN,
                            titleEn = "${nextUp.displayName}, you're #1 Next!",
                            messageEn = "$targetName went on break. You are now #1.",
                            titleMl = "${nextUp.displayName}, അടുത്തത് നിങ്ങളുടെ പണിയാണ്!",
                            messageMl = "$targetName ബ്രേക്ക് എടുത്തു. ഇപ്പോൾ ക്യൂവിൽ നിങ്ങളാണ് #1."
                        )
                    }
                }
            }
            AttendanceState.PRESENT -> {
                val arrivedList = _accounts.value
                    .filter {
                        it.role == UserRole.STYLIST &&
                            (it.attendance == AttendanceState.PRESENT || it.attendance == AttendanceState.BREAK) &&
                            it.checkedInAtMs > 0L
                    }
                    .sortedBy { it.checkedInAtMs }
                val arrivalRank = arrivedList.indexOfFirst { it.id == staffId } + 1
                val queueRank = priorityQueue().indexOfFirst { it.id == staffId } + 1
                val arrivedAt = updatedStaff?.checkedInAtMs?.takeIf { it > 0L } ?: nowMs
                val arrivedLabel = java.text.SimpleDateFormat("h:mm a", Locale.US).format(Date(arrivedAt))
                _toast.value = if (isMl()) {
                    val vacNote = if (wasOnVacation) " • വെക്കേഷൻ അവസാനിപ്പിച്ചു" else ""
                    val ordText = when {
                        arrivalRank == 1 -> " • ആദ്യം വന്നത് (#1)"
                        arrivalRank > 1 -> " • വന്ന ക്രമം #$arrivalRank"
                        else -> ""
                    }
                    "$targetName എത്തിയ സമയം: $arrivedLabel$vacNote$ordText" + (if (queueRank > 0) " • ക്യൂ #$queueRank" else "")
                } else {
                    val vacNote = if (wasOnVacation) " • Vacation ended" else ""
                    val ordText = when {
                        arrivalRank == 1 -> " • Arrived #1 (First)"
                        arrivalRank > 1 -> " • Arrived #$arrivalRank"
                        else -> ""
                    }
                    "$targetName checked in at $arrivedLabel$vacNote$ordText" + (if (queueRank > 0) " • Queue #$queueRank" else "")
                }
                if (wasOnlyFree && updatedStaff?.chair == ChairState.FREE) {
                    emitAlert(
                        target = updatedStaff,
                        kind = AlertKind.YOUR_TURN,
                        titleEn = "${updatedStaff.displayName}, you're #1 Next!",
                        messageEn = "You are first in the priority queue.",
                        titleMl = "${updatedStaff.displayName}, അടുത്തത് നിങ്ങളുടെ പണിയാണ്!",
                        messageMl = "പ്രയോറിറ്റി ക്യൂവിൽ നിങ്ങളാണ് #1."
                    )
                }
            }
            AttendanceState.ABSENT -> {
                _toast.value = if (isMl()) {
                    if (wasOnVacation) "$targetName വെക്കേഷൻ ഓഫ് ചെയ്തു (ഇന്ന് ഇല്ല)" else "$targetName ഡ്യൂട്ടി അവസാനിപ്പിച്ചു ($timeLabel)"
                } else {
                    if (wasOnVacation) "$targetName vacation turned off (marked absent)" else "$targetName marked absent ($timeLabel)"
                }
            }
            AttendanceState.VACATION -> {
                _toast.value = if (isMl()) {
                    "$targetName വെക്കേഷൻ ഓൺ ചെയ്തു • ഡ്യൂട്ടിയിൽ ചെക്ക് ഇൻ ചെയ്യുമ്പോൾ താനെ തുറക്കും"
                } else {
                    "$targetName set to Vacation (ON) • Auto-clears on check-in"
                }
                if (wasFirst) {
                    priorityQueue().firstOrNull { it.id != staffId }?.let { nextUp ->
                        emitAlert(
                            target = nextUp,
                            kind = AlertKind.YOUR_TURN,
                            titleEn = "${nextUp.displayName}, you're #1 Next!",
                            messageEn = "$targetName is now on vacation. You are now #1.",
                            titleMl = "${nextUp.displayName}, അടുത്തത് നിങ്ങളുടെ പണിയാണ്!",
                            messageMl = "$targetName വെക്കേഷനിൽ പോയി. ഇപ്പോൾ ക്യൂവിൽ നിങ്ങളാണ് #1."
                        )
                    }
                }
            }
        }
    }

    fun resetDailyAttendance() {
        var cleared = 0
        var skippedBusy = 0
        var keptVacation = 0
        _accounts.value = _accounts.value.map { acc ->
            if (acc.role != UserRole.STYLIST) {
                acc
            } else if (acc.attendance == AttendanceState.VACATION) {
                // Vacation stays ON continuously across days until turned off or staff checks in
                keptVacation += 1
                acc
            } else if (acc.chair == ChairState.BUSY) {
                skippedBusy += 1
                acc
            } else {
                cleared += 1
                acc.copy(
                    attendance = AttendanceState.ABSENT,
                    chair = ChairState.OFF_DUTY,
                    checkedInAtMs = 0L,
                    breakStartedAtMs = 0L,
                    queueOrderMs = 0L
                )
            }
        }
        refreshCurrentUser()
        saveAccounts()
        _accounts.value.filter { it.role == UserRole.STYLIST && it.attendance == AttendanceState.ABSENT && it.chair == ChairState.OFF_DUTY }
            .forEach { cloudSyncListener?.onAccountUpserted(it) }
        _toast.value = if (isMl()) {
            val skipNote = if (skippedBusy > 0) " • $skippedBusy പേർ പണിയിൽ" else ""
            val vacNote = if (keptVacation > 0) " • $keptVacation പേർ വെക്കേഷനിൽ തുടരുന്നു" else ""
            "അറ്റൻഡൻസ് ക്ലിയർ ചെയ്തു ($cleared പേർ)$skipNote$vacNote"
        } else {
            val skipNote = if (skippedBusy > 0) " • $skippedBusy busy skipped" else ""
            val vacNote = if (keptVacation > 0) " • $keptVacation kept on vacation" else ""
            "Attendance cleared ($cleared staff)$skipNote$vacNote"
        }
    }

    // --- LEAVES ---

    fun addLeave(
        staffId: String,
        dateKey: String,
        leaveType: LeaveType,
        reason: String
    ) {
        val staff = _accounts.value.firstOrNull { it.id == staffId } ?: return
        val cleanDate = dateKey.trim().ifBlank { todayKey() }
        val rec = LocalLeaveRecord(
            id = "lv_${UUID.randomUUID().toString().take(8)}",
            staffId = staff.id,
            staffName = staff.displayName,
            dateKey = cleanDate,
            leaveType = leaveType,
            reason = reason.trim().take(100),
            createdAtMs = System.currentTimeMillis()
        )
        _leaves.value = listOf(rec) + _leaves.value
        saveLeaves()
        cloudSyncListener?.onLeaveUpserted(rec)
        // If leave is Vacation (today or earlier), turn Vacation ON continuously; otherwise mark Absent for today
        if (leaveType == LeaveType.VACATION && cleanDate <= todayKey()) {
            setAttendance(staff.id, AttendanceState.VACATION)
        } else if (cleanDate == todayKey()) {
            setAttendance(staff.id, AttendanceState.ABSENT)
        }
        _toast.value = if (isMl()) {
            if (leaveType == LeaveType.VACATION) "${staff.displayName} വെക്കേഷൻ ഓൺ ചെയ്തു" else "${staff.displayName} ലീവ് രേഖപ്പെടുത്തി"
        } else {
            if (leaveType == LeaveType.VACATION) "Vacation enabled for ${staff.displayName}" else "Leave recorded for ${staff.displayName}"
        }
    }

    fun deleteLeave(leaveId: String) {
        _leaves.value = _leaves.value.filterNot { it.id == leaveId }
        saveLeaves()
        cloudSyncListener?.onLeaveDeleted(leaveId)
    }

    fun leaveCountForMonth(staffId: String, monthKey: String): Double =
        _leaves.value
            .filter { it.staffId == staffId && it.dateKey.startsWith(monthKey) }
            .sumOf { if (it.leaveType == LeaveType.HALF_DAY) 0.5 else 1.0 }

    // --- SERVICES ---

    fun addService(nameEn: String, nameMl: String, nameAr: String, price: Long, durationMin: Int) {
        val svc = LocalService(
            id = "svc_${UUID.randomUUID().toString().take(6)}",
            nameEn = nameEn.trim().take(60),
            nameMl = nameMl.trim().take(60),
            nameAr = nameAr.trim().take(60),
            price = price.coerceIn(0L, 1_000_000L),
            durationMin = durationMin.coerceIn(5, 300)
        )
        _services.value = (_services.value + svc).sortedBy { it.price }
        saveServices()
        cloudSyncListener?.onServiceUpserted(svc)
        _toast.value = if (isMl()) "സർവീസ് ചേർത്തു" else "Service added"
    }

    fun updateService(id: String, nameEn: String, nameMl: String, nameAr: String, price: Long, durationMin: Int) {
        _services.value = _services.value.map { s ->
            if (s.id != id) s
            else s.copy(
                nameEn = nameEn.trim().ifBlank { s.nameEn }.take(60),
                nameMl = nameMl.trim().take(60),
                nameAr = nameAr.trim().take(60),
                price = price.coerceIn(0L, 1_000_000L),
                durationMin = durationMin.coerceIn(5, 300)
            )
        }.sortedBy { it.price }
        saveServices()
        _services.value.firstOrNull { it.id == id }?.let { cloudSyncListener?.onServiceUpserted(it) }
        _toast.value = if (isMl()) "സർവീസ് നിരക്ക് അപ്ഡേറ്റ് ചെയ്തു" else "Service updated"
    }

    fun deleteService(id: String) {
        _services.value = _services.value.filterNot { it.id == id }
        saveServices()
        cloudSyncListener?.onServiceDeleted(id)
    }

    // --- BOOKINGS, REGULAR OVERRIDE & PRIORITY ROTATION ---

    fun createJob(
        customerName: String,
        note: String,
        serviceName: String,
        price: Long,
        type: JobType,
        requestedStaffId: String?,
        scheduledTimeLabel: String,
        startNow: Boolean,
        serviceNameAr: String = "",
        serviceNameMl: String = "",
        scheduledDateKey: String = "",
        customerPhone: String = ""
    ) {
        val nowMs = System.currentTimeMillis()
        val freeQueue = priorityQueue()
        val requested = requestedStaffId?.let { id -> _accounts.value.firstOrNull { it.id == id } }
        val matchingSvc = _services.value.firstOrNull { it.nameEn.equals(serviceName.trim(), ignoreCase = true) }
        val resolvedAr = serviceNameAr.ifBlank { matchingSvc?.nameAr.orEmpty() }
        val resolvedMl = serviceNameMl.ifBlank { matchingSvc?.nameMl.orEmpty() }

        val targetBarber: LocalAccount? = when {
            !startNow -> requested
            type == JobType.REGULAR && requested != null -> if (requested.chair != ChairState.BUSY) requested else null
            requested != null && requested.chair == ChairState.FREE -> requested
            else -> freeQueue.firstOrNull()
        }
        val willStart = startNow && targetBarber != null && targetBarber.chair != ChairState.BUSY
        val jobId = "j_${UUID.randomUUID().toString().take(8)}"

        val resolvedDateKey = if (type == JobType.APPOINTMENT) {
            scheduledDateKey.trim().ifBlank { todayKey() }
        } else {
            scheduledDateKey.trim()
        }

        val job = LocalJob(
            id = jobId,
            customerName = customerName.trim().ifBlank { if (isMl()) "കസ്റ്റമർ" else "Walk-In" },
            note = note.trim(),
            serviceName = serviceName.trim().ifBlank { "Haircut" },
            serviceNameAr = resolvedAr,
            serviceNameMl = resolvedMl,
            price = price.coerceIn(0L, 1_000_000L),
            type = type,
            status = if (willStart) JobStatus.IN_PROGRESS else JobStatus.WAITING,
            assignedStaffId = if (willStart) targetBarber?.id.orEmpty() else "",
            assignedStaffName = if (willStart) targetBarber?.displayName.orEmpty() else "",
            requestedStaffId = requested?.id.orEmpty(),
            scheduledTimeLabel = scheduledTimeLabel.trim(),
            scheduledDateKey = resolvedDateKey,
            customerPhone = customerPhone.trim().take(24),
            startedAtMs = if (willStart) nowMs else 0L,
            createdAtMs = nowMs
        )
        _jobs.value = listOf(job) + _jobs.value

        if (willStart && targetBarber != null) {
            // Record start time AND rotate this barber to the back of the queue!
            _accounts.value = _accounts.value.map { acc ->
                if (acc.id != targetBarber.id) acc
                else acc.copy(
                    attendance = AttendanceState.PRESENT,
                    chair = ChairState.BUSY,
                    checkedInAtMs = if (acc.checkedInAtMs > 0L) acc.checkedInAtMs else nowMs,
                    vacationStartedAtMs = 0L,
                    lastTurnStartedAtMs = nowMs,
                    queueOrderMs = nowMs,
                    activeJobId = jobId,
                    activeCustomerName = job.customerName
                )
            }
            if (type == JobType.REGULAR) {
                emitAlert(
                    target = targetBarber,
                    kind = AlertKind.REGULAR_ASSIGNED,
                    titleEn = "Regular customer: ${job.customerName}",
                    messageEn = "${targetBarber.displayName} started (${job.serviceName}). Priority rotated.",
                    titleMl = "${targetBarber.displayName} — സ്ഥിരം കസ്റ്റമർ!",
                    messageMl = "${job.customerName} (${job.serviceName}) തുടങ്ങി. പ്രയോറിറ്റി മാറ്റി."
                )
            }
            priorityQueue().firstOrNull { it.id != targetBarber.id }?.let { nextUp ->
                emitAlert(
                    target = nextUp,
                    kind = AlertKind.YOUR_TURN,
                    titleEn = "${nextUp.displayName}, you're #1 Next!",
                    messageEn = "${targetBarber.displayName} took ${job.customerName}. You are now #1.",
                    titleMl = "${nextUp.displayName}, അടുത്തത് നിങ്ങളുടെ പണിയാണ്!",
                    messageMl = "${targetBarber.displayName} കസ്റ്റമറെ എടുത്തു. ഇപ്പോൾ നിങ്ങളാണ് #1."
                )
            }
            _toast.value = if (isMl()) {
                "${targetBarber.displayName} പണി തുടങ്ങി • പ്രയോറിറ്റി മാറ്റി"
            } else {
                "${targetBarber.displayName} started & rotated"
            }
        } else if (type == JobType.REGULAR && requested != null) {
            emitAlert(
                target = requested,
                kind = AlertKind.REGULAR_ASSIGNED,
                titleEn = "Regular waiting for ${requested.displayName}",
                messageEn = "${job.customerName} (${job.serviceName}) is waiting.",
                titleMl = "${requested.displayName} — സ്ഥിരം കസ്റ്റമർ കാത്തിരിക്കുന്നു",
                messageMl = "${job.customerName} (${job.serviceName}) നിങ്ങൾക്കായി കാത്തിരിക്കുന്നു."
            )
        } else if (type == JobType.APPOINTMENT && requested != null) {
            emitAlert(
                target = requested,
                kind = AlertKind.REGULAR_ASSIGNED,
                titleEn = "Booking at ${job.scheduledTimeLabel.ifBlank { "scheduled time" }}",
                messageEn = "${job.customerName} (${job.serviceName}) assigned to ${requested.displayName}.",
                titleMl = "${requested.displayName} — പുതിയ ബുക്കിംഗ് (${job.scheduledTimeLabel})",
                messageMl = "${job.customerName} (${job.serviceName}) നിങ്ങൾക്ക് അസൈൻ ചെയ്തു."
            )
            _toast.value = if (isMl()) "ബുക്കിംഗ് സേവ് ചെയ്തു (${requested.displayName.substringBefore("(").trim()})" else "Booking saved for ${requested.displayName.substringBefore("(").trim()}"
        } else if (type == JobType.APPOINTMENT) {
            _toast.value = if (isMl()) "ബുക്കിംഗ് സേവ് ചെയ്തു" else "Booking saved"
        } else {
            freeQueue.firstOrNull()?.let { nextUp ->
                emitAlert(
                    target = nextUp,
                    kind = AlertKind.YOUR_TURN,
                    titleEn = "${nextUp.displayName}, new walk-in!",
                    messageEn = "${job.customerName} (${job.serviceName}) is waiting.",
                    titleMl = "${nextUp.displayName}, പുതിയ കസ്റ്റമർ വന്നു!",
                    messageMl = "${job.customerName} (${job.serviceName}) — അടുത്തത് നിങ്ങളുടെ പണിയാണ്."
                )
            }
        }

        refreshCurrentUser()
        saveAll()
        cloudSyncListener?.onJobUpserted(job)
        if (willStart && targetBarber != null) {
            _accounts.value.firstOrNull { it.id == targetBarber.id }?.let { cloudSyncListener?.onAccountUpserted(it) }
        }
    }

    fun reassignJobStaff(jobId: String, staffId: String?) {
        val target = staffId?.let { id -> _accounts.value.firstOrNull { it.id == id } }
        var updatedJob: LocalJob? = null
        _jobs.value = _jobs.value.map { j ->
            if (j.id != jobId) j
            else j.copy(requestedStaffId = target?.id.orEmpty()).also { updatedJob = it }
        }
        saveJobs()
        val job = updatedJob
        if (job != null) cloudSyncListener?.onJobUpserted(job)
        if (target != null && job != null) {
            emitAlert(
                target = target,
                kind = AlertKind.REGULAR_ASSIGNED,
                titleEn = "Booking assigned: ${job.customerName}",
                messageEn = "${job.serviceName} at ${job.scheduledTimeLabel.ifBlank { "scheduled time" }}.",
                titleMl = "${target.displayName} — ബുക്കിംഗ് അസൈൻ ചെയ്തു",
                messageMl = "${job.customerName} (${job.serviceName}) • ${job.scheduledTimeLabel}"
            )
            saveAlerts()
            _toast.value = if (isMl()) "${target.displayName.substringBefore("(").trim()}ന് അസൈൻ ചെയ്തു" else "Assigned to ${target.displayName.substringBefore("(").trim()}"
        } else {
            _toast.value = if (isMl()) "ഓട്ടോ (#1) ആക്കി മാറ്റി" else "Set to Auto (#1)"
        }
    }

    fun startWaitingJob(jobId: String, staffId: String) {
        val nowMs = System.currentTimeMillis()
        val job = _jobs.value.firstOrNull { it.id == jobId } ?: return
        val barber = _accounts.value.firstOrNull { it.id == staffId } ?: return
        if (barber.chair == ChairState.BUSY) {
            _toast.value = if (isMl()) "${barber.displayName} ഇപ്പോൾ പണിയിലാണ്" else "${barber.displayName} is currently busy"
            return
        }

        _jobs.value = _jobs.value.map {
            if (it.id != jobId) it
            else it.copy(
                status = JobStatus.IN_PROGRESS,
                assignedStaffId = barber.id,
                assignedStaffName = barber.displayName,
                startedAtMs = nowMs
            )
        }
        _accounts.value = _accounts.value.map { acc ->
            if (acc.id != barber.id) acc
            else acc.copy(
                attendance = AttendanceState.PRESENT,
                chair = ChairState.BUSY,
                checkedInAtMs = if (acc.checkedInAtMs > 0L) acc.checkedInAtMs else nowMs,
                vacationStartedAtMs = 0L,
                lastTurnStartedAtMs = nowMs,
                queueOrderMs = nowMs,
                activeJobId = jobId,
                activeCustomerName = job.customerName
            )
        }
        priorityQueue().firstOrNull { it.id != barber.id }?.let { nextUp ->
            emitAlert(
                target = nextUp,
                kind = AlertKind.YOUR_TURN,
                titleEn = "${nextUp.displayName}, you're #1 Next!",
                messageEn = "${barber.displayName} started ${job.customerName}. You are now #1.",
                titleMl = "${nextUp.displayName}, അടുത്തത് നിങ്ങളുടെ പണിയാണ്!",
                messageMl = "${barber.displayName} പണി തുടങ്ങി. ഇപ്പോൾ ക്യൂവിൽ നിങ്ങളാണ് #1."
            )
        }
        refreshCurrentUser()
        saveAll()
        _jobs.value.firstOrNull { it.id == jobId }?.let { cloudSyncListener?.onJobUpserted(it) }
        _accounts.value.firstOrNull { it.id == barber.id }?.let { cloudSyncListener?.onAccountUpserted(it) }
    }

    fun completeJob(
        jobId: String,
        finalPrice: Long,
        discountAmount: Long,
        method: PayMethod,
        cashPaid: Long,
        cardPaid: Long,
        vatPctOverride: Int? = null,
        vatInclusiveOverride: Boolean? = null
    ): LocalLedgerEntry? {
        val nowMs = System.currentTimeMillis()
        val job = _jobs.value.firstOrNull { it.id == jobId } ?: return null
        val barber = _accounts.value.firstOrNull { it.id == job.assignedStaffId }
        val commPct = barber?.commissionPct ?: _config.value.defaultCommissionPct
        val cleanDiscount = discountAmount.coerceIn(0L, finalPrice)
        val baseAfterDiscount = (finalPrice - cleanDiscount).coerceAtLeast(0L)
        val vatPct = (vatPctOverride ?: _config.value.vatPct).coerceIn(0, 30)
        val isVatInclusive = vatInclusiveOverride ?: _config.value.vatInclusive
        val exactVat: Double
        val exactTotal: Double
        if (vatPct > 0 && baseAfterDiscount > 0L) {
            if (isVatInclusive) {
                val rawNet = baseAfterDiscount.toDouble() / (1.0 + vatPct.toDouble() / 100.0)
                exactVat = Math.round((baseAfterDiscount.toDouble() - rawNet) * 100.0) / 100.0
                exactTotal = baseAfterDiscount.toDouble()
            } else {
                exactVat = Math.round((baseAfterDiscount.toDouble() * vatPct.toDouble() / 100.0) * 100.0) / 100.0
                exactTotal = Math.round((baseAfterDiscount.toDouble() + exactVat) * 100.0) / 100.0
            }
        } else {
            exactVat = 0.0
            exactTotal = baseAfterDiscount.toDouble()
        }
        val vatAmount = Math.round(exactVat)
        val totalAmount = Math.round(exactTotal)
        // 60/40 Split (40% Staff / 60% Company) so Shop + Staff matches bill total cleanly
        val commAmt = (totalAmount * commPct) / 100L
        val invoiceNo = "INV-${_config.value.nextInvoiceNo}"
        val matchingSvc = _services.value.firstOrNull { it.nameEn.equals(job.serviceName, ignoreCase = true) }
        val resolvedAr = job.serviceNameAr.ifBlank { matchingSvc?.nameAr.orEmpty() }
        val resolvedMl = job.serviceNameMl.ifBlank { matchingSvc?.nameMl.orEmpty() }
        val cleanMethod = if (method == PayMethod.PENDING) PayMethod.CASH else method
        val finalCash: Long
        val finalCard: Long
        when (cleanMethod) {
            PayMethod.CASH -> {
                finalCash = totalAmount
                finalCard = 0L
            }
            PayMethod.CARD -> {
                finalCash = 0L
                finalCard = totalAmount
            }
            PayMethod.SPLIT -> {
                finalCash = cashPaid.coerceIn(0L, totalAmount)
                finalCard = (totalAmount - finalCash).coerceAtLeast(0L)
            }
            PayMethod.PENDING -> {
                finalCash = totalAmount
                finalCard = 0L
            }
        }

        _config.value = _config.value.copy(nextInvoiceNo = _config.value.nextInvoiceNo + 1)

        _jobs.value = _jobs.value.map {
            if (it.id != jobId) it
            else it.copy(
                price = totalAmount,
                status = JobStatus.COMPLETED,
                paymentMethod = cleanMethod,
                completedAtMs = nowMs
            )
        }
        if (barber != null) {
            _accounts.value = _accounts.value.map { acc ->
                if (acc.id != barber.id) acc
                else acc.copy(
                    chair = if (acc.attendance == AttendanceState.PRESENT) ChairState.FREE else ChairState.OFF_DUTY,
                    activeJobId = "",
                    activeCustomerName = "",
                    todayJobs = acc.todayJobs + 1,
                    todayRevenue = acc.todayRevenue + totalAmount,
                    todayCommission = acc.todayCommission + commAmt
                )
            }
        }
        val entry = LocalLedgerEntry(
            id = "ld_${UUID.randomUUID().toString().take(8)}",
            kind = LedgerKind.INCOME,
            title = "${job.serviceName} • ${job.customerName}",
            category = job.serviceName,
            amount = totalAmount,
            staffId = barber?.id.orEmpty(),
            staffName = barber?.displayName.orEmpty(),
            commissionAmount = commAmt,
            paymentMethod = cleanMethod,
            dateKey = todayKey(),
            createdAtMs = nowMs,
            invoiceNumber = invoiceNo,
            customerName = job.customerName,
            serviceNameEn = job.serviceName,
            serviceNameAr = resolvedAr,
            serviceNameMl = resolvedMl,
            subtotalAmount = finalPrice,
            discountAmount = cleanDiscount,
            vatPct = vatPct,
            vatAmount = vatAmount,
            vatInclusive = isVatInclusive,
            exactVatAmount = exactVat,
            exactTotalAmount = exactTotal,
            cashPaid = finalCash,
            cardPaid = finalCard
        )
        _ledger.value = listOf(entry) + _ledger.value
        _toast.value = if (isMl()) "ബിൽ ($invoiceNo) തയ്യാറായി" else "Invoice $invoiceNo ready"
        refreshCurrentUser()
        saveAll()
        cloudSyncListener?.onInvoiceNoIncremented(_config.value.nextInvoiceNo)
        _jobs.value.firstOrNull { it.id == jobId }?.let { cloudSyncListener?.onJobUpserted(it) }
        if (barber != null) {
            _accounts.value.firstOrNull { it.id == barber.id }?.let { cloudSyncListener?.onAccountUpserted(it) }
        }
        cloudSyncListener?.onLedgerUpserted(entry)
        return entry
    }

    fun cancelJob(jobId: String) {
        val job = _jobs.value.firstOrNull { it.id == jobId } ?: return
        _jobs.value = _jobs.value.map {
            if (it.id != jobId) it else it.copy(status = JobStatus.CANCELLED)
        }
        if (job.assignedStaffId.isNotEmpty()) {
            _accounts.value = _accounts.value.map { acc ->
                if (acc.id != job.assignedStaffId) acc
                else acc.copy(
                    chair = if (acc.attendance == AttendanceState.PRESENT) ChairState.FREE else ChairState.OFF_DUTY,
                    activeJobId = "",
                    activeCustomerName = ""
                )
            }
        }
        refreshCurrentUser()
        saveAll()
        _jobs.value.firstOrNull { it.id == jobId }?.let { cloudSyncListener?.onJobUpserted(it) }
        if (job.assignedStaffId.isNotEmpty()) {
            _accounts.value.firstOrNull { it.id == job.assignedStaffId }?.let { cloudSyncListener?.onAccountUpserted(it) }
        }
    }

    // --- ACCOUNTING ---

    fun addExpense(title: String, category: String, amount: Long, method: PayMethod, dateKey: String = todayKey()) {
        val cleanMethod = if (method == PayMethod.CARD) PayMethod.CARD else PayMethod.CASH
        val entry = LocalLedgerEntry(
            id = "ld_${UUID.randomUUID().toString().take(8)}",
            kind = LedgerKind.EXPENSE,
            title = title.trim().take(80),
            category = category.trim().ifBlank { "General" },
            amount = amount.coerceIn(0L, 10_000_000L),
            commissionAmount = 0L,
            paymentMethod = cleanMethod,
            dateKey = dateKey.ifBlank { todayKey() },
            createdAtMs = System.currentTimeMillis()
        )
        _ledger.value = listOf(entry) + _ledger.value
        saveLedger()
        cloudSyncListener?.onLedgerUpserted(entry)
    }

    fun deleteLedgerEntry(id: String) {
        _ledger.value = _ledger.value.filterNot { it.id == id }
        saveLedger()
        cloudSyncListener?.onLedgerDeleted(id)
    }

    // --- DAILY CASH DRAWER (ഗല്ല / CASH FLOW) ---

    fun setOpeningCash(dateKey: String, amount: Long) {
        val key = dateKey.ifBlank { todayKey() }
        val clean = amount.coerceAtLeast(0L)
        _openingCashMap.value = _openingCashMap.value.toMutableMap().apply { put(key, clean) }
        saveCashDrawer()
        cloudSyncListener?.onOpeningCashChanged(key, clean)
        _toast.value = if (isMl()) "ഗല്ലയിലെ ആരംഭ തുക സേവ് ചെയ്തു" else "Opening drawer cash saved"
    }

    fun addCashMovement(dateKey: String, kind: CashMovementKind, amount: Long, note: String) {
        if (amount <= 0L) return
        val mv = LocalCashMovement(
            id = "cm_${UUID.randomUUID().toString().take(8)}",
            dateKey = dateKey.ifBlank { todayKey() },
            kind = kind,
            amount = amount.coerceIn(1L, 10_000_000L),
            note = note.trim().take(80),
            createdAtMs = System.currentTimeMillis()
        )
        _cashMovements.value = listOf(mv) + _cashMovements.value
        saveCashDrawer()
        cloudSyncListener?.onCashMovementUpserted(mv)
        _toast.value = if (isMl()) {
            if (kind == CashMovementKind.IN) "ഗല്ലയിൽ തുക ചേർത്തു" else "ഗല്ലയിൽ നിന്ന് എടുത്തത് രേഖപ്പെടുത്തി"
        } else {
            if (kind == CashMovementKind.IN) "Cash added to drawer" else "Cash withdrawal recorded"
        }
    }

    fun deleteCashMovement(id: String) {
        _cashMovements.value = _cashMovements.value.filterNot { it.id == id }
        saveCashDrawer()
        cloudSyncListener?.onCashMovementDeleted(id)
    }

    fun dailyCashSummary(dateKey: String): DailyCashSummary {
        val dayEntries = _ledger.value.filter { it.dateKey == dateKey }
        var cashSales = 0L
        var cardSales = 0L
        var cashExpenses = 0L
        var cardExpenses = 0L
        var jobCount = 0
        for (e in dayEntries) {
            if (e.kind == LedgerKind.INCOME) {
                jobCount += 1
                when (e.paymentMethod) {
                    PayMethod.CASH -> cashSales += if (e.cashPaid > 0L) e.cashPaid else e.amount
                    PayMethod.CARD -> cardSales += if (e.cardPaid > 0L) e.cardPaid else e.amount
                    PayMethod.SPLIT -> {
                        cashSales += e.cashPaid
                        cardSales += e.cardPaid
                    }
                    else -> {}
                }
            } else {
                when (e.paymentMethod) {
                    PayMethod.CARD -> cardExpenses += e.amount
                    else -> cashExpenses += e.amount
                }
            }
        }
        val dayMoves = _cashMovements.value
            .filter { it.dateKey == dateKey }
            .sortedByDescending { it.createdAtMs }
        val cashIn = dayMoves.filter { it.kind == CashMovementKind.IN }.sumOf { it.amount }
        val cashOut = dayMoves.filter { it.kind == CashMovementKind.OUT }.sumOf { it.amount }

        val explicitOpening = _openingCashMap.value[dateKey]
        val openingCash = if (explicitOpening != null) {
            explicitOpening
        } else {
            // Carry forward most recent earlier date's closing cash if available
            val prevKey = _openingCashMap.value.keys
                .plus(_ledger.value.map { it.dateKey })
                .plus(_cashMovements.value.map { it.dateKey })
                .filter { it < dateKey }
                .maxOrNull()
            if (prevKey != null) {
                carryForwardClosing(prevKey, depth = 0)
            } else {
                0L
            }
        }
        val closing = openingCash + cashSales - cashExpenses + cashIn - cashOut
        return DailyCashSummary(
            dateKey = dateKey,
            totalSales = cashSales + cardSales,
            cashSales = cashSales,
            cardSales = cardSales,
            cashExpenses = cashExpenses,
            cardExpenses = cardExpenses,
            openingCash = openingCash,
            hasExplicitOpening = explicitOpening != null,
            manualCashIn = cashIn,
            manualCashOut = cashOut,
            expectedClosingCash = closing,
            jobCount = jobCount,
            movements = dayMoves
        )
    }

    private fun carryForwardClosing(dateKey: String, depth: Int): Long {
        if (depth > 30) return 0L
        val explicit = _openingCashMap.value[dateKey]
        val opening = explicit ?: run {
            val earlier = _openingCashMap.value.keys
                .filter { it < dateKey }
                .maxOrNull()
            if (earlier != null) carryForwardClosing(earlier, depth + 1) else 0L
        }
        val dayEntries = _ledger.value.filter { it.dateKey == dateKey }
        val cSales = dayEntries.filter { it.kind == LedgerKind.INCOME }.sumOf { e ->
            when (e.paymentMethod) {
                PayMethod.CASH -> if (e.cashPaid > 0L) e.cashPaid else e.amount
                PayMethod.SPLIT -> e.cashPaid
                else -> 0L
            }
        }
        val cExp = dayEntries.filter { it.kind == LedgerKind.EXPENSE && it.paymentMethod != PayMethod.CARD }.sumOf { it.amount }
        val moves = _cashMovements.value.filter { it.dateKey == dateKey }
        val cIn = moves.filter { it.kind == CashMovementKind.IN }.sumOf { it.amount }
        val cOut = moves.filter { it.kind == CashMovementKind.OUT }.sumOf { it.amount }
        return opening + cSales - cExp + cIn - cOut
    }

    fun summarizeAccounts(
        range: AccountingRange,
        onlyStaffId: String? = null,
        monthKey: String? = null,
        dayKey: String? = null
    ): AccountsSummary {
        val today = dayKey ?: todayKey()
        val month = monthKey ?: today.take(7)
        val filtered = _ledger.value.filter { e ->
            val inRange = when (range) {
                AccountingRange.TODAY -> e.dateKey == today
                AccountingRange.MONTH -> e.dateKey.startsWith(month)
                AccountingRange.ALL -> true
            }
            val matchesUser = onlyStaffId == null || e.staffId == onlyStaffId
            inRange && matchesUser
        }
        var income = 0L
        var expenses = 0L
        var commissions = 0L
        var jobCount = 0
        var cash = 0L
        var card = 0L
        val staffMap = linkedMapOf<String, Pair<Long, Long>>()
        for (e in filtered) {
            if (e.kind == LedgerKind.INCOME) {
                income += e.amount
                commissions += e.commissionAmount
                jobCount += 1
                when (e.paymentMethod) {
                    PayMethod.CASH -> cash += if (e.cashPaid > 0L) e.cashPaid else e.amount
                    PayMethod.CARD -> card += if (e.cardPaid > 0L) e.cardPaid else e.amount
                    PayMethod.SPLIT -> {
                        cash += e.cashPaid
                        card += e.cardPaid
                    }
                    else -> {}
                }
                val sName = e.staffName.ifBlank { "Unassigned" }
                val prev = staffMap[sName] ?: (0L to 0L)
                staffMap[sName] = (prev.first + e.amount) to (prev.second + e.commissionAmount)
            } else {
                expenses += e.amount
            }
        }
        val companyShare = (income - commissions).coerceAtLeast(0L)
        return AccountsSummary(
            totalIncome = income,
            totalExpenses = expenses,
            totalCommissions = commissions,
            companyShare = companyShare,
            netProfit = if (onlyStaffId != null) commissions else (companyShare - expenses),
            jobCount = jobCount,
            cashTotal = cash,
            cardTotal = card,
            staffTotals = staffMap.entries.sortedByDescending { it.value.first }.map { it.key to it.value },
            entries = filtered
        )
    }

    // --- ALERTS ---

    fun acknowledgeAlert(id: String) {
        _alerts.value = _alerts.value.map {
            if (it.id == id) it.copy(acknowledged = true) else it
        }
        saveAlerts()
        _alerts.value.firstOrNull { it.id == id }?.let { cloudSyncListener?.onAlertUpserted(it) }
    }

    private fun emitAlert(
        target: LocalAccount,
        kind: AlertKind,
        titleEn: String,
        messageEn: String,
        titleMl: String,
        messageMl: String
    ) {
        val alert = LocalAlert(
            id = "al_${UUID.randomUUID().toString().take(8)}",
            targetStaffId = target.id,
            targetStaffName = target.displayName,
            kind = kind,
            titleEn = titleEn,
            messageEn = messageEn,
            titleMl = titleMl,
            messageMl = messageMl
        )
        _alerts.value = (listOf(alert) + _alerts.value).take(50)
        cloudSyncListener?.onAlertUpserted(alert)

        val user = _currentUser.value
        val shouldNotify = user != null && (
            user.id == target.id ||
                (user.role == UserRole.ADMIN && _config.value.notifyAllTurnsForAdmin)
            )
        if (shouldNotify) {
            TurnNotificationHelper.showTargetedTurnNotification(
                context = appContext,
                notificationKey = alert.id,
                title = if (isMl()) titleMl else titleEn,
                body = if (isMl()) messageMl else messageEn
            )
        }
    }

    // --- SEED ---

    private fun seedInitialData(lang: String = "ml", darkTheme: Boolean = false) {
        val nowMs = System.currentTimeMillis()
        val today = todayKey()
        _config.value = SalonConfig(
            salonName = "Super Oasis Group",
            salonNameAr = "مجموعة سوبر اوايسيس",
            salonPhone = "+971 50 123 4567",
            salonAddressEn = "Al Karama, Dubai, UAE",
            salonAddressAr = "الكرامة، دبي، الإمارات",
            vatNumber = "",
            vatPct = 5,
            nextInvoiceNo = 1004,
            defaultCommissionPct = 40,
            currencySymbol = "AED ",
            language = lang,
            darkTheme = darkTheme,
            notifyAllTurnsForAdmin = true
        )

        fun makeAcc(
            id: String,
            username: String,
            password: String,
            role: UserRole,
            name: String,
            spec: String,
            cabin: String,
            att: AttendanceState,
            chair: ChairState,
            minsAgo: Long,
            jobsDone: Int
        ): LocalAccount {
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(password, salt)
            val orderMs = nowMs - minsAgo * 60_000L
            return LocalAccount(
                id = id,
                username = username,
                passwordSalt = salt,
                passwordHash = hash,
                role = role,
                displayName = name,
                specialty = spec,
                cabinNumber = cabin,
                commissionPct = 40,
                attendance = att,
                chair = chair,
                queueOrderMs = orderMs,
                checkedInAtMs = if (att == AttendanceState.ABSENT) 0L else nowMs - (minsAgo + 30L) * 60_000L,
                lastTurnStartedAtMs = orderMs,
                activeJobId = if (id == "u_vinod") "j_active_1" else "",
                activeCustomerName = if (id == "u_vinod") "രാഹുൽ (Rahul)" else "",
                todayJobs = jobsDone,
                todayRevenue = jobsDone * 45L,
                todayCommission = jobsDone * 18L
            )
        }

        _accounts.value = listOf(
            makeAcc("u_admin", "admin", "admin123", UserRole.ADMIN, "അഡ്മിൻ (Admin)", "Owner / Manager", "", AttendanceState.ABSENT, ChairState.OFF_DUTY, 200L, 0),
            makeAcc("u_sajeevan", "sajeevan", "1234", UserRole.STYLIST, "സജീവൻ (Sajeevan)", "Senior Stylist", "1", AttendanceState.PRESENT, ChairState.FREE, 120L, 3),
            makeAcc("u_unni", "unni", "1234", UserRole.STYLIST, "ഉണ്ണി (Unni)", "Classic Cut", "2", AttendanceState.PRESENT, ChairState.FREE, 105L, 2),
            makeAcc("u_adil", "adil", "1234", UserRole.STYLIST, "ആദിൽ (Adil)", "Fade & Beard", "3", AttendanceState.PRESENT, ChairState.FREE, 90L, 3),
            makeAcc("u_kochukuttan", "kochukuttan", "1234", UserRole.STYLIST, "കൊച്ചുക്കുട്ടൻ (Kochukuttan)", "Beard Styling", "4", AttendanceState.PRESENT, ChairState.FREE, 75L, 1),
            makeAcc("u_sabeer", "sabeer", "1234", UserRole.STYLIST, "സബീർ (Sabeer)", "Facial & Grooming", "5", AttendanceState.PRESENT, ChairState.FREE, 60L, 4),
            makeAcc("u_biju", "biju", "1234", UserRole.STYLIST, "ബിജു (Biju)", "Hair Color", "6", AttendanceState.PRESENT, ChairState.FREE, 45L, 2),
            makeAcc("u_tharun", "tharun", "1234", UserRole.STYLIST, "തരുൺ (Tharun)", "Kids & Fade", "7", AttendanceState.PRESENT, ChairState.FREE, 30L, 2),
            makeAcc("u_vinod", "vinod", "1234", UserRole.STYLIST, "വിനോദ് (Vinod)", "Fade Specialist", "8", AttendanceState.PRESENT, ChairState.BUSY, 10L, 3),
            makeAcc("u_rajesh", "rajesh", "1234", UserRole.STYLIST, "രാജേഷ് (Rajesh)", "Shave & Massage", "9", AttendanceState.BREAK, ChairState.OFF_DUTY, 5L, 1)
        )

        _services.value = listOf(
            LocalService("svc_1", "Beard Trim", "ബെയർഡ് ട്രിം", "تشذيب اللحية", 20L, 15),
            LocalService("svc_2", "Head Massage", "ഹെഡ് മസാജ്", "مساج الرأس", 25L, 20),
            LocalService("svc_3", "Haircut", "ഹെയർ കട്ട്", "قص الشعر", 35L, 25),
            LocalService("svc_4", "Haircut & Beard", "കട്ട് & ബെയർഡ്", "قص الشعر واللحية", 50L, 35),
            LocalService("svc_5", "Hair Color", "ഹെയർ കളർ", "صبغة الشعر", 100L, 45),
            LocalService("svc_6", "Facial", "ഫേഷ്യൽ", "تنظيف البشرة", 120L, 40)
        )

        _jobs.value = listOf(
            LocalJob(
                id = "j_active_1",
                customerName = "രാഹുൽ (Rahul)",
                serviceName = "Haircut & Beard",
                serviceNameAr = "قص الشعر واللحية",
                serviceNameMl = "കട്ട് & ബെയർഡ്",
                price = 50L,
                type = JobType.WALK_IN,
                status = JobStatus.IN_PROGRESS,
                assignedStaffId = "u_vinod",
                assignedStaffName = "വിനോദ് (Vinod)",
                startedAtMs = nowMs - 9 * 60_000L,
                createdAtMs = nowMs - 11 * 60_000L
            ),
            LocalJob(
                id = "j_wait_1",
                customerName = "ഷമീർ (Shameer)",
                serviceName = "Haircut",
                serviceNameAr = "قص الشعر",
                serviceNameMl = "ഹെയർ കട്ട്",
                price = 35L,
                type = JobType.WALK_IN,
                status = JobStatus.WAITING,
                createdAtMs = nowMs - 5 * 60_000L
            ),
            LocalJob(
                id = "j_wait_2",
                customerName = "അഭിജിത്ത് (Abhijith)",
                serviceName = "Haircut & Beard",
                serviceNameAr = "قص الشعر واللحية",
                serviceNameMl = "കട്ട് & ബെയർഡ്",
                price = 50L,
                type = JobType.REGULAR,
                status = JobStatus.WAITING,
                requestedStaffId = "u_adil",
                createdAtMs = nowMs - 3 * 60_000L
            ),
            LocalJob(
                id = "j_appt_1",
                customerName = "ഫൈസൽ (Faisal)",
                customerPhone = "+971 50 456 7890",
                note = "Low fade",
                serviceName = "Haircut & Beard",
                serviceNameAr = "قص الشعر واللحية",
                serviceNameMl = "കട്ട് & ബെയർഡ്",
                price = 50L,
                type = JobType.APPOINTMENT,
                status = JobStatus.WAITING,
                requestedStaffId = "u_sajeevan",
                scheduledTimeLabel = "4:30 PM",
                scheduledDateKey = today,
                createdAtMs = nowMs - 30 * 60_000L
            ),
            LocalJob(
                id = "j_appt_2",
                customerName = "ആസിഫ് (Asif)",
                customerPhone = "+971 55 234 5678",
                serviceName = "Haircut",
                serviceNameAr = "قص الشعر",
                serviceNameMl = "ഹെയർ കട്ട്",
                price = 35L,
                type = JobType.APPOINTMENT,
                status = JobStatus.WAITING,
                requestedStaffId = "",
                scheduledTimeLabel = "6:00 PM",
                scheduledDateKey = today,
                createdAtMs = nowMs - 20 * 60_000L
            )
        )

        _ledger.value = listOf(
            LocalLedgerEntry(
                id = "ld_1", kind = LedgerKind.INCOME, title = "Haircut • Anoop", category = "Haircut",
                amount = 35L, staffId = "u_sajeevan", staffName = "സജീവൻ (Sajeevan)", commissionAmount = 14L,
                paymentMethod = PayMethod.SPLIT, dateKey = today, createdAtMs = nowMs - 110 * 60_000L,
                invoiceNumber = "INV-1001", customerName = "Anoop", serviceNameEn = "Haircut",
                serviceNameAr = "قص الشعر", serviceNameMl = "ഹെയർ കട്ട്", subtotalAmount = 35L,
                discountAmount = 0L, vatPct = 5, vatAmount = 2L, vatInclusive = true, cashPaid = 20L, cardPaid = 15L
            ),
            LocalLedgerEntry(
                id = "ld_2", kind = LedgerKind.INCOME, title = "Facial • Vivek", category = "Facial",
                amount = 105L, staffId = "u_sabeer", staffName = "സബീർ (Sabeer)", commissionAmount = 42L,
                paymentMethod = PayMethod.CARD, dateKey = today, createdAtMs = nowMs - 85 * 60_000L,
                invoiceNumber = "INV-1002", customerName = "Vivek", serviceNameEn = "Facial",
                serviceNameAr = "تنظيف البشرة", serviceNameMl = "ഫേഷ്യൽ", subtotalAmount = 120L,
                discountAmount = 15L, vatPct = 5, vatAmount = 5L, vatInclusive = true, cashPaid = 0L, cardPaid = 105L
            ),
            LocalLedgerEntry(
                id = "ld_3", kind = LedgerKind.INCOME, title = "Haircut & Beard • Naveen", category = "Haircut & Beard",
                amount = 50L, staffId = "u_unni", staffName = "ഉണ്ണി (Unni)", commissionAmount = 20L,
                paymentMethod = PayMethod.CASH, dateKey = today, createdAtMs = nowMs - 65 * 60_000L,
                invoiceNumber = "INV-1003", customerName = "Naveen", serviceNameEn = "Haircut & Beard",
                serviceNameAr = "قص الشعر واللحية", serviceNameMl = "കട്ട് & ബെയർഡ്", subtotalAmount = 50L,
                discountAmount = 0L, vatPct = 5, vatAmount = 2L, vatInclusive = true, cashPaid = 50L, cardPaid = 0L
            ),
            LocalLedgerEntry("ld_4", LedgerKind.EXPENSE, "Hair Wax & Blades", "Products", 65L, "", "", 0L, PayMethod.CASH, today, nowMs - 40 * 60_000L)
        )

        _alerts.value = listOf(
            LocalAlert(
                id = "al_1",
                targetStaffId = "u_sajeevan",
                targetStaffName = "സജീവൻ (Sajeevan)",
                kind = AlertKind.YOUR_TURN,
                titleEn = "Sajeevan, you're #1 Next!",
                messageEn = "Next walk-in customer is ready for you.",
                titleMl = "സജീവൻ, അടുത്തത് നിങ്ങളുടെ പണിയാണ്!",
                messageMl = "പ്രയോറിറ്റി ക്യൂവിൽ നിങ്ങളാണ് #1. അടുത്ത കസ്റ്റമർ നിങ്ങൾക്കാണ്.",
                acknowledged = false,
                createdAtMs = nowMs - 2 * 60_000L
            )
        )
        _leaves.value = listOf(
            LocalLeaveRecord(
                id = "lv_seed_1",
                staffId = "u_rajesh",
                staffName = "രാജേഷ് (Rajesh)",
                dateKey = today,
                leaveType = LeaveType.HALF_DAY,
                reason = "Personal",
                createdAtMs = nowMs - 120 * 60_000L
            )
        )
        _openingCashMap.value = mapOf(today to 500L)
        _cashMovements.value = listOf(
            LocalCashMovement(
                id = "cm_seed_1",
                dateKey = today,
                kind = CashMovementKind.OUT,
                amount = 50L,
                note = "Tea & change float",
                createdAtMs = nowMs - 55 * 60_000L
            )
        )
        prefs.edit()
            .putBoolean(KEY_UAE_DEFAULTS_APPLIED, true)
            .putBoolean(KEY_BRAND_OASIS_APPLIED, true)
            .putBoolean(KEY_STAFF_LIST_OASIS_V1, true)
            .putBoolean(KEY_CABIN_DEFAULTS_V1, true)
            .apply()
    }

    // --- PERSISTENCE (SharedPreferences JSON) ---

    private fun saveAll() {
        saveConfig()
        saveAccounts()
        saveServices()
        saveJobs()
        saveLedger()
        saveAlerts()
        saveLeaves()
        saveCashDrawer()
    }

    private fun saveConfig() {
        val c = _config.value
        val obj = JSONObject()
            .put("salonName", c.salonName)
            .put("salonNameAr", c.salonNameAr)
            .put("salonPhone", c.salonPhone)
            .put("salonAddressEn", c.salonAddressEn)
            .put("salonAddressAr", c.salonAddressAr)
            .put("vatNumber", c.vatNumber)
            .put("vatPct", c.vatPct)
            .put("vatInclusive", c.vatInclusive)
            .put("nextInvoiceNo", c.nextInvoiceNo)
            .put("defaultCommissionPct", c.defaultCommissionPct)
            .put("currencySymbol", c.currencySymbol)
            .put("language", c.language)
            .put("darkTheme", c.darkTheme)
            .put("notifyAllTurnsForAdmin", c.notifyAllTurnsForAdmin)
            .put("geofenceEnabled", c.geofenceEnabled)
            .put("shopLatitude", c.shopLatitude)
            .put("shopLongitude", c.shopLongitude)
            .put("geofenceRadiusMeters", c.geofenceRadiusMeters)
        prefs.edit().putString(KEY_CONFIG, obj.toString()).apply()
    }

    private fun saveAccounts() {
        val arr = JSONArray()
        _accounts.value.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("username", a.username)
                    .put("passwordSalt", a.passwordSalt)
                    .put("passwordHash", a.passwordHash)
                    .put("role", a.role.name)
                    .put("displayName", a.displayName)
                    .put("specialty", a.specialty)
                    .put("cabinNumber", a.cabinNumber)
                    .put("commissionPct", a.commissionPct)
                    .put("attendance", a.attendance.name)
                    .put("chair", a.chair.name)
                    .put("queueOrderMs", a.queueOrderMs)
                    .put("checkedInAtMs", a.checkedInAtMs)
                    .put("lastTurnStartedAtMs", a.lastTurnStartedAtMs)
                    .put("breakStartedAtMs", a.breakStartedAtMs)
                    .put("vacationStartedAtMs", a.vacationStartedAtMs)
                    .put("activeJobId", a.activeJobId)
                    .put("activeCustomerName", a.activeCustomerName)
                    .put("todayJobs", a.todayJobs)
                    .put("todayRevenue", a.todayRevenue)
                    .put("todayCommission", a.todayCommission)
            )
        }
        prefs.edit().putString(KEY_ACCOUNTS, arr.toString()).apply()
    }

    private fun saveServices() {
        val arr = JSONArray()
        _services.value.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("nameEn", s.nameEn)
                    .put("nameMl", s.nameMl)
                    .put("nameAr", s.nameAr)
                    .put("price", s.price)
                    .put("durationMin", s.durationMin)
            )
        }
        prefs.edit().putString(KEY_SERVICES, arr.toString()).apply()
    }

    private fun saveJobs() {
        val arr = JSONArray()
        _jobs.value.forEach { j ->
            arr.put(
                JSONObject()
                    .put("id", j.id)
                    .put("customerName", j.customerName)
                    .put("note", j.note)
                    .put("serviceName", j.serviceName)
                    .put("serviceNameAr", j.serviceNameAr)
                    .put("serviceNameMl", j.serviceNameMl)
                    .put("price", j.price)
                    .put("type", j.type.name)
                    .put("status", j.status.name)
                    .put("paymentMethod", j.paymentMethod.name)
                    .put("assignedStaffId", j.assignedStaffId)
                    .put("assignedStaffName", j.assignedStaffName)
                    .put("requestedStaffId", j.requestedStaffId)
                    .put("scheduledTimeLabel", j.scheduledTimeLabel)
                    .put("scheduledDateKey", j.scheduledDateKey)
                    .put("customerPhone", j.customerPhone)
                    .put("startedAtMs", j.startedAtMs)
                    .put("completedAtMs", j.completedAtMs)
                    .put("createdAtMs", j.createdAtMs)
            )
        }
        prefs.edit().putString(KEY_JOBS, arr.toString()).apply()
    }

    private fun saveLedger() {
        val arr = JSONArray()
        _ledger.value.forEach { l ->
            arr.put(
                JSONObject()
                    .put("id", l.id)
                    .put("kind", l.kind.name)
                    .put("title", l.title)
                    .put("category", l.category)
                    .put("amount", l.amount)
                    .put("staffId", l.staffId)
                    .put("staffName", l.staffName)
                    .put("commissionAmount", l.commissionAmount)
                    .put("paymentMethod", l.paymentMethod.name)
                    .put("dateKey", l.dateKey)
                    .put("createdAtMs", l.createdAtMs)
                    .put("invoiceNumber", l.invoiceNumber)
                    .put("customerName", l.customerName)
                    .put("serviceNameEn", l.serviceNameEn)
                    .put("serviceNameAr", l.serviceNameAr)
                    .put("serviceNameMl", l.serviceNameMl)
                    .put("subtotalAmount", l.subtotalAmount)
                    .put("discountAmount", l.discountAmount)
                    .put("vatPct", l.vatPct)
                    .put("vatAmount", l.vatAmount)
                    .put("vatInclusive", l.vatInclusive)
                    .put("exactVatAmount", l.exactVatAmount)
                    .put("exactTotalAmount", l.exactTotalAmount)
                    .put("cashPaid", l.cashPaid)
                    .put("cardPaid", l.cardPaid)
            )
        }
        prefs.edit().putString(KEY_LEDGER, arr.toString()).apply()
    }

    private fun saveAlerts() {
        val arr = JSONArray()
        _alerts.value.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("targetStaffId", a.targetStaffId)
                    .put("targetStaffName", a.targetStaffName)
                    .put("kind", a.kind.name)
                    .put("titleEn", a.titleEn)
                    .put("messageEn", a.messageEn)
                    .put("titleMl", a.titleMl)
                    .put("messageMl", a.messageMl)
                    .put("acknowledged", a.acknowledged)
                    .put("createdAtMs", a.createdAtMs)
            )
        }
        prefs.edit().putString(KEY_ALERTS, arr.toString()).apply()
    }

    private fun saveLeaves() {
        val arr = JSONArray()
        _leaves.value.forEach { lv ->
            arr.put(
                JSONObject()
                    .put("id", lv.id)
                    .put("staffId", lv.staffId)
                    .put("staffName", lv.staffName)
                    .put("dateKey", lv.dateKey)
                    .put("leaveType", lv.leaveType.name)
                    .put("reason", lv.reason)
                    .put("createdAtMs", lv.createdAtMs)
            )
        }
        prefs.edit().putString(KEY_LEAVES, arr.toString()).apply()
    }

    private fun saveCashDrawer() {
        val openObj = JSONObject()
        _openingCashMap.value.forEach { (k, v) -> openObj.put(k, v) }
        val mvArr = JSONArray()
        _cashMovements.value.forEach { mv ->
            mvArr.put(
                JSONObject()
                    .put("id", mv.id)
                    .put("dateKey", mv.dateKey)
                    .put("kind", mv.kind.name)
                    .put("amount", mv.amount)
                    .put("note", mv.note)
                    .put("createdAtMs", mv.createdAtMs)
            )
        }
        prefs.edit()
            .putString(KEY_OPENING_CASH, openObj.toString())
            .putString(KEY_CASH_MOVEMENTS, mvArr.toString())
            .apply()
    }

    private fun loadFromPrefs(): Boolean {
        val accountsStr = prefs.getString(KEY_ACCOUNTS, null) ?: return false
        return try {
            prefs.getString(KEY_CONFIG, null)?.let { str ->
                val o = JSONObject(str)
                val uaeMigrated = prefs.getBoolean(KEY_UAE_DEFAULTS_APPLIED, false)
                val oasisMigrated = prefs.getBoolean(KEY_BRAND_OASIS_APPLIED, false)
                val rawCurr = o.optString("currencySymbol", "AED ")
                val rawVat = o.optInt("vatPct", 5)
                val rawName = o.optString("salonName", "Super Oasis Group")
                val rawNameAr = o.optString("salonNameAr", "مجموعة سوبر اوايسيس")
                val resolvedCurr = if (!uaeMigrated && rawCurr == "₹") "AED " else rawCurr
                val resolvedVat = if (!uaeMigrated && rawVat == 0) 5 else rawVat
                val resolvedName = if (!oasisMigrated && (rawName.isBlank() || rawName == "Royal Cuts Salon")) "Super Oasis Group" else rawName
                val resolvedNameAr = if (!oasisMigrated && (rawNameAr.isBlank() || rawNameAr == "صالون رويال كاتس")) "مجموعة سوبر اوايسيس" else rawNameAr
                _config.value = SalonConfig(
                    salonName = resolvedName,
                    salonNameAr = resolvedNameAr,
                    salonPhone = o.optString("salonPhone", ""),
                    salonAddressEn = o.optString("salonAddressEn", ""),
                    salonAddressAr = o.optString("salonAddressAr", ""),
                    vatNumber = o.optString("vatNumber", ""),
                    vatPct = resolvedVat,
                    vatInclusive = if (!prefs.getBoolean(KEY_VAT_EXCL_DEFAULT_V1, false)) false else o.optBoolean("vatInclusive", false),
                    nextInvoiceNo = o.optInt("nextInvoiceNo", 1004),
                    defaultCommissionPct = o.optInt("defaultCommissionPct", 40),
                    currencySymbol = resolvedCurr,
                    language = o.optString("language", "ml"),
                    darkTheme = o.optBoolean("darkTheme", false),
                    notifyAllTurnsForAdmin = o.optBoolean("notifyAllTurnsForAdmin", true),
                    geofenceEnabled = o.optBoolean("geofenceEnabled", false),
                    shopLatitude = o.optDouble("shopLatitude", 0.0),
                    shopLongitude = o.optDouble("shopLongitude", 0.0),
                    geofenceRadiusMeters = o.optInt("geofenceRadiusMeters", 10)
                )
                if (!uaeMigrated || !oasisMigrated || !prefs.getBoolean(KEY_VAT_EXCL_DEFAULT_V1, false)) {
                    saveConfig()
                    prefs.edit()
                        .putBoolean(KEY_UAE_DEFAULTS_APPLIED, true)
                        .putBoolean(KEY_BRAND_OASIS_APPLIED, true)
                        .putBoolean(KEY_VAT_EXCL_DEFAULT_V1, true)
                        .apply()
                }
            }
            val cabinMigrated = prefs.getBoolean(KEY_CABIN_DEFAULTS_V1, false)
            val defaultCabins = mapOf(
                "u_sajeevan" to "1",
                "u_unni" to "2",
                "u_adil" to "3",
                "u_kochukuttan" to "4",
                "u_sabeer" to "5",
                "u_biju" to "6",
                "u_tharun" to "7",
                "u_vinod" to "8",
                "u_rajesh" to "9"
            )
            val accArr = JSONArray(accountsStr)
            _accounts.value = (0 until accArr.length()).map { i ->
                val o = accArr.getJSONObject(i)
                val accId = o.getString("id")
                val rawCabin = o.optString("cabinNumber", "")
                val resolvedCabin = if (!cabinMigrated && rawCabin.isBlank()) {
                    defaultCabins[accId].orEmpty()
                } else rawCabin
                LocalAccount(
                    id = accId,
                    username = o.getString("username"),
                    passwordSalt = o.getString("passwordSalt"),
                    passwordHash = o.getString("passwordHash"),
                    role = runCatching { UserRole.valueOf(o.getString("role")) }.getOrDefault(UserRole.STYLIST),
                    displayName = o.getString("displayName"),
                    specialty = o.optString("specialty", ""),
                    cabinNumber = resolvedCabin,
                    commissionPct = o.optInt("commissionPct", 40),
                    attendance = runCatching { AttendanceState.valueOf(o.getString("attendance")) }.getOrDefault(AttendanceState.ABSENT),
                    chair = runCatching { ChairState.valueOf(o.getString("chair")) }.getOrDefault(ChairState.OFF_DUTY),
                    queueOrderMs = o.optLong("queueOrderMs", 0L),
                    checkedInAtMs = o.optLong("checkedInAtMs", 0L),
                    lastTurnStartedAtMs = o.optLong("lastTurnStartedAtMs", 0L),
                    breakStartedAtMs = o.optLong("breakStartedAtMs", 0L),
                    vacationStartedAtMs = o.optLong("vacationStartedAtMs", 0L),
                    activeJobId = o.optString("activeJobId", ""),
                    activeCustomerName = o.optString("activeCustomerName", ""),
                    todayJobs = o.optInt("todayJobs", 0),
                    todayRevenue = o.optLong("todayRevenue", 0L),
                    todayCommission = o.optLong("todayCommission", 0L)
                )
            }
            if (!cabinMigrated) {
                saveAccounts()
                prefs.edit().putBoolean(KEY_CABIN_DEFAULTS_V1, true).apply()
            }
            prefs.getString(KEY_SERVICES, null)?.let { str ->
                val arr = JSONArray(str)
                _services.value = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    LocalService(
                        id = o.getString("id"),
                        nameEn = o.getString("nameEn"),
                        nameMl = o.optString("nameMl", ""),
                        nameAr = o.optString("nameAr", ""),
                        price = o.getLong("price"),
                        durationMin = o.getInt("durationMin")
                    )
                }
            }
            prefs.getString(KEY_JOBS, null)?.let { str ->
                val arr = JSONArray(str)
                _jobs.value = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    LocalJob(
                        id = o.getString("id"),
                        customerName = o.getString("customerName"),
                        note = o.optString("note", ""),
                        serviceName = o.getString("serviceName"),
                        serviceNameAr = o.optString("serviceNameAr", ""),
                        serviceNameMl = o.optString("serviceNameMl", ""),
                        price = o.getLong("price"),
                        type = runCatching { JobType.valueOf(o.getString("type")) }.getOrDefault(JobType.WALK_IN),
                        status = runCatching { JobStatus.valueOf(o.getString("status")) }.getOrDefault(JobStatus.WAITING),
                        paymentMethod = runCatching { PayMethod.valueOf(o.getString("paymentMethod")) }.getOrDefault(PayMethod.PENDING),
                        assignedStaffId = o.optString("assignedStaffId", ""),
                        assignedStaffName = o.optString("assignedStaffName", ""),
                        requestedStaffId = o.optString("requestedStaffId", ""),
                        scheduledTimeLabel = o.optString("scheduledTimeLabel", ""),
                        scheduledDateKey = o.optString("scheduledDateKey", ""),
                        customerPhone = o.optString("customerPhone", ""),
                        startedAtMs = o.optLong("startedAtMs", 0L),
                        completedAtMs = o.optLong("completedAtMs", 0L),
                        createdAtMs = o.optLong("createdAtMs", 0L)
                    )
                }
            }
            prefs.getString(KEY_LEDGER, null)?.let { str ->
                val arr = JSONArray(str)
                _ledger.value = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val amt = o.getLong("amount")
                        val rawPm = o.optString("paymentMethod", "CASH")
                        val pm = if (rawPm == "UPI") PayMethod.CARD else runCatching { PayMethod.valueOf(rawPm) }.getOrDefault(PayMethod.CASH)
                        val defaultCash = if (pm == PayMethod.CASH) amt else 0L
                        val defaultCard = if (pm == PayMethod.CARD) amt else 0L
                        LocalLedgerEntry(
                        id = o.getString("id"),
                        kind = runCatching { LedgerKind.valueOf(o.getString("kind")) }.getOrDefault(LedgerKind.INCOME),
                        title = o.getString("title"),
                        category = o.getString("category"),
                        amount = amt,
                        staffId = o.optString("staffId", ""),
                        staffName = o.optString("staffName", ""),
                        commissionAmount = o.optLong("commissionAmount", 0L),
                        paymentMethod = pm,
                        dateKey = o.getString("dateKey"),
                        createdAtMs = o.optLong("createdAtMs", 0L),
                        invoiceNumber = o.optString("invoiceNumber", ""),
                        customerName = o.optString("customerName", ""),
                        serviceNameEn = o.optString("serviceNameEn", ""),
                        serviceNameAr = o.optString("serviceNameAr", ""),
                        serviceNameMl = o.optString("serviceNameMl", ""),
                        subtotalAmount = o.optLong("subtotalAmount", amt),
                        discountAmount = o.optLong("discountAmount", 0L),
                        vatPct = o.optInt("vatPct", 0),
                        vatAmount = o.optLong("vatAmount", 0L),
                        vatInclusive = o.optBoolean("vatInclusive", true),
                        exactVatAmount = o.optDouble("exactVatAmount", 0.0),
                        exactTotalAmount = o.optDouble("exactTotalAmount", 0.0),
                        cashPaid = o.optLong("cashPaid", defaultCash),
                        cardPaid = o.optLong("cardPaid", defaultCard)
                    )
                }
            }
            prefs.getString(KEY_ALERTS, null)?.let { str ->
                val arr = JSONArray(str)
                _alerts.value = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    LocalAlert(
                        id = o.getString("id"),
                        targetStaffId = o.getString("targetStaffId"),
                        targetStaffName = o.getString("targetStaffName"),
                        kind = runCatching { AlertKind.valueOf(o.getString("kind")) }.getOrDefault(AlertKind.YOUR_TURN),
                        titleEn = o.getString("titleEn"),
                        messageEn = o.getString("messageEn"),
                        titleMl = o.optString("titleMl", ""),
                        messageMl = o.optString("messageMl", ""),
                        acknowledged = o.optBoolean("acknowledged", false),
                        createdAtMs = o.optLong("createdAtMs", 0L)
                    )
                }
            }
            prefs.getString(KEY_LEAVES, null)?.let { str ->
                val arr = JSONArray(str)
                _leaves.value = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    LocalLeaveRecord(
                        id = o.getString("id"),
                        staffId = o.getString("staffId"),
                        staffName = o.getString("staffName"),
                        dateKey = o.getString("dateKey"),
                        leaveType = runCatching { LeaveType.valueOf(o.getString("leaveType")) }.getOrDefault(LeaveType.FULL_DAY),
                        reason = o.optString("reason", ""),
                        createdAtMs = o.optLong("createdAtMs", 0L)
                    )
                }
            }
            prefs.getString(KEY_OPENING_CASH, null)?.let { str ->
                val o = JSONObject(str)
                val map = linkedMapOf<String, Long>()
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = o.optLong(k, 0L)
                }
                _openingCashMap.value = map
            }
            prefs.getString(KEY_CASH_MOVEMENTS, null)?.let { str ->
                val arr = JSONArray(str)
                _cashMovements.value = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    LocalCashMovement(
                        id = o.getString("id"),
                        dateKey = o.getString("dateKey"),
                        kind = runCatching { CashMovementKind.valueOf(o.getString("kind")) }.getOrDefault(CashMovementKind.OUT),
                        amount = o.optLong("amount", 0L),
                        note = o.optString("note", ""),
                        createdAtMs = o.optLong("createdAtMs", 0L)
                    )
                }
            }
            _accounts.value.isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val KEY_SESSION_UID = "session_uid"
        private const val KEY_SAVED_LOGIN_UID = "saved_login_uid"
        private const val KEY_SAVED_TOKEN_BLOB = "saved_login_token_blob"
        private const val KEY_SAVED_TOKEN_SALT = "saved_login_token_salt"
        private const val KEY_SAVED_TOKEN_HASH = "saved_login_token_hash"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_REMEMBER_ENABLED = "remember_login_enabled"
        private const val KEY_CONFIG = "config"
        private const val KEY_ACCOUNTS = "accounts"
        private const val KEY_SERVICES = "services"
        private const val KEY_JOBS = "jobs"
        private const val KEY_LEDGER = "ledger"
        private const val KEY_ALERTS = "alerts"
        private const val KEY_LEAVES = "leaves"
        private const val KEY_OPENING_CASH = "opening_cash"
        private const val KEY_CASH_MOVEMENTS = "cash_movements"
        private const val KEY_UAE_DEFAULTS_APPLIED = "uae_defaults_v1"
        private const val KEY_BRAND_OASIS_APPLIED = "brand_oasis_v1"
        private const val KEY_STAFF_LIST_OASIS_V1 = "staff_list_oasis_v1"
        private const val KEY_CABIN_DEFAULTS_V1 = "cabin_defaults_v1"
        private const val KEY_VAT_EXCL_DEFAULT_V1 = "vat_excl_default_v1"
    }
}
