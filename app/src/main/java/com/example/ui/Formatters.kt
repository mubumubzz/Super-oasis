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

/**
 * Computes UAE VAT-inclusive breakdown so that (netExclVat + vatAmount == grossAmount).
 * Example: gross = 50, vatPct = 5 -> (47.62, 2.38)
 */
fun vatInclusiveBreakdown(grossAmount: Long, vatPct: Int): Pair<Double, Double> {
    if (vatPct <= 0 || grossAmount <= 0L) return grossAmount.toDouble() to 0.0
    val rawNet = grossAmount.toDouble() / (1.0 + vatPct.toDouble() / 100.0)
    val roundedVat = Math.round((grossAmount.toDouble() - rawNet) * 100.0) / 100.0
    val roundedNet = Math.round((grossAmount.toDouble() - roundedVat) * 100.0) / 100.0
    return roundedNet to roundedVat
}

fun formatEpochShort(ms: Long): String {
    if (ms <= 0L) return "--:--"
    return SimpleDateFormat("h:mm a", Locale.US).format(Date(ms))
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

fun initialsOf(name: String): String {
    val clean = name.substringBefore("(").trim().ifBlank { name }
    val parts = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.US)
    }
}
