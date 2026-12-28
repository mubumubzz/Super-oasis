package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.local.CashMovementKind
import com.example.local.JobType
import com.example.local.LeaveType
import com.example.local.LocalAccount
import com.example.local.LocalJob
import com.example.local.LocalLeaveRecord
import com.example.local.LocalLedgerEntry
import com.example.local.LocalService
import com.example.local.PayMethod
import com.example.local.SalonConfig
import com.example.local.UserRole
import com.example.ui.theme.ArabicFontFamily
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.MalayalamFontFamily
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.TerracottaRose
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun nextDayKey(todayKey: String): String {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = sdf.parse(todayKey) ?: return todayKey
        cal.add(Calendar.DAY_OF_YEAR, 1)
        sdf.format(cal.time)
    } catch (_: Exception) {
        todayKey
    }
}

@Composable
fun NewJobDialog(
    isMl: Boolean,
    currencySymbol: String,
    todayKey: String,
    currentUser: LocalAccount,
    initialType: JobType,
    services: List<LocalService>,
    accounts: List<LocalAccount>,
    priorityQueue: List<LocalAccount>,
    onDismiss: () -> Unit,
    onCreate: (
        customerName: String,
        customerPhone: String,
        note: String,
        serviceName: String,
        serviceNameAr: String,
        serviceNameMl: String,
        price: Long,
        type: JobType,
        requestedStaffId: String?,
        scheduledDateKey: String,
        scheduledTimeLabel: String,
        startNow: Boolean
    ) -> Unit
) {
    val defaultSvc = services.firstOrNull()
    val tomorrowKey = remember(todayKey) { nextDayKey(todayKey) }
    val timeSlots = remember { listOf("10:00 AM", "11:30 AM", "1:00 PM", "3:00 PM", "4:30 PM", "6:00 PM", "7:30 PM", "9:00 PM") }
    var jobType by remember { mutableStateOf(initialType) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedServiceEn by remember { mutableStateOf(defaultSvc?.nameEn ?: "Haircut") }
    var selectedServiceAr by remember { mutableStateOf(defaultSvc?.nameAr ?: "قص الشعر") }
    var selectedServiceMl by remember { mutableStateOf(defaultSvc?.nameMl ?: "ഹെയർ കട്ട്") }
    var priceText by remember { mutableStateOf((defaultSvc?.price ?: 200L).toString()) }
    var scheduledDateKey by remember { mutableStateOf(todayKey) }
    var scheduledTime by remember { mutableStateOf(if (initialType == JobType.APPOINTMENT) "4:30 PM" else "") }
    var startNow by remember { mutableStateOf(initialType != JobType.APPOINTMENT) }
    var selectedStaffId by remember {
        mutableStateOf(
            when {
                initialType == JobType.APPOINTMENT && currentUser.role == UserRole.STYLIST -> currentUser.id
                initialType == JobType.REGULAR -> accounts.firstOrNull { it.role == UserRole.STYLIST }?.id
                initialType == JobType.APPOINTMENT -> null
                else -> priorityQueue.firstOrNull()?.id
            }
        )
    }

    val stylists = remember(accounts) { accounts.filter { it.role == UserRole.STYLIST } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (jobType) {
                    JobType.REGULAR -> if (isMl) "സ്ഥിരം കസ്റ്റമർ" else "Regular Customer"
                    JobType.APPOINTMENT -> if (isMl) "ടൈം ബുക്കിംഗ്" else "Time-Slot Booking"
                    JobType.WALK_IN -> if (isMl) "പുതിയ വാക്ക്-ഇൻ" else "New Walk-In"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = jobType == JobType.WALK_IN,
                        onClick = { jobType = JobType.WALK_IN; startNow = true },
                        label = { Text(if (isMl) "വാക്ക്-ഇൻ" else "Walk-In") }
                    )
                    FilterChip(
                        selected = jobType == JobType.REGULAR,
                        onClick = { jobType = JobType.REGULAR; startNow = true },
                        label = { Text(if (isMl) "സ്ഥിരം" else "Regular") }
                    )
                    FilterChip(
                        selected = jobType == JobType.APPOINTMENT,
                        onClick = {
                            jobType = JobType.APPOINTMENT
                            startNow = false
                            if (scheduledTime.isBlank()) scheduledTime = "4:30 PM"
                            if (currentUser.role == UserRole.STYLIST) selectedStaffId = currentUser.id
                        },
                        label = { Text(if (isMl) "ബുക്കിംഗ്" else "Booking") }
                    )
                }

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(if (isMl) "കസ്റ്റമർ പേര്" else "Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_job_customer_input")
                )

                if (jobType == JobType.APPOINTMENT) {
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' } },
                        label = { Text(if (isMl) "ഫോൺ നമ്പർ (ഐച്ഛികം)" else "Phone (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(if (isMl) "തീയതി & സമയം" else "Date & Arrival Time", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = scheduledDateKey == todayKey,
                            onClick = { scheduledDateKey = todayKey },
                            label = { Text(if (isMl) "ഇന്ന്" else "Today") }
                        )
                        FilterChip(
                            selected = scheduledDateKey == tomorrowKey,
                            onClick = { scheduledDateKey = tomorrowKey },
                            label = { Text(if (isMl) "നാളെ" else "Tomorrow") }
                        )
                    }
                    OutlinedTextField(
                        value = scheduledDateKey,
                        onValueChange = { scheduledDateKey = it.take(10) },
                        label = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        timeSlots.forEach { slot ->
                            FilterChip(
                                selected = scheduledTime == slot,
                                onClick = { scheduledTime = slot },
                                label = { Text(slot) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = scheduledTime,
                        onValueChange = { scheduledTime = it },
                        label = { Text(if (isMl) "സമയം (ഉദാ: 4:30 PM)" else "Time (e.g. 4:30 PM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(if (isMl) "സർവീസ് തിരഞ്ഞെടുക്കുക" else "Select Service", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    services.forEach { svc ->
                        FilterChip(
                            selected = selectedServiceEn == svc.nameEn,
                            onClick = {
                                selectedServiceEn = svc.nameEn
                                selectedServiceAr = svc.nameAr
                                selectedServiceMl = svc.nameMl
                                priceText = svc.price.toString()
                            },
                            label = {
                                Text(
                                    (if (isMl && svc.nameMl.isNotBlank()) svc.nameMl else svc.nameEn) +
                                        " • ${formatCurrency(svc.price, currencySymbol)}"
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text((if (isMl) "തുക " else "Price ") + "($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (jobType == JobType.REGULAR) {
                        if (isMl) "കസ്റ്റമറുടെ സ്ഥിരം സ്റ്റാഫ് (പ്രയോറിറ്റി സ്വയം മാറും)" else "Requested Staff (priority rotates automatically)"
                    } else if (jobType == JobType.APPOINTMENT) {
                        if (isMl) "ഏത് സ്റ്റാഫിന് അസൈൻ ചെയ്യണം?" else "Assign Booking to Staff"
                    } else {
                        if (isMl) "സ്റ്റാഫ് (ഐച്ഛികം — ഒഴിച്ചിട്ടാൽ #1 അടുത്ത ആൾ)" else "Staff (optional — defaults to #1 in queue)"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (jobType != JobType.REGULAR) {
                        FilterChip(
                            selected = selectedStaffId == null,
                            onClick = { selectedStaffId = null },
                            label = { Text(if (isMl) "ആർക്കും (#1)" else "Auto (#1)") }
                        )
                    }
                    stylists.forEach { staff ->
                        val rank = priorityQueue.indexOfFirst { it.id == staff.id }
                        FilterChip(
                            selected = selectedStaffId == staff.id,
                            onClick = { selectedStaffId = staff.id },
                            label = {
                                Text(
                                    staff.displayName.substringBefore("(").trim() +
                                        if (rank >= 0) " (#${rank + 1})" else ""
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (isMl) "കുറിപ്പ്" else "Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (jobType != JobType.APPOINTMENT) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = startNow, onCheckedChange = { startNow = it })
                        Text(
                            text = if (isMl) "ഇപ്പോൾ തന്നെ പണി തുടങ്ങുക (സമയം കുറിക്കും)" else "Start immediately & rotate turn timer",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        customerName,
                        customerPhone,
                        note,
                        selectedServiceEn,
                        selectedServiceAr,
                        selectedServiceMl,
                        priceText.toLongOrNull() ?: 0L,
                        jobType,
                        selectedStaffId,
                        if (jobType == JobType.APPOINTMENT) scheduledDateKey else "",
                        scheduledTime,
                        if (jobType == JobType.APPOINTMENT) false else startNow
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp).testTag("confirm_new_job_button")
            ) {
                Text(
                    when {
                        jobType == JobType.APPOINTMENT -> if (isMl) "ബുക്ക് ചെയ്യുക" else "Save Booking"
                        startNow -> if (isMl) "തുടങ്ങുക" else "Start"
                        else -> if (isMl) "ചേർക്കുക" else "Add"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}

@Composable
fun CompleteJobBillDialog(
    isMl: Boolean,
    config: SalonConfig,
    job: LocalJob,
    staff: LocalAccount?,
    onDismiss: () -> Unit,
    onConfirm: (
        subtotal: Long,
        discount: Long,
        method: PayMethod,
        cashPaid: Long,
        cardPaid: Long,
        vatPct: Int,
        vatInclusive: Boolean
    ) -> Unit
) {
    var priceText by remember { mutableStateOf(job.price.toString()) }
    var discountText by remember { mutableStateOf("0") }
    var vatText by remember { mutableStateOf(config.vatPct.toString()) }
    var vatInclusive by remember { mutableStateOf(config.vatInclusive) }
    var method by remember { mutableStateOf(PayMethod.CASH) }
    var splitCashText by remember { mutableStateOf((job.price / 2L).toString()) }

    val subtotal = priceText.toLongOrNull() ?: 0L
    val discount = (discountText.toLongOrNull() ?: 0L).coerceIn(0L, subtotal)
    val baseAfterDiscount = (subtotal - discount).coerceAtLeast(0L)
    val vatPct = (vatText.toIntOrNull() ?: 0).coerceIn(0, 30)
    val vatBreakdown = computeVatBreakdown(baseAfterDiscount, vatPct, vatInclusive)
    val total = Math.round(vatBreakdown.grandTotal)
    val splitCash = (splitCashText.toLongOrNull() ?: 0L).coerceIn(0L, total)
    val splitCard = (total - splitCash).coerceAtLeast(0L)
    val commPct = staff?.commissionPct ?: config.defaultCommissionPct
    val commAmt = (total * commPct) / 100L
    val companyAmt = (total - commAmt).coerceAtLeast(0L)
    val svcEn = cleanBillEnglishName(job.serviceName, "Salon Service")
    val svcAr = job.serviceNameAr.ifBlank { "خدمة صالون" }
    val customerEn = cleanBillEnglishName(job.customerName, "Walk-In Customer")
    val staffEn = cleanBillEnglishName(staff?.displayName ?: job.assignedStaffName, "Staff")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Customer Bill", style = MaterialTheme.typography.titleLarge)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text("فاتورة العميل", style = MaterialTheme.typography.titleMedium.copy(fontFamily = ArabicFontFamily), color = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(
                    "$customerEn • Stylist: $staffEn",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "$svcEn • $svcAr",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Prominent Amount Paid / Charge input (EN / AR only — zero Malayalam on bill)
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it.filter { ch -> ch.isDigit() }
                        if (method == PayMethod.SPLIT) {
                            val newSub = priceText.toLongOrNull() ?: 0L
                            val newTot = (newSub - (discountText.toLongOrNull() ?: 0L).coerceIn(0L, newSub)).coerceAtLeast(0L)
                            splitCashText = (newTot / 2L).toString()
                        }
                    },
                    label = {
                        Text(
                            if (vatInclusive) {
                                "Enter Amount (${config.currencySymbol.trim()} Incl. VAT) / أدخل المبلغ"
                            } else {
                                "Enter Amount (${config.currencySymbol.trim()} Excl. VAT) / أدخل المبلغ"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = ArabicFontFamily)
                        )
                    },
                    placeholder = { Text("0") },
                    prefix = {
                        Text(
                            config.currencySymbol,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = BurnishedBrass
                        )
                    },
                    trailingIcon = {
                        if (priceText.isNotEmpty()) {
                            IconButton(onClick = { priceText = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear amount", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("bill_subtotal_input")
                )

                // Quick amount chips for fast checkout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(20L, 25L, 35L, 50L, 75L, 100L, 120L, 150L).forEach { quickAmt ->
                        FilterChip(
                            selected = subtotal == quickAmt,
                            onClick = {
                                priceText = quickAmt.toString()
                                if (method == PayMethod.SPLIT) {
                                    val newTot = (quickAmt - discount.coerceIn(0L, quickAmt)).coerceAtLeast(0L)
                                    splitCashText = (newTot / 2L).toString()
                                }
                            },
                            label = {
                                Text(
                                    text = "$quickAmt",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Discount / الخصم", style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("bill_discount_input")
                    )
                    OutlinedTextField(
                        value = vatText,
                        onValueChange = { vatText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("VAT % / الضريبة %", style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // VAT Mode selector: Exclude VAT (default) vs Include VAT
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !vatInclusive,
                        onClick = {
                            vatInclusive = false
                            if (method == PayMethod.SPLIT) {
                                val nextTot = Math.round(computeVatBreakdown(baseAfterDiscount, vatPct, false).grandTotal)
                                splitCashText = (nextTot / 2L).toString()
                            }
                        },
                        label = {
                            Text(
                                "Exclude VAT (+$vatPct%)\nغير شامل الضريبة",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily),
                                textAlign = TextAlign.Center
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("bill_vat_exclude_chip")
                    )
                    FilterChip(
                        selected = vatInclusive,
                        onClick = {
                            vatInclusive = true
                            if (method == PayMethod.SPLIT) {
                                val nextTot = Math.round(computeVatBreakdown(baseAfterDiscount, vatPct, true).grandTotal)
                                splitCashText = (nextTot / 2L).toString()
                            }
                        },
                        label = {
                            Text(
                                "Include VAT\nشامل الضريبة",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily),
                                textAlign = TextAlign.Center
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("bill_vat_include_chip")
                    )
                }

                Text("Payment / الدفع", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ArabicFontFamily))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PayMethod.CASH to "Cash\nنقدي",
                        PayMethod.CARD to "Card\nبطاقة",
                        PayMethod.SPLIT to "Split\nمقسّم"
                    ).forEach { (m, lbl) ->
                        FilterChip(
                            selected = method == m,
                            onClick = {
                                method = m
                                if (m == PayMethod.SPLIT) {
                                    splitCashText = (total / 2L).toString()
                                }
                            },
                            label = {
                                Text(
                                    lbl,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily),
                                    textAlign = TextAlign.Center
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (method == PayMethod.SPLIT) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = splitCashText,
                            onValueChange = { splitCashText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Cash / نقدي", style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("bill_split_cash_input")
                        )
                        OutlinedTextField(
                            value = splitCard.toString(),
                            onValueChange = {},
                            enabled = false,
                            label = { Text("Card / بطاقة", style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                when {
                                    vatPct <= 0 -> "Amount:"
                                    vatInclusive -> "Amount (Incl. VAT):"
                                    else -> "Subtotal (Excl. VAT):"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                formatCurrencyDecimal(subtotal.toDouble(), config.currencySymbol),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (discount > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Discount / الخصم:", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily), color = MaterialTheme.colorScheme.primary)
                                Text("-${formatCurrencyDecimal(discount.toDouble(), config.currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (vatPct > 0) {
                            if (vatInclusive || discount > 0L) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Net (Excl. VAT) / قبل الضريبة:", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily), color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(formatCurrencyDecimal(vatBreakdown.netExclVat, config.currencySymbol), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                val modeEn = if (vatInclusive) "Incl." else "Excl."
                                val pref = if (vatInclusive) "" else "+"
                                Text("VAT ($vatPct% $modeEn) / الضريبة:", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily), color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("$pref${formatCurrencyDecimal(vatBreakdown.vatAmount, config.currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (vatPct > 0) "TOTAL (Incl. VAT) / الإجمالي:" else "TOTAL / الإجمالي:",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFamily = ArabicFontFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(formatCurrencyDecimal(vatBreakdown.grandTotal, config.currencySymbol), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "Shop (${100 - commPct}%): ${formatCurrencyDecimal(companyAmt.toDouble(), config.currencySymbol)}  •  Staff ($commPct%): ${formatCurrencyDecimal(commAmt.toDouble(), config.currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalCash = when (method) {
                        PayMethod.CASH -> total
                        PayMethod.CARD -> 0L
                        PayMethod.SPLIT -> splitCash
                        PayMethod.PENDING -> total
                    }
                    val finalCard = when (method) {
                        PayMethod.CASH -> 0L
                        PayMethod.CARD -> total
                        PayMethod.SPLIT -> splitCard
                        PayMethod.PENDING -> 0L
                    }
                    onConfirm(subtotal, discount, method, finalCash, finalCard, vatPct, vatInclusive)
                },
                enabled = subtotal > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp).testTag("confirm_complete_bill_button")
            ) {
                Text("Issue Bill / إصدار الفاتورة", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ArabicFontFamily))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ReceiptPreviewDialog(
    entry: LocalLedgerEntry,
    config: SalonConfig,
    isMl: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val inv = resolvedInvoiceNo(entry)
    val salonEn = resolvedSalonNameEn(config)
    val svcEn = resolvedServiceEn(entry)
    val svcAr = resolvedServiceAr(entry)
    val customer = resolvedCustomerName(entry)
    val stylist = resolvedStaffName(entry)
    val vatInfo = resolvedEntryVat(entry)
    val subtotalBeforeDiscount = if (entry.subtotalAmount > 0L) entry.subtotalAmount else Math.round(vatInfo.netExclVat) + entry.discountAmount
    val pay = payMethodBi(entry.paymentMethod)
    val headingEn = if (entry.vatPct > 0) "TAX INVOICE" else "CUSTOMER BILL"
    val headingAr = if (entry.vatPct > 0) "فاتورة ضريبية" else "فاتورة العميل"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Crisp Red / White / Black Bilingual (English + Arabic ONLY) Receipt Paper
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color(0xFF111111)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EspressoDark)
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Image(
                                    painter = androidx.compose.ui.res.painterResource(com.example.R.drawable.brand_logo_round),
                                    contentDescription = salonEn,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                                Text(salonEn, style = MaterialTheme.typography.titleLarge, color = Color.White, textAlign = TextAlign.Center)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(
                                        config.salonNameAr.ifBlank { "مجموعة سوبر اوايسيس" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = ArabicFontFamily, fontWeight = FontWeight.Bold),
                                        color = Color(0xFFFF6B8A),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (config.salonPhone.isNotBlank()) {
                                    Text("Tel: ${config.salonPhone}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE4E4E7))
                                }
                                if (config.salonAddressEn.isNotBlank()) {
                                    Text(config.salonAddressEn, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE4E4E7), textAlign = TextAlign.Center)
                                }
                                if (config.salonAddressAr.isNotBlank()) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                        Text(config.salonAddressAr, style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily), color = Color(0xFFE4E4E7), textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(BurnishedBrass))

                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(headingEn, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EspressoDark)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(headingAr, style = MaterialTheme.typography.titleSmall.copy(fontFamily = ArabicFontFamily, fontWeight = FontWeight.Bold), color = BurnishedBrass)
                                }
                            }
                            if (config.vatNumber.isNotBlank()) {
                                ReceiptBilingualRow("TRN: ${config.vatNumber}", "الرقم الضريبي", "", muted = true)
                            }
                            HorizontalDivider(color = Color(0xFFD4D4D8))
                            ReceiptBilingualRow("Invoice No", "رقم الفاتورة", inv, bold = true)
                            ReceiptBilingualRow("Date", "التاريخ", formatReceiptDateTime(entry.createdAtMs), muted = true)
                            ReceiptBilingualRow("Customer", "العميل", customer)
                            ReceiptBilingualRow("Stylist", "الحلاق", stylist)
                            HorizontalDivider(color = Color(0xFFD4D4D8))

                            // Service item row in EN / AR only
                            ReceiptBilingualRow("Service", "الخدمة", "", muted = true)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(svcEn, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EspressoDark)
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                        Text(svcAr, style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily), color = Color(0xFF4B4B52))
                                    }
                                }
                                Text(formatCurrencyDecimal(subtotalBeforeDiscount.toDouble(), config.currencySymbol), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EspressoDark)
                            }

                            HorizontalDivider(color = Color(0xFFD4D4D8))
                            ReceiptBilingualRow(
                                when {
                                    entry.vatPct <= 0 -> "Amount"
                                    entry.vatInclusive -> "Amount (Incl. VAT)"
                                    else -> "Subtotal (Excl. VAT)"
                                },
                                when {
                                    entry.vatPct <= 0 -> "المبلغ"
                                    entry.vatInclusive -> "المبلغ شامل الضريبة"
                                    else -> "المبلغ قبل الضريبة"
                                },
                                formatCurrencyDecimal(subtotalBeforeDiscount.toDouble(), config.currencySymbol),
                                muted = true
                            )
                            if (entry.discountAmount > 0L) {
                                ReceiptBilingualRow(
                                    "Discount",
                                    "الخصم",
                                    "-${formatCurrencyDecimal(entry.discountAmount.toDouble(), config.currencySymbol)}",
                                    bold = true
                                )
                            }
                            if (entry.vatPct > 0) {
                                if (entry.vatInclusive || entry.discountAmount > 0L) {
                                    ReceiptBilingualRow(
                                        "Net (Excl. VAT)",
                                        "الصافي قبل الضريبة",
                                        formatCurrencyDecimal(vatInfo.netExclVat, config.currencySymbol),
                                        muted = true
                                    )
                                }
                                val vatModeEn = if (entry.vatInclusive) "Incl." else "Excl."
                                val vatPrefix = if (entry.vatInclusive) "" else "+"
                                ReceiptBilingualRow(
                                    "VAT (${entry.vatPct}% $vatModeEn)",
                                    "ضريبة القيمة المضافة ${entry.vatPct}%",
                                    "$vatPrefix${formatCurrencyDecimal(vatInfo.vatAmount, config.currencySymbol)}",
                                    muted = true
                                )
                            }

                            Surface(
                                color = Color(0xFFFFF1F3),
                                border = BorderStroke(1.dp, BurnishedBrass),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(
                                            if (entry.vatPct > 0) "TOTAL (Incl. VAT)" else "TOTAL",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = EspressoDark
                                        )
                                        Text(
                                            if (entry.vatPct > 0) "الإجمالي شامل الضريبة" else "الإجمالي",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily, fontWeight = FontWeight.Bold),
                                            color = Color(0xFF525A6B)
                                        )
                                    }
                                    Text(formatCurrencyDecimal(vatInfo.grandTotal, config.currencySymbol), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = BurnishedBrass)
                                }
                            }

                            ReceiptBilingualRow("Payment", "طريقة الدفع", "${pay.en} / ${pay.ar}")
                            if (entry.paymentMethod == PayMethod.SPLIT) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Cash / نقدي: ${formatCurrencyDecimal(entry.cashPaid.toDouble(), config.currencySymbol)}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily), color = Color(0xFF525A6B))
                                    Text("Card / بطاقة: ${formatCurrencyDecimal(entry.cardPaid.toDouble(), config.currencySymbol)}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily), color = Color(0xFF525A6B))
                                }
                            }
                            HorizontalDivider(color = Color(0xFFD4D4D8))

                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Thank you for visiting!", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = EspressoDark)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text("شكراً لزيارتكم!", style = MaterialTheme.typography.titleSmall.copy(fontFamily = ArabicFontFamily, fontWeight = FontWeight.Bold), color = BurnishedBrass)
                                }
                            }
                        }
                    }
                }

                // Share & Print actions (Zero storage permission required)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { shareReceiptImage(context, entry, config) },
                        colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("share_bill_image_button")
                    ) {
                        Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isMl) "ഷെയർ (PNG)" else "Share Bill", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { printReceipt(context, entry, config) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("print_bill_button")
                    ) {
                        Icon(Icons.Filled.Print, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isMl) "പ്രിന്റ് / PDF" else "Print / PDF", maxLines = 1)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { shareReceiptText(context, entry, config) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("share_bill_text_button")
                    ) {
                        Icon(Icons.Outlined.Description, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isMl) "ടെക്സ്റ്റ്" else "Text", maxLines = 1)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = EspressoDark, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (isMl) "ശരി" else "Done")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptBilingualRow(
    labelEn: String,
    labelAr: String,
    value: String,
    bold: Boolean = false,
    muted: Boolean = false
) {
    val labelColor = if (muted) Color(0xFF55555C) else EspressoDark
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text(labelEn, style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium), color = labelColor)
            Text(
                labelAr,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily),
                color = Color(0xFF6B6B73)
            )
        }
        if (value.isNotEmpty()) {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, fontFamily = ArabicFontFamily),
                color = EspressoDark,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
fun CreateEditUserDialog(
    isMl: Boolean,
    editing: LocalAccount?,
    defaultCommissionPct: Int,
    onDismiss: () -> Unit,
    onSubmit: (
        username: String,
        password: String,
        displayName: String,
        specialty: String,
        cabinNumber: String,
        role: UserRole,
        commissionPct: Int,
        startPresent: Boolean
    ) -> Result<Unit>
) {
    val isEdit = editing != null
    var username by remember { mutableStateOf(editing?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf(editing?.displayName.orEmpty()) }
    var specialty by remember { mutableStateOf(editing?.specialty.orEmpty()) }
    var cabinNumber by remember { mutableStateOf(editing?.cabinNumber.orEmpty()) }
    var role by remember { mutableStateOf(editing?.role ?: UserRole.STYLIST) }
    var commText by remember { mutableStateOf((editing?.commissionPct ?: defaultCommissionPct).toString()) }
    var startPresent by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEdit) (if (isMl) "അക്കൗണ്ട് & ക്യാബിൻ എഡിറ്റ്" else "Edit Account & Cabin")
                else (if (isMl) "പുതിയ സ്റ്റാഫ് / അഡ്മിൻ" else "New Staff / Admin")
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '.' }
                        errorMsg = null
                    },
                    label = { Text(if (isMl) "യൂസർനെയിം (login ID)" else "Username (login ID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("user_form_username")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = {
                        Text(
                            if (isEdit) (if (isMl) "പുതിയ പാസ്‌വേഡ് (മാറ്റണമെങ്കിൽ)" else "New Password (optional)")
                            else (if (isMl) "പാസ്‌വേഡ്" else "Password")
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle password"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("user_form_password")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(if (isMl) "പേര്" else "Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cabinNumber,
                    onValueChange = { cabinNumber = it.take(12) },
                    label = { Text(if (isMl) "ക്യാബിൻ നമ്പർ (ഉദാ: 1, 2, VIP)" else "Cabin / Chair No. (e.g. 1, 2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("user_form_cabin")
                )
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text(if (isMl) "വിശേഷത (ഉദാ: Fade & Beard)" else "Specialty") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = role == UserRole.STYLIST,
                        onClick = { role = UserRole.STYLIST },
                        label = { Text(if (isMl) "സ്റ്റാഫ്" else "Stylist") }
                    )
                    FilterChip(
                        selected = role == UserRole.ADMIN,
                        onClick = { role = UserRole.ADMIN },
                        label = { Text("Admin") }
                    )
                }
                OutlinedTextField(
                    value = commText,
                    onValueChange = { commText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text(if (isMl) "കമ്മീഷൻ (%)" else "Commission (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isEdit && role == UserRole.STYLIST) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = startPresent, onCheckedChange = { startPresent = it })
                        Text(if (isMl) "ഇന്ന് ഹാജരായി ക്യൂവിൽ ചേർക്കുക" else "Start present in queue", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onSubmit(
                        username,
                        password,
                        displayName,
                        specialty,
                        cabinNumber,
                        role,
                        (commText.toIntOrNull() ?: defaultCommissionPct).coerceIn(0, 100),
                        startPresent
                    )
                    res.onFailure { errorMsg = it.message }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp).testTag("user_form_submit")
            ) {
                Text(if (isEdit) (if (isMl) "സേവ്" else "Save") else (if (isMl) "ചേർക്കുക" else "Create"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}

@Composable
fun AddExpenseDialog(
    isMl: Boolean,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onAdd: (title: String, category: String, amount: Long, method: PayMethod) -> Unit
) {
    val categories = listOf("Rent", "Products", "Electricity", "Salary", "Tea/Snacks", "Other")
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Products") }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PayMethod.CASH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isMl) "ചെലവ് ചേർക്കുക" else "Add Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isMl) "ചെലവിന്റെ വിവരം" else "Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text((if (isMl) "തുക " else "Amount ") + "($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        PayMethod.CASH to (if (isMl) "ക്യാഷ് (Cash)" else "Cash"),
                        PayMethod.CARD to (if (isMl) "കാർഡ് (Card)" else "Card")
                    ).forEach { (m, lbl) ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(lbl) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (title.isNotBlank() && amt > 0L) onAdd(title, category, amt, method)
                },
                colors = ButtonDefaults.buttonColors(containerColor = TerracottaRose, contentColor = Color.White),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isMl) "സേവ്" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}

@Composable
fun AddEditServiceDialog(
    isMl: Boolean,
    currencySymbol: String,
    editing: LocalService?,
    onDismiss: () -> Unit,
    onSave: (nameEn: String, nameMl: String, nameAr: String, price: Long, durationMin: Int) -> Unit
) {
    val isEdit = editing != null
    var nameEn by remember { mutableStateOf(editing?.nameEn.orEmpty()) }
    var nameMl by remember { mutableStateOf(editing?.nameMl.orEmpty()) }
    var nameAr by remember { mutableStateOf(editing?.nameAr.orEmpty()) }
    var priceText by remember { mutableStateOf(editing?.price?.toString().orEmpty()) }
    var durationText by remember { mutableStateOf((editing?.durationMin ?: 25).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEdit) (if (isMl) "സർവീസ് എഡിറ്റ് ചെയ്യുക" else "Edit Service")
                else (if (isMl) "പുതിയ സർവീസ് ചേർക്കുക" else "Add Service")
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text("Service Name (English)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text("اسم الخدمة (Arabic)", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameMl,
                    onValueChange = { nameMl = it },
                    label = { Text("പേര് (മലയാളം)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Price (${currencySymbol.trim()})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toLongOrNull() ?: 0L
                    if (nameEn.isNotBlank() && p > 0L) {
                        onSave(nameEn, nameMl, nameAr, p, durationText.toIntOrNull() ?: 25)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isEdit) (if (isMl) "സേവ്" else "Save") else (if (isMl) "ചേർക്കുക" else "Add"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}

@Composable
fun LeaveTrackerDialog(
    isMl: Boolean,
    isAdmin: Boolean,
    accounts: List<LocalAccount>,
    leaves: List<LocalLeaveRecord>,
    initialStaff: LocalAccount?,
    todayKey: String,
    onDismiss: () -> Unit,
    onAddLeave: (staffId: String, dateKey: String, type: LeaveType, reason: String) -> Unit,
    onDeleteLeave: (String) -> Unit
) {
    val stylists = remember(accounts) { accounts.filter { it.role == UserRole.STYLIST } }
    var selectedStaffId by remember { mutableStateOf(initialStaff?.id ?: stylists.firstOrNull()?.id.orEmpty()) }
    var dateKey by remember { mutableStateOf(todayKey) }
    var leaveType by remember { mutableStateOf(LeaveType.FULL_DAY) }
    var reason by remember { mutableStateOf("") }

    val filteredLeaves = remember(leaves, initialStaff) {
        if (initialStaff != null) leaves.filter { it.staffId == initialStaff.id } else leaves
    }.sortedByDescending { it.dateKey }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialStaff != null) {
                    (if (isMl) "ലീവ് ട്രാക്കർ • " else "Leave Tracker • ") + initialStaff.displayName.substringBefore("(").trim()
                } else {
                    if (isMl) "സ്റ്റാഫ് ലീവ് ട്രാക്കർ" else "Staff Leave Tracker"
                }
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isAdmin) {
                    if (initialStaff == null && stylists.isNotEmpty()) {
                        Text(if (isMl) "സ്റ്റാഫ്" else "Staff", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            stylists.forEach { st ->
                                FilterChip(
                                    selected = selectedStaffId == st.id,
                                    onClick = { selectedStaffId = st.id },
                                    label = { Text(st.displayName.substringBefore("(").trim()) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = dateKey,
                        onValueChange = { dateKey = it.take(10) },
                        label = { Text(if (isMl) "തീയതി (YYYY-MM-DD)" else "Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            LeaveType.FULL_DAY to if (isMl) "ഫുൾ ഡേ" else "Full Day",
                            LeaveType.HALF_DAY to if (isMl) "ഹാഫ് ഡേ" else "Half Day",
                            LeaveType.SICK to if (isMl) "സിക്ക്" else "Sick",
                            LeaveType.EMERGENCY to if (isMl) "അത്യാവശ്യം" else "Emergency",
                            LeaveType.VACATION to if (isMl) "വെക്കേഷൻ (ഓൺ)" else "Vacation (ON)"
                        ).forEach { (t, lbl) ->
                            FilterChip(selected = leaveType == t, onClick = { leaveType = t }, label = { Text(lbl) })
                        }
                    }
                    if (leaveType == LeaveType.VACATION) {
                        Text(
                            text = if (isMl) {
                                "വെക്കേഷൻ പുതിയ ദിവസത്തിലും ഓൺ ആയി തുടരും. സ്റ്റാഫ് ഡ്യൂട്ടിയിൽ ചെക്ക് ഇൻ ചെയ്യുമ്പോഴോ അഡ്മിൻ ഓഫ് ചെയ്യുമ്പോഴോ മാത്രമേ തുറക്കൂ."
                            } else {
                                "Vacation stays ON across daily resets until the staff checks in for duty or Admin turns it off."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(if (isMl) "കാരണം (ഐച്ഛികം)" else "Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (selectedStaffId.isNotBlank()) {
                                onAddLeave(selectedStaffId, dateKey, leaveType, reason)
                                reason = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("log_leave_submit_button")
                    ) {
                        Text(
                            if (leaveType == LeaveType.VACATION) {
                                if (isMl) "വെക്കേഷൻ ഓൺ ചെയ്യുക" else "Turn Vacation ON"
                            } else {
                                if (isMl) "ലീവ് രേഖപ്പെടുത്തുക" else "Log Leave"
                            }
                        )
                    }
                    HorizontalDivider()
                }

                Text(
                    if (isMl) "ലീവ് ചരിത്രം (${filteredLeaves.size})" else "Leave History (${filteredLeaves.size})",
                    style = MaterialTheme.typography.titleSmall
                )
                if (filteredLeaves.isEmpty()) {
                    Text(
                        if (isMl) "ലീവുകൾ ഒന്നുമില്ല" else "No leaves recorded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredLeaves.take(20).forEach { lv ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${lv.staffName.substringBefore("(").trim()} • ${lv.leaveType.name.replace('_', ' ')}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        lv.dateKey + if (lv.reason.isNotBlank()) " • ${lv.reason}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAdmin) {
                                    IconButton(onClick = { onDeleteLeave(lv.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete leave", tint = TerracottaRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "അടയ്ക്കുക" else "Close")
            }
        }
    )
}

@Composable
fun OpeningCashDialog(
    isMl: Boolean,
    currencySymbol: String,
    dayKey: String,
    currentAmount: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var amountText by remember { mutableStateOf(currentAmount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isMl) "മുമ്പ് ഗല്ലയിൽ ഉണ്ടായിരുന്നത്" else "Opening Cash in Drawer")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isMl) "$dayKey രാവിലെ ഗല്ലയിൽ ഉണ്ടായിരുന്ന ആരംഭ തുക നൽകുക." else "Enter the starting cash balance in the drawer for $dayKey.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text((if (isMl) "തുക " else "Amount ") + "(${currencySymbol.trim()})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("opening_cash_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(amountText.toLongOrNull() ?: 0L) },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp).testTag("save_opening_cash_button")
            ) {
                Text(if (isMl) "സേവ്" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}

@Composable
fun CashMovementDialog(
    isMl: Boolean,
    currencySymbol: String,
    dayKey: String,
    onDismiss: () -> Unit,
    onSave: (kind: CashMovementKind, amount: Long, note: String) -> Unit
) {
    var kind by remember { mutableStateOf(CashMovementKind.OUT) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isMl) "ഗല്ല ക്യാഷ് ഫ്ലോ ($dayKey)" else "Drawer Cash Flow ($dayKey)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == CashMovementKind.IN,
                        onClick = { kind = CashMovementKind.IN },
                        label = { Text(if (isMl) "+ ഗല്ലയിൽ വെച്ചു" else "+ Cash In") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = kind == CashMovementKind.OUT,
                        onClick = { kind = CashMovementKind.OUT },
                        label = { Text(if (isMl) "− ഗല്ലയിൽ നിന്ന് എടുത്തു" else "− Cash Out") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text((if (isMl) "തുക " else "Amount ") + "(${currencySymbol.trim()})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cash_movement_amount_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (isMl) "കുറിപ്പ് (ഉദാ: ചില്ലറ / ഉടമ എടുത്തത്)" else "Note (e.g. Change / Owner draw)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (amt > 0L) onSave(kind, amt, note)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (kind == CashMovementKind.IN) SageEmerald else BurnishedBrass,
                    contentColor = Color.White
                ),
                modifier = Modifier.height(48.dp).testTag("save_cash_movement_button")
            ) {
                Text(if (isMl) "സേവ്" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}

@Composable
fun AssignBookingStaffDialog(
    isMl: Boolean,
    booking: LocalJob,
    accounts: List<LocalAccount>,
    onDismiss: () -> Unit,
    onAssign: (staffId: String?) -> Unit
) {
    val stylists = remember(accounts) { accounts.filter { it.role == UserRole.STYLIST } }
    var selectedId by remember { mutableStateOf(booking.requestedStaffId.ifBlank { null }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isMl) "ബുക്കിംഗ് അസൈൻ ചെയ്യുക" else "Assign Booking") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${booking.customerName} • ${booking.scheduledTimeLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                FilterChip(
                    selected = selectedId == null,
                    onClick = { selectedId = null },
                    label = { Text(if (isMl) "ആർക്കും (ഓട്ടോ #1)" else "Anyone (Auto #1)") }
                )
                stylists.forEach { st ->
                    FilterChip(
                        selected = selectedId == st.id,
                        onClick = { selectedId = st.id },
                        label = { Text(st.displayName) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAssign(selectedId) },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isMl) "അസൈൻ" else "Assign")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}

@Composable
fun BillingSettingsDialog(
    isMl: Boolean,
    config: SalonConfig,
    onDismiss: () -> Unit,
    onSave: (
        salonName: String,
        salonNameAr: String,
        salonPhone: String,
        salonAddressEn: String,
        salonAddressAr: String,
        vatNumber: String,
        vatPct: Int,
        vatInclusive: Boolean,
        currencySymbol: String
    ) -> Unit
) {
    var nameEn by remember { mutableStateOf(config.salonName) }
    var nameAr by remember { mutableStateOf(config.salonNameAr) }
    var phone by remember { mutableStateOf(config.salonPhone) }
    var addrEn by remember { mutableStateOf(config.salonAddressEn) }
    var addrAr by remember { mutableStateOf(config.salonAddressAr) }
    var vatNo by remember { mutableStateOf(config.vatNumber) }
    var vatPctText by remember { mutableStateOf(config.vatPct.toString()) }
    var vatInclusive by remember { mutableStateOf(config.vatInclusive) }
    var currency by remember { mutableStateOf(config.currencySymbol) }

    val currencies = listOf("AED " to "AED", "SAR " to "SAR", "QAR " to "QAR", "OMR " to "OMR", "₹" to "INR ₹")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(if (isMl) "ബില്ലിംഗ് സെറ്റിംഗുകൾ" else "Billing & Receipt Settings")
                Text(
                    "English • العربية",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = ArabicFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Salon Name (English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nameAr, onValueChange = { nameAr = it }, label = { Text("اسم الصالون (Arabic)", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone / هاتف / ഫോൺ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = addrEn, onValueChange = { addrEn = it }, label = { Text("Address (English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = addrAr, onValueChange = { addrAr = it }, label = { Text("العنوان (Arabic)", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily)) }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("Currency / العملة / കറൻസി", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ArabicFontFamily))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    currencies.forEach { (sym, lbl) ->
                        FilterChip(selected = currency == sym, onClick = { currency = sym }, label = { Text(lbl) })
                    }
                }

                Text(
                    if (isMl) "ഡിഫോൾട്ട് VAT രീതി" else "Default VAT Mode",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !vatInclusive,
                        onClick = { vatInclusive = false },
                        label = { Text(if (isMl) "Exclude VAT\n(+5% ചേർക്കും)" else "Exclude VAT\n(+VAT added)", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f).testTag("settings_vat_exclude_chip")
                    )
                    FilterChip(
                        selected = vatInclusive,
                        onClick = { vatInclusive = true },
                        label = { Text(if (isMl) "Include VAT\n(നിരക്കിൽ ഉള്ളത്)" else "Include VAT\n(VAT included)", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f).testTag("settings_vat_include_chip")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vatPctText,
                        onValueChange = { vatPctText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("VAT %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = vatNo,
                        onValueChange = { vatNo = it },
                        label = { Text("TRN / VAT No (الرقم الضريبي)") },
                        placeholder = { Text("e.g. 100123456700003") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                Text(
                    text = if (isMl) {
                        if (!vatInclusive) {
                            "Exclude VAT: തുകയ്ക്ക് മുകളിൽ 5% VAT കൂട്ടും (ഉദാ: 50 + 2.50 = AED 52.50)."
                        } else {
                            "Include VAT: തുകയിൽ തന്നെ 5% VAT ഉൾപ്പെട്ടിരിക്കും (ഉദാ: 47.62 + 2.38 = AED 50.00)."
                        }
                    } else {
                        if (!vatInclusive) {
                            "Exclude VAT: adds VAT on top of price (e.g., 50 + 2.50 = AED 52.50)."
                        } else {
                            "Include VAT: extracts VAT inside price (e.g., 47.62 + 2.38 = AED 50.00)."
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        nameEn, nameAr, phone, addrEn, addrAr, vatNo,
                        (vatPctText.toIntOrNull() ?: 0).coerceIn(0, 30),
                        vatInclusive,
                        currency
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isMl) "സേവ്" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "വേണ്ട" else "Cancel")
            }
        }
    )
}
