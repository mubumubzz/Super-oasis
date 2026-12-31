package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.local.AccountingRange
import com.example.local.AttendanceState
import com.example.local.ChairState
import com.example.local.JobStatus
import com.example.local.JobType
import com.example.local.LocalAccount
import com.example.local.LocalJob
import com.example.local.LocalLedgerEntry
import com.example.local.LocalSalonStore
import com.example.local.LocalService
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import com.example.cloud.CloudSyncController
import com.example.local.UserRole
import com.example.ui.theme.GlassIconChip
import com.example.ui.theme.GlassNavItem
import com.example.ui.theme.FloatingGlassNavBar
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.LiquidGlassPill
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.theme.LocalSalonDarkTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun shiftDayKey(dayKey: String, delta: Int): String {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = sdf.parse(dayKey) ?: return dayKey
        cal.add(Calendar.DAY_OF_YEAR, delta)
        sdf.format(cal.time)
    } catch (_: Exception) {
        dayKey
    }
}

private fun shiftMonthKey(monthKey: String, delta: Int): String {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = sdf.parse(monthKey) ?: return monthKey
        cal.add(Calendar.MONTH, delta)
        sdf.format(cal.time)
    } catch (_: Exception) {
        monthKey
    }
}

private data class NavDest(
    val labelEn: String,
    val labelMl: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalonAppShell(
    store: LocalSalonStore,
    currentUser: LocalAccount,
    showNotifBanner: Boolean,
    onRequestNotifPermission: () -> Unit,
    onLogout: () -> Unit,
    cloudController: CloudSyncController? = null,
    connectedEmail: String = "",
    onSignOutCloud: () -> Unit = {}
) {
    val config by store.config.collectAsStateWithLifecycle()
    val accounts by store.accounts.collectAsStateWithLifecycle()
    val services by store.services.collectAsStateWithLifecycle()
    val jobs by store.jobs.collectAsStateWithLifecycle()
    val ledger by store.ledger.collectAsStateWithLifecycle()
    val alerts by store.alerts.collectAsStateWithLifecycle()
    val leaves by store.leaves.collectAsStateWithLifecycle()
    val openingCashMap by store.openingCashMap.collectAsStateWithLifecycle()
    val cashMovements by store.cashMovements.collectAsStateWithLifecycle()
    val toast by store.toast.collectAsStateWithLifecycle()
    val biometricEnabled by store.biometricEnabled.collectAsStateWithLifecycle()
    val savedLoginUser by store.savedLoginUser.collectAsStateWithLifecycle()
    val cloudMeta = cloudController?.cloudMeta?.collectAsStateWithLifecycle()?.value
    val isSyncing = cloudController?.isSyncing?.collectAsStateWithLifecycle()?.value ?: false
    val lastSyncedAtMs = cloudController?.lastSyncedAtMs?.collectAsStateWithLifecycle()?.value ?: 0L
    val syncError = cloudController?.syncError?.collectAsStateWithLifecycle()?.value

    val isMl = config.language != "en"
    val isAdmin = currentUser.role == UserRole.ADMIN
    val snackbarHostState = remember { SnackbarHostState() }
    val todayKey = remember { store.todayKey() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var accountingRange by remember { mutableStateOf(AccountingRange.TODAY) }
    var selectedDayKey by remember { mutableStateOf(todayKey) }
    var selectedMonthKey by remember { mutableStateOf(todayKey.take(7)) }

    // Modal state
    var newJobModalType by remember { mutableStateOf<JobType?>(null) }
    var bookingToAssign by remember { mutableStateOf<LocalJob?>(null) }
    var jobToBill by remember { mutableStateOf<LocalJob?>(null) }
    var receiptToView by remember { mutableStateOf<LocalLedgerEntry?>(null) }
    var showCreateUserDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<LocalAccount?>(null) }
    var showAddExpense by remember { mutableStateOf(false) }
    var showAddService by remember { mutableStateOf(false) }
    var editingService by remember { mutableStateOf<LocalService?>(null) }
    var showBillingSettings by remember { mutableStateOf(false) }
    var showLeaveTracker by remember { mutableStateOf(false) }
    var leaveTrackerStaff by remember { mutableStateOf<LocalAccount?>(null) }
    var showOpeningCashDialog by remember { mutableStateOf(false) }
    var showCashMovementDialog by remember { mutableStateOf(false) }
    var showShopLocationDialog by remember { mutableStateOf(false) }
    var showCloudSyncDialog by remember { mutableStateOf(false) }
    var showCloudOfflineDialog by remember { mutableStateOf(false) }

    LaunchedEffect(toast) {
        val msg = toast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            store.clearToast()
        }
    }

    val priorityQueue = remember(accounts) {
        accounts.filter { it.attendance == AttendanceState.PRESENT && it.chair == ChairState.FREE }
            .sortedBy { it.queueOrderMs }
    }
    val activeJobs = remember(jobs) {
        jobs.filter { it.status == JobStatus.IN_PROGRESS }.sortedBy { it.startedAtMs }
    }
    val waitingJobs = remember(jobs) {
        jobs.filter { it.status == JobStatus.WAITING && it.type != JobType.APPOINTMENT }.sortedBy { it.createdAtMs }
    }
    val visibleActiveJobs = remember(activeJobs, isAdmin, currentUser.id) {
        if (isAdmin) activeJobs else activeJobs.filter { it.assignedStaffId == currentUser.id }
    }
    val appointments = remember(jobs, isAdmin, currentUser.id) {
        jobs.filter {
            it.status == JobStatus.WAITING &&
                it.type == JobType.APPOINTMENT &&
                (isAdmin || it.requestedStaffId == currentUser.id)
        }
            .sortedWith(compareBy<LocalJob> { it.scheduledDateKey.ifBlank { "9999-99-99" } }.thenBy { it.scheduledTimeLabel }.thenBy { it.createdAtMs })
    }
    val visibleWaitingJobs = remember(waitingJobs, priorityQueue, isAdmin, currentUser.id) {
        if (isAdmin) waitingJobs else waitingJobs.filter {
            it.requestedStaffId == currentUser.id ||
                (it.requestedStaffId.isEmpty() && priorityQueue.firstOrNull()?.id == currentUser.id)
        }
    }
    val summary = remember(ledger, accountingRange, selectedDayKey, selectedMonthKey, isAdmin, currentUser.id) {
        store.summarizeAccounts(
            range = accountingRange,
            onlyStaffId = if (isAdmin) null else currentUser.id,
            monthKey = selectedMonthKey,
            dayKey = selectedDayKey
        )
    }
    val dailyCash = remember(ledger, openingCashMap, cashMovements, selectedDayKey) {
        store.dailyCashSummary(selectedDayKey)
    }
    val myMonthLeaves = remember(leaves, currentUser.id, selectedMonthKey) {
        store.leaveCountForMonth(currentUser.id, selectedMonthKey)
    }
    val unreadAlerts = remember(alerts, isAdmin, currentUser.id) {
        alerts.count { !it.acknowledged && (isAdmin || it.targetStaffId == currentUser.id) }
    }

    val destinations = remember(isAdmin) {
        listOf(
            NavDest("Queue", "ക്യൂ", Icons.Filled.FormatListNumbered, Icons.Outlined.FormatListNumbered, "nav_queue"),
            if (isAdmin) {
                NavDest("Admin", "അഡ്മിൻ", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
            } else {
                NavDest("My Duty", "എന്റെ ഡ്യൂട്ടി", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_staff")
            },
            NavDest("Bills", "ബിൽ", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_accounts"),
            NavDest("Alerts", "അലേർട്ട്", Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_alerts")
        )
    }

    val isDark = LocalSalonDarkTheme.current

    LiquidGlassBackground(darkTheme = isDark) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = if (isAdmin) {
                                    Modifier.clickable { showBillingSettings = true }
                                } else {
                                    Modifier
                                }
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.brand_logo_round),
                                    contentDescription = config.salonName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                )
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = config.salonName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isAdmin) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = "Edit shop name",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LiquidGlassPill(
                                        text = if (isAdmin) "ADMIN • @${currentUser.username}" else "@${currentUser.username}",
                                        containerColor = if (isAdmin) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                        } else {
                                            if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.70f)
                                        },
                                        borderColor = if (isAdmin) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                                        } else {
                                            if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.90f)
                                        },
                                        contentColor = if (isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                }
                            }
                        },
                        actions = {
                            if (cloudController != null) {
                                GlassIconChip(
                                    onClick = { showCloudSyncDialog = true },
                                    modifier = Modifier.testTag("topbar_cloud_sync_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudDone,
                                        contentDescription = "Cloud Sync",
                                        tint = if (isSyncing) com.example.ui.theme.BurnishedBrass else com.example.ui.theme.SageEmerald,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            } else {
                                GlassIconChip(
                                    onClick = { showCloudOfflineDialog = true },
                                    modifier = Modifier.testTag("topbar_cloud_offline_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = "Cloud Sync Offline",
                                        tint = com.example.ui.theme.TerracottaRose,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            GlassIconChip(
                                onClick = { store.toggleDarkTheme() },
                                modifier = Modifier.testTag("toggle_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (config.darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = if (config.darkTheme) "Switch to Light Theme" else "Switch to Dark Theme",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            TextButton(
                                onClick = { store.toggleLanguage() },
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .background(
                                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.74f),
                                        shape = RoundedCornerShape(50)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.92f),
                                        shape = RoundedCornerShape(50)
                                    )
                                    .testTag("toggle_language_button")
                            ) {
                                Text(
                                    text = if (isMl) "EN" else "മലയാളം",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        val navItems = destinations.mapIndexed { idx, dest ->
                            GlassNavItem(
                                label = if (isMl) dest.labelMl else dest.labelEn,
                                contentDesc = dest.labelEn,
                                selectedIcon = dest.selectedIcon,
                                unselectedIcon = dest.unselectedIcon,
                                tag = dest.tag,
                                badgeCount = if (idx == 3) unreadAlerts else 0
                            )
                        }
                        FloatingGlassNavBar(
                            items = navItems,
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it }
                        )
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail) {
                        NavigationRail(containerColor = if (isDark) Color(0xFF141824).copy(alpha = 0.75f) else Color.White.copy(alpha = 0.72f)) {
                            destinations.forEachIndexed { idx, dest ->
                                val selected = selectedTab == idx
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = idx },
                                icon = {
                                    val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
                                    if (idx == 3 && unreadAlerts > 0) {
                                        BadgedBox(badge = { Badge { Text("$unreadAlerts") } }) {
                                            Icon(iconVector, contentDescription = dest.labelEn, modifier = Modifier.size(22.dp))
                                        }
                                    } else {
                                        Icon(iconVector, contentDescription = dest.labelEn, modifier = Modifier.size(22.dp))
                                    }
                                },
                                label = { Text(if (isMl) dest.labelMl else dest.labelEn, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> QueueFloorScreen(
                            isMl = isMl,
                            config = config,
                            currencySymbol = config.currencySymbol,
                            todayKey = todayKey,
                            currentUser = currentUser,
                            priorityQueue = priorityQueue,
                            allAccounts = accounts,
                            activeJobs = visibleActiveJobs,
                            waitingJobs = visibleWaitingJobs,
                            appointments = appointments,
                            showNotifBanner = showNotifBanner,
                            onRequestNotifPermission = onRequestNotifPermission,
                            onOpenNewJob = { newJobModalType = it },
                            onAssignBooking = { bookingToAssign = it },
                            onStartWaitingJob = { job, staff -> store.startWaitingJob(job.id, staff.id) },
                            onCompleteJob = { job -> jobToBill = job },
                            onCancelJob = { job -> store.cancelJob(job.id) },
                            onSetAttendance = { acc, st -> store.setAttendance(acc.id, st) },
                            onResetDailyAttendance = { store.resetDailyAttendance() },
                            onShowToast = { store.showToast(it) }
                        )

                        1 -> AdminStaffScreen(
                            isMl = isMl,
                            config = config,
                            currencySymbol = config.currencySymbol,
                            salonName = config.salonName,
                            currentMonthKey = selectedMonthKey,
                            currentUser = currentUser,
                            accounts = accounts,
                            priorityQueue = priorityQueue,
                            leaves = leaves,
                            onSetAttendance = { acc, st -> store.setAttendance(acc.id, st) },
                            onOpenCreateUser = { showCreateUserDialog = true },
                            onEditUser = { acc -> editingUser = acc },
                            onEditShopName = { showBillingSettings = true },
                            onOpenShopLocation = { showShopLocationDialog = true },
                            onOpenLeaveTracker = { staff ->
                                leaveTrackerStaff = staff
                                showLeaveTracker = true
                            },
                            onDeleteUser = { acc ->
                                store.deleteUserAccount(acc.id).onFailure {
                                    store.showToast(it.message ?: "Error")
                                }
                            },
                            onResetDailyAttendance = { store.resetDailyAttendance() },
                            onShowToast = { store.showToast(it) }
                        )

                        2 -> AccountingScreen(
                            isMl = isMl,
                            currencySymbol = config.currencySymbol,
                            isAdmin = isAdmin,
                            range = accountingRange,
                            todayKey = todayKey,
                            selectedDayKey = selectedDayKey,
                            selectedMonthKey = selectedMonthKey,
                            summary = summary,
                            dailyCash = dailyCash,
                            myMonthLeaves = myMonthLeaves,
                            onSelectRange = { accountingRange = it },
                            onShiftDay = { delta -> selectedDayKey = shiftDayKey(selectedDayKey, delta) },
                            onShiftMonth = { delta -> selectedMonthKey = shiftMonthKey(selectedMonthKey, delta) },
                            onOpenAddExpense = { showAddExpense = true },
                            onEditOpeningCash = { showOpeningCashDialog = true },
                            onOpenCashMovement = { showCashMovementDialog = true },
                            onDeleteCashMovement = { id -> store.deleteCashMovement(id) },
                            onViewReceipt = { entry -> receiptToView = entry },
                            onDeleteEntry = { id -> store.deleteLedgerEntry(id) }
                        )

                        3 -> AlertsScreen(
                            config = config,
                            currentUser = currentUser,
                            alerts = alerts,
                            services = services,
                            biometricEnabled = biometricEnabled,
                            hasSavedLogin = savedLoginUser != null,
                            cloudConnectedEmail = connectedEmail,
                            onToggleBiometric = { store.setBiometricEnabled(it) },
                            onClearSavedLogin = {
                                store.clearSavedLogin()
                                store.showToast(if (isMl) "സേവ് ചെയ്ത ലോഗിൻ നീക്കം ചെയ്തു" else "Saved login cleared")
                            },
                            onOpenCloudSync = { showCloudSyncDialog = true },
                            onAcknowledge = { store.acknowledgeAlert(it) },
                            onToggleLanguage = { store.toggleLanguage() },
                            onToggleDarkTheme = { store.toggleDarkTheme() },
                            onToggleNotifyAll = { enabled ->
                                store.updateSalonSettings(config.salonName, config.defaultCommissionPct, enabled)
                            },
                            onOpenAddService = {
                                editingService = null
                                showAddService = true
                            },
                            onEditService = { svc ->
                                editingService = svc
                                showAddService = true
                            },
                            onDeleteService = { store.deleteService(it) },
                            onOpenBillingSettings = { showBillingSettings = true },
                            onResetSampleData = { store.resetToSampleData() },
                            onLogout = onLogout
                        )
                    }
                }
            }
        }
    }
    }

    // --- Modals ---

    newJobModalType?.let { initial ->
        NewJobDialog(
            isMl = isMl,
            currencySymbol = config.currencySymbol,
            todayKey = todayKey,
            currentUser = currentUser,
            initialType = initial,
            services = services,
            accounts = accounts,
            priorityQueue = priorityQueue,
            onDismiss = { newJobModalType = null },
            onCreate = { cust, phone, note, svcEn, svcAr, svcMl, price, type, reqId, dateKey, time, startNow ->
                store.createJob(
                    customerName = cust,
                    note = note,
                    serviceName = svcEn,
                    price = price,
                    type = type,
                    requestedStaffId = reqId,
                    scheduledTimeLabel = time,
                    startNow = startNow,
                    serviceNameAr = svcAr,
                    serviceNameMl = svcMl,
                    scheduledDateKey = dateKey,
                    customerPhone = phone
                )
                newJobModalType = null
            }
        )
    }

    bookingToAssign?.let { booking ->
        AssignBookingStaffDialog(
            isMl = isMl,
            booking = booking,
            accounts = accounts,
            onDismiss = { bookingToAssign = null },
            onAssign = { staffId ->
                store.reassignJobStaff(booking.id, staffId)
                bookingToAssign = null
            }
        )
    }

    jobToBill?.let { job ->
        val assigned = accounts.firstOrNull { it.id == job.assignedStaffId }
        CompleteJobBillDialog(
            isMl = isMl,
            config = config,
            job = job,
            staff = assigned,
            onDismiss = { jobToBill = null },
            onConfirm = { subtotal, discount, method, cashPaid, cardPaid, vatPct, vatInclusive ->
                val createdReceipt = store.completeJob(
                    jobId = job.id,
                    finalPrice = subtotal,
                    discountAmount = discount,
                    method = method,
                    cashPaid = cashPaid,
                    cardPaid = cardPaid,
                    vatPctOverride = vatPct,
                    vatInclusiveOverride = vatInclusive
                )
                jobToBill = null
                if (createdReceipt != null) {
                    receiptToView = createdReceipt
                }
            }
        )
    }

    receiptToView?.let { entry ->
        ReceiptPreviewDialog(
            entry = entry,
            config = config,
            isMl = isMl,
            onDismiss = { receiptToView = null }
        )
    }

    if (showCreateUserDialog || editingUser != null) {
        val editing = editingUser
        CreateEditUserDialog(
            isMl = isMl,
            editing = editing,
            defaultCommissionPct = config.defaultCommissionPct,
            onDismiss = {
                showCreateUserDialog = false
                editingUser = null
            },
            onSubmit = { uname, pwd, name, spec, cabin, role, comm, present ->
                val res = if (editing == null) {
                    store.createUserAccount(uname, pwd, name, spec, cabin, role, comm, present)
                } else {
                    store.updateUserAccount(editing.id, uname, name, spec, cabin, role, comm, pwd.ifBlank { null })
                }
                if (res.isSuccess) {
                    showCreateUserDialog = false
                    editingUser = null
                }
                res
            }
        )
    }

    if (showAddExpense) {
        AddExpenseDialog(
            isMl = isMl,
            currencySymbol = config.currencySymbol,
            onDismiss = { showAddExpense = false },
            onAdd = { title, cat, amt, method ->
                val targetDate = if (accountingRange == AccountingRange.TODAY) selectedDayKey else todayKey
                store.addExpense(title, cat, amt, method, targetDate)
                showAddExpense = false
            }
        )
    }

    if (showAddService || editingService != null) {
        val svc = editingService
        AddEditServiceDialog(
            isMl = isMl,
            currencySymbol = config.currencySymbol,
            editing = svc,
            onDismiss = {
                showAddService = false
                editingService = null
            },
            onSave = { en, ml, ar, price, min ->
                if (svc == null) {
                    store.addService(en, ml, ar, price, min)
                } else {
                    store.updateService(svc.id, en, ml, ar, price, min)
                }
                showAddService = false
                editingService = null
            }
        )
    }

    if (showLeaveTracker) {
        LeaveTrackerDialog(
            isMl = isMl,
            isAdmin = isAdmin,
            accounts = accounts,
            leaves = leaves,
            initialStaff = leaveTrackerStaff,
            todayKey = todayKey,
            onDismiss = {
                showLeaveTracker = false
                leaveTrackerStaff = null
            },
            onAddLeave = { staffId, dateKey, type, reason ->
                store.addLeave(staffId, dateKey, type, reason)
            },
            onDeleteLeave = { id ->
                store.deleteLeave(id)
            }
        )
    }

    if (showOpeningCashDialog) {
        OpeningCashDialog(
            isMl = isMl,
            currencySymbol = config.currencySymbol,
            dayKey = selectedDayKey,
            currentAmount = dailyCash.openingCash,
            onDismiss = { showOpeningCashDialog = false },
            onSave = { amt ->
                store.setOpeningCash(selectedDayKey, amt)
                showOpeningCashDialog = false
            }
        )
    }

    if (showCashMovementDialog) {
        CashMovementDialog(
            isMl = isMl,
            currencySymbol = config.currencySymbol,
            dayKey = selectedDayKey,
            onDismiss = { showCashMovementDialog = false },
            onSave = { kind, amt, note ->
                store.addCashMovement(selectedDayKey, kind, amt, note)
                showCashMovementDialog = false
            }
        )
    }

    if (showBillingSettings) {
        BillingSettingsDialog(
            isMl = isMl,
            config = config,
            onDismiss = { showBillingSettings = false },
            onSave = { nameEn, nameAr, phone, addrEn, addrAr, vatNo, vatPct, vatInclusive, currency ->
                store.updateBillingSettings(nameEn, nameAr, phone, addrEn, addrAr, vatNo, vatPct, vatInclusive, currency)
                showBillingSettings = false
            }
        )
    }

    if (showShopLocationDialog) {
        ShopLocationDialog(
            isMl = isMl,
            config = config,
            onDismiss = { showShopLocationDialog = false },
            onSave = { enabled, lat, lon, radius ->
                store.updateGeofenceSettings(enabled, lat, lon, radius)
                showShopLocationDialog = false
            }
        )
    }

    if (showCloudSyncDialog) {
        CloudSyncDialog(
            isMl = isMl,
            connectedEmail = connectedEmail,
            meta = cloudMeta,
            isSyncing = isSyncing,
            lastSyncedAtMs = lastSyncedAtMs,
            syncError = syncError,
            onDismiss = { showCloudSyncDialog = false },
            onAddApprovedEmail = { email, onDone ->
                cloudController?.addApprovedEmail(email, onDone)
                    ?: onDone(Result.failure(IllegalStateException("Cloud not connected")))
            },
            onRemoveApprovedEmail = { email ->
                cloudController?.removeApprovedEmail(email)
            },
            onSyncNow = { cloudController?.pushLocalDataToCloud() },
            onSignOutCloud = {
                showCloudSyncDialog = false
                onSignOutCloud()
            }
        )
    }

    if (showCloudOfflineDialog) {
        AlertDialog(
            onDismissRequest = { showCloudOfflineDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = com.example.ui.theme.TerracottaRose
                )
            },
            title = {
                Text(if (isMl) "Cloud Sync ഓഫ് ആണ്" else "Cloud Sync Not Configured")
            },
            text = {
                Text(
                    if (isMl) {
                        "ഈ APK ബിൽഡിൽ google-services.json ഇല്ലാത്തതിനാൽ ആപ്പ് ലോക്കൽ മോഡിലാണ് പ്രവർത്തിക്കുന്നത്. അതുകൊണ്ട് രണ്ട് ഫോണുകൾ തമ്മിൽ സിങ്ക് ആകില്ല.\n\nസിങ്ക് ആക്കാൻ GitHub Repo → Settings → Secrets → Actions-ൽ GOOGLE_SERVICES_JSON ചേർത്ത് പുതിയ APK ബിൽഡ് ചെയ്യുക."
                    } else {
                        "This APK was built without google-services.json, so data is stored locally on this phone only and will not sync across devices.\n\nTo enable Google Cloud Sync, add GOOGLE_SERVICES_JSON in GitHub Repo Settings → Secrets → Actions and rebuild the APK."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showCloudOfflineDialog = false },
                    modifier = Modifier.testTag("cloud_offline_ok_button")
                ) {
                    Text(if (isMl) "മനസ്സിലായി" else "OK")
                }
            }
        )
    }
}
