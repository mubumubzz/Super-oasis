package com.example.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.local.AccountingRange
import com.example.local.AccountsSummary
import com.example.local.CashMovementKind
import com.example.local.DailyCashSummary
import com.example.local.LedgerKind
import com.example.local.LocalLedgerEntry
import com.example.local.PayMethod
import com.example.ui.theme.ArabicFontFamily
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassHeroCard
import com.example.ui.theme.LiquidGlassMiniBox
import com.example.ui.theme.MintEmeraldGlow
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.WarmAmberGlow
import java.text.SimpleDateFormat
import java.util.Locale

private fun formatDayLabel(dayKey: String, todayKey: String, isMl: Boolean): String {
    val label = try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dayKey) ?: return dayKey
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed)
    } catch (_: Exception) {
        dayKey
    }
    return if (dayKey == todayKey) (if (isMl) "ഇന്ന് • $label" else "Today • $label") else label
}

private fun formatMonthLabel(monthKey: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return monthKey
        SimpleDateFormat("MMMM yyyy", Locale.US).format(parsed)
    } catch (_: Exception) {
        monthKey
    }
}

@Composable
fun AccountingScreen(
    isMl: Boolean,
    currencySymbol: String,
    isAdmin: Boolean,
    range: AccountingRange,
    todayKey: String,
    selectedDayKey: String,
    selectedMonthKey: String,
    summary: AccountsSummary,
    dailyCash: DailyCashSummary,
    myMonthLeaves: Double,
    onSelectRange: (AccountingRange) -> Unit,
    onShiftDay: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onOpenAddExpense: () -> Unit,
    onEditOpeningCash: () -> Unit,
    onOpenCashMovement: () -> Unit,
    onDeleteCashMovement: (String) -> Unit,
    onViewReceipt: (LocalLedgerEntry) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val itemsList = listOf(
                    AccountingRange.TODAY to if (isMl) "ദിവസം" else "Day",
                    AccountingRange.MONTH to if (isMl) "മാസം" else "Month",
                    AccountingRange.ALL to if (isMl) "ആകെ" else "All"
                )
                itemsList.forEachIndexed { idx, (r, label) ->
                    SegmentedButton(
                        selected = range == r,
                        onClick = { onSelectRange(r) },
                        shape = SegmentedButtonDefaults.itemShape(idx, itemsList.size)
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        if (range == AccountingRange.TODAY) {
            item {
                LiquidGlassCard(shape = RoundedCornerShape(16.dp), shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { onShiftDay(-1) }, modifier = Modifier.testTag("prev_day_button")) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                        }
                        Text(
                            text = formatDayLabel(selectedDayKey, todayKey, isMl),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(onClick = { onShiftDay(1) }, modifier = Modifier.testTag("next_day_button")) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                        }
                    }
                }
            }
        }

        if (range == AccountingRange.MONTH) {
            item {
                LiquidGlassCard(shape = RoundedCornerShape(16.dp), shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { onShiftMonth(-1) }, modifier = Modifier.testTag("prev_month_button")) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = formatMonthLabel(selectedMonthKey),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(onClick = { onShiftMonth(1) }, modifier = Modifier.testTag("next_month_button")) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                }
            }
        }

        // Hero Summary Card — 60/40 Split clearly shown
        item {
            LiquidGlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column {
                                Text(
                                    text = if (isAdmin) {
                                        if (isMl) "കമ്പനി ലാഭം (60% − ചെലവ്)" else "Company Net Profit (60% − Exp)"
                                    } else {
                                        if (isMl) "എന്റെ കമ്മീഷൻ (40%)" else "My Earnings (40%)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFEF5350)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = formatCurrency(summary.netProfit, currencySymbol),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isAdmin) {
                                        if (isMl) "${summary.jobCount} ബില്ലുകൾ • ആകെ 60/40 വിഹിതം" else "${summary.jobCount} bills • All staff (60/40 split)"
                                    } else {
                                        val lv = if (myMonthLeaves % 1.0 == 0.0) "${myMonthLeaves.toInt()}" else "$myMonthLeaves"
                                        if (isMl) "${summary.jobCount} പണികൾ • ലീവ്: $lv" else "${summary.jobCount} jobs • Leaves: $lv"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFA1A1AA)
                                )
                            }
                            if (isAdmin) {
                                Button(
                                    onClick = onOpenAddExpense,
                                    colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp).testTag("add_expense_button")
                                ) {
                                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isMl) "ചെലവ്" else "Expense", maxLines = 1)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(if (isMl) "ആകെ ബിൽ" else "Total Sales", formatCurrency(summary.totalIncome, currencySymbol), Color.White, Modifier.weight(1f))
                            if (isAdmin) {
                                MetricTile(if (isMl) "കമ്പനി (60%)" else "Shop 60%", formatCurrency(summary.companyShare, currencySymbol), Color(0xFFEF5350), Modifier.weight(1f))
                                MetricTile(if (isMl) "സ്റ്റാഫ് (40%)" else "Staff 40%", formatCurrency(summary.totalCommissions, currencySymbol), Color(0xFFE4E4E7), Modifier.weight(1f))
                            } else {
                                MetricTile(if (isMl) "എന്റെ 40%" else "My 40%", formatCurrency(summary.totalCommissions, currencySymbol), Color(0xFFEF5350), Modifier.weight(1f))
                            }
                        }

                        if (isAdmin) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (isMl) "ആകെ ചെലവുകൾ:" else "Total Expenses:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA1A1AA)
                                )
                                Text(
                                    text = formatCurrency(summary.totalExpenses, currencySymbol),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFEF5350)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Admin Daily Collection & Cash Drawer (ഗല്ല / Cash Flow)
        if (isAdmin && range == AccountingRange.TODAY) {
            item {
                DailyCashDrawerCard(
                    isMl = isMl,
                    currencySymbol = currencySymbol,
                    dailyCash = dailyCash,
                    onEditOpeningCash = onEditOpeningCash,
                    onOpenCashMovement = onOpenCashMovement,
                    onDeleteCashMovement = onDeleteCashMovement
                )
            }
        }

        // Visual 60 / 40 Split Bar (Admin ONLY)
        if (isAdmin && summary.totalIncome > 0L) {
            item {
                val totalInc = summary.totalIncome.coerceAtLeast(1L)
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isMl) "60% കമ്പനി / 40% സ്റ്റാഫ് വിഹിതം" else "60% Company / 40% Staff Split", style = MaterialTheme.typography.titleSmall)
                            Text("60 / 40", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Canvas(modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(50))) {
                            val companyW = size.width * (summary.companyShare.toFloat() / totalInc.toFloat())
                            drawRect(Color(0xFF0E1117), Offset.Zero, Size(companyW, size.height))
                            drawRect(BurnishedBrass, Offset(companyW, 0f), Size(size.width - companyW, size.height))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            PayLegend(if (isMl) "കമ്പനി (60%)" else "Company (60%)", formatCurrency(summary.companyShare, currencySymbol), Color(0xFF0E1117))
                            PayLegend(if (isMl) "സ്റ്റാഫ് (40%)" else "Staff (40%)", formatCurrency(summary.totalCommissions, currencySymbol), BurnishedBrass)
                        }
                    }
                }
            }
        }

        // Payment Split Bar — Cash vs Card ONLY (no UPI)
        item {
            val totalPay = (summary.cashTotal + summary.cardTotal).coerceAtLeast(1L)
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isMl) "ക്യാഷ് / കാർഡ് കളക്ഷൻ" else "Cash vs Card Collection", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "نقدي / بطاقة",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = ArabicFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Canvas(modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(50))) {
                        val hasData = (summary.cashTotal + summary.cardTotal) > 0L
                        if (!hasData) {
                            drawRoundRect(Color(0xFFE4E4E7), size = size, cornerRadius = CornerRadius(size.height / 2f))
                        } else {
                            val cashW = size.width * (summary.cashTotal.toFloat() / totalPay.toFloat())
                            drawRect(SageEmerald, Offset.Zero, Size(cashW, size.height))
                            drawRect(BurnishedBrass, Offset(cashW, 0f), Size(size.width - cashW, size.height))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PayLegend(
                            if (isMl) "ക്യാഷ് • نقدي" else "Cash • نقدي",
                            formatCurrency(summary.cashTotal, currencySymbol),
                            SageEmerald
                        )
                        PayLegend(
                            if (isMl) "കാർഡ് • بطاقة" else "Card • بطاقة",
                            formatCurrency(summary.cardTotal, currencySymbol),
                            BurnishedBrass
                        )
                    }
                }
            }
        }

        // Staff Earnings Breakdown (Admin ONLY)
        if (isAdmin && summary.staffTotals.isNotEmpty()) {
            item {
                val maxRev = (summary.staffTotals.maxOfOrNull { it.second.first } ?: 1L).coerceAtLeast(1L)
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (isMl) "സ്റ്റാഫ് വരുമാനം (ആകെ / 40% / 60%)" else "Staff Earnings (Total / 40% / 60%)", style = MaterialTheme.typography.titleMedium)
                        summary.staffTotals.forEach { (name, pair) ->
                            val company = (pair.first - pair.second).coerceAtLeast(0L)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(
                                        "${formatCurrency(pair.first, currencySymbol)}  |  40%: ${formatCurrency(pair.second, currencySymbol)}  |  60%: ${formatCurrency(company, currencySymbol)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (pair.first.toFloat() / maxRev.toFloat()).coerceIn(0f, 1f) },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isAdmin) {
                        (if (isMl) "എല്ലാ ബില്ലുകളും കണക്കും" else "All Bills & Ledger") + " (${summary.entries.size})"
                    } else {
                        (if (isMl) "എന്റെ ബില്ലുകൾ" else "My Bills") + " (${summary.entries.size})"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "الفواتير والحسابات",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = ArabicFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (summary.entries.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                        Text(if (isMl) "ഈ കാലയളവിൽ ഇടപാടുകൾ ഒന്നുമില്ല" else "No entries recorded for this period", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            items(summary.entries, key = { it.id }) { entry ->
                LedgerRow(
                    entry = entry,
                    currencySymbol = currencySymbol,
                    canDelete = isAdmin,
                    onViewReceipt = { onViewReceipt(entry) },
                    onDelete = { onDeleteEntry(entry.id) }
                )
            }
        }
    }
}

@Composable
private fun DailyCashDrawerCard(
    isMl: Boolean,
    currencySymbol: String,
    dailyCash: DailyCashSummary,
    onEditOpeningCash: () -> Unit,
    onOpenCashMovement: () -> Unit,
    onDeleteCashMovement: (String) -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth().testTag("daily_cash_drawer_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(BurnishedBrass.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PointOfSale, null, tint = BurnishedBrass, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = if (isMl) "ഡെയിലി കളക്ഷൻ & ഗല്ല" else "Daily Collection & Cash Drawer",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isMl) "ക്യാഷ് • കാർഡ് • ക്യാഷ് ഫ്ലോ" else "Cash • Card • Opening & Cash Flow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Daily Sales row: Total / Cash / Card boxed glass tiles
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassMiniBox(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(if (isMl) "ആകെ കളക്ഷൻ" else "Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatCurrency(dailyCash.totalSales, currencySymbol), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                }
                LiquidGlassMiniBox(tintColor = SageEmerald, accentBorderColor = SageEmerald.copy(alpha = 0.45f), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(if (isMl) "ക്യാഷ് കളക്ഷൻ" else "Cash In", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatCurrency(dailyCash.cashSales, currencySymbol), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = SageEmerald, maxLines = 1)
                    }
                }
                LiquidGlassMiniBox(tintColor = BurnishedBrass, accentBorderColor = BurnishedBrass.copy(alpha = 0.45f), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(if (isMl) "കാർഡ് കളക്ഷൻ" else "Card In", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatCurrency(dailyCash.cardSales, currencySymbol), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = BurnishedBrass, maxLines = 1)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            // Cash flow formula lines
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMl) "മുമ്പ് ഗല്ലയിൽ ഉണ്ടായിരുന്നത് (Opening)" else "Opening Cash in Drawer",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (!dailyCash.hasExplicitOpening && dailyCash.openingCash > 0L) {
                        Text(
                            text = if (isMl) "മുൻ ദിവസത്തെ ബാക്കി" else "Carried from previous day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        formatCurrency(dailyCash.openingCash, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = onEditOpeningCash, modifier = Modifier.testTag("edit_opening_cash_button")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit opening cash", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            CashFlowLine(if (isMl) "+ ക്യാഷ് ബിൽ കളക്ഷൻ" else "+ Cash Sales", "+${formatCurrency(dailyCash.cashSales, currencySymbol)}", SageEmerald)
            if (dailyCash.manualCashIn > 0L) {
                CashFlowLine(if (isMl) "+ ഗല്ലയിൽ ചേർത്തത് (Cash In)" else "+ Manual Cash In", "+${formatCurrency(dailyCash.manualCashIn, currencySymbol)}", SageEmerald)
            }
            if (dailyCash.cashExpenses > 0L) {
                CashFlowLine(if (isMl) "− ക്യാഷ് ചെലവുകൾ" else "− Cash Expenses", "−${formatCurrency(dailyCash.cashExpenses, currencySymbol)}", BurnishedBrass)
            }
            if (dailyCash.manualCashOut > 0L) {
                CashFlowLine(if (isMl) "− ഗല്ലയിൽ നിന്ന് എടുത്തത് (Out)" else "− Cash Out / Withdrawal", "−${formatCurrency(dailyCash.manualCashOut, currencySymbol)}", BurnishedBrass)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isMl) "ഗല്ലയിൽ ഉണ്ടാകേണ്ട ബാക്കി" else "Expected Cash in Drawer",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (dailyCash.cardExpenses > 0L) {
                            Text(
                                text = (if (isMl) "കാർഡ് ചെലവ്: " else "Card exp: ") + formatCurrency(dailyCash.cardExpenses, currencySymbol),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                        }
                    }
                    Text(
                        text = formatCurrency(dailyCash.expectedClosingCash, currencySymbol),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenCashMovement,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_cash_movement_button")
            ) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isMl) "ഗല്ലയിൽ പണം വെച്ചു / എടുത്തു" else "Record Cash In / Cash Out")
            }

            if (dailyCash.movements.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isMl) "ഇന്നത്തെ ഗല്ല ക്യാഷ് ഫ്ലോ" else "Drawer Movements",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    dailyCash.movements.forEach { mv ->
                        val isIn = mv.kind == CashMovementKind.IN
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = (if (isIn) "+" else "−") + formatCurrency(mv.amount, currencySymbol),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isIn) SageEmerald else BurnishedBrass
                                )
                                Text(
                                    text = mv.note.ifBlank { if (isIn) "Cash In" else "Cash Out" },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatEpochShort(mv.createdAtMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(onClick = { onDeleteCashMovement(mv.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete movement", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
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
private fun CashFlowLine(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun MetricTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    LiquidGlassMiniBox(
        onDarkSurface = true,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB5BCCE), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PayLegend(label: String, amount: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(amount, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LedgerRow(
    entry: LocalLedgerEntry,
    currencySymbol: String,
    canDelete: Boolean,
    onViewReceipt: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncome = entry.kind == LedgerKind.INCOME
    val accent = if (isIncome) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
    val (payEn, payAr) = payMethodEnAr(entry.paymentMethod)
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(if (isIncome) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward, null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (isIncome && entry.invoiceNumber.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                entry.invoiceNumber,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    buildString {
                        if (isIncome && entry.serviceNameAr.isNotBlank()) append("${entry.serviceNameAr} • ")
                        else append("${entry.category} • ")
                        if (entry.paymentMethod == PayMethod.SPLIT) {
                            append("Cash ${formatCurrency(entry.cashPaid, currencySymbol)} + Card ${formatCurrency(entry.cardPaid, currencySymbol)}")
                        } else {
                            append("$payEn/$payAr")
                        }
                        if (entry.discountAmount > 0L) {
                            append(" • −${formatCurrency(entry.discountAmount, currencySymbol)}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = ArabicFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text((if (isIncome) "+" else "-") + formatCurrency(entry.amount, currencySymbol), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = accent)
                Text(entry.dateKey.takeLast(5) + " • " + formatEpochShort(entry.createdAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (isIncome) {
                IconButton(onClick = onViewReceipt, modifier = Modifier.testTag("view_bill_${entry.id}")) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = "View Bill", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
