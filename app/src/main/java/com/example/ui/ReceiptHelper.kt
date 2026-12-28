package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.local.LocalLedgerEntry
import com.example.local.PayMethod
import com.example.local.SalonConfig
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BiLabel(val en: String, val ar: String)

private val malayalamRegex = Regex("[\\u0D00-\\u0D7F]+")

/**
 * Extracts a clean English-only label for bills.
 * Example: "അർജുൻ (Arjun)" -> "Arjun", "രാഹുൽ (Rahul)" -> "Rahul".
 */
fun cleanBillEnglishName(raw: String, fallback: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return fallback
    // Prefer text inside parentheses if it contains Latin letters (e.g., "അർജുൻ (Arjun)")
    val inParens = Regex("\\(([^)]+)\\)").find(trimmed)?.groupValues?.get(1)?.trim()
    if (!inParens.isNullOrBlank() && inParens.any { it in 'A'..'Z' || it in 'a'..'z' }) {
        return inParens.replace(malayalamRegex, "").replace(Regex("\\s+"), " ").trim()
    }
    val stripped = trimmed
        .replace(malayalamRegex, "")
        .replace(Regex("[()]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return stripped.ifBlank { fallback }
}

fun payMethodBi(method: PayMethod): BiLabel = when (method) {
    PayMethod.CASH -> BiLabel("Cash", "نقدي")
    PayMethod.CARD -> BiLabel("Card", "بطاقة")
    PayMethod.SPLIT -> BiLabel("Split (Cash + Card)", "مقسّم (نقدي + بطاقة)")
    PayMethod.PENDING -> BiLabel("Pending", "قيد الانتظار")
}

fun payMethodEnAr(method: PayMethod): Pair<String, String> {
    val t = payMethodBi(method)
    return t.en to t.ar
}

fun formatReceiptDateTime(ms: Long): String {
    if (ms <= 0L) return "--"
    return SimpleDateFormat("dd MMM yyyy • h:mm a", Locale.US).format(Date(ms))
}

fun resolvedInvoiceNo(entry: LocalLedgerEntry): String =
    entry.invoiceNumber.ifBlank { "INV-${entry.id.takeLast(4).uppercase(Locale.US)}" }

fun resolvedServiceEn(entry: LocalLedgerEntry): String {
    val raw = entry.serviceNameEn.ifBlank { entry.category.ifBlank { entry.title.substringBefore("•").trim() } }
    return cleanBillEnglishName(raw, "Salon Service")
}

fun resolvedServiceAr(entry: LocalLedgerEntry): String =
    entry.serviceNameAr.ifBlank {
        when (resolvedServiceEn(entry).lowercase(Locale.US)) {
            "haircut" -> "قص الشعر"
            "beard trim" -> "تشذيب اللحية"
            "haircut & beard" -> "قص الشعر واللحية"
            "head massage" -> "مساج الرأس"
            "hair color" -> "صبغة الشعر"
            "facial" -> "تنظيف البشرة"
            else -> "خدمة صالون"
        }
    }

fun resolvedCustomerName(entry: LocalLedgerEntry): String {
    val raw = entry.customerName.ifBlank { entry.title.substringAfter("•", "").trim() }
    return cleanBillEnglishName(raw, "Walk-In Customer")
}

fun resolvedStaffName(entry: LocalLedgerEntry): String =
    cleanBillEnglishName(entry.staffName, "Staff")

fun resolvedSalonNameEn(config: SalonConfig): String =
    cleanBillEnglishName(config.salonName, "Super Oasis Group")

fun resolvedEntryVat(entry: LocalLedgerEntry): VatBreakdown {
    val base = if (entry.subtotalAmount > 0L) {
        (entry.subtotalAmount - entry.discountAmount).coerceAtLeast(0L)
    } else {
        entry.amount
    }
    return if (entry.exactTotalAmount > 0.0) {
        val net = Math.round((entry.exactTotalAmount - entry.exactVatAmount) * 100.0) / 100.0
        VatBreakdown(netExclVat = net, vatAmount = entry.exactVatAmount, grandTotal = entry.exactTotalAmount)
    } else {
        computeVatBreakdown(base, entry.vatPct, entry.vatInclusive)
    }
}

fun buildReceiptText(entry: LocalLedgerEntry, config: SalonConfig): String {
    val inv = resolvedInvoiceNo(entry)
    val salonEn = resolvedSalonNameEn(config)
    val svcEn = resolvedServiceEn(entry)
    val svcAr = resolvedServiceAr(entry)
    val customer = resolvedCustomerName(entry)
    val stylist = resolvedStaffName(entry)
    val vatInfo = resolvedEntryVat(entry)
    val subtotalBeforeDiscount = if (entry.subtotalAmount > 0L) entry.subtotalAmount else Math.round(vatInfo.netExclVat) + entry.discountAmount
    val pay = payMethodBi(entry.paymentMethod)
    val heading = if (entry.vatPct > 0) {
        "TAX INVOICE | فاتورة ضريبية"
    } else {
        "CUSTOMER BILL | فاتورة العميل"
    }
    return buildString {
        appendLine("════════════════════════")
        appendLine(salonEn)
        if (config.salonNameAr.isNotBlank()) appendLine(config.salonNameAr)
        if (config.salonPhone.isNotBlank()) appendLine("Tel / هاتف: ${config.salonPhone}")
        if (config.salonAddressEn.isNotBlank()) appendLine(config.salonAddressEn)
        if (config.salonAddressAr.isNotBlank()) appendLine(config.salonAddressAr)
        if (config.vatNumber.isNotBlank()) appendLine("TRN / الرقم الضريبي: ${config.vatNumber}")
        appendLine("────────────────────────")
        appendLine(heading)
        appendLine("Invoice No / رقم الفاتورة: $inv")
        appendLine("Date / التاريخ: ${formatReceiptDateTime(entry.createdAtMs)}")
        appendLine("Customer / العميل: $customer")
        appendLine("Stylist / الحلاق: $stylist")
        appendLine("────────────────────────")
        appendLine("Service / الخدمة:")
        appendLine("$svcEn • $svcAr")
        appendLine("────────────────────────")
        val amtLabel = when {
            entry.vatPct <= 0 -> "Amount / المبلغ"
            entry.vatInclusive -> "Amount (Incl. VAT) / المبلغ شامل الضريبة"
            else -> "Subtotal (Excl. VAT) / المبلغ قبل الضريبة"
        }
        appendLine("$amtLabel: ${formatCurrencyDecimal(subtotalBeforeDiscount.toDouble(), config.currencySymbol)}")
        if (entry.discountAmount > 0L) {
            appendLine("Discount / الخصم: -${formatCurrencyDecimal(entry.discountAmount.toDouble(), config.currencySymbol)}")
        }
        if (entry.vatPct > 0) {
            if (entry.vatInclusive || entry.discountAmount > 0L) {
                appendLine("Net (Excl. VAT) / الصافي قبل الضريبة: ${formatCurrencyDecimal(vatInfo.netExclVat, config.currencySymbol)}")
            }
            val vatModeEn = if (entry.vatInclusive) "Incl." else "Excl."
            val vatPrefix = if (entry.vatInclusive) "" else "+"
            appendLine("VAT (${entry.vatPct}% $vatModeEn) / ضريبة القيمة المضافة ${entry.vatPct}%: $vatPrefix${formatCurrencyDecimal(vatInfo.vatAmount, config.currencySymbol)}")
        }
        val totalLabel = if (entry.vatPct > 0) "TOTAL (Incl. VAT) / الإجمالي شامل الضريبة" else "TOTAL / الإجمالي"
        appendLine("$totalLabel: ${formatCurrencyDecimal(vatInfo.grandTotal, config.currencySymbol)}")
        appendLine("Payment / طريقة الدفع: ${pay.en} / ${pay.ar}")
        if (entry.paymentMethod == PayMethod.SPLIT) {
            appendLine("  • Cash / نقدي: ${formatCurrencyDecimal(entry.cashPaid.toDouble(), config.currencySymbol)}")
            appendLine("  • Card / بطاقة: ${formatCurrencyDecimal(entry.cardPaid.toDouble(), config.currencySymbol)}")
        }
        appendLine("════════════════════════")
        appendLine("Thank you for visiting!")
        appendLine("شكراً لزيارتكم!")
    }
}

fun renderReceiptBitmap(context: Context, entry: LocalLedgerEntry, config: SalonConfig): Bitmap {
    val width = 780
    val pad = 44f
    val arabicFont = ResourcesCompat.getFont(context, R.font.noto_sans_arabic) ?: Typeface.DEFAULT
    val latinFont = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.DEFAULT

    // Modern Ruby Crimson / White / Obsidian thermal receipt styling
    val black = Color.parseColor("#0E1117")
    val red = Color.parseColor("#D61F45")
    val ink = Color.parseColor("#0E1117")
    val muted = Color.parseColor("#525A6B")
    val paper = Color.parseColor("#FFFFFF")

    val salonEn = resolvedSalonNameEn(config)
    val inv = resolvedInvoiceNo(entry)
    val svcEn = resolvedServiceEn(entry)
    val svcAr = resolvedServiceAr(entry)
    val customer = resolvedCustomerName(entry)
    val stylist = resolvedStaffName(entry)
    val vatInfo = resolvedEntryVat(entry)
    val subtotalBeforeDiscount = if (entry.subtotalAmount > 0L) entry.subtotalAmount else Math.round(vatInfo.netExclVat) + entry.discountAmount
    val pay = payMethodBi(entry.paymentMethod)
    val headingEn = if (entry.vatPct > 0) "TAX INVOICE" else "CUSTOMER BILL"
    val headingAr = if (entry.vatPct > 0) "فاتورة ضريبية" else "فاتورة العميل"

    val hasPhone = config.salonPhone.isNotBlank()
    val hasAddr = config.salonAddressEn.isNotBlank() || config.salonAddressAr.isNotBlank()
    val hasVatNo = config.vatNumber.isNotBlank()
    val extraHeight = (if (hasPhone) 32 else 0) +
        (if (hasAddr) 58 else 0) +
        (if (hasVatNo) 38 else 0) +
        (if (entry.discountAmount > 0L) 62 else 0) +
        (if (entry.vatPct > 0) 120 else 0) +
        (if (entry.paymentMethod == PayMethod.SPLIT) 52 else 0)
    val height = 1000 + extraHeight

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(paper)

    // Jet Black Header + Crimson Red Bar + Super Oasis Circular Logo
    val logoBitmap = runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.brand_logo_round)
    }.getOrNull()
    val logoSize = if (logoBitmap != null) 108f else 0f
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = black }
    val headerHeight = 165f + (if (logoBitmap != null) 124f else 0f) + (if (hasPhone) 28f else 0f) + (if (hasAddr) 52f else 0f)
    canvas.drawRect(0f, 0f, width.toFloat(), headerHeight, headerPaint)
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = red }
    canvas.drawRect(0f, headerHeight, width.toFloat(), headerHeight + 10f, accentPaint)

    var y = 34f
    if (logoBitmap != null) {
        val left = (width - logoSize) / 2f
        val dest = RectF(left, y, left + logoSize, y + logoSize)
        canvas.drawBitmap(logoBitmap, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        y += logoSize + 44f
    } else {
        y = 58f
    }

    val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
    }
    centerPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    centerPaint.textSize = 36f
    canvas.drawText(salonEn, width / 2f, y, centerPaint)

    y += 46f
    centerPaint.typeface = Typeface.create(arabicFont, Typeface.BOLD)
    centerPaint.textSize = 31f
    centerPaint.color = Color.parseColor("#FF6B8A")
    canvas.drawText(config.salonNameAr.ifBlank { "مجموعة سوبر اوايسيس" }, width / 2f, y, centerPaint)

    centerPaint.color = Color.parseColor("#E4E4E7")
    centerPaint.textSize = 20f
    if (hasPhone) {
        y += 34f
        centerPaint.typeface = latinFont
        canvas.drawText("Tel: ${config.salonPhone}", width / 2f, y, centerPaint)
    }
    if (config.salonAddressEn.isNotBlank()) {
        y += 26f
        centerPaint.typeface = latinFont
        canvas.drawText(config.salonAddressEn, width / 2f, y, centerPaint)
    }
    if (config.salonAddressAr.isNotBlank()) {
        y += 26f
        centerPaint.typeface = arabicFont
        canvas.drawText(config.salonAddressAr, width / 2f, y, centerPaint)
    }

    val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT; color = ink }
    val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT; color = ink }
    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D4D4D8")
        strokeWidth = 2f
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }

    fun drawDivider(yy: Float) {
        canvas.drawLine(pad, yy, width - pad, yy, dashPaint)
    }

    fun drawBiRow(
        en: String,
        ar: String,
        value: String,
        bold: Boolean = false,
        color: Int = ink
    ) {
        leftPaint.typeface = Typeface.create(latinFont, if (bold) Typeface.BOLD else Typeface.NORMAL)
        leftPaint.textSize = 22f
        leftPaint.color = color
        canvas.drawText(en, pad, y, leftPaint)

        if (value.isNotEmpty()) {
            rightPaint.typeface = Typeface.create(latinFont, if (bold) Typeface.BOLD else Typeface.NORMAL)
            rightPaint.textSize = if (bold) 24f else 22f
            rightPaint.color = color
            canvas.drawText(value, width - pad, y, rightPaint)
        }

        y += 25f
        rightPaint.typeface = Typeface.create(arabicFont, Typeface.NORMAL)
        rightPaint.textSize = 19f
        rightPaint.color = muted
        canvas.drawText(ar, width - pad, y, rightPaint)
    }

    y = headerHeight + 54f
    leftPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    leftPaint.textSize = 26f
    leftPaint.color = black
    canvas.drawText(headingEn, pad, y, leftPaint)
    rightPaint.typeface = Typeface.create(arabicFont, Typeface.BOLD)
    rightPaint.textSize = 26f
    rightPaint.color = red
    canvas.drawText(headingAr, width - pad, y, rightPaint)

    if (hasVatNo) {
        y += 32f
        leftPaint.typeface = latinFont
        leftPaint.textSize = 19f
        leftPaint.color = muted
        canvas.drawText("TRN: ${config.vatNumber}", pad, y, leftPaint)
        rightPaint.typeface = arabicFont
        rightPaint.textSize = 19f
        rightPaint.color = muted
        canvas.drawText("الرقم الضريبي", width - pad, y, rightPaint)
    }

    y += 24f
    drawDivider(y)

    y += 36f
    drawBiRow("Invoice No", "رقم الفاتورة", inv, bold = true)
    y += 36f
    drawBiRow("Date", "التاريخ", formatReceiptDateTime(entry.createdAtMs), color = muted)
    y += 36f
    drawBiRow("Customer", "العميل", customer.take(26))
    y += 36f
    drawBiRow("Stylist", "الحلاق", stylist.take(26))

    y += 24f
    drawDivider(y)

    y += 36f
    leftPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    leftPaint.textSize = 20f
    leftPaint.color = muted
    canvas.drawText("Service", pad, y, leftPaint)
    rightPaint.typeface = Typeface.create(arabicFont, Typeface.BOLD)
    rightPaint.textSize = 20f
    rightPaint.color = muted
    canvas.drawText("الخدمة", width - pad, y, rightPaint)

    y += 36f
    leftPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    leftPaint.textSize = 26f
    leftPaint.color = black
    canvas.drawText(svcEn, pad, y, leftPaint)
    rightPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    rightPaint.textSize = 26f
    rightPaint.color = black
    canvas.drawText(formatCurrencyDecimal(subtotalBeforeDiscount.toDouble(), config.currencySymbol), width - pad, y, rightPaint)

    y += 32f
    rightPaint.typeface = Typeface.create(arabicFont, Typeface.NORMAL)
    rightPaint.textSize = 23f
    rightPaint.color = muted
    canvas.drawText(svcAr, width - pad, y, rightPaint)

    y += 26f
    drawDivider(y)

    y += 36f
    drawBiRow(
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
        color = muted
    )
    if (entry.discountAmount > 0L) {
        y += 36f
        drawBiRow(
            "Discount",
            "الخصم",
            "-${formatCurrencyDecimal(entry.discountAmount.toDouble(), config.currencySymbol)}",
            color = red
        )
    }
    if (entry.vatPct > 0) {
        if (entry.vatInclusive || entry.discountAmount > 0L) {
            y += 36f
            drawBiRow(
                "Net (Excl. VAT)",
                "الصافي قبل الضريبة",
                formatCurrencyDecimal(vatInfo.netExclVat, config.currencySymbol),
                color = muted
            )
        }
        val vatModeEn = if (entry.vatInclusive) "Incl." else "Excl."
        val vatPrefix = if (entry.vatInclusive) "" else "+"
        y += 36f
        drawBiRow(
            "VAT (${entry.vatPct}% $vatModeEn)",
            "ضريبة القيمة المضافة ${entry.vatPct}%",
            "$vatPrefix${formatCurrencyDecimal(vatInfo.vatAmount, config.currencySymbol)}",
            color = muted
        )
    }

    y += 34f
    val totalBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF1F3") }
    canvas.drawRoundRect(pad - 12f, y - 28f, width - pad + 12f, y + 54f, 18f, 18f, totalBoxPaint)
    val totalBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = red
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    canvas.drawRoundRect(pad - 12f, y - 28f, width - pad + 12f, y + 54f, 18f, 18f, totalBorderPaint)

    y += 8f
    leftPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    leftPaint.textSize = 24f
    leftPaint.color = black
    canvas.drawText(if (entry.vatPct > 0) "TOTAL (Incl. VAT)" else "TOTAL", pad, y, leftPaint)
    rightPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    rightPaint.textSize = 30f
    rightPaint.color = red
    canvas.drawText(formatCurrencyDecimal(vatInfo.grandTotal, config.currencySymbol), width - pad, y + 4f, rightPaint)

    y += 28f
    rightPaint.typeface = Typeface.create(arabicFont, Typeface.BOLD)
    rightPaint.textSize = 20f
    rightPaint.color = black
    canvas.drawText(if (entry.vatPct > 0) "الإجمالي شامل الضريبة" else "الإجمالي", width - pad, y, rightPaint)

    y += 50f
    drawBiRow("Payment", "طريقة الدفع", "${pay.en} / ${pay.ar}", color = black)
    if (entry.paymentMethod == PayMethod.SPLIT) {
        y += 32f
        leftPaint.typeface = latinFont
        leftPaint.textSize = 19f
        leftPaint.color = muted
        canvas.drawText("Cash / نقدي: ${formatCurrencyDecimal(entry.cashPaid.toDouble(), config.currencySymbol)}", pad, y, leftPaint)
        rightPaint.typeface = latinFont
        rightPaint.textSize = 19f
        rightPaint.color = muted
        canvas.drawText("Card / بطاقة: ${formatCurrencyDecimal(entry.cardPaid.toDouble(), config.currencySymbol)}", width - pad, y, rightPaint)
    }

    y += 28f
    drawDivider(y)

    y += 42f
    centerPaint.typeface = Typeface.create(latinFont, Typeface.BOLD)
    centerPaint.textSize = 22f
    centerPaint.color = black
    canvas.drawText("Thank you for visiting!", width / 2f, y, centerPaint)

    y += 36f
    centerPaint.typeface = Typeface.create(arabicFont, Typeface.BOLD)
    centerPaint.textSize = 24f
    centerPaint.color = red
    canvas.drawText("شكراً لزيارتكم!", width / 2f, y, centerPaint)

    return bitmap
}

