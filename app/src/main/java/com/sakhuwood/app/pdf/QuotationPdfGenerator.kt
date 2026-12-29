package com.sakhuwood.app.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.sakhuwood.app.cad.CadMath
import com.sakhuwood.app.cad.CutRow
import com.sakhuwood.app.cad.amountInWords
import com.sakhuwood.app.cad.buildCuttingList
import com.sakhuwood.app.cad.formatCft
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.cad.fittedSections
import com.sakhuwood.app.cad.shutterCost
import com.sakhuwood.app.model.ShutterKind
import com.sakhuwood.app.render.Frame3DRenderer
import com.sakhuwood.app.render.ShutterPainter
import com.sakhuwood.app.data.AppSettings
import com.sakhuwood.app.data.BankDetails
import com.sakhuwood.app.data.ShopInfo
import com.sakhuwood.app.model.PallaSpec
import com.sakhuwood.app.model.QuotationItem
import com.sakhuwood.app.model.QuotationMeta
import com.sakhuwood.app.model.QuotationTotals
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.model.formatBarLength
import com.sakhuwood.app.model.formatFeetInches
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A4 quotation laid out like an engineering drawing sheet: ruled tables, a title block,
 * arrow-headed dimension lines and text drawn straight onto the paper (no boxes around text).
 */
object QuotationPdfGenerator {

    // A4 dimensions in PDF points (72 dpi)
    const val PAGE_W = 595
    const val PAGE_H = 842
    private const val FRAME = 20f
    private const val LEFT = 36f
    private const val RIGHT = PAGE_W - 36f
    private const val BOTTOM = PAGE_H - 52f

    private const val INK = 0xFF111418.toInt()
    private const val MUTED = 0xFF5B636E.toInt()
    private const val HAIR = 0xFFC9CED6.toInt()
    private const val TIMBER = 0xFF2B1B10.toInt()
    private const val ACCENT = 0xFF8A3B12.toInt()
    private const val DIM = 0xFF1D4E89.toInt()

    fun buildPlainTextSummary(
        items: List<QuotationItem>,
        meta: QuotationMeta,
        settings: AppSettings = AppSettings(),
    ): String {
        val t = QuotationTotals.of(items, meta)
        val lines = buildList {
            add("*${settings.shopName}*")
            if (settings.shopGstin.isNotBlank()) add("GSTIN: ${settings.shopGstin}")
            if (settings.shopPhone.isNotBlank()) add("Phone: ${settings.shopPhone}")
            add(settings.shopAddress)
            if (meta.quotationNo.isNotBlank()) add("Quotation No.: ${meta.quotationNo}")
            if (meta.date.isNotBlank()) add("Date: ${meta.date}")
            if (meta.customerName.isNotBlank()) add("Customer: ${meta.customerName}")
            if (meta.customerPhone.isNotBlank()) add("Phone: ${meta.customerPhone}")
            if (meta.customerAddress.isNotBlank()) add("Address: ${meta.customerAddress}")
            add("──────────────────────")
            items.forEachIndexed { idx, it ->
                add(
                    "${idx + 1}. ${it.description}${if (it.remark.isBlank()) "" else " (${it.remark})"} | ${it.sizeLine} | ${it.sectionLabel} | " +
                        "Qty: ${it.qty} | Rate: ₹${formatInr(it.unitPrice)} | Amt: ₹${formatInr(it.amount)}"
                )
            }
            add("──────────────────────")
            if (t.hasAdjustments) add("Subtotal: ₹${formatInr(t.subtotal)}")
            if (t.discount > 0) add("Discount (${fmtDim(meta.discountPct)}%): -₹${formatInr(t.discount)}")
            if (t.labour > 0) add("Labour: ₹${formatInr(t.labour)}")
            if (t.transport > 0) add("Transport: ₹${formatInr(t.transport)}")
            if (t.gst > 0) add("GST (${fmtDim(meta.gstPct)}%): ₹${formatInr(t.gst)}")
            add("*Grand Total*: ₹${formatInr(t.total)}")
            if (t.advance > 0) {
                add("Advance: ₹${formatInr(t.advance)}")
                add("*Balance Due*: ₹${formatInr(t.balance)}")
            }
            if (meta.notes.isNotBlank()) add("Notes: ${meta.notes.trim()}")
            if (!meta.includeBankDetails) return@buildList
            add("")
            add("*Bank Details:*")
            add("A/C: ${BankDetails.ACCOUNT_NUMBER}")
            add("IFSC: ${BankDetails.IFSC_CODE}")
            add("Name: ${BankDetails.ACCOUNT_NAME}")
            add("Branch: ${BankDetails.BRANCH_ADDRESS}")
        }
        return lines.joinToString("\n")
    }

