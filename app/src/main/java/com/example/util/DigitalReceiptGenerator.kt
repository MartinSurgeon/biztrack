package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.AppSettingsEntity
import com.example.data.model.CartItem
import com.example.data.model.CustomerEntity
import com.example.data.model.SaleOrderEntity
import com.example.data.remote.SmsService
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders receipts and customer statements as a PNG image or a PDF for sharing.
 *
 * Both formats use the same layout, drawn in "points" on a 360pt-wide receipt:
 * - PNG is rendered at 3x (1080px wide) so it stays sharp on phones.
 * - PDF uses a receipt-sized page whose height fits the content, instead of a
 *   mostly blank A4 sheet.
 * Every layout runs twice: once without a canvas to measure the height, then to draw.
 *
 * The colour and the seasonal greeting come from the owner's settings (see ReceiptStyle.kt).
 */
object DigitalReceiptGenerator {

    private const val TAG = "DigitalReceiptGenerator"
    private const val PAGE_WIDTH = 360f
    private const val PNG_SCALE = 3f

    /**
     * Black, white and grey only: the single accent colour is the owner's choice, and money
     * still owed stands out as a solid block rather than by another colour.
     * Text colours meet WCAG AA on their backgrounds.
     */
    private object Ink {
        const val paper = 0xFFFFFFFF.toInt()
        const val text = 0xFF18181B.toInt()
        const val muted = 0xFF52525B.toInt()
        const val subtle = 0xFF71717A.toInt()
        const val line = 0xFFD4D4D8.toInt()
        const val shadow = 0x26303656
    }

    private fun methodLabel(method: String) = when (method.uppercase()) {
        "CASH" -> "Cash"
        "MOMO" -> "Mobile money"
        "BANK_TRANSFER", "BANK" -> "Bank transfer"
        else -> method.lowercase().replaceFirstChar { it.uppercase() }.ifBlank { "Cash" }
    }

    private fun qty(q: Double) = if (q % 1.0 == 0.0) q.toInt().toString() else q.toString()

    // ------------------------------------------------------------------
    // Public API
    // ------------------------------------------------------------------

    /** Receipt as a sharp PNG (1080px wide), sized to its content. */
    fun generateReceiptBitmap(context: Context, order: SaleOrderEntity, settings: AppSettingsEntity): File? = try {
        val bitmap = renderBitmap(settings) { pen -> drawReceipt(pen, order, settings) }
        saveBitmapToCache(context, bitmap, "receipt_${safeName(order.invoiceNumber)}.png")
    } catch (e: Exception) {
        Log.e(TAG, "Error generating receipt image", e)
        null
    }

    /** Receipt as a compact PDF: a 360pt-wide page exactly as tall as the receipt. */
    fun generateReceiptPdf(context: Context, order: SaleOrderEntity, settings: AppSettingsEntity): File? {
        val dir = File(context.cacheDir, "pdf_receipts").apply { mkdirs() }
        val file = File(dir, "receipt_${safeName(order.invoiceNumber)}.pdf")
        return renderPdf(file, settings) { pen -> drawReceipt(pen, order, settings) }
    }

    /** Customer account statement as a PNG. */
    fun generateCustomerStatementBitmap(
        context: Context,
        customer: CustomerEntity,
        orders: List<SaleOrderEntity> = emptyList(),
        settings: AppSettingsEntity
    ): File? = try {
        val bitmap = renderBitmap(settings) { pen -> drawStatement(pen, customer, orders, settings) }
        saveBitmapToCache(context, bitmap, "statement_${safeName(customer.name)}.png")
    } catch (e: Exception) {
        Log.e(TAG, "Error generating statement image", e)
        null
    }

    /** A made-up sale drawn exactly like a real receipt, to preview the look in Settings. */
    fun previewReceipt(settings: AppSettingsEntity): Bitmap {
        val item = CartItem(0, "Sample item", "", "Piece", 25.0, 2.0, 50.0)
        val order = SaleOrderEntity(
            invoiceNumber = "INV-0001", customerId = 0, customerName = "Ama Mensah", customerPhone = "", customerWhatsapp = "",
            itemsJson = Formatters.serializeCartItems(listOf(item)), totalAmount = 50.0, amountPaid = 50.0, balanceDue = 0.0,
            paymentStatus = "PAID", paymentMethod = "CASH"
        )
        return renderBitmap(settings, scale = 2f) { pen -> drawReceipt(pen, order, settings) }
    }

