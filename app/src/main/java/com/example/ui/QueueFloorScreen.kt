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
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.theme.WarmAmberGlow
import kotlinx.coroutines.delay

@Composable
fun QueueFloorScreen(
    isMl: Boolean,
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
    onSetAttendance: (LocalAccount, AttendanceState) -> Unit = { _, _ -> }
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    var floorMode by remember { mutableIntStateOf(0) } // 0 = Live Queue, 1 = Bookings
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeJobs.isNotEmpty()) {
        while (activeJobs.isNotEmpty()) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val nextUp = priorityQueue.firstOrNull()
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

        // Staff Arrival / Duty Check-In Card
        if (!isAdmin) {
            item {
                val isPresent = currentUser.attendance == AttendanceState.PRESENT
                val isBreak = currentUser.attendance == AttendanceState.BREAK
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    tintColor = when {
                        isPresent -> SageEmerald
                        isBreak -> BurnishedBrass
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    accentBorderColor = when {
                        isPresent -> SageEmerald
                        isBreak -> BurnishedBrass
                        else -> BurnishedBrass
                    },
                    borderWidth = 1.4.dp,
                    modifier = Modifier.fillMaxWidth().testTag("staff_checkin_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isPresent) SageEmerald.copy(alpha = 0.22f) else BurnishedBrass.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPresent) Icons.Filled.CheckCircle else Icons.Filled.Login,
                                contentDescription = null,
                                tint = if (isPresent) SageEmerald else BurnishedBrass,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    isPresent -> if (isMl) "ഡ്യൂട്ടിയിലാണ് ✓" else "On Duty ✓"
                                    isBreak -> if (isMl) "ബ്രേക്കിലാണ്" else "Currently on Break"
                                    else -> if (isMl) "ഷോപ്പിൽ എത്തിയോ?" else "Arrived at the shop?"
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
                                            (if (isMl) " • തിരികെ വന്നാൽ ക്യൂവിൽ ചേരാം" else " • Tap Return to rejoin queue")
                                    }
                                    else -> {
                                        if (isMl) "അറ്റൻഡൻസ് ഇട്ടാൽ അപ്പോൾ മുതൽ പണി തുടങ്ങാം" else "Check in to record arrival time & start your turn"
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isPresent) {
                            Button(
                                onClick = { onSetAttendance(currentUser, AttendanceState.PRESENT) },
                                colors = ButtonDefaults.buttonColors(containerColor = SageEmerald, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("quick_checkin_button")
                            ) {
                                Text(
                                    text = if (isBreak) {
                                        if (isMl) "തിരികെ" else "Return"
                                    } else {
                                        if (isMl) "ചെക്ക് ഇൻ" else "Check In"
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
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
                    Text(if (isMl) "ലൈവ് ക്യൂ (${priorityQueue.size})" else "Live Queue (${priorityQueue.size})", maxLines = 1)
                }
                SegmentedButton(
                    selected = floorMode == 1,
                    onClick = { floorMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("floor_tab_bookings")
                ) {
                    Text(if (isMl) "ബുക്കിംഗ് (${appointments.size})" else "Bookings (${appointments.size})", maxLines = 1)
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
                                        text = if (isMl) "അടുത്ത ഊഴം" else "Up Next",
                                        color = BurnishedBrass,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = nextUp?.displayName ?: if (isMl) "നിലവിൽ ആരും ഫ്രീയല്ല" else "No Staff Free",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFFF6F1EA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (nextUp != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.AccessTime, null, tint = Color(0xFFCBBFAF), modifier = Modifier.size(14.dp))
                                        Text(
                                            text = (if (isMl) "അവസാന പണി: " else "Last turn: ") + formatEpochShort(nextUp.queueOrderMs),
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
                                    .background(BurnishedBrass),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (nextUp != null) "#1" else "—",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FloorPill(if (isMl) "ഫ്രീ" else "Free", "${priorityQueue.size}", MintEmeraldGlow, Modifier.weight(1f))
                            FloorPill(if (isMl) "പണിയിൽ" else "Busy", "${activeJobs.size}", WarmAmberGlow, Modifier.weight(1f))
                            FloorPill(if (isMl) "ക്യൂവിൽ" else "Waiting", "${waitingJobs.size}", Color(0xFFC5CEE0), Modifier.weight(1f))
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

        // Priority Queue strip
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
                                    if (isAdmin || isMe) {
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
                                    } else {
                                        Text(
                                            text = if (isFirst) (if (isMl) "അടുത്തത്" else "Up Next") else (if (isMl) "ക്യൂവിൽ" else "In Queue"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isFirst) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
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
