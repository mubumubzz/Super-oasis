package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.local.AttendanceState
import com.example.local.ChairState
import com.example.local.LeaveType
import com.example.local.LocalAccount
import com.example.local.LocalLeaveRecord
import com.example.local.SalonConfig
import com.example.local.UserRole
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassHeroCard
import com.example.ui.theme.LiquidGlassMiniBox
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.TerracottaRose
import com.example.ui.theme.VacationBlue

@Composable
fun AdminStaffScreen(
    isMl: Boolean,
    config: SalonConfig,
    currencySymbol: String,
    salonName: String,
    currentMonthKey: String,
    currentUser: LocalAccount,
    accounts: List<LocalAccount>,
    priorityQueue: List<LocalAccount>,
    leaves: List<LocalLeaveRecord>,
    onSetAttendance: (LocalAccount, AttendanceState) -> Unit,
    onOpenCreateUser: () -> Unit,
    onEditUser: (LocalAccount) -> Unit,
    onEditShopName: () -> Unit,
    onOpenShopLocation: () -> Unit = {},
    onOpenLeaveTracker: (LocalAccount?) -> Unit,
    onDeleteUser: (LocalAccount) -> Unit,
    onResetDailyAttendance: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    val gpsGuard = rememberGpsCheckInGuard(
        isMl = isMl,
        isAdmin = isAdmin,
        config = config,
        onAllowed = { dist ->
            onSetAttendance(currentUser, AttendanceState.PRESENT)
            if (dist != null) {
                onShowToast(if (isMl) "ഷോപ്പിൽ എത്തി (${dist}m) ✓ ചെക്ക് ഇൻ ചെയ്തു" else "At shop (${dist}m) ✓ Checked in")
            }
        }
    )
    var showResetConfirm by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val hasActiveAttendance = accounts.any { it.role == UserRole.STYLIST && (it.attendance == AttendanceState.PRESENT || it.attendance == AttendanceState.BREAK) }
    LaunchedEffect(hasActiveAttendance) {
        while (hasActiveAttendance) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val rankMap = priorityQueue.mapIndexed { idx, a -> a.id to (idx + 1) }.toMap()
    val arrivedOrdered = remember(accounts) {
        accounts.filter {
            it.role == UserRole.STYLIST &&
                (it.attendance == AttendanceState.PRESENT || it.attendance == AttendanceState.BREAK) &&
                it.checkedInAtMs > 0L
        }.sortedBy { it.checkedInAtMs }
    }
    val arrivalRankMap = remember(arrivedOrdered) {
        arrivedOrdered.mapIndexed { idx, a -> a.id to (idx + 1) }.toMap()
    }
    val absentStylists = remember(accounts, arrivalRankMap) {
        accounts.filter { it.role == UserRole.STYLIST && it.id !in arrivalRankMap && it.attendance != AttendanceState.VACATION }
    }
    val vacationStylists = remember(accounts) {
        accounts.filter { it.role == UserRole.STYLIST && it.attendance == AttendanceState.VACATION }
    }
    val visibleAccounts = if (isAdmin) {
        accounts.sortedWith(
            compareBy<LocalAccount> { it.role != UserRole.ADMIN }
                .thenBy {
                    when (it.attendance) {
                        AttendanceState.PRESENT -> 0
                        AttendanceState.BREAK -> 1
                        AttendanceState.ABSENT -> 2
                        AttendanceState.VACATION -> 3
                    }
                }
                .thenBy { it.chair != ChairState.FREE }
                .thenBy { it.queueOrderMs }
        )
    } else {
        accounts.filter { it.id == currentUser.id }
    }

    fun monthLeavesOf(staffId: String): Double =
        leaves.filter { it.staffId == staffId && it.dateKey.startsWith(currentMonthKey) }
            .sumOf { if (it.leaveType == LeaveType.HALF_DAY) 0.5 else 1.0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isAdmin) {
            item {
                LiquidGlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(CircleShape).background(BurnishedBrass.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, null, tint = Color(0xFFEF5350))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isMl) "അഡ്മിൻ പാനൽ" else "Admin Panel",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                val presentCount = accounts.count { it.role == UserRole.STYLIST && it.attendance == AttendanceState.PRESENT }
                                val totalStaffCount = accounts.count { it.role == UserRole.STYLIST }
                                val vacCount = vacationStylists.size
                                Text(
                                    text = "$salonName • " + if (isMl) {
                                        "ഹാജർ: $presentCount/$totalStaffCount" + if (vacCount > 0) " • വെക്കേഷൻ: $vacCount" else ""
                                    } else {
                                        "In: $presentCount/$totalStaffCount" + if (vacCount > 0) " • Vac: $vacCount" else ""
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFF6B8A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = onOpenCreateUser,
                                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("admin_add_user_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isMl) "പുതിയത്" else "Add")
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onEditShopName,
                                border = BorderStroke(1.dp, Color(0xFFEF5350).copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("edit_shop_name_button")
                            ) {
                                Icon(Icons.Filled.Edit, null, tint = Color(0xFFEF5350), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isMl) "ഷോപ്പ് പേര്" else "Shop Name",
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { onOpenLeaveTracker(null) },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_leave_tracker_button")
                            ) {
                                Icon(Icons.Filled.EventBusy, null, tint = Color(0xFFEF5350), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isMl) "ലീവ് (${leaves.count { it.dateKey.startsWith(currentMonthKey) }})" else "Leaves (${leaves.count { it.dateKey.startsWith(currentMonthKey) }})",
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onOpenShopLocation,
                                border = BorderStroke(
                                    1.dp,
                                    if (config.hasShopLocation) SageEmerald else Color.White.copy(alpha = 0.35f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_shop_gps_button")
                            ) {
                                Icon(
                                    Icons.Filled.LocationOn,
                                    null,
                                    tint = if (config.hasShopLocation) SageEmerald else Color(0xFF9BA4B8),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (config.hasShopLocation) {
                                        if (isMl) "GPS (${config.geofenceRadiusMeters}m ✓)" else "GPS (${config.geofenceRadiusMeters}m ✓)"
                                    } else {
                                        if (isMl) "ഷോപ്പ് GPS" else "Shop GPS"
                                    },
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { showResetConfirm = true },
                                border = BorderStroke(1.dp, TerracottaRose.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reset_attendance_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, null, tint = Color(0xFFFF8A80), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isMl) "പുതിയ ദിവസം" else "Clear Day",
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Admin-only Today's Arrival Order Board (First -> Last)
            item {
                LiquidGlassCard(
                    accentBorderColor = SageEmerald.copy(alpha = 0.55f),
                    borderWidth = 1.2.dp,
                    modifier = Modifier.fillMaxWidth().testTag("admin_arrival_order_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isMl) "ഇന്ന് ആദ്യം വന്നത് → അവസാനം വന്നത്" else "Today's Arrival Order (First → Last)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (isMl) {
                                        "ആദ്യം ചെക്ക് ഇൻ ചെയ്തയാൾ മുതൽ ഡ്യൂട്ടി സമയം എണ്ണും"
                                    } else {
                                        "Duty timer counts from each staff member's check-in"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(color = SageEmerald.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = "${arrivedOrdered.size}/${arrivedOrdered.size + absentStylists.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SageEmerald,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (arrivedOrdered.isEmpty()) {
                            Text(
                                text = if (isMl) "ഇന്ന് ഇതുവരെ ആരും അറ്റൻഡൻസ് ഇട്ടിട്ടില്ല. ആദ്യം വരുന്നയാൾ ചെക്ക് ഇൻ ചെയ്യുമ്പോൾ ഇവിടെ #1 ആദ്യം കാണിക്കും." else "No check-ins yet today. The first person to check in appears here as #1 First.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            arrivedOrdered.forEachIndexed { idx, s ->
                                val isFirst = idx == 0
                                val isLast = arrivedOrdered.size >= 2 && idx == arrivedOrdered.lastIndex
                                val statusColor = if (s.attendance == AttendanceState.PRESENT) SageEmerald else BurnishedBrass
                                val ordBadge = when {
                                    isFirst -> if (isMl) "#1 ആദ്യം" else "#1 First"
                                    isLast -> if (isMl) "#${idx + 1} അവസാനം" else "#${idx + 1} Last"
                                    else -> "#${idx + 1}"
                                }
                                LiquidGlassMiniBox(
                                    tintColor = if (isFirst) SageEmerald else if (isLast) BurnishedBrass else null,
                                    accentBorderColor = if (isFirst) SageEmerald else if (isLast) BurnishedBrass else null,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = (if (isFirst) SageEmerald else if (isLast) BurnishedBrass else MaterialTheme.colorScheme.primary).copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = ordBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (isFirst) SageEmerald else if (isLast) BurnishedBrass else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                maxLines = 1
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = s.displayName.substringBefore("(").trim() +
                                                    if (s.cabinNumber.isNotBlank()) " • C${s.cabinNumber}" else "",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = (if (isMl) "എത്തിയത്: " else "In: ") + formatEpochShort(s.checkedInAtMs) +
                                                    (if (s.attendance == AttendanceState.BREAK) (if (isMl) " • ബ്രേക്കിൽ" else " • Break") else ""),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = if (s.attendance == AttendanceState.PRESENT) {
                                                formatTimerHms(s.checkedInAtMs, nowMs)
                                            } else {
                                                if (isMl) "ബ്രേക്ക്" else "BRK"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = statusColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        if (absentStylists.isNotEmpty()) {
                            Text(
                                text = (if (isMl) "ഇന്ന് വന്നിട്ടില്ല (${absentStylists.size}): " else "Absent today (${absentStylists.size}): ") +
                                    absentStylists.joinToString(", ") { it.displayName.substringBefore("(").trim() },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (vacationStylists.isNotEmpty()) {
                            Surface(
                                color = VacationBlue.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = (if (isMl) "വെക്കേഷനിൽ (${vacationStylists.size} • സ്ഥിരം ON): " else "On Vacation (${vacationStylists.size} • stays ON): ") +
                                        vacationStylists.joinToString(", ") { it.displayName.substringBefore("(").trim() },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = VacationBlue,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        items(visibleAccounts, key = { it.id }) { acc ->
            val rank = rankMap[acc.id]
            val chairColor = when {
                acc.attendance == AttendanceState.VACATION -> VacationBlue
                acc.chair == ChairState.FREE -> MaterialTheme.colorScheme.onSurface
                acc.chair == ChairState.BUSY -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val chairLabel = when {
                acc.attendance == AttendanceState.VACATION -> if (isMl) "വെക്കേഷൻ" else "Vacation"
                acc.chair == ChairState.FREE -> if (isMl) "ഫ്രീ" else "Free"
                acc.chair == ChairState.BUSY -> if (isMl) "പണിയിൽ" else "Busy"
                acc.attendance == AttendanceState.BREAK -> if (isMl) "ബ്രേക്ക്" else "Break"
                else -> if (isMl) "ഓഫ്" else "Off"
            }
            val canToggleAtt = isAdmin || acc.id == currentUser.id
            val leaveDays = monthLeavesOf(acc.id)
            val leaveLabel = if (leaveDays % 1.0 == 0.0) "${leaveDays.toInt()}" else "$leaveDays"

            LiquidGlassCard(
                accentBorderColor = when {
                    rank == 1 -> BurnishedBrass
                    acc.id == currentUser.id -> SageEmerald
                    else -> null
                },
                borderWidth = if (rank == 1 || acc.id == currentUser.id) 1.5.dp else 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(
                                if (rank == 1) BurnishedBrass else chairColor.copy(alpha = 0.14f)
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (rank != null) "#$rank" else initialsOf(acc.displayName),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (rank == 1) Color.White else chairColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(acc.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (acc.cabinNumber.isNotBlank()) {
                                    Surface(
                                        color = BurnishedBrass.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (isMl) "ക്യാബിൻ ${acc.cabinNumber}" else "Cabin ${acc.cabinNumber}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = BurnishedBrass,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    color = if (acc.role == UserRole.ADMIN) MaterialTheme.colorScheme.primaryContainer else chairColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (acc.role == UserRole.ADMIN) "ADMIN" else chairLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (acc.role == UserRole.ADMIN) MaterialTheme.colorScheme.primary else chairColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = "@${acc.username}" +
                                    (if (acc.specialty.isNotBlank()) " • ${acc.specialty}" else "") +
                                    (if (acc.role == UserRole.STYLIST) " • ${acc.commissionPct}/${100 - acc.commissionPct}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (acc.role == UserRole.STYLIST) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val dotColor = when (acc.attendance) {
                                        AttendanceState.PRESENT -> SageEmerald
                                        AttendanceState.BREAK -> BurnishedBrass
                                        AttendanceState.VACATION -> VacationBlue
                                        AttendanceState.ABSENT -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.AccessTime,
                                        contentDescription = null,
                                        tint = dotColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = when {
                                            acc.attendance == AttendanceState.PRESENT && acc.checkedInAtMs > 0L -> {
                                                val arrOrd = arrivalRankMap[acc.id]
                                                val ordTag = when {
                                                    arrOrd == 1 -> if (isMl) " (#1 ആദ്യം)" else " (#1 First)"
                                                    arrOrd != null && arrivedOrdered.size >= 2 && arrOrd == arrivedOrdered.size -> if (isMl) " (#$arrOrd അവസാനം)" else " (#$arrOrd Last)"
                                                    arrOrd != null -> " (#$arrOrd)"
                                                    else -> ""
                                                }
                                                (if (isMl) "എത്തിയത്: " else "Arrived: ") + formatEpochShort(acc.checkedInAtMs) + ordTag +
                                                    " • ${formatTimerHms(acc.checkedInAtMs, nowMs)}"
                                            }
                                            acc.attendance == AttendanceState.BREAK -> {
                                                val arr = if (acc.checkedInAtMs > 0L) {
                                                    (if (isMl) "എത്തിയത്: " else "In: ") + formatEpochShort(acc.checkedInAtMs) + " • "
                                                } else ""
                                                val brk = if (acc.breakStartedAtMs > 0L) formatEpochShort(acc.breakStartedAtMs) else ""
                                                arr + (if (isMl) "ബ്രേക്ക് $brk • പ്രയോറിറ്റി മാറ്റി" else "Break $brk • rotated")
                                            }
                                            acc.attendance == AttendanceState.VACATION -> {
                                                val since = formatEpochDateShort(acc.vacationStartedAtMs)
                                                if (isMl) {
                                                    (if (since.isNotBlank()) "വെക്കേഷൻ ($since മുതൽ) • " else "വെക്കേഷൻ ON • ") + "ചെക്ക് ഇൻ ചെയ്യുമ്പോൾ മാറും"
                                                } else {
                                                    (if (since.isNotBlank()) "Vacation since $since • " else "Vacation ON • ") + "clears on check-in"
                                                }
                                            }
                                            else -> {
                                                if (isMl) "അറ്റൻഡൻസ് ഇട്ടിട്ടില്ല (Absent)" else "Not checked in yet"
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = dotColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (isAdmin) {
                            Row {
                                if (acc.role == UserRole.STYLIST) {
                                    IconButton(onClick = { onOpenLeaveTracker(acc) }, modifier = Modifier.testTag("leave_user_${acc.username}")) {
                                        Icon(Icons.Filled.EventBusy, contentDescription = "Log leave", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { onEditUser(acc) }, modifier = Modifier.testTag("edit_user_${acc.username}")) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit user", modifier = Modifier.size(18.dp))
                                }
                                if (acc.id != currentUser.id) {
                                    IconButton(onClick = { onDeleteUser(acc) }, modifier = Modifier.testTag("delete_user_${acc.username}")) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete user", tint = TerracottaRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (canToggleAtt && acc.role != UserRole.ADMIN) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = acc.attendance == AttendanceState.PRESENT,
                                onClick = {
                                    if (!isAdmin && acc.id == currentUser.id) {
                                        gpsGuard.verifyAndProceed()
                                    } else {
                                        onSetAttendance(acc, AttendanceState.PRESENT)
                                    }
                                },
                                label = {
                                    Text(
                                        if (gpsGuard.isChecking && !isAdmin && acc.id == currentUser.id) {
                                            if (isMl) "GPS..." else "GPS..."
                                        } else {
                                            if (isMl) "ഹാജർ" else "Present"
                                        },
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("att_present_${acc.username}")
                            )
                            FilterChip(
                                selected = acc.attendance == AttendanceState.BREAK,
                                onClick = {
                                    if (!isAdmin) gpsGuard.clearError()
                                    onSetAttendance(acc, AttendanceState.BREAK)
                                },
                                label = { Text(if (isMl) "ബ്രേക്ക്" else "Break", maxLines = 1) },
                                modifier = Modifier.testTag("att_break_${acc.username}")
                            )
                            FilterChip(
                                selected = acc.attendance == AttendanceState.ABSENT,
                                onClick = {
                                    if (!isAdmin) gpsGuard.clearError()
                                    onSetAttendance(acc, AttendanceState.ABSENT)
                                },
                                label = { Text(if (isMl) "ഇല്ല (1 ദിവസം)" else "Absent", maxLines = 1) },
                                modifier = Modifier.testTag("att_absent_${acc.username}")
                            )
                            FilterChip(
                                selected = acc.attendance == AttendanceState.VACATION,
                                onClick = {
                                    if (!isAdmin) gpsGuard.clearError()
                                    val next = if (acc.attendance == AttendanceState.VACATION) AttendanceState.ABSENT else AttendanceState.VACATION
                                    onSetAttendance(acc, next)
                                },
                                label = { Text(if (isMl) "വെക്കേഷൻ" else "Vacation", maxLines = 1) },
                                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VacationBlue.copy(alpha = 0.2f),
                                    selectedLabelColor = VacationBlue
                                ),
                                modifier = Modifier.testTag("att_vacation_${acc.username}")
                            )
                        }
                        if (!isAdmin && acc.id == currentUser.id && gpsGuard.errorMessage != null) {
                            Surface(
                                color = TerracottaRose.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = gpsGuard.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = TerracottaRose,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (acc.role == UserRole.STYLIST && (isAdmin || acc.id == currentUser.id)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatSmall(if (isMl) "ഇന്നത്തെ പണി" else "Jobs", "${acc.todayJobs}", Modifier.weight(1f))
                            StatSmall(if (isMl) "വരുമാനം" else "Sales", formatCurrency(acc.todayRevenue, currencySymbol), Modifier.weight(1f))
                            StatSmall(if (isMl) "സ്റ്റാഫ് (${acc.commissionPct}%)" else "Share (${acc.commissionPct}%)", formatCurrency(acc.todayCommission, currencySymbol), Modifier.weight(1f))
                            StatSmall(if (isMl) "ലീവ്" else "Leaves", leaveLabel, Modifier.weight(0.85f))
                        }
                    }
                }
            }
        }

        // Strict privacy: Non-admin staff see ONLY their own card — never other staff's check-in or turn details.
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(if (isMl) "പുതിയ ദിവസം തുടങ്ങണോ?" else "Start a New Day?") },
            text = {
                Text(
                    if (isMl) {
                        "ഇന്നത്തെ അറ്റൻഡൻസും ടൈമറും ക്ലിയർ ചെയ്യും. വെക്കേഷനിൽ (Vacation) ഉള്ളവർ അവർ ചെക്ക് ഇൻ ചെയ്യുന്നതുവരെ വെക്കേഷനിൽ തന്നെ തുടരും."
                    } else {
                        "This clears today's attendance and duty timers so arrival order (#1 First → Last) starts fresh. Staff on Vacation remain on Vacation until they check in."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetDailyAttendance()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaRose, contentColor = Color.White),
                    modifier = Modifier.height(48.dp).testTag("admin_confirm_reset_attendance_button")
                ) {
                    Text(if (isMl) "ക്ലിയർ ചെയ്യുക" else "Clear Day")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }, modifier = Modifier.height(48.dp)) {
                    Text(if (isMl) "വേണ്ട" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatSmall(label: String, value: String, modifier: Modifier = Modifier) {
    LiquidGlassMiniBox(shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