    fun generatePdfFile(
        context: Context,
        items: List<QuotationItem>,
        meta: QuotationMeta,
        settings: AppSettings = AppSettings(),
    ): File {
        val outDir = File(context.cacheDir, "quotations").apply { mkdirs() }
        val cleanNo = meta.quotationNo.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_")
        val fileName = if (cleanNo.isEmpty()) "Sakhu_Quotation.pdf" else "Sakhu_Quotation_$cleanNo.pdf"
        val file = File(outDir, fileName)

        val doc = PdfDocument()
        try {
            var page: PdfDocument.Page? = null
            var pageNo = 0
            render(items, meta, settings) {
                page?.let(doc::finishPage)
                pageNo += 1
                doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
                    .also { page = it }.canvas
            }
            page?.let(doc::finishPage)
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }

    /** Draws every sheet; [newPage] supplies a fresh A4 canvas each time it is called. */
    fun render(
        items: List<QuotationItem>,
        meta: QuotationMeta,
        settings: AppSettings = AppSettings(),
        newPage: () -> Canvas,
    ) {
        // First pass only counts sheets so the footer can print "SHEET n OF N".
        val scratch = Canvas()
        var total = 0
        Sheets(items, meta, settings, 0) { total += 1; scratch }.draw()
        Sheets(items, meta, settings, total, newPage).draw()
    }

    // ---------------- Paint helpers ----------------

    private val SANS: Typeface get() = Typeface.create("sans-serif", Typeface.NORMAL)
    private val SANS_BOLD: Typeface get() = Typeface.create("sans-serif", Typeface.BOLD)
    private val COND: Typeface get() = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    private val COND_BOLD: Typeface get() = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    private fun text(
        size: Float,
        color: Int = INK,
        face: Typeface = SANS,
        align: Paint.Align = Paint.Align.LEFT,
        spacing: Float = 0f,
    ) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = face
        textAlign = align
        letterSpacing = spacing
    }

    private fun stroke(width: Float, color: Int = INK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color
    }

    private fun label(size: Float = 6.8f, align: Paint.Align = Paint.Align.LEFT) =
        text(size, MUTED, COND_BOLD, align, 0.1f)

    /** Word-wraps [value] to [width]; the last permitted line is ellipsised. */
    private fun wrap(value: String, paint: Paint, width: Float, maxLines: Int): List<String> {
        val words = value.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val lines = mutableListOf<String>()
        var line = ""
        for (word in words) {
            var rest = word
            val joined = if (line.isEmpty()) rest else "$line $rest"
            if (paint.measureText(joined) <= width) {
                line = joined
                continue
            }
            if (line.isNotEmpty()) lines += line
            while (paint.measureText(rest) > width && rest.length > 1) {
                val n = paint.breakText(rest, true, width, null).coerceAtLeast(1)
                lines += rest.take(n)
                rest = rest.drop(n)
            }
            line = rest
        }
        if (line.isNotEmpty()) lines += line
        if (lines.size <= maxLines) return lines
        var last = lines[maxLines - 1]
        while (last.isNotEmpty() && paint.measureText("$last…") > width) last = last.dropLast(1)
        return lines.take(maxLines - 1) + "$last…"
    }

    private class Col(val title: String, val width: Float, val align: Paint.Align)

