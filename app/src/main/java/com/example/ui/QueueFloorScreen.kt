package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.local.AttendanceState
import com.example.local.JobType
import com.example.local.LocalAccount
import com.example.local.LocalJob
import com.example.local.SalonConfig
import com.example.local.UserRole
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassHeroCard
import com.example.ui.theme.LiquidGlassMiniBox
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.MintEmeraldGlow
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.TerracottaRose
import com.example.ui.theme.VacationBlue
import com.example.ui.theme.WarmAmberGlow
import kotlinx.coroutines.delay

@Composable
fun QueueFloorScreen(
    isMl: Boolean,
    config: SalonConfig,
    currencySymbol: String,
    todayKey: String,
    currentUser: LocalAccount,
    priorityQueue: List<LocalAccount>,
    allAccounts: List<LocalAccount>,
    activeJobs: List<LocalJob>,
    waitingJobs: List<LocalJob>,
    appointments: List<LocalJob>,
    showNotifBanner: Boolean,
    onRequestNotifPermission: () -> Unit,
    onOpenNewJob: (JobType) -> Unit,
    onAssignBooking: (LocalJob) -> Unit,
    onStartWaitingJob: (LocalJob, LocalAccount) -> Unit,
    onCompleteJob: (LocalJob) -> Unit,
    onCancelJob: (LocalJob) -> Unit,
    onSetAttendance: (LocalAccount, AttendanceState) -> Unit = { _, _ -> },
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
                onShowToast(
                    if (isMl) "ഷോപ്പിൽ എത്തി (${dist}m) ✓ ചെക്ക് ഇൻ ചെയ്തു" else "At shop (${dist}m) ✓ Checked in"
                )
            }
        }
    )
    var floorMode by remember { mutableIntStateOf(0) } // 0 = Live Queue, 1 = Bookings
    var showResetAttendanceConfirm by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val hasRunningTimers = activeJobs.isNotEmpty() ||
        currentUser.attendance == AttendanceState.PRESENT ||
        currentUser.attendance == AttendanceState.BREAK ||
        (isAdmin && allAccounts.any { it.role == UserRole.STYLIST && (it.attendance == AttendanceState.PRESENT || it.attendance == AttendanceState.BREAK) })
    LaunchedEffect(hasRunningTimers) {
        while (hasRunningTimers) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val nextUp = priorityQueue.firstOrNull()
    val myQueueRank = remember(priorityQueue, currentUser.id) {
        val idx = priorityQueue.indexOfFirst { it.id == currentUser.id }
        if (idx >= 0) idx + 1 else 0
    }
    val isMyTurn = nextUp?.id == currentUser.id
    val accountsById = remember(allAccounts) { allAccounts.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (showNotifBanner) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (isMl) "നിങ്ങളുടെ പണിയാകുമ്പോൾ അലേർട്ട് ലഭിക്കാൻ നോട്ടിഫിക്കേഷൻ ഓൺ ചെയ്യുക" else "Enable notifications for targeted turn alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRequestNotifPermission) {
                            Text(if (isMl) "ഓൺ ചെയ്യുക" else "Enable", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = isMyTurn) {
                Surface(
                    color = BurnishedBrass,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(EspressoDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMl) "അടുത്തത് നിങ്ങളുടെ പണിയാണ്!" else "It's Your Turn Next!",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = if (isMl) "കസ്റ്റമറെ സ്വീകരിക്കാൻ തയ്യാറാകൂ" else "Get ready for the next customer",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }

        // Attendance Check-In & Live Duty Timer Card (visible to BOTH Staff & Admin!)
        if (!isAdmin) {
            item {
                val isPresent = currentUser.attendance == AttendanceState.PRESENT
                val isBreak = currentUser.attendance == AttendanceState.BREAK
                val isVacation = currentUser.attendance == AttendanceState.VACATION
                val timerStartMs = when {
                    isPresent -> currentUser.checkedInAtMs
                    isBreak -> currentUser.breakStartedAtMs
                    else -> 0L
                }
                val accentColor = when {
                    isPresent -> SageEmerald
                    isBreak -> BurnishedBrass
                    isVacation -> VacationBlue
                    else -> MaterialTheme.colorScheme.primary
                }
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    tintColor = accentColor,
                    accentBorderColor = accentColor,
                    borderWidth = 1.5.dp,
                    modifier = Modifier.fillMaxWidth().testTag("staff_checkin_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        isPresent -> Icons.Filled.CheckCircle
                                        isBreak -> Icons.Filled.AccessTime
                                        isVacation -> Icons.Filled.FlightTakeoff
                                        else -> Icons.Filled.Login
                                    },
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = when {
                                        isPresent -> if (isMl) "അറ്റൻഡൻസ് ടൈമർ: ON ✓" else "Attendance Timer: ON ✓"
                                        isBreak -> if (isMl) "ബ്രേക്ക് ടൈമർ: ON" else "Break Timer: ON"
                                        isVacation -> if (isMl) "വെക്കേഷൻ മോഡ്: ON" else "Vacation Mode: ON"
                                        else -> if (isMl) "ഷോപ്പിൽ എത്തിയോ? (ടൈമർ OFF)" else "Arrived at shop? (Timer OFF)"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = when {
                                        isPresent && currentUser.checkedInAtMs > 0L -> {
                                            (if (isMl) "വന്ന സമയം: " else "Checked in: ") + formatEpochShort(currentUser.checkedInAtMs)
                                        }
                                        isBreak && currentUser.checkedInAtMs > 0L -> {
                                            (if (isMl) "വന്ന സമയം: " else "In: ") + formatEpochShort(currentUser.checkedInAtMs) +
                                                (if (isMl) " • ബ്രേക്കിലാണ്" else " • On break")
                                        }
                                        isVacation -> {
                                            val since = formatEpochDateShort(currentUser.vacationStartedAtMs)
                                            if (isMl) {
                                                (if (since.isNotBlank()) "തുടങ്ങിയത്: $since • " else "") + "ചെക്ക് ഇൻ ചെയ്യുമ്പോൾ താനെ ഓപ്പൺ ആകും"
                                            } else {
                                                (if (since.isNotBlank()) "Since $since • " else "") + "Auto-clears when you check in"
                                            }
                                        }
                                        else -> {
                                            if (isMl) "അറ്റൻഡൻസ് ബട്ടൺ അമർത്തിയാൽ ടൈമറും ഡ്യൂട്ടിയും തുടങ്ങും" else "Tap Check In to start timer & join the queue"
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (timerStartMs > 0L) {
                                Surface(
                                    color = accentColor,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("duty_live_timer_badge")
                                ) {
                                    Text(
                                        text = formatTimerHms(timerStartMs, nowMs),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        if (config.hasShopLocation) {
                            Surface(
                                color = SageEmerald.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().testTag("staff_gps_lock_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.LocationOn, null, tint = SageEmerald, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (isMl) {
                                            "GPS ലോക്ക് ON • ഷോപ്പിന്റെ ${config.geofenceRadiusMeters}m ഉള്ളിൽ എത്തുമ്പോൾ മാത്രം ചെക്ക് ഇൻ"
                                        } else {
                                            "GPS Lock ON • Check in only within ${config.geofenceRadiusMeters}m of shop"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SageEmerald
                                    )
                                }
                            }
                        }

                        if (gpsGuard.errorMessage != null) {
                            Surface(
                                color = TerracottaRose.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, TerracottaRose.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().testTag("staff_gps_error_banner")
                            ) {
                                Text(
                                    text = gpsGuard.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = TerracottaRose,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                !isPresent -> {
                                    Button(
                                        onClick = { gpsGuard.verifyAndProceed() },
                                        enabled = !gpsGuard.isChecking,
                                        colors = ButtonDefaults.buttonColors(containerColor = SageEmerald, contentColor = Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("quick_checkin_button")
                                    ) {
                                        if (gpsGuard.isChecking) {
                                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (isMl) "GPS പരിശോധിക്കുന്നു..." else "Checking GPS...", maxLines = 1)
                                        } else {
                                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    isBreak -> if (isMl) "തിരികെ (ക്യൂവിൽ)" else "Return"
                                                    isVacation -> if (isMl) "ഡ്യൂട്ടിയിൽ ചേരുക (ON)" else "Check In (End Vacation)"
                                                    else -> if (isMl) "ചെക്ക് ഇൻ (ടൈമർ ON)" else "Check In (Start Timer)"
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isBreak) {
                                        OutlinedButton(
                                            onClick = {
                                                gpsGuard.clearError()
                                                onSetAttendance(currentUser, AttendanceState.ABSENT)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(0.8f).height(48.dp).testTag("quick_checkout_button")
                                        ) {
                                            Text(if (isMl) "ഓഫ്" else "Off", maxLines = 1)
                                        }
                                    } else if (!isVacation) {
                                        OutlinedButton(
                                            onClick = {
                                                gpsGuard.clearError()
                                                onSetAttendance(currentUser, AttendanceState.VACATION)
                                            },
                                            border = BorderStroke(1.dp, VacationBlue.copy(alpha = 0.7f)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(0.9f).height(48.dp).testTag("quick_vacation_button")
                                        ) {
                                            Text(if (isMl) "വെക്കേഷൻ" else "Vacation", color = VacationBlue, maxLines = 1)
                                        }
                                    }
                                }
                                else -> {
                                    OutlinedButton(
                                        onClick = {
                                            gpsGuard.clearError()
                                            onSetAttendance(currentUser, AttendanceState.BREAK)
                                        },
                                        border = BorderStroke(1.dp, BurnishedBrass),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("quick_break_button")
                                    ) {
                                        Icon(Icons.Filled.AccessTime, null, tint = BurnishedBrass, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isMl) "ബ്രേക്ക്" else "Break", color = BurnishedBrass, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            gpsGuard.clearError()
                                            onSetAttendance(currentUser, AttendanceState.ABSENT)
                                        },
                                        border = BorderStroke(1.dp, TerracottaRose.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("quick_checkout_button")
                                    ) {
                                        Text(if (isMl) "ഡ്യൂട്ടി ഓഫ്" else "Check Out", color = TerracottaRose, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                val allStylists = allAccounts.filter { it.role == UserRole.STYLIST }
                val arrivedOrdered = allStylists
                    .filter { (it.attendance == AttendanceState.PRESENT || it.attendance == AttendanceState.BREAK) && it.checkedInAtMs > 0L }
                    .sortedBy { it.checkedInAtMs }
                val arrivalRankMap = arrivedOrdered.mapIndexed { idx, s -> s.id to (idx + 1) }.toMap()
                val totalArrived = arrivedOrdered.size
                val absentStylists = allStylists.filter { it.id !in arrivalRankMap && it.attendance != AttendanceState.VACATION }
                val vacationStylists = allStylists.filter { it.attendance == AttendanceState.VACATION }
                val sortedStylists = arrivedOrdered + absentStylists + vacationStylists
                val presentCount = allStylists.count { it.attendance == AttendanceState.PRESENT }
                val vacCount = vacationStylists.size

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMl) "ആദ്യം വന്ന ക്രമം & അറ്റൻഡൻസ്" else "Arrival Order & Attendance",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (totalArrived == 0) {
                                    if (isMl) "ആദ്യം ചെക്ക് ഇൻ ചെയ്യുന്നയാൾ മുതൽ ടൈമർ തുടങ്ങും" else "Timer starts when first staff checks in"
                                } else {
                                    if (isMl) {
                                        "ഹാജർ: $presentCount/${allStylists.size}" + (if (vacCount > 0) " • വെക്കേഷൻ: $vacCount" else "") + " • ആദ്യം → അവസാനം"
                                    } else {
                                        "On Duty: $presentCount/${allStylists.size}" + (if (vacCount > 0) " • Vac: $vacCount" else "") + " • First → Last"
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { showResetAttendanceConfirm = true },
                            modifier = Modifier.height(48.dp).testTag("queue_reset_attendance_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = TerracottaRose, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isMl) "പുതിയ ദിവസം" else "Clear Day",
                                color = TerracottaRose,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sortedStylists, key = { "att_${it.id}" }) { s ->
                            val isPres = s.attendance == AttendanceState.PRESENT
                            val isBrk = s.attendance == AttendanceState.BREAK
                            val isVac = s.attendance == AttendanceState.VACATION
                            val arrRank = arrivalRankMap[s.id]
                            val isFirstArr = arrRank == 1
                            val isLastArr = arrRank != null && totalArrived >= 2 && arrRank == totalArrived
                            val chipColor = when {
                                isPres -> SageEmerald
                                isBrk -> BurnishedBrass
                                isVac -> VacationBlue
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val badgeLabel = when {
                                isFirstArr -> if (isMl) "#1 ആദ്യം" else "#1 First"
                                isLastArr -> if (isMl) "#$arrRank അവസാനം" else "#$arrRank Last"
                                arrRank != null -> "#$arrRank"
                                isVac -> if (isMl) "വെക്കേഷൻ" else "Vacation"
                                else -> if (isMl) "വന്നിട്ടില്ല" else "Not In"
                            }
                            val badgeColor = when {
                                isFirstArr -> SageEmerald
                                isLastArr -> BurnishedBrass
                                arrRank != null -> MaterialTheme.colorScheme.primary
                                isVac -> VacationBlue
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            LiquidGlassCard(
                                shape = RoundedCornerShape(16.dp),
                                tintColor = if (isPres || isBrk || isVac) chipColor else null,
                                accentBorderColor = if (isFirstArr) SageEmerald else if (isPres || isBrk || isVac) chipColor else null,
                                borderWidth = if (isFirstArr || isPres || isBrk || isVac) 1.4.dp else 1.dp,
                                shadowElevation = 2.dp,
                                modifier = Modifier.width(164.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = badgeColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                maxLines = 1
                                            )
                                        }
                                        if (s.cabinNumber.isNotBlank()) {
                                            Text(
                                                text = "C${s.cabinNumber}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = BurnishedBrass
                                            )
                                        }
                                    }
                                    Text(
                                        text = s.displayName.substringBefore("(").trim(),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            arrRank != null && s.checkedInAtMs > 0L -> (if (isMl) "എത്തിയത്: " else "In: ") + formatEpochShort(s.checkedInAtMs)
                                            isVac -> {
                                                val since = formatEpochDateShort(s.vacationStartedAtMs)
                                                if (since.isNotBlank()) (if (isMl) "തുടങ്ങിയത്: $since" else "Since $since") else (if (isMl) "ദീർഘ അവധി" else "Ongoing off")
                                            }
                                            else -> if (isMl) "സമയം രേഖപ്പെടുത്തിയിട്ടില്ല" else "No check-in yet"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = when {
                                            isPres && s.checkedInAtMs > 0L -> "ON • ${formatTimerHms(s.checkedInAtMs, nowMs)}"
                                            isBrk -> if (isMl) "ബ്രേക്ക് • ${formatElapsedSinceMs(s.breakStartedAtMs, nowMs)}" else "BRK • ${formatElapsedSinceMs(s.breakStartedAtMs, nowMs)}"
                                            isVac -> if (isMl) "ഓൺ (സ്ഥിരം)" else "ON (Persistent)"
                                            else -> if (isMl) "ടൈമർ OFF" else "Timer OFF"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = chipColor,
                                        maxLines = 1
                                    )
                                    Button(
                                        onClick = {
                                            val nextState = when (s.attendance) {
                                                AttendanceState.ABSENT, AttendanceState.BREAK, AttendanceState.VACATION -> AttendanceState.PRESENT
                                                AttendanceState.PRESENT -> AttendanceState.BREAK
                                            }
                                            onSetAttendance(s, nextState)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isPres) BurnishedBrass else SageEmerald,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_att_toggle_${s.username}")
                                    ) {
                                        Text(
                                            text = when (s.attendance) {
                                                AttendanceState.ABSENT -> if (isMl) "ചെക്ക് ഇൻ (ON)" else "Check In"
                                                AttendanceState.BREAK -> if (isMl) "തിരികെ (ON)" else "Return"
                                                AttendanceState.VACATION -> if (isMl) "ഡ്യൂട്ടി (ON)" else "Return"
                                                AttendanceState.PRESENT -> if (isMl) "ബ്രേക്ക്" else "Break"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showResetAttendanceConfirm) {
                    AlertDialog(
                        onDismissRequest = { showResetAttendanceConfirm = false },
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
                                    showResetAttendanceConfirm = false
                                    onResetDailyAttendance()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TerracottaRose, contentColor = Color.White),
                                modifier = Modifier.height(48.dp).testTag("confirm_reset_attendance_button")
                            ) {
                                Text(if (isMl) "ക്ലിയർ ചെയ്യുക" else "Clear Day")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showResetAttendanceConfirm = false }, modifier = Modifier.height(48.dp)) {
                                Text(if (isMl) "വേണ്ട" else "Cancel")
                            }
                        }
                    )
                }
            }
        }

        // Queue vs Bookings switcher
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = floorMode == 0,
                    onClick = { floorMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("floor_tab_queue")
                ) {
                    Text(
                        if (isAdmin) {
                            if (isMl) "ലൈവ് ക്യൂ (${priorityQueue.size})" else "Live Queue (${priorityQueue.size})"
                        } else {
                            if (isMl) "എന്റെ ക്യൂ" else "My Queue"
                        },
                        maxLines = 1
                    )
                }
                SegmentedButton(
                    selected = floorMode == 1,
                    onClick = { floorMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("floor_tab_bookings")
                ) {
                    Text(
                        if (isAdmin) {
                            if (isMl) "ബുക്കിംഗ് (${appointments.size})" else "Bookings (${appointments.size})"
                        } else {
                            if (isMl) "എന്റെ ബുക്കിംഗ് (${appointments.size})" else "My Bookings (${appointments.size})"
                        },
                        maxLines = 1
                    )
                }
            }
        }

        if (floorMode == 1) {
            item {
                LiquidGlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(BurnishedBrass.copy(alpha = 0.28f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Event, null, tint = Color(0xFFFF6B8A))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMl) "ടൈം ബുക്കിംഗുകൾ" else "Time-Slot Bookings",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = if (isMl) "കസ്റ്റമർ വരുന്ന സമയം ചേർക്കുക / സ്റ്റാഫിന് അസൈൻ ചെയ്യുക" else "Save customer arrival times & assign to staff",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA9B2C5)
                            )
                        }
                        Button(
                            onClick = { onOpenNewJob(JobType.APPOINTMENT) },
                            colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp).testTag("add_booking_button")
                        ) {
                            Icon(Icons.Filled.Event, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isMl) "+ ബുക്ക്" else "+ Book", maxLines = 1)
                        }
                    }
                }
            }

            if (appointments.isEmpty()) {
                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.EventAvailable, null, tint = BurnishedBrass, modifier = Modifier.size(36.dp))
                            Text(if (isMl) "ഇപ്പോൾ ബുക്കിംഗുകൾ ഒന്നുമില്ല" else "No bookings yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (isMl) "ഒരാൾ വരുന്ന സമയം പറഞ്ഞാൽ ഇവിടെ ചേർക്കാം." else "Tap + Book to schedule a customer arrival time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(appointments, key = { it.id }) { booking ->
                    val assigned = if (booking.requestedStaffId.isNotEmpty()) accountsById[booking.requestedStaffId] else null
                    val startTarget = assigned ?: nextUp
                    val canStart = startTarget != null && (isAdmin || startTarget.id == currentUser.id)
                    val dateLabel = when {
                        booking.scheduledDateKey.isBlank() || booking.scheduledDateKey == todayKey -> if (isMl) "ഇന്ന്" else "Today"
                        else -> booking.scheduledDateKey.takeLast(5)
                    }

                    LiquidGlassCard(
                        accentBorderColor = if (assigned != null) BurnishedBrass else null,
                        borderWidth = if (assigned != null) 1.4.dp else 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = BurnishedBrass,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = booking.scheduledTimeLabel.ifBlank { "--:--" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(booking.customerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${booking.serviceName} • ${formatCurrency(booking.price, currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (booking.customerPhone.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Filled.Phone, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                            Text(booking.customerPhone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text(
                                        text = if (assigned != null) {
                                            (if (isMl) "അസൈൻ ചെയ്തത്: " else "Assigned: ") + assigned.displayName.substringBefore("(").trim()
                                        } else {
                                            if (isMl) "ആർക്കും (ഓട്ടോ #1)" else "Anyone (Auto #1)"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (assigned != null) BurnishedBrass else SageEmerald
                                    )
                                    if (booking.note.isNotBlank()) {
                                        Text(booking.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isAdmin) {
                                    OutlinedButton(
                                        onClick = { onAssignBooking(booking) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("assign_booking_${booking.id}")
                                    ) {
                                        Icon(Icons.Filled.SwapHoriz, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isMl) "അസൈൻ" else "Assign", maxLines = 1)
                                    }
                                }
                                if (canStart && startTarget != null) {
                                    Button(
                                        onClick = { onStartWaitingJob(booking, startTarget) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("start_booking_${booking.id}")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isMl) "തുടങ്ങുക" else "Start", maxLines = 1)
                                    }
                                }
                                if (isAdmin || booking.requestedStaffId == currentUser.id) {
                                    IconButton(onClick = { onCancelJob(booking) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel booking", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (floorMode == 0) {
        item {
            LiquidGlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = BurnishedBrass.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (isAdmin) {
                                            if (isMl) "അടുത്ത ഊഴം" else "Up Next"
                                        } else {
                                            if (isMl) "എന്റെ ഡ്യൂട്ടി നില" else "My Duty Status"
                                        },
                                        color = BurnishedBrass,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (isAdmin) {
                                        nextUp?.displayName ?: if (isMl) "നിലവിൽ ആരും ഫ്രീയല്ല" else "No Staff Free"
                                    } else {
                                        when {
                                            isMyTurn -> if (isMl) "അടുത്തത് നിങ്ങളാണ്!" else "You're #1 Next!"
                                            myQueueRank > 0 -> if (isMl) "ക്യൂ നമ്പർ #$myQueueRank" else "Your Queue #$myQueueRank"
                                            currentUser.attendance == AttendanceState.BREAK -> if (isMl) "നിങ്ങൾ ബ്രേക്കിലാണ്" else "On Break"
                                            currentUser.attendance == AttendanceState.VACATION -> if (isMl) "വെക്കേഷനിലാണ്" else "On Vacation"
                                            activeJobs.isNotEmpty() -> if (isMl) "നിങ്ങൾ പണിയിലാണ്" else "You're In Chair"
                                            else -> if (isMl) "ചെക്ക് ഇൻ ചെയ്തിട്ടില്ല" else "Not Checked In"
                                        }
                                    },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFFF6F1EA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val heroTime = if (isAdmin) nextUp?.queueOrderMs ?: 0L else currentUser.checkedInAtMs
                                if (heroTime > 0L) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.AccessTime, null, tint = Color(0xFFCBBFAF), modifier = Modifier.size(14.dp))
                                        Text(
                                            text = if (isAdmin) {
                                                (if (isMl) "അവസാന പണി: " else "Last turn: ") + formatEpochShort(heroTime)
                                            } else {
                                                (if (isMl) "ചെക്ക് ഇൻ: " else "Checked in: ") + formatEpochShort(heroTime)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFCBBFAF)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(if (!isAdmin && myQueueRank == 0) Color.White.copy(alpha = 0.16f) else BurnishedBrass),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isAdmin) {
                                        if (nextUp != null) "#1" else "—"
                                    } else {
                                        if (myQueueRank > 0) "#$myQueueRank" else "—"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isAdmin) {
                                FloorPill(if (isMl) "ഫ്രീ" else "Free", "${priorityQueue.size}", MintEmeraldGlow, Modifier.weight(1f))
                                FloorPill(if (isMl) "പണിയിൽ" else "Busy", "${activeJobs.size}", WarmAmberGlow, Modifier.weight(1f))
                                FloorPill(if (isMl) "ക്യൂവിൽ" else "Waiting", "${waitingJobs.size}", Color(0xFFC5CEE0), Modifier.weight(1f))
                            } else {
                                FloorPill(if (isMl) "എന്റെ ക്യൂ" else "My Rank", if (myQueueRank > 0) "#$myQueueRank" else "—", MintEmeraldGlow, Modifier.weight(1f))
                                FloorPill(if (isMl) "എന്റെ പണി" else "My Jobs", "${activeJobs.size}", WarmAmberGlow, Modifier.weight(1f))
                                FloorPill(if (isMl) "അപ്കമിംഗ്" else "Upcoming", "${appointments.size}", Color(0xFFC5CEE0), Modifier.weight(1f))
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onOpenNewJob(JobType.WALK_IN) },
                                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("new_walkin_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isMl) "പുതിയ കസ്റ്റമർ" else "New Walk-In", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onOpenNewJob(JobType.REGULAR) },
                                border = BorderStroke(1.dp, BurnishedBrass.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF6F1EA)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("regular_customer_button")
                            ) {
                                Icon(Icons.Filled.Star, null, tint = BurnishedBrass, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isMl) "സ്ഥിരം കസ്റ്റമർ" else "Regular", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = { onOpenNewJob(JobType.APPOINTMENT) },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF6F1EA)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("quick_book_button")
                        ) {
                            Icon(Icons.Filled.Event, null, tint = Color(0xFFEF5350), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isMl) "സമയം ബുക്ക് ചെയ്യുക (${appointments.size})" else "Book Time Slot (${appointments.size})", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Priority Queue strip (Admin sees all; Staff sees strictly their own position only)
        if (isAdmin) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isMl) "പ്രയോറിറ്റി ക്യൂ (സമയക്രമത്തിൽ)" else "Priority Queue (by Time)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (priorityQueue.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isMl) "സ്റ്റാഫ് ടാബിൽ അറ്റൻഡൻസ് ഓൺ ചെയ്യുക" else "Mark staff present in the Admin/Staff tab",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(priorityQueue, key = { _, a -> a.id }) { idx, barber ->
                                val isFirst = idx == 0
                                val isMe = barber.id == currentUser.id
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    tintColor = if (isFirst) MaterialTheme.colorScheme.primaryContainer else null,
                                    accentBorderColor = when {
                                        isFirst -> BurnishedBrass
                                        isMe -> SageEmerald
                                        else -> null
                                    },
                                    borderWidth = if (isFirst || isMe) 1.5.dp else 1.dp,
                                    shadowElevation = 4.dp,
                                    modifier = Modifier.width(136.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = if (isFirst) BurnishedBrass else MaterialTheme.colorScheme.surfaceVariant,
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = "#${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isFirst) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (barber.cabinNumber.isNotBlank()) {
                                                Surface(
                                                    color = if (isFirst) Color.White.copy(alpha = 0.24f) else BurnishedBrass.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "C${barber.cabinNumber}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isFirst) MaterialTheme.colorScheme.onPrimaryContainer else BurnishedBrass,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        maxLines = 1
                                                    )
                                                }
                                            } else if (isMe) {
                                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                            }
                                        }
                                        Text(
                                            text = barber.displayName.substringBefore("(").trim(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isFirst) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatEpochShort(barber.queueOrderMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isFirst) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "@${barber.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isFirst) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.62f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Chairs
        if (activeJobs.isNotEmpty()) {
            item {
                Text(
                    text = (if (isMl) "നിലവിൽ പണിയിലുള്ളവർ" else "In Chair Now") + " (${activeJobs.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(activeJobs, key = { it.id }) { job ->
                val canAct = isAdmin || job.assignedStaffId == currentUser.id
                LiquidGlassCard(
                    accentBorderColor = TerracottaRose.copy(alpha = 0.72f),
                    borderWidth = 1.2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier.size(40.dp).clip(CircleShape).background(TerracottaRose.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(initialsOf(job.assignedStaffName), style = MaterialTheme.typography.labelLarge, color = TerracottaRose)
                                }
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(job.assignedStaffName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                        val assignedCabin = accountsById[job.assignedStaffId]?.cabinNumber.orEmpty()
                                        if (assignedCabin.isNotBlank()) {
                                            Surface(color = BurnishedBrass.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
                                                Text(
                                                    text = if (isMl) "ക്യാബിൻ $assignedCabin" else "Cabin $assignedCabin",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = BurnishedBrass,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (job.type == JobType.REGULAR) {
                                            Surface(color = BurnishedBrass.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                                Text(
                                                    if (isMl) "സ്ഥിരം" else "Regular",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = BurnishedBrass,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (canAct) {
                                            "${job.customerName} • ${job.serviceName}"
                                        } else {
                                            if (isMl) "പണിയിൽ" else "In Chair"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatElapsedSinceMs(job.startedAtMs, nowMs), style = MaterialTheme.typography.titleSmall, color = TerracottaRose)
                                if (canAct) {
                                    Text(formatCurrency(job.price, currencySymbol), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (if (isMl) "തുടങ്ങിയ സമയം: " else "Started: ") + formatEpochShort(job.startedAtMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canAct) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onCancelJob(job) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                    Button(
                                        onClick = { onCompleteJob(job) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SageEmerald),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp).testTag("complete_job_${job.id}")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isMl) "കഴിഞ്ഞു / ബിൽ" else "Bill")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Waiting Customers
        if (waitingJobs.isNotEmpty()) {
            item {
                Text(
                    text = (if (isMl) "കാത്തിരിക്കുന്ന കസ്റ്റമേഴ്സ്" else "Waiting Customers") + " (${waitingJobs.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(waitingJobs, key = { it.id }) { job ->
                val isRegular = job.type == JobType.REGULAR
                val suggested = if (job.requestedStaffId.isNotEmpty()) {
                    accountsById[job.requestedStaffId] ?: nextUp
                } else {
                    nextUp
                }
                val canStart = suggested != null && (isAdmin || suggested.id == currentUser.id)
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    accentBorderColor = if (isRegular) BurnishedBrass else null,
                    borderWidth = if (isRegular) 1.4.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(job.customerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Surface(
                                    color = if (isRegular) BurnishedBrass.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = when (job.type) {
                                            JobType.REGULAR -> if (isMl) "സ്ഥിരം" else "Regular"
                                            JobType.APPOINTMENT -> if (isMl) "ബുക്കിംഗ്" else "Appt"
                                            JobType.WALK_IN -> if (isMl) "വാക്ക്-ഇൻ" else "Walk-In"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isRegular) BurnishedBrass else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                "${job.serviceName} • ${formatCurrency(job.price, currencySymbol)}" +
                                    if (job.scheduledTimeLabel.isNotBlank()) " • ${job.scheduledTimeLabel}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (suggested != null) {
                                Text(
                                    (if (isMl) "സ്റ്റാഫ്: " else "Assign: ") + suggested.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SageEmerald
                                )
                            }
                        }
                        if (isAdmin) {
                            IconButton(onClick = { onCancelJob(job) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                        if (canStart && suggested != null) {
                            FilledTonalButton(
                                onClick = { onStartWaitingJob(job, suggested) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isMl) "തുടങ്ങുക" else "Start")
                            }
                        }
                    }
                }
            }
        }

        if (activeJobs.isEmpty() && waitingJobs.isEmpty()) {
            item {
                val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_studio_tools) else null
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AsyncImage(
                            model = R.drawable.img_studio_tools,
                            contentDescription = "Empty queue",
                            placeholder = previewPainter,
                            error = previewPainter,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 7f),
                            contentScale = ContentScale.Crop
                        )
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.EventAvailable, null, tint = BurnishedBrass, modifier = Modifier.size(28.dp))
                            Text(if (isMl) "ക്യൂവിൽ കസ്റ്റമേഴ്സ് ഇല്ല" else "Floor Queue Is Clear", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (isMl) "പുതിയ വാക്ക്-ഇൻ അല്ലെങ്കിൽ സ്ഥിരം കസ്റ്റമറെ ചേർക്കാം. പണി തുടങ്ങുമ്പോൾ പ്രയോറിറ്റി സ്വയം മാറും." else "Add a walk-in or regular customer. Starting a job rotates priority automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        } // end if (floorMode == 0)
    }
}

@Composable
private fun FloorPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    LiquidGlassMiniBox(
        onDarkSurface = true,
        accentBorderColor = color.copy(alpha = 0.42f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFBFC8DA), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
