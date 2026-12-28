package com.example.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCurrency(amount: Long, symbol: String = "AED "): String {
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    return "$symbol${nf.format(amount)}"
}

fun formatCurrencyDecimal(amount: Double, symbol: String = "AED "): String {
    return "$symbol${String.format(Locale.US, "%.2f", amount)}"
}

data class VatBreakdown(
    val netExclVat: Double,
    val vatAmount: Double,
    val grandTotal: Double
)

private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0

/**
 * Computes UAE VAT breakdown for both Exclude VAT (adds VAT on top) and Include VAT (extracts VAT).
 * Exclude example: base = 50, vatPct = 5 -> (50.00, 2.50, 52.50)
 * Include example: base = 50, vatPct = 5 -> (47.62, 2.38, 50.00)
 */
fun computeVatBreakdown(baseAmount: Long, vatPct: Int, vatInclusive: Boolean): VatBreakdown {
    val base = baseAmount.coerceAtLeast(0L).toDouble()
    if (vatPct <= 0 || base <= 0.0) {
        return VatBreakdown(netExclVat = base, vatAmount = 0.0, grandTotal = base)
    }
    return if (vatInclusive) {
        val rawNet = base / (1.0 + vatPct.toDouble() / 100.0)
        val vat = round2(base - rawNet)
        val net = round2(base - vat)
        VatBreakdown(netExclVat = net, vatAmount = vat, grandTotal = base)
    } else {
        val vat = round2(base * vatPct.toDouble() / 100.0)
        val total = round2(base + vat)
        VatBreakdown(netExclVat = base, vatAmount = vat, grandTotal = total)
    }
}

/**
 * Computes UAE VAT-inclusive breakdown so that (netExclVat + vatAmount == grossAmount).
 * Example: gross = 50, vatPct = 5 -> (47.62, 2.38)
 */
fun vatInclusiveBreakdown(grossAmount: Long, vatPct: Int): Pair<Double, Double> {
    val res = computeVatBreakdown(grossAmount, vatPct, vatInclusive = true)
    return res.netExclVat to res.vatAmount
}

fun formatEpochShort(ms: Long): String {
    if (ms <= 0L) return "--:--"
    return SimpleDateFormat("h:mm a", Locale.US).format(Date(ms))
}

fun formatEpochDateShort(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("dd MMM", Locale.US).format(Date(ms))
}

fun formatElapsedSinceMs(startMs: Long, nowMs: Long): String {
    if (startMs <= 0L) return "00:00"
    val diffSec = ((nowMs - startMs) / 1000L).coerceAtLeast(0L)
    val mins = diffSec / 60L
    val secs = diffSec % 60L
    return if (mins >= 60L) {
        "${mins / 60L}h ${mins % 60L}m"
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatTimerHms(startMs: Long, nowMs: Long): String {
    if (startMs <= 0L) return "00:00:00"
    val diffSec = ((nowMs - startMs) / 1000L).coerceAtLeast(0L)
    val hrs = diffSec / 3600L
    val mins = (diffSec % 3600L) / 60L
    val secs = diffSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
}

fun initialsOf(name: String): String {
    val clean = name.substringBefore("(").trim().ifBlank { name }
    val parts = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.US)
    }
}