    private class Sheets(
        val items: List<QuotationItem>,
        val meta: QuotationMeta,
        val settings: AppSettings,
        val sheetCount: Int,
        val newPage: () -> Canvas,
    ) {
        private var sheet = 0
        private lateinit var c: Canvas
        private var y = 0f
        private val totals = QuotationTotals.of(items, meta)

        fun draw() {
            startSheet()
            partyBlock()
            itemTable()
            summaryBlock()
            if (meta.includeDrawings) drawings()
            if (meta.includeCuttingList) cuttingList()
            closingBlock()
        }

        // ---------------- Sheet furniture ----------------

        private fun startSheet() {
            sheet += 1
            c = newPage()
            c.drawColor(Color.WHITE)
            c.drawRect(FRAME, FRAME, PAGE_W - FRAME, PAGE_H - FRAME, stroke(1.1f))
            footer()
            if (sheet == 1) mainHeader() else continuationHeader()
        }

        private fun footer() {
            val top = PAGE_H - 40f
            c.drawLine(FRAME, top, PAGE_W - FRAME, top, stroke(0.7f))
            val base = PAGE_H - 27f
            c.drawText("All dimensions in feet and inches. Verify on site before cutting.", LEFT, base, text(6.8f, MUTED, COND))
            c.drawText("CFT = L(ft) × W(in) × T(in) ÷ 144", PAGE_W / 2f + 62f, base, text(6.8f, MUTED, COND, Paint.Align.CENTER))
            c.drawText("SHEET $sheet OF $sheetCount", RIGHT, base, text(7f, INK, COND_BOLD, Paint.Align.RIGHT, 0.08f))
        }

        private fun mainHeader() {
            val nameW = 330f
            var ly = 50f
            val name = text(16f, INK, COND_BOLD, spacing = 0.02f)
            wrap(settings.shopName, name, nameW, 2).forEach {
                c.drawText(it, LEFT, ly, name)
                ly += 17f
            }
            ly -= 4f
            c.drawText(settings.shopTagline, LEFT, ly, text(8f, ACCENT, SANS_BOLD))
            val addr = text(7.6f, MUTED)
            wrap(settings.shopAddress, addr, nameW, 2).forEach {
                ly += 11f
                c.drawText(it, LEFT, ly, addr)
            }
            if (settings.shopGstin.isNotBlank() || settings.shopPhone.isNotBlank()) {
                ly += 11f
                val line = listOfNotNull(
                    settings.shopGstin.takeIf { it.isNotBlank() }?.let { "GSTIN  $it" },
                    settings.shopPhone.takeIf { it.isNotBlank() }?.let { "Ph  $it" },
                ).joinToString("     ")
                c.drawText(line, LEFT, ly, text(7.6f, INK, SANS_BOLD))
            }

            c.drawText("QUOTATION", RIGHT, 52f, text(20f, INK, SANS_BOLD, Paint.Align.RIGHT, 0.12f))
            val keyX = RIGHT - 150f
            var ry = 68f
            listOf(
                "NUMBER" to meta.quotationNo.ifBlank { "—" },
                "DATE" to meta.date.ifBlank { "—" },
                "CURRENCY" to "INR (₹)",
            ).forEach { (k, v) ->
                c.drawLine(keyX, ry - 9f, RIGHT, ry - 9f, stroke(0.5f, HAIR))
                c.drawText(k, keyX, ry, label())
                c.drawText(v, RIGHT, ry, text(8.4f, INK, SANS_BOLD, Paint.Align.RIGHT))
                ry += 14f
            }

            y = max(ly, ry - 14f) + 12f
            c.drawLine(LEFT, y, RIGHT, y, stroke(1.8f))
            c.drawLine(LEFT, y + 2.8f, RIGHT, y + 2.8f, stroke(0.5f))
            y += 18f
        }

        private fun continuationHeader() {
            c.drawText(settings.shopName, LEFT, 40f, text(10f, INK, COND_BOLD))
            val ref = listOf(meta.quotationNo.takeIf { it.isNotBlank() }?.let { "No. $it" }, meta.date.takeIf { it.isNotBlank() })
                .filterNotNull().joinToString("   ")
            c.drawText("QUOTATION  $ref", RIGHT, 40f, text(8f, MUTED, COND_BOLD, Paint.Align.RIGHT, 0.06f))
            c.drawLine(LEFT, 47f, RIGHT, 47f, stroke(1.2f))
            y = 62f
        }

        /** Starts a new sheet when [height] will not fit. Returns true if it did. */
        private fun ensure(height: Float): Boolean {
            if (y + height <= BOTTOM) return false
            startSheet()
            return true
        }

        private fun sectionTitle(title: String, note: String = "") {
            c.drawText(title, LEFT, y, text(9f, INK, SANS_BOLD, spacing = 0.12f))
            if (note.isNotEmpty()) c.drawText(note, RIGHT, y, text(7.2f, MUTED, COND, Paint.Align.RIGHT))
            c.drawLine(LEFT, y + 5f, RIGHT, y + 5f, stroke(1f))
            y += 9f
        }

        private fun partyBlock() {
            val midX = LEFT + 300f
            c.drawText("CLIENT", LEFT, y, label())
            c.drawText("MATERIAL", midX, y, label())
            var ly = y + 14f
            c.drawText(meta.customerName.ifBlank { "—" }, LEFT, ly, text(10f, INK, SANS_BOLD))
            val small = text(8f, INK)
            if (meta.customerPhone.isNotBlank()) {
                ly += 12f
                c.drawText("Phone  ${meta.customerPhone}", LEFT, ly, small)
            }
            if (meta.customerAddress.isNotBlank()) {
                wrap(meta.customerAddress, small, 280f, 3).forEach {
                    ly += 11f
                    c.drawText(it, LEFT, ly, small)
                }
            }
            var ry = y + 14f
            c.drawText("Original Desi Sakhu (Sal) timber", midX, ry, text(8.6f, INK, SANS_BOLD))
            val cft = items.sumOf { it.cftOne * it.qty }
            if (cft > 0.001) {
                ry += 12f
                c.drawText("Total volume  ${formatCft(cft)} CFT", midX, ry, small)
            }
            ry += 11f
            c.drawText("Line items  ${items.size}", midX, ry, small)
            y = max(ly, ry) + 24f
        }

        // ---------------- Ruled tables ----------------

        private fun tableHead(cols: List<Col>) {
            c.drawLine(LEFT, y, RIGHT, y, stroke(1f))
            var x = LEFT
            cols.forEach { col ->
                cell(col, x, y + 11f, col.title, label(6.8f, col.align))
                x += col.width
            }
            y += 16f
            c.drawLine(LEFT, y, RIGHT, y, stroke(0.7f))
        }

        private fun cell(col: Col, x: Float, baseline: Float, value: String, paint: Paint) {
            paint.textAlign = col.align
            val tx = when (col.align) {
                Paint.Align.LEFT -> x + 3f
                Paint.Align.CENTER -> x + col.width / 2f
                Paint.Align.RIGHT -> x + col.width - 3f
            }
            c.drawText(value, tx, baseline, paint)
        }

        private fun itemTable() {
            val cols = listOf(
                Col("#", 22f, Paint.Align.CENTER),
                Col("DESCRIPTION", 171f, Paint.Align.LEFT),
                Col("SECTION", 58f, Paint.Align.LEFT),
                Col("CFT / PC", 52f, Paint.Align.RIGHT),
                Col("QTY", 34f, Paint.Align.RIGHT),
                Col("RATE / PC", 88f, Paint.Align.RIGHT),
                Col("AMOUNT", 98f, Paint.Align.RIGHT),
            )
            ensure(60f)
            tableHead(cols)
            if (items.isEmpty()) {
                c.drawText("No items in quotation yet.", PAGE_W / 2f, y + 18f, text(8.5f, MUTED, SANS, Paint.Align.CENTER))
                y += 28f
            }
            val desc = text(8.4f, INK, SANS_BOLD)
            val sub = text(7.2f, MUTED, COND)
            items.forEachIndexed { i, item ->
                val w = cols[1].width - 6f
                val title = wrap(item.description, desc, w, 2)
                val size = wrap(item.sizeLine, sub, w, 2)
                val fitted = fittedSections(item.bars, item.fills)
                val totalShutterCost = shutterCost(item.bars, item.fills, item.breadthIn, item.pallaRate, item.khidkiRate)
                val frameRate = if (item.timberUnitPrice > 0.0) item.timberUnitPrice else (item.unitPrice - totalShutterCost).coerceAtLeast(0.0)
                val shutters = buildList {
                    if (fitted.isNotEmpty()) {
                        add("Chaukhat frame: ₹${formatInr(frameRate)} / pc")
                        fitted.forEach { (n, s, f) ->
                            val face = item.breadthIn
                            val area = s.clearAreaSqFt(face)
                            val rate = if (f.design.kind == ShutterKind.PALLA) item.pallaRate else item.khidkiRate
                            val cost = area * rate
                            val ratePart = if (rate > 0) " • ${fmtDim(area)} sq ft @ ₹${formatInr(rate)} = ₹${formatInr(cost)}" else ""
                            add(
                                "  Opening $n (${f.design.kind.label} – ${f.design.label}, " +
                                    "${if (f.leaves > 1) "2" else "1"} leaf, " +
                                    "${formatFeetInches(s.width - face)} × ${formatFeetInches(s.height - face)})$ratePart"
                            )
                        }
                        if (totalShutterCost > 0) {
                            add("Shutters subtotal: ₹${formatInr(totalShutterCost)} / pc")
                        }
                    }
                }.flatMap { wrap(it, sub, w + cols[2].width + cols[3].width, 2) }
                val room = if (item.remark.isBlank()) emptyList() else wrap("Location: ${item.remark}", sub, w, 2)
                val h = title.size * 10f + size.size * 9f + (room.size + shutters.size) * 9f + 9f
                if (ensure(h)) tableHead(cols)
                var x = LEFT
                val base = y + 12f
                val values = listOf(
                    "${i + 1}",
                    "",
                    item.sectionLabel,
                    if (item.cftOne > 0) formatCft(item.cftOne) else "—",
                    "${item.qty}",
                    formatInr(item.unitPrice),
                    formatInr(item.amount),
                )
                cols.forEachIndexed { ci, col ->
                    cell(col, x, base, values[ci], text(8.2f, INK, if (ci == 6) SANS_BOLD else SANS))
                    x += col.width
                }
                var ty = base
                title.forEach {
                    c.drawText(it, LEFT + cols[0].width + 3f, ty, desc)
                    ty += 10f
                }
                size.forEach {
                    c.drawText(it, LEFT + cols[0].width + 3f, ty - 1f, sub)
                    ty += 9f
                }
                shutters.forEach {
                    c.drawText(it, LEFT + cols[0].width + 3f, ty - 1f, sub)
                    ty += 9f
                }
                room.forEach {
                    c.drawText(it, LEFT + cols[0].width + 3f, ty - 1f, text(7.2f, ACCENT, COND_BOLD))
                    ty += 9f
                }
                y += h
                c.drawLine(LEFT, y, RIGHT, y, stroke(0.5f, HAIR))
            }
        }

        private fun summaryBlock() {
            val rows = buildList {
                if (totals.hasAdjustments) add("Items subtotal" to formatInr(totals.subtotal))
                if (totals.discount > 0) add("Discount ${fmtDim(meta.discountPct)}%" to "− ${formatInr(totals.discount)}")
                if (totals.labour > 0) add("Labour / fitting" to formatInr(totals.labour))
                if (totals.transport > 0) add("Transport" to formatInr(totals.transport))
                if (totals.gst > 0) add("GST ${fmtDim(meta.gstPct)}%" to formatInr(totals.gst))
            }
            val advanceRows = if (totals.advance > 0) 2 else 0
            ensure(rows.size * 14f + advanceRows * 14f + 52f)
            val keyX = RIGHT - 210f
            val top = y
            y += 4f
            rows.forEach { (k, v) ->
                y += 14f
                c.drawText(k, keyX, y, text(8.2f, MUTED))
                c.drawText(v, RIGHT - 3f, y, text(8.4f, INK, SANS, Paint.Align.RIGHT))
            }
            y += 8f
            c.drawLine(keyX, y, RIGHT, y, stroke(1f))
            y += 17f
            c.drawText("GRAND TOTAL", keyX, y - 1f, text(8.6f, INK, SANS_BOLD, spacing = 0.1f))
            c.drawText("₹ ${formatInr(totals.total)}", RIGHT - 3f, y, text(13f, INK, SANS_BOLD, Paint.Align.RIGHT))
            y += 7f
            c.drawLine(keyX, y, RIGHT, y, stroke(1f))
            c.drawLine(keyX, y + 2.5f, RIGHT, y + 2.5f, stroke(0.5f))
            if (totals.advance > 0) {
                y += 16f
                c.drawText("Advance received", keyX, y, text(8.2f, MUTED))
                c.drawText(formatInr(totals.advance), RIGHT - 3f, y, text(8.4f, INK, SANS, Paint.Align.RIGHT))
                y += 14f
                c.drawText("Balance due", keyX, y, text(8.6f, ACCENT, SANS_BOLD))
                c.drawText("₹ ${formatInr(totals.balance)}", RIGHT - 3f, y, text(9.4f, ACCENT, SANS_BOLD, Paint.Align.RIGHT))
            }

            // Amount in words sits to the left of the totals column.
            c.drawText("AMOUNT IN WORDS", LEFT, top + 18f, label())
            val words = text(8.4f, INK, SANS_BOLD)
            var wy = top + 31f
            wrap(amountInWords(totals.total), words, keyX - LEFT - 20f, 4).forEach {
                c.drawText(it, LEFT, wy, words)
                wy += 11f
            }
            y = max(y, wy) + 26f
        }

        // ---------------- 3D Drawings ----------------

        private fun drawings() {
            val drawn = items.withIndex().filter { it.value.bars.isNotEmpty() || it.value.palla != null }
            if (drawn.isEmpty()) return
            drawn.forEachIndexed { n, (idx, item) ->
                if (item.bars.isNotEmpty()) {
                    val height = if (drawn.size == 1) 420f else 330f
                    ensure(height + if (n == 0) 18f else 0f)
                    if (n == 0) sectionTitle("3D VIEWS & DIMENSIONS", "Solid 3D view with member sizes and fitted palla/khidki.")
                    solidView(idx + 1, item, height)
                } else if (item.palla != null) {
                    val height = 310f
                    ensure(height + if (n == 0) 18f else 0f)
                    if (n == 0) sectionTitle("3D VIEWS & DIMENSIONS", "Solid 3D view with member sizes and fitted palla/khidki.")
                    val area = RectF(LEFT, y, RIGHT, y + height)
                    pallaFigure(area, idx + 1, item, item.palla)
                    y += height + 14f
                }
            }
        }

        /** True 3D solid view of the frame + shutters with member sizes right on the frame lines. */
        private fun solidView(itemNo: Int, item: QuotationItem, height: Float) {
            val area = RectF(LEFT, y, RIGHT, y + height)
            val view = RectF(area.left + 32f, area.top + 8f, area.right - 32f, area.bottom - 42f)
            val fitted = fittedSections(item.bars, item.fills)
            Frame3DRenderer.render(
                c = c,
                area = view,
                bars = item.bars,
                fills = item.fills,
                face = item.breadthIn,
                depth = item.widthIn,
                yawDeg = -28f,
                pitchDeg = 16f,
                swingDeg = 32f,
                zoom = 1.0f,
                showDimensions = true,
                showOpeningBadges = fitted.isNotEmpty(),
            )
            val note = if (fitted.isEmpty()) {
                "3D view • Section ${item.sectionLabel} • Member lengths shown on frame • Qty ${item.qty}"
            } else {
                "3D view • Section ${item.sectionLabel} • Openings numbered as in item table • Shutters shown part open • Qty ${item.qty}"
            }
            caption(area, itemNo, item, note)
            y += height + 14f
        }

        /** A label outside the drawing and the point on the drawing its arrow touches. */
        private class Callout(
            val title: String,
            val detail: String,
            val x: Float,
            val y: Float,
            val color: Int,
            /** Preferred vertical offset of the label from the arrow tip. */
            val lift: Float = 0f,
        )

        /**
         * Stacks one side's labels in the same vertical order as the points they describe, so
         * labels never overlap each other.
         */
        private fun column(side: List<Callout>, isLeft: Boolean, area: RectF, top: Float, bottom: Float) {
            if (side.isEmpty()) return
            val sorted = side.sortedBy { it.y + it.lift }
            val gap = min(27f, (bottom - top) / sorted.size)
            val ys = FloatArray(sorted.size)
            sorted.forEachIndexed { i, co -> ys[i] = max(co.y + co.lift, if (i == 0) top else ys[i - 1] + gap) }
            for (i in ys.indices.reversed()) {
                ys[i] = min(ys[i], if (i == ys.lastIndex) bottom else ys[i + 1] - gap)
            }
            val textX = if (isLeft) area.left else area.right
            val align = if (isLeft) Paint.Align.LEFT else Paint.Align.RIGHT
            sorted.forEachIndexed { i, co ->
                val title = text(8.2f, co.color, SANS_BOLD, align)
                val detail = text(6.8f, MUTED, COND, align)
                c.drawText(co.title, textX, ys[i] - 1.5f, title)
                c.drawText(co.detail, textX, ys[i] + 7.5f, detail)
                val reach = max(title.measureText(co.title), detail.measureText(co.detail)) + 4f
                val startX = if (isLeft) textX + reach else textX - reach
                val elbowX = if (isLeft) startX + 8f else startX - 8f
                c.drawLine(startX, ys[i], elbowX, ys[i], stroke(0.6f, INK))
                c.drawLine(elbowX, ys[i], co.x, co.y, stroke(0.6f, INK))
                arrowHead(co.x, co.y, atan2(ys[i] - co.y, elbowX - co.x), INK)
            }
        }

        private fun arrowHead(tipX: Float, tipY: Float, towardTail: Float, color: Int) {
            val path = Path()
            path.moveTo(tipX, tipY)
            path.lineTo(tipX + cos(towardTail + 0.28f) * 6.5f, tipY + sin(towardTail + 0.28f) * 6.5f)
            path.lineTo(tipX + cos(towardTail - 0.28f) * 6.5f, tipY + sin(towardTail - 0.28f) * 6.5f)
            path.close()
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }

        private fun caption(area: RectF, itemNo: Int, item: QuotationItem, detail: String) {
            val cap = area.bottom - 20f
            c.drawLine(area.left, cap - 12f, area.right, cap - 12f, stroke(0.5f, HAIR))
            val head = text(8.4f, INK, SANS_BOLD, spacing = 0.04f)
            val room = if (item.remark.isBlank()) "" else "  —  ${item.remark.uppercase()}"
            c.drawText(wrap("FIG. $itemNo   ${item.description.uppercase()}$room", head, area.width(), 1).first(), area.left, cap, head)
            c.drawText(detail, area.left, cap + 11f, text(7.6f, MUTED, COND))
        }

        private fun figure(area: RectF, itemNo: Int, item: QuotationItem, marks: Map<CutRow, String>) {
            val pts = item.bars.flatMap { it.geometryPoints }
            val (minPt, maxPt, _) = CadMath.boundsOf(pts)
            val spanW = max(12.0, maxPt.x - minPt.x)
            val spanH = max(12.0, maxPt.y - minPt.y)
            val view = RectF(area.left + 135f, area.top + 24f, area.right - 135f, area.bottom - 76f)
            val scale = min(view.width() / spanW.toFloat(), view.height() / spanH.toFloat())
            val cx = (minPt.x + maxPt.x) / 2.0
            val cy = (minPt.y + maxPt.y) / 2.0
            fun toX(wx: Double) = view.centerX() + ((wx - cx) * scale).toFloat()
            fun toY(wy: Double) = view.centerY() - ((wy - cy) * scale).toFloat()

            if (item.fills.isNotEmpty()) {
                ShutterPainter.front(
                    c, item.bars, item.fills, item.breadthIn, scale,
                    toX = ::toX,
                    toY = ::toY,
                )
            }

            for (b in item.bars) {
                val path = Path()
                b.samplePoints(if (b.isCurved) 40 else 2).forEachIndexed { i, p ->
                    if (i == 0) path.moveTo(toX(p.x), toY(p.y)) else path.lineTo(toX(p.x), toY(p.y))
                }
                c.drawPath(path, stroke(2.2f, if (b.isCurved) ACCENT else TIMBER).apply { strokeCap = Paint.Cap.SQUARE })
            }

            // One arrow per piece. Arrow tips are spread along the pieces so leaders stay apart.
            val midX = view.centerX()
            var centred = 0
            var leftUprights = 0
            var rightUprights = 0
            val uprightAt = floatArrayOf(0.74f, 0.30f, 0.62f, 0.40f, 0.86f, 0.18f)
            val list = item.bars.sortedBy { min(it.start.x, it.end.x) }.map { b ->
                val centreX = toX(b.arcApex.x)
                val onLeft = when {
                    centreX < midX - 4f -> true
                    centreX > midX + 4f -> false
                    else -> centred++ % 2 == 0
                }
                val tipX: Float
                val tipY: Float
                when {
                    b.isCurved -> {
                        val samples = b.samplePoints(40).sortedBy { it.x }
                        val p = samples[if (onLeft) 10 else 30]
                        tipX = toX(p.x)
                        tipY = toY(p.y)
                    }
                    b.isVertical -> {
                        val n = if (onLeft) leftUprights++ else rightUprights++
                        val t = uprightAt[n % uprightAt.size]
                        tipX = toX(b.start.x)
                        tipY = toY(b.start.y + (b.end.y - b.start.y) * t)
                    }
                    else -> {
                        val (a, z) = if (b.start.x <= b.end.x) b.start to b.end else b.end to b.start
                        val t = if (onLeft) 0.22 else 0.78
                        tipX = toX(a.x + (z.x - a.x) * t)
                        tipY = toY(a.y + (z.y - a.y) * t)
                    }
                }
                val key = CutRow(item.sectionLabel, (b.lengthIn * 4.0).roundToInt() / 4.0, 0, b.isCurved)
                val mark = marks.entries.firstOrNull { it.key.copy(pieces = 0) == key }?.value ?: ""
                val detail = when {
                    b.isCurved -> "Arch, rise ${formatFeetInches(abs(b.effectiveCurveHeightIn))}"
                    b.isVertical -> "Upright  ${item.sectionLabel}"
                    b.isHorizontal -> "Cross piece  ${item.sectionLabel}"
                    else -> "Angled  ${item.sectionLabel}"
                }
                val lift = when {
                    !b.isHorizontal -> 0f
                    tipY <= toY(maxPt.y) + 2f -> -16f
                    else -> 16f
                }
                Callout("$mark   ${formatBarLength(b)}", detail, tipX, tipY, if (b.isCurved) ACCENT else INK, lift) to onLeft
            }
            val leftSet = list.filter { it.second }.map { it.first }.toSet()
            calloutColumns(list.map { it.first }, leftSet, area, area.top + 14f, area.bottom - 42f)

            val leftX = toX(minPt.x)
            val rightX = toX(maxPt.x)
            val topY = toY(maxPt.y)
            val botY = toY(minPt.y)
            if (maxPt.x - minPt.x > 0.5) {
                val dy = botY + 22f
                extension(leftX, botY + 4f, leftX, dy + 4f)
                extension(rightX, botY + 4f, rightX, dy + 4f)
                dimension(leftX, dy, rightX, dy, "${formatFeetInches(maxPt.x - minPt.x)} OVERALL")
            }
            if (maxPt.y - minPt.y > 0.5) {
                val dx = leftX - 18f
                extension(leftX - 4f, topY, dx - 4f, topY)
                extension(leftX - 4f, botY, dx - 4f, botY)
                dimension(dx, botY, dx, topY, "${formatFeetInches(maxPt.y - minPt.y)} OVERALL")
            }

            val ratio = (72f / scale).roundToInt().coerceAtLeast(1)
            caption(
                area, itemNo, item,
                "Section ${item.sectionLabel}     Total wood ${formatFeetInches(item.bars.sumOf { it.lengthIn })}     Qty ${item.qty}     Scale 1 : $ratio",
            )
        }

        /** Front view of a door shutter: leaves, stiles and rails, panels and swing lines. */
        private fun pallaFigure(area: RectF, itemNo: Int, item: QuotationItem, palla: PallaSpec) {
            val view = RectF(area.left + 135f, area.top + 24f, area.right - 135f, area.bottom - 76f)
            val scale = min(view.width() / palla.widthIn.toFloat(), view.height() / palla.heightIn.toFloat())
            val w = palla.widthIn.toFloat() * scale
            val h = palla.heightIn.toFloat() * scale
            val left = view.centerX() - w / 2f
            val top = view.centerY() - h / 2f
            val leafW = w / palla.leaves
            // Indicative stile/rail width: 4", but never more than a fifth of a leaf.
            val frame = min(4f * scale, min(leafW, h) / 5f)
            val list = mutableListOf<Callout>()
            val leftSet = mutableSetOf<Callout>()

            repeat(palla.leaves) { i ->
                val x = left + i * leafW
                c.drawRect(x, top, x + leafW, top + h, stroke(1.6f, TIMBER))
                val panelH = (h - frame * (palla.panels + 1)) / palla.panels
                repeat(palla.panels) { p ->
                    val py = top + frame + p * (panelH + frame)
                    c.drawRect(x + frame, py, x + leafW - frame, py + panelH, stroke(0.8f, TIMBER))
                }
                // Swing convention: the dashed V points at the hinged edge.
                val hingeLeft = i == 0
                val hingeX = if (hingeLeft) x else x + leafW
                val freeX = if (hingeLeft) x + leafW else x
                val dashed = stroke(0.5f, DIM).apply { pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f) }
                c.drawLine(freeX, top, hingeX, top + h / 2f, dashed)
                c.drawLine(hingeX, top + h / 2f, freeX, top + h, dashed)

                val onLeft = i == 0
                val leaf = Callout(
                    "${formatFeetInches(palla.leafWidthIn)} × ${formatFeetInches(palla.heightIn)}",
                    if (palla.leaves == 1) "Single leaf, ${palla.panels} panel" else "Leaf ${i + 1}, ${palla.panels} panel",
                    x + leafW / 2f, top + h * 0.3f, INK,
                )
                list += leaf
                if (onLeft) leftSet += leaf
            }

            val dy = top + h + 22f
            extension(left, top + h + 4f, left, dy + 4f)
            extension(left + w, top + h + 4f, left + w, dy + 4f)
            dimension(left, dy, left + w, dy, "${formatFeetInches(palla.widthIn)} OVERALL")
            val dx = left - 18f
            extension(left - 4f, top, dx - 4f, top)
            extension(left - 4f, top + h, dx - 4f, top + h)
            dimension(dx, top + h, dx, top, "${formatFeetInches(palla.heightIn)} OVERALL")
            calloutColumns(list, leftSet, area, area.top + 14f, area.bottom - 42f)

            val ratio = (72f / scale).roundToInt().coerceAtLeast(1)
            caption(
                area, itemNo, item,
                "Area ${fmtDim(palla.areaSqFt)} sq ft     Qty ${item.qty}     Scale 1 : $ratio     Panel layout is indicative",
            )
        }