fun shareReceiptText(context: Context, entry: LocalLedgerEntry, config: SalonConfig) {
    val text = buildReceiptText(entry, config)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Invoice ${resolvedInvoiceNo(entry)} - ${config.salonName}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Bill / مشاركة الفاتورة"))
}

fun shareReceiptImage(context: Context, entry: LocalLedgerEntry, config: SalonConfig) {
    try {
        val bitmap = renderReceiptBitmap(context, entry, config)
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "${resolvedInvoiceNo(entry)}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildReceiptText(entry, config))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Bill / مشاركة الفاتورة"))
    } catch (_: Exception) {
        shareReceiptText(context, entry, config)
    }
}

fun printReceipt(context: Context, entry: LocalLedgerEntry, config: SalonConfig) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val jobName = "${config.salonName} - ${resolvedInvoiceNo(entry)}"
    val bitmap = renderReceiptBitmap(context, entry, config)
    printManager.print(
        jobName,
        object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${resolvedInvoiceNo(entry)}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    val doc = PdfDocument()
                    val pageWidth = 595
                    val scale = (pageWidth - 80f) / bitmap.width.toFloat()
                    val drawHeight = (bitmap.height * scale).toInt()
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, maxOf(842, drawHeight + 80), 1).create()
                    val page = doc.startPage(pageInfo)
                    val dest = android.graphics.RectF(40f, 40f, pageWidth - 40f, 40f + drawHeight)
                    page.canvas.drawColor(Color.WHITE)
                    page.canvas.drawBitmap(bitmap, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                    doc.finishPage(page)
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    doc.close()
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        },
        PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()
    )
}