    // ------------------------------------------------------------------
    // Rendering targets
    // ------------------------------------------------------------------

    private fun renderBitmap(settings: AppSettingsEntity, scale: Float = PNG_SCALE, draw: (Pen) -> Float): Bitmap {
        val accent = settings.receiptLook().color
        val height = draw(Pen(null, accent, forPdf = false))
        val bitmap = Bitmap.createBitmap((PAGE_WIDTH * scale).toInt(), (height * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        draw(Pen(canvas, accent, forPdf = false, pageHeight = height))
        return bitmap
    }

    private fun renderPdf(file: File, settings: AppSettingsEntity, draw: (Pen) -> Float): File? {
        val accent = settings.receiptLook().color
        val height = draw(Pen(null, accent, forPdf = true))
        val document = PdfDocument()
        return try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH.toInt(), height.toInt() + 1, 1).create())
            draw(Pen(page.canvas, accent, forPdf = true, pageHeight = height))
            document.finishPage(page)
            FileOutputStream(file).use { document.writeTo(it) }
            file
        } catch (e: Exception) {
            Log.e(TAG, "Error generating PDF", e)
            null
        } finally {
            document.close()
        }
    }

    // ------------------------------------------------------------------
    // Layouts
    // ------------------------------------------------------------------

    private const val MARGIN = 16f     // page edge -> paper
    private const val PAD = 24f        // paper edge -> content
    private const val LEFT = MARGIN + PAD
    private const val RIGHT = PAGE_WIDTH - MARGIN - PAD
    private const val WIDTH = RIGHT - LEFT
    private const val MIDDLE = PAGE_WIDTH / 2f

    /** Draws the receipt and returns its total height. */
    private fun drawReceipt(pen: Pen, order: SaleOrderEntity, settings: AppSettingsEntity): Float {
        val items = Formatters.parseCartItems(order.itemsJson)
        val look = settings.receiptLook()
        val owing = order.balanceDue > 0.009
        fun money(amount: Double) = Formatters.formatCurrency(amount, settings.currencySymbol)

        return pen.paper {
            var y = drawHeader(pen, settings, look.santaHat) + 22f

            // Amount + status: the first thing a customer looks for.
            pen.text("Total", MIDDLE, y + 11f, size = 12f, color = Ink.muted, align = Paint.Align.CENTER)
            y += 16f
            y += pen.headline(money(order.totalAmount), y, size = 36f) + 8f
            y += when {
                !owing -> pen.pill("Paid", y, pen.accent.tint, pen.accent.onTint)
                order.amountPaid > 0.009 -> pen.pill("Part paid · ${money(order.balanceDue)} due", y, Ink.text, Ink.paper)
                else -> pen.pill("Unpaid", y, Ink.text, Ink.paper)
            }

            y = pen.divider(y + 20f)
            y += pen.row("Receipt no.", order.invoiceNumber, y)
            y += pen.row("Date", formatReceiptDate(order.timestamp), y)
            y += pen.row("Customer", order.customerName.ifBlank { "Walk-in customer" }, y)
            y += pen.row("Payment", methodLabel(order.paymentMethod), y)

            if (items.isNotEmpty()) {
                y = pen.divider(y + 8f)
                items.forEachIndexed { i, item -> y += itemRow(pen, item, settings.currencySymbol, y) + if (i < items.lastIndex) 12f else 6f }
            }

            y = pen.divider(y + 8f)
            if (order.discountAmount > 0.009) {
                y += pen.row("Subtotal", money(items.sumOf { it.lineTotal }), y)
                y += pen.row("Discount", "− ${money(order.discountAmount)}", y)
            }
            y += pen.row("Total", money(order.totalAmount), y, strong = true)
            y += pen.row("Paid", money(order.amountPaid), y)

            if (owing) {
                y += 10f
                y += payBlock(pen, "Balance due", money(order.balanceDue), settings.momoPaymentDetails, y)
            }
            if (order.notes.isNotBlank()) {
                y += 14f
                pen.text("Note", LEFT, y + 11f, size = 11f, weight = Weight.SEMIBOLD, color = Ink.subtle)
                y += 16f
                y += pen.paragraph(order.notes, LEFT, y, WIDTH, size = 12f, color = Ink.muted, maxLines = 4)
            }
            drawFooter(pen, look.greeting, y + 26f)
        }
    }

    /** Draws a customer statement and returns its total height. Same look as the receipt, without the greeting. */
    private fun drawStatement(pen: Pen, customer: CustomerEntity, orders: List<SaleOrderEntity>, settings: AppSettingsEntity): Float {
        val recent = orders.sortedByDescending { it.timestamp }.take(10)
        val owes = customer.currentBalance > 0.009
        fun money(amount: Double) = Formatters.formatCurrency(amount, settings.currencySymbol)

        return pen.paper {
            var y = drawHeader(pen, settings, santaHat = false) + 22f

            pen.text("Account statement", MIDDLE, y + 11f, size = 12f, color = Ink.muted, align = Paint.Align.CENTER)
            y += 18f
            y += pen.paragraph(customer.name, LEFT, y, WIDTH, size = 22f, weight = Weight.BOLD, color = Ink.text, maxLines = 2, centered = true) + 4f
            val sub = listOf(customer.phone, "As of ${formatReceiptDate(System.currentTimeMillis())}").filter { it.isNotBlank() }.joinToString("  ·  ")
            y += pen.paragraph(sub, LEFT, y, WIDTH, size = 11.5f, color = Ink.muted, maxLines = 2, centered = true) + 16f

            y += if (owes) payBlock(pen, "Balance owed", money(customer.currentBalance), settings.momoPaymentDetails, y)
            else pen.pill("All settled", y, pen.accent.tint, pen.accent.onTint)

            y += 14f
            y += pen.row("Total bought", money(customer.totalPurchases), y)
            y += pen.row("Total paid", money(customer.totalPaid), y)

            y = pen.divider(y + 8f)
            pen.text("Recent invoices", LEFT, y + 11f, size = 12f, color = Ink.muted)
            y += 24f
            if (recent.isEmpty()) {
                pen.text("No invoices yet.", LEFT, y + 12f, size = 13f, color = Ink.text)
                y += 20f
            }
            recent.forEach { o ->
                val due = o.balanceDue > 0.009
                pen.text(o.invoiceNumber, LEFT, y + 12f, size = 13f, weight = Weight.SEMIBOLD, color = Ink.text, maxWidth = WIDTH * 0.55f)
                pen.text(money(o.totalAmount), RIGHT, y + 12f, size = 13f, weight = Weight.SEMIBOLD, color = Ink.text, align = Paint.Align.RIGHT)
                pen.text(formatReceiptDate(o.timestamp), LEFT, y + 28f, size = 11.5f, color = Ink.muted)
                pen.text(if (due) "Owes ${money(o.balanceDue)}" else "Paid", RIGHT, y + 28f, size = 11.5f,
                    weight = if (due) Weight.SEMIBOLD else Weight.REGULAR, color = if (due) Ink.text else Ink.muted, align = Paint.Align.RIGHT)
                y += 44f
            }
            if (orders.size > recent.size) {
                pen.text("+ ${orders.size - recent.size} older invoices", LEFT, y + 10f, size = 11.5f, color = Ink.subtle)
                y += 18f
            }
            drawFooter(pen, greeting = null, top = y + 14f)
        }
    }

    // ------------------------------------------------------------------
    // Shared blocks
    // ------------------------------------------------------------------

    /** Business logo and details on a band of the accent colour. Returns the bottom of the band. */
    private fun drawHeader(pen: Pen, settings: AppSettingsEntity, santaHat: Boolean): Float {
        val r = 29f
        val logoTop = MARGIN + if (santaHat) 44f else 24f // the hat sits above the logo
        val contact = listOf(settings.businessPhone, settings.businessLocation).filter { it.isNotBlank() }.joinToString("  ·  ")

        fun details(measureOnly: Boolean): Float {
            var y = logoTop + 2 * r + 12f
            y += pen.paragraph(settings.businessName.ifBlank { "My Business" }, LEFT, y, WIDTH, size = 20f, weight = Weight.BOLD,
                color = Ink.paper, maxLines = 3, centered = true, measureOnly = measureOnly) + 3f
            y += pen.paragraph(settings.businessTagline, LEFT, y, WIDTH, size = 12f, color = Ink.paper, maxLines = 2, centered = true, measureOnly = measureOnly) + 2f
            y += pen.paragraph(contact, LEFT, y, WIDTH, size = 12f, color = Ink.paper, maxLines = 2, centered = true, measureOnly = measureOnly)
            return y + 20f
        }

        val bottom = details(measureOnly = true)
        pen.band(bottom)
        pen.circle(MIDDLE, logoTop + r, r, pen.accent.tint)
        pen.text(logoInitials(settings.businessName), MIDDLE, logoTop + r + 7.5f, size = 21f, weight = Weight.BOLD, color = pen.accent.argb, align = Paint.Align.CENTER)
        if (santaHat) pen.canvas?.let { SantaHat.draw(it, MIDDLE, logoTop + r, r) }
        details(measureOnly = false)
        return bottom
    }

    private fun itemRow(pen: Pen, item: CartItem, cur: String, top: Float): Float {
        val amount = Formatters.formatCurrency(item.lineTotal, cur)
        val nameW = WIDTH - pen.measure(amount, 13.5f, Weight.SEMIBOLD) - 14f
        pen.text(amount, RIGHT, top + 13f, size = 13.5f, weight = Weight.SEMIBOLD, color = Ink.text, align = Paint.Align.RIGHT)
        var h = pen.paragraph(item.productName, LEFT, top, nameW, size = 13.5f, weight = Weight.SEMIBOLD, color = Ink.text, maxLines = 2)
        val unit = if (item.unit.isNotBlank()) " / ${item.unit}" else ""
        h += 2f
        h += pen.paragraph("${qty(item.quantity)} × ${Formatters.formatCurrency(item.unitPrice, cur)}$unit", LEFT, top + h, nameW, size = 12f, color = Ink.muted, maxLines = 1)
        return h
    }

    /** What is owed and how to pay it: the only solid block in the body, because it is the only thing left to do. */
    private fun payBlock(pen: Pen, label: String, amount: String, howToPay: String, top: Float): Float {
        val detailsH = pen.paragraph(howToPay, LEFT, top, WIDTH, size = 13f, weight = Weight.SEMIBOLD, color = Ink.paper, maxLines = 4, measureOnly = true)
        val h = if (detailsH > 0f) 48f + 28f + detailsH + 14f else 48f
        pen.roundRect(LEFT - 12f, top, RIGHT + 12f, top + h, 14f, Ink.text)
        pen.text(label, LEFT, top + 30f, size = 13f, weight = Weight.SEMIBOLD, color = Ink.paper)
        pen.text(amount, RIGHT, top + 30f, size = 19f, weight = Weight.BOLD, color = Ink.paper, align = Paint.Align.RIGHT)
        if (detailsH > 0f) {
            pen.rule(top + 48f, 0xFF3F3F46.toInt())
            pen.text("How to pay", LEFT, top + 48f + 21f, size = 11.5f, color = Ink.line)
            pen.paragraph(howToPay, LEFT, top + 48f + 28f, WIDTH, size = 13f, weight = Weight.SEMIBOLD, color = Ink.paper, maxLines = 4)
        }
        return h
    }

    private fun drawFooter(pen: Pen, greeting: String?, top: Float): Float {
        var y = top
        if (greeting != null) {
            y += pen.paragraph(greeting, LEFT, y, WIDTH, size = if (greeting.length > 24) 22f else 30f, weight = Weight.SCRIPT,
                color = pen.accent.argb, maxLines = 3, centered = true) + 8f
        }
        pen.text("Thank YOU for choosing OUR PRODUCT.", MIDDLE, y + 12f, size = 13f, weight = Weight.SEMIBOLD, color = Ink.text, align = Paint.Align.CENTER)
        pen.text("Generated with BizTrack", MIDDLE, y + 30f, size = 10f, color = Ink.subtle, align = Paint.Align.CENTER)
        return y + 32f
    }

    private fun formatReceiptDate(ts: Long): String = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(ts))

    private fun safeName(s: String) = s.replace(Regex("[^A-Za-z0-9_-]"), "_").take(60)

    // ------------------------------------------------------------------
    // Drawing primitives. With a null canvas every call only measures.
    // ------------------------------------------------------------------

    private enum class Weight { REGULAR, SEMIBOLD, BOLD, SCRIPT }

    /**
     * @param canvas null for the measuring pass.
     * @param pageHeight total height from the measuring pass, so the paper can be drawn
     *   before the content that sits on top of it.
     */
    private class Pen(val canvas: Canvas?, val accent: ReceiptColor, val forPdf: Boolean, val pageHeight: Float = 0f) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val typefaces = mapOf(
            Weight.REGULAR to Typeface.create("sans-serif", Typeface.NORMAL),
            Weight.SEMIBOLD to Typeface.create("sans-serif-medium", Typeface.NORMAL),
            Weight.BOLD to Typeface.create("sans-serif", Typeface.BOLD),
            Weight.SCRIPT to Typeface.create("cursive", Typeface.BOLD) // the phone's handwriting font, for greetings
        )

        private fun textPaint(size: Float, weight: Weight, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = size
            typeface = typefaces[weight]
            this.color = color
        }

        /** Draws the page and the paper, then the [content], which returns its own bottom y. Returns the full page height. */
        fun paper(content: () -> Float): Float {
            drawPaper(pageHeight - MARGIN)
            return content() + PAD + TOOTH + MARGIN
        }

        /** White paper with rounded top corners and a torn, zigzag bottom edge. */
        private fun drawPaper(bottom: Float) {
            val c = canvas ?: return
            val l = MARGIN; val r = PAGE_WIDTH - MARGIN; val teeth = 28; val tooth = (r - l) / teeth
            val path = Path().apply {
                addRoundRect(RectF(l, MARGIN, r, MARGIN + 2 * CORNER), CORNER, CORNER, Path.Direction.CW)
                val sheet = Path().apply {
                    moveTo(l, MARGIN + CORNER); lineTo(r, MARGIN + CORNER); lineTo(r, bottom - TOOTH)
                    for (i in teeth downTo 1) { lineTo(l + (i - 0.5f) * tooth, bottom); lineTo(l + (i - 1) * tooth, bottom - TOOTH) }
                    close()
                }
                op(sheet, Path.Op.UNION)
            }
            c.drawColor(if (forPdf) Ink.paper else accent.tint)
            fill.style = Paint.Style.FILL
            fill.color = Ink.paper
            if (!forPdf) fill.setShadowLayer(18f, 0f, 6f, Ink.shadow)
            c.drawPath(path, fill)
            fill.clearShadowLayer()
            if (forPdf) {
                fill.style = Paint.Style.STROKE
                fill.strokeWidth = 0.75f
                fill.color = Ink.line
                c.drawPath(path, fill)
            }
        }

        /** Accent-coloured band from the top of the paper down to [bottom]. */
        fun band(bottom: Float) {
            val c = canvas ?: return
            fill.style = Paint.Style.FILL
            fill.color = accent.argb
            val radii = floatArrayOf(CORNER, CORNER, CORNER, CORNER, 0f, 0f, 0f, 0f)
            c.drawPath(Path().apply { addRoundRect(RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, bottom), radii, Path.Direction.CW) }, fill)
        }

        fun text(
            s: String, x: Float, baseline: Float, size: Float, color: Int,
            weight: Weight = Weight.REGULAR, align: Paint.Align = Paint.Align.LEFT, maxWidth: Float = 0f
        ) {
            val c = canvas ?: return
            val p = textPaint(size, weight, color).apply { textAlign = align }
            val str = if (maxWidth > 0f) TextUtils.ellipsize(s, p, maxWidth, TextUtils.TruncateAt.END).toString() else s
            c.drawText(str, x, baseline, p)
        }

        /** Large centred amount starting at [top]; shrinks to fit so digits are never cut off. Returns its height. */
        fun headline(s: String, top: Float, size: Float): Float {
            val fitted = minOf(size, size * WIDTH / measure(s, size, Weight.BOLD).coerceAtLeast(1f))
            text(s, MIDDLE, top + size * 0.93f, fitted, Ink.text, Weight.BOLD, Paint.Align.CENTER)
            return size * 1.12f
        }

        /** "Label ........ value" line starting at [top]; returns its height. */
        fun row(label: String, value: String, top: Float, strong: Boolean = false): Float {
            val size = if (strong) 16f else 13f
            val weight = if (strong) Weight.BOLD else Weight.SEMIBOLD
            text(label, LEFT, top + size, size, if (strong) Ink.text else Ink.muted, if (strong) Weight.BOLD else Weight.REGULAR)
            text(value, RIGHT, top + size, size, Ink.text, weight, Paint.Align.RIGHT, maxWidth = WIDTH - measure(label, size, weight) - 16f)
            return if (strong) 28f else 23f
        }

        /** Wrapped text block starting at [top]; returns its height. */
        fun paragraph(
            s: String, x: Float, top: Float, width: Float, size: Float, color: Int, weight: Weight = Weight.REGULAR,
            maxLines: Int = Int.MAX_VALUE, centered: Boolean = false, measureOnly: Boolean = false
        ): Float {
            if (s.isBlank() || width <= 0f) return 0f
            val p = textPaint(size, weight, color)
            val layout = StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt().coerceAtLeast(1))
                .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.1f)
                .setIncludePad(false)
                .setBreakStrategy(if (centered) Layout.BREAK_STRATEGY_BALANCED else Layout.BREAK_STRATEGY_SIMPLE)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            if (!measureOnly) canvas?.let { c ->
                c.save(); c.translate(x, top); layout.draw(c); c.restore()
            }
            return layout.height.toFloat()
        }

        fun measure(s: String, size: Float, weight: Weight) = textPaint(size, weight, 0).measureText(s)

        /** Centred status pill starting at [top]; returns its height. */
        fun pill(label: String, top: Float, bg: Int, fg: Int): Float {
            val w = measure(label, 12f, Weight.SEMIBOLD) + 24f
            roundRect(MIDDLE - w / 2f, top, MIDDLE + w / 2f, top + 24f, 12f, bg)
            text(label, MIDDLE, top + 16.3f, 12f, fg, Weight.SEMIBOLD, Paint.Align.CENTER)
            return 24f
        }

        fun roundRect(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
            val c = canvas ?: return
            fill.style = Paint.Style.FILL
            fill.color = color
            c.drawRoundRect(RectF(l, t, r, b), radius, radius, fill)
        }

        fun circle(cx: Float, cy: Float, r: Float, color: Int) {
            val c = canvas ?: return
            fill.style = Paint.Style.FILL
            fill.color = color
            c.drawCircle(cx, cy, r, fill)
        }

        fun rule(y: Float, color: Int, dash: PathEffect? = null) {
            val c = canvas ?: return
            fill.style = Paint.Style.STROKE
            fill.strokeWidth = 1f
            fill.color = color
            fill.pathEffect = dash
            c.drawLine(LEFT, y, RIGHT, y, fill)
            fill.pathEffect = null
        }

        /** Dashed line between sections, starting and ending on a dash; returns where the next section starts. */
        fun divider(y: Float): Float {
            rule(y, Ink.line, DashPathEffect(floatArrayOf(WIDTH / 71f, WIDTH / 71f), 0f))
            return y + 16f
        }

        private companion object {
            const val CORNER = 22f
            const val TOOTH = 7f
        }
    }

    // ------------------------------------------------------------------
    // Files & sharing
    // ------------------------------------------------------------------

    private fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): File? {
        val receiptsDir = File(context.cacheDir, "receipts")
        if (!receiptsDir.exists()) receiptsDir.mkdirs()
        val file = File(receiptsDir, fileName)

        return try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            file
        } catch (e: IOException) {
            Log.e(TAG, "Error saving bitmap to cache", e)
            null
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Shares a generated digital file (Image or PDF) directly to WhatsApp or Android share sheet.
     */
    fun shareDigitalFile(
        context: Context,
        file: File,
        mimeType: String,
        captionText: String = "",
        recipientPhone: String = "",
        preferWhatsApp: Boolean = true
    ) {
        try {
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                if (captionText.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, captionText)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            if (preferWhatsApp) {
                // Open the customer's chat directly when we know their number; WhatsApp
                // ignores the extra (and shows its contact picker) if it can't match it.
                val waNumber = SmsService.formatGhanaPhoneNumber(recipientPhone)
                if (waNumber.length >= 9) shareIntent.putExtra("jid", "$waNumber@s.whatsapp.net")
                shareIntent.setPackage("com.whatsapp")

                try {
                    context.startActivity(shareIntent)
                    return
                } catch (e: Exception) {
                    // Try WhatsApp Business package
                    try {
                        val waBizIntent = Intent(shareIntent).apply { setPackage("com.whatsapp.w4b") }
                        context.startActivity(waBizIntent)
                        return
                    } catch (e2: Exception) {
                        // Fallback to system chooser
                        shareIntent.setPackage(null)
                    }
                }
            }

            val chooser = Intent.createChooser(shareIntent, "Share receipt via…").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share digital receipt file", e)
            Toast.makeText(context, "Could not open share dialog: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