        private fun calloutColumns(all: List<Callout>, leftSet: Set<Callout>, area: RectF, top: Float, bottom: Float) {
            column(all.filter { it in leftSet }, true, area, top, bottom)
            column(all.filterNot { it in leftSet }, false, area, top, bottom)
        }

        /** Centred text with a thin white halo so it stays legible where lines cross. */
        private fun rotatedText(value: String, x: Float, y: Float, degrees: Float, paint: Paint) {
            val halo = Paint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.6f
                strokeJoin = Paint.Join.ROUND
                color = Color.WHITE
            }
            c.save()
            c.rotate(degrees, x, y)
            val base = y + paint.textSize * 0.35f
            c.drawText(value, x, base, halo)
            c.drawText(value, x, base, paint)
            c.restore()
        }

        private fun extension(x1: Float, y1: Float, x2: Float, y2: Float) =
            c.drawLine(x1, y1, x2, y2, stroke(0.4f, DIM))

        /** Dimension line with filled arrowheads and its value written above the line. */
        private fun dimension(x1: Float, y1: Float, x2: Float, y2: Float, value: String) {
            c.drawLine(x1, y1, x2, y2, stroke(0.6f, DIM))
            val a = atan2(y2 - y1, x2 - x1)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DIM }
            fun arrow(tipX: Float, tipY: Float, dir: Float) {
                val path = Path()
                path.moveTo(tipX, tipY)
                path.lineTo(tipX + cos(dir + 0.28f) * 6.5f, tipY + sin(dir + 0.28f) * 6.5f)
                path.lineTo(tipX + cos(dir - 0.28f) * 6.5f, tipY + sin(dir - 0.28f) * 6.5f)
                path.close()
                c.drawPath(path, fill)
            }
            arrow(x1, y1, a)
            arrow(x2, y2, a + Math.PI.toFloat())
            val vertical = abs(x2 - x1) < abs(y2 - y1)
            val mx = (x1 + x2) / 2f
            val my = (y1 + y2) / 2f
            val paint = text(7.4f, DIM, SANS_BOLD, Paint.Align.CENTER)
            if (vertical) rotatedText(value, mx - 6f, my, -90f, paint) else rotatedText(value, mx, my - 6f, 0f, paint)
        }

        // ---------------- Cutting list ----------------

        private fun cuttingList() {
            val rows = buildCuttingList(items)
            if (rows.isEmpty()) return
            val cols = listOf(
                Col("MARK", 50f, Paint.Align.CENTER),
                Col("SECTION", 90f, Paint.Align.LEFT),
                Col("CUT LENGTH", 110f, Paint.Align.RIGHT),
                Col("PIECES", 70f, Paint.Align.RIGHT),
                Col("RUNNING LENGTH", 110f, Paint.Align.RIGHT),
                Col("SHAPE", 93f, Paint.Align.CENTER),
            )
            ensure(70f)
            sectionTitle("CUTTING LIST", "All frames × quantity")
            y += 8f
            tableHead(cols)
            rows.forEachIndexed { i, row ->
                if (ensure(15f)) tableHead(cols)
                val values = listOf(
                    "M${i + 1}",
                    row.section,
                    formatFeetInches(row.lengthIn),
                    "${row.pieces}",
                    formatFeetInches(row.lengthIn * row.pieces),
                    if (row.curved) "Curved" else "Straight",
                )
                var x = LEFT
                cols.forEachIndexed { ci, col ->
                    cell(col, x, y + 10.5f, values[ci], text(8f, INK, if (ci == 0) SANS_BOLD else SANS))
                    x += col.width
                }
                y += 15f
                c.drawLine(LEFT, y, RIGHT, y, stroke(0.5f, HAIR))
            }
            y += 26f
        }

        // ---------------- Notes, bank, signature ----------------

        private fun closingBlock() {
            val body = text(7.8f, INK)
            val notes = meta.notes.lines().filter { it.isNotBlank() }.flatMap { wrap(it, body, RIGHT - LEFT, 6) }
            if (notes.isNotEmpty()) {
                ensure(14f + notes.size * 11f + 8f)
                c.drawText("NOTES & TERMS", LEFT, y, label())
                y += 13f
                notes.forEach {
                    ensure(11f)
                    c.drawText(it, LEFT, y, body)
                    y += 11f
                }
                y += 14f
            }
            ensure(82f)
            c.drawLine(LEFT, y - 6f, RIGHT, y - 6f, stroke(1f))
            y += 6f
            if (meta.includeBankDetails) {
                c.drawText("PAYMENT — BANK DETAILS", LEFT, y, label())
                var by = y + 14f
                listOf(
                    "A/C name" to BankDetails.ACCOUNT_NAME,
                    "A/C number" to BankDetails.ACCOUNT_NUMBER,
                    "IFSC" to BankDetails.IFSC_CODE,
                    "Branch" to BankDetails.BRANCH_ADDRESS,
                ).forEach { (k, v) ->
                    c.drawText(k, LEFT, by, text(7.6f, MUTED))
                    c.drawText(v, LEFT + 62f, by, text(8f, INK, SANS_BOLD))
                    by += 12f
                }
            }
            val sigLeft = RIGHT - 170f
            val mid = (sigLeft + RIGHT) / 2f
            val forLine = text(7.4f, INK, COND_BOLD, Paint.Align.CENTER)
            c.drawText(wrap("For ${settings.shopName}", forLine, 170f, 1).first(), mid, y, forLine)
            c.drawLine(sigLeft, y + 46f, RIGHT, y + 46f, stroke(0.7f))
            c.drawText("Authorised Signatory", mid, y + 57f, text(7.6f, MUTED, SANS, Paint.Align.CENTER))
            y += 70f
        }
    }
}
