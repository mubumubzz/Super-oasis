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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.PersonAdd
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.local.AttendanceState
import com.example.local.ChairState
import com.example.local.LeaveType
import com.example.local.LocalAccount
import com.example.local.LocalLeaveRecord
import com.example.local.UserRole
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassHeroCard
import com.example.ui.theme.LiquidGlassMiniBox
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.TerracottaRose

@Composable
fun AdminStaffScreen(
    isMl: Boolean,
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
    onOpenLeaveTracker: (LocalAccount?) -> Unit,
    onDeleteUser: (LocalAccount) -> Unit
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    val rankMap = priorityQueue.mapIndexed { idx, a -> a.id to (idx + 1) }.toMap()
    val visibleAccounts = if (isAdmin) {
        accounts.sortedWith(
            compareBy<LocalAccount> { it.role != UserRole.ADMIN }
                .thenBy { it.attendance != AttendanceState.PRESENT }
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
                                Text(
                                    text = "$salonName • " + (if (isMl) "ഹാജർ: $presentCount/$totalStaffCount" else "In: $presentCount/$totalStaffCount"),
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
                    }
                }
            }
        }

        items(visibleAccounts, key = { it.id }) { acc ->
            val rank = rankMap[acc.id]
            val chairColor = when (acc.chair) {
                ChairState.FREE -> MaterialTheme.colorScheme.onSurface
                ChairState.BUSY -> MaterialTheme.colorScheme.primary
                ChairState.OFF_DUTY -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val chairLabel = when (acc.chair) {
                ChairState.FREE -> if (isMl) "ഫ്രീ" else "Free"
                ChairState.BUSY -> if (isMl) "പണിയിൽ" else "Busy"
                ChairState.OFF_DUTY -> if (acc.attendance == AttendanceState.BREAK) {
                    if (isMl) "ബ്രേക്ക്" else "Break"
                } else {
                    if (isMl) "ഓഫ്" else "Off"
                }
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
                                                (if (isMl) "എത്തിയത്: " else "Arrived: ") + formatEpochShort(acc.checkedInAtMs) +
                                                    (if (isMl) " • ഡ്യൂട്ടിയിൽ" else " • On duty")
                                            }
                                            acc.attendance == AttendanceState.BREAK -> {
                                                val arr = if (acc.checkedInAtMs > 0L) {
                                                    (if (isMl) "എത്തിയത്: " else "In: ") + formatEpochShort(acc.checkedInAtMs) + " • "
                                                } else ""
                                                val brk = if (acc.breakStartedAtMs > 0L) formatEpochShort(acc.breakStartedAtMs) else ""
                                                arr + (if (isMl) "ബ്രേക്ക് $brk • പ്രയോറിറ്റി മാറ്റി" else "Break $brk • rotated")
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = acc.attendance == AttendanceState.PRESENT,
                                onClick = { onSetAttendance(acc, AttendanceState.PRESENT) },
                                label = { Text(if (isMl) "ഹാജർ" else "Present", maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = acc.attendance == AttendanceState.BREAK,
                                onClick = { onSetAttendance(acc, AttendanceState.BREAK) },
                                label = { Text(if (isMl) "ബ്രേക്ക്" else "Break", maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = acc.attendance == AttendanceState.ABSENT,
                                onClick = { onSetAttendance(acc, AttendanceState.ABSENT) },
                                label = { Text(if (isMl) "ഇല്ല" else "Absent", maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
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

        // For non-admin staff: show strictly Turn Order (names + rank ONLY — zero sales, jobs, leaves, or details)
        if (!isAdmin) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isMl) "അടുത്ത ഊഴം (ടേൺ ഓർഡർ മാത്രം)" else "Next Turn Order (Names Only)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (priorityQueue.isEmpty()) {
                            Text(
                                text = if (isMl) "ഇപ്പോൾ ആരും ക്യൂവിൽ ഇല്ല" else "No staff currently in queue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            priorityQueue.forEachIndexed { idx, qStaff ->
                                val isMe = qStaff.id == currentUser.id
                                LiquidGlassMiniBox(
                                    tintColor = if (idx == 0 || isMe) BurnishedBrass else null,
                                    accentBorderColor = if (idx == 0) BurnishedBrass else if (isMe) SageEmerald else null,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(if (idx == 0) BurnishedBrass else MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "#${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (idx == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = qStaff.displayName.substringBefore("(").trim() +
                                                if (qStaff.cabinNumber.isNotBlank()) " • C${qStaff.cabinNumber}" else "",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (idx == 0 || isMe) FontWeight.Bold else FontWeight.Medium),
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (idx == 0) {
                                            Text(
                                                text = if (isMl) "അടുത്തത്" else "Next",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = BurnishedBrass
                                            )
                                        } else if (isMe) {
                                            Text(
                                                text = if (isMl) "നിങ്ങൾ" else "You",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = SageEmerald
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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
