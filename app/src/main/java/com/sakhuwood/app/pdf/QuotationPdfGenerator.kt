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
import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.CadMath
import com.sakhuwood.app.cad.formatCft
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.data.BankDetails
import com.sakhuwood.app.data.ShopInfo
import com.sakhuwood.app.model.QuotationItem
import com.sakhuwood.app.model.QuotationMeta
import com.sakhuwood.app.model.formatBarLength
import com.sakhuwood.app.model.formatFeetInches
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object QuotationPdfGenerator {

    // A4 dimensions in PDF points (72 dpi)
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 36f
    private const val CONTENT_W = PAGE_W - MARGIN * 2

    private const val COLOR_INK = 0xFF241911.toInt()
    private const val COLOR_WOOD_DARK = 0xFF4A2C18.toInt()
    private const val COLOR_WOOD_FILL = 0xFFDAB993.toInt()
    private const val COLOR_ACCENT = 0xFFA64B1E.toInt()
    private const val COLOR_MUTED = 0xFF655344.toInt()
    private const val COLOR_HEADER_BG = 0xFFF3EADC.toInt()
    private const val COLOR_BORDER = 0xFFB8A38C.toInt()
    private const val COLOR_GREEN = 0xFF15803D.toInt()
    private const val COLOR_AMBER = 0xFFD97706.toInt()

    fun buildPlainTextSummary(items: List<QuotationItem>, meta: QuotationMeta): String {
        val total = items.sumOf { it.amount }
        val lines = buildList {
            add("*${ShopInfo.NAME}*")
            add("GSTIN: ${ShopInfo.GSTIN}")
            add(ShopInfo.ADDRESS)
            if (meta.quotationNo.isNotBlank()) add("Quotation No.: ${meta.quotationNo}")
            if (meta.date.isNotBlank()) add("Date: ${meta.date}")
            if (meta.customerName.isNotBlank()) add("Customer: ${meta.customerName}")
            if (meta.customerPhone.isNotBlank()) add("Phone: ${meta.customerPhone}")
            if (meta.customerAddress.isNotBlank()) add("Address: ${meta.customerAddress}")
            add("──────────────────────")
            items.forEachIndexed { idx, it ->
                add(
                    "${idx + 1}. ${it.description} | ${it.sizeLine} | ${it.sectionLabel} | " +
                        "Qty: ${it.qty} | Rate: ₹${formatInr(it.unitPrice)} | Amt: ₹${formatInr(it.amount)}"
                )
            }
            add("──────────────────────")
            add("*Grand Total*: ₹${formatInr(total)}")
            add("")
            add("*Bank Details:*")
            add("A/C: ${BankDetails.ACCOUNT_NUMBER}")
            add("IFSC: ${BankDetails.IFSC_CODE}")
            add("Name: ${BankDetails.ACCOUNT_NAME}")
            add("Branch: ${BankDetails.BRANCH_ADDRESS}")
        }
        return lines.joinToString("\n")
    }

    fun generatePdfFile(context: Context, items: List<QuotationItem>, meta: QuotationMeta): File {
        val outDir = File(context.cacheDir, "quotations").apply { mkdirs() }
        val cleanNo = meta.quotationNo.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_")
        val fileName = if (cleanNo.isEmpty()) "Sakhu_Quotation.pdf" else "Sakhu_Quotation_$cleanNo.pdf"
        val file = File(outDir, fileName)

        val regular = try {
            Typeface.createFromAsset(context.assets, "fonts/NotoSerif-Regular.ttf")
        } catch (_: Exception) {
            Typeface.SERIF
        }
        val bold = try {
            Typeface.createFromAsset(context.assets, "fonts/NotoSerif-Bold.ttf")
        } catch (_: Exception) {
            Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }

        val doc = PdfDocument()
        try {
            var pageNo = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            var canvas = page.canvas
            var y = drawHeader(canvas, meta, regular, bold)

            fun newPageIfNeeded(requiredHeight: Float) {
                if (y + requiredHeight > PAGE_H - MARGIN - 24f) {
                    drawFooter(canvas, pageNo, regular)
                    doc.finishPage(page)
                    pageNo += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
                    canvas = page.canvas
                    y = drawContinuationHeader(canvas, meta, regular, bold)
                }
            }

            // ---- Items Table ----
            y = drawTableHeader(canvas, y, bold)
            if (items.isEmpty()) {
                val pBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = COLOR_BORDER
                    strokeWidth = 0.8f
                }
                canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 32f, pBorder)
                val pEmpty = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = regular
                    textSize = 9.5f
                    color = COLOR_MUTED
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("No items in quotation yet.", PAGE_W / 2f, y + 20f, pEmpty)
                y += 32f
            } else {
                items.forEachIndexed { i, it ->
                    val rowH = 30f
                    newPageIfNeeded(rowH + 10f)
                    if (y < 90f) {
                        y = drawTableHeader(canvas, y, bold)
                    }
                    y = drawTableRow(canvas, y, i + 1, it, regular, bold, i % 2 == 1)
                }
            }

            // ---- Grand Total Box ----
            newPageIfNeeded(48f)
            y += 10f
            val total = items.sumOf { it.amount }
            val totalCft = items.sumOf { it.cftOne * it.qty }
            val boxW = 225f
            val boxRect = RectF(PAGE_W - MARGIN - boxW, y, PAGE_W - MARGIN, y + 36f)
            canvas.drawRoundRect(
                boxRect, 5f, 5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_WOOD_DARK }
            )
            canvas.drawText(
                if (totalCft > 0.001) "Total CFT: ${formatCft(totalCft)}" else "Items: ${items.size}",
                boxRect.left + 10f,
                boxRect.top + 14f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = regular
                    textSize = 8f
                    color = 0xFFE4C4A2.toInt()
                }
            )
            canvas.drawText(
                "Grand Total: ₹${formatInr(total)}",
                boxRect.right - 10f,
                boxRect.top + 27f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = bold
                    textSize = 12f
                    color = Color.WHITE
                    textAlign = Paint.Align.RIGHT
                }
            )
            y += 50f

            // ---- Large Clean Single-Line CAD Elevation Drawings ----
            if (items.isNotEmpty()) {
                newPageIfNeeded(280f)
                canvas.drawText(
                    "FRAME ELEVATION DRAWINGS (SINGLE-LINE SCALE)",
                    MARGIN,
                    y + 10f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = bold
                        textSize = 9.5f
                        color = COLOR_WOOD_DARK
                        letterSpacing = 0.04f
                    }
                )
                canvas.drawLine(
                    MARGIN, y + 14f, PAGE_W - MARGIN, y + 14f,
                    Paint().apply { color = COLOR_WOOD_DARK; strokeWidth = 1.1f }
                )
                y += 22f

                items.forEachIndexed { idx, item ->
                    val cardH = when {
                        item.bars.isEmpty() -> 92f
                        items.size == 1 -> 380f
                        item.bars.size <= 4 -> 275f
                        item.bars.size <= 7 -> 330f
                        else -> 385f
                    }
                    newPageIfNeeded(cardH + 10f)
                    drawElevationCard(
                        canvas = canvas,
                        rect = RectF(MARGIN, y, PAGE_W - MARGIN, y + cardH),
                        itemNo = idx + 1,
                        item = item,
                        regular = regular,
                        bold = bold,
                    )
                    y += cardH + 10f
                }
            }

            // ---- Bank Details & Signature ----
            newPageIfNeeded(96f)
            y += 8f
            val bankRect = RectF(MARGIN, y, MARGIN + CONTENT_W * 0.63f, y + 82f)
            canvas.drawRoundRect(
                bankRect, 6f, 6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_HEADER_BG }
            )
            canvas.drawRoundRect(
                bankRect, 6f, 6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = COLOR_BORDER
                    strokeWidth = 0.8f
                }
            )
            val pBankTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 10f
                color = COLOR_WOOD_DARK
            }
            val pBankText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 8.3f
                color = COLOR_INK
            }
            canvas.drawText("Bank Details for Payment", bankRect.left + 10f, bankRect.top + 16f, pBankTitle)
            canvas.drawText("A/C No.: ${BankDetails.ACCOUNT_NUMBER}", bankRect.left + 10f, bankRect.top + 31f, pBankText)
            canvas.drawText("IFSC Code: ${BankDetails.IFSC_CODE}", bankRect.left + 10f, bankRect.top + 44f, pBankText)
            canvas.drawText("Name: ${BankDetails.ACCOUNT_NAME}", bankRect.left + 10f, bankRect.top + 57f, pBankText)
            canvas.drawText("Branch: ${BankDetails.BRANCH_ADDRESS}", bankRect.left + 10f, bankRect.top + 70f, pBankText)

            val sigLeft = bankRect.right + 16f
            canvas.drawText(
                "For, ${ShopInfo.NAME}",
                (sigLeft + PAGE_W - MARGIN) / 2f,
                y + 18f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = bold
                    textSize = 7.4f
                    color = COLOR_WOOD_DARK
                    textAlign = Paint.Align.CENTER
                }
            )
            canvas.drawLine(
                sigLeft + 8f, y + 62f, PAGE_W - MARGIN - 8f, y + 62f,
                Paint().apply { color = COLOR_INK; strokeWidth = 0.7f }
            )
            canvas.drawText(
                "Authorized Signatory",
                (sigLeft + PAGE_W - MARGIN) / 2f,
                y + 74f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = regular
                    textSize = 8f
                    color = COLOR_MUTED
                    textAlign = Paint.Align.CENTER
                }
            )

            drawFooter(canvas, pageNo, regular)
            doc.finishPage(page)

            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }

    private fun drawHeader(canvas: Canvas, meta: QuotationMeta, regular: Typeface, bold: Typeface): Float {
        // Accent top band
        canvas.drawRect(
            MARGIN, MARGIN, PAGE_W - MARGIN, MARGIN + 5f,
            Paint().apply { color = COLOR_WOOD_DARK }
        )
        canvas.drawRect(
            MARGIN, MARGIN + 5f, PAGE_W - MARGIN, MARGIN + 7.5f,
            Paint().apply { color = COLOR_ACCENT }
        )

        var y = MARGIN + 26f
        canvas.drawText(
            ShopInfo.NAME,
            PAGE_W / 2f,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 17f
                color = COLOR_WOOD_DARK
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.03f
            }
        )
        y += 13f
        canvas.drawText(
            ShopInfo.TAGLINE,
            PAGE_W / 2f,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 8.5f
                color = COLOR_ACCENT
                textAlign = Paint.Align.CENTER
            }
        )
        y += 12f
        canvas.drawText(
            "GSTIN: ${ShopInfo.GSTIN}  •  ${ShopInfo.ADDRESS}",
            PAGE_W / 2f,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 8f
                color = COLOR_MUTED
                textAlign = Paint.Align.CENTER
            }
        )
        y += 10f
        canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, Paint().apply { color = COLOR_BORDER; strokeWidth = 1f })
        y += 10f

        // Metadata box: Left = Customer, Right = Quotation No & Date
        val infoRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 60f)
        canvas.drawRoundRect(infoRect, 5f, 5f, Paint().apply { color = 0xFFFCFAF7.toInt() })
        canvas.drawRoundRect(
            infoRect, 5f, 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = COLOR_BORDER
                strokeWidth = 0.8f
            }
        )
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 8.2f; color = COLOR_WOOD_DARK }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 8.5f; color = COLOR_INK }

        canvas.drawText("QUOTATION TO:", infoRect.left + 10f, infoRect.top + 14f, lblP)
        canvas.drawText(meta.customerName.ifBlank { "—" }, infoRect.left + 10f, infoRect.top + 27f, valP)
        canvas.drawText(
            "Phone: ${meta.customerPhone.ifBlank { "—" }}",
            infoRect.left + 10f, infoRect.top + 40f, valP
        )
        canvas.drawText(
            "Address: ${meta.customerAddress.ifBlank { "—" }}".take(54),
            infoRect.left + 10f, infoRect.top + 52f, valP
        )

        val splitX = infoRect.right - 155f
        canvas.drawLine(splitX, infoRect.top + 6f, splitX, infoRect.bottom - 6f, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })
        canvas.drawText("QUOTATION DETAILS", splitX + 10f, infoRect.top + 14f, lblP)
        canvas.drawText("No.: ${meta.quotationNo.ifBlank { "—" }}", splitX + 10f, infoRect.top + 30f, valP)
        canvas.drawText("Date: ${meta.date.ifBlank { "—" }}", splitX + 10f, infoRect.top + 46f, valP)

        return infoRect.bottom + 14f
    }

    private fun drawContinuationHeader(canvas: Canvas, meta: QuotationMeta, regular: Typeface, bold: Typeface): Float {
        canvas.drawText(
            "${ShopInfo.NAME}  ${if (meta.quotationNo.isNotBlank()) "(No. ${meta.quotationNo})" else ""}",
            MARGIN,
            MARGIN + 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 9.5f; color = COLOR_WOOD_DARK }
        )
        canvas.drawLine(MARGIN, MARGIN + 18f, PAGE_W - MARGIN, MARGIN + 18f, Paint().apply { color = COLOR_WOOD_DARK; strokeWidth = 0.9f })
        return MARGIN + 28f
    }

    private val colFracs = floatArrayOf(0.07f, 0.24f, 0.29f, 0.08f, 0.15f, 0.17f)

    private fun drawTableHeader(canvas: Canvas, y: Float, bold: Typeface): Float {
        val h = 24f
        canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, Paint().apply { color = COLOR_HEADER_BG })
        val borderP = Paint().apply { style = Paint.Style.STROKE; color = COLOR_BORDER; strokeWidth = 0.8f }
        canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, borderP)

        val headers = listOf("S.No", "Description", "Size / Section", "Qty", "Rate (₹)", "Amount (₹)")
        val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 8.4f; color = COLOR_WOOD_DARK }
        var x = MARGIN
        headers.forEachIndexed { idx, text ->
            val w = CONTENT_W * colFracs[idx]
            pText.textAlign = when (idx) {
                0, 3 -> Paint.Align.CENTER
                4, 5 -> Paint.Align.RIGHT
                else -> Paint.Align.LEFT
            }
            val tx = when (idx) {
                0, 3 -> x + w / 2f
                4, 5 -> x + w - 5f
                else -> x + 5f
            }
            canvas.drawText(text, tx, y + 15.5f, pText)
            if (idx > 0) canvas.drawLine(x, y, x, y + h, borderP)
            x += w
        }
        return y + h
    }

    private fun drawTableRow(
        canvas: Canvas,
        y: Float,
        sNo: Int,
        item: QuotationItem,
        regular: Typeface,
        bold: Typeface,
        altBg: Boolean,
    ): Float {
        val h = 30f
        if (altBg) {
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, Paint().apply { color = 0xFFFAF6F0.toInt() })
        }
        val borderP = Paint().apply { style = Paint.Style.STROKE; color = COLOR_BORDER; strokeWidth = 0.6f }
        canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, borderP)

        val pReg = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 8.2f; color = COLOR_INK }
        val pSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 7.2f; color = COLOR_MUTED }
        val pAmt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 8.2f; color = COLOR_WOOD_DARK }

        var x = MARGIN
        colFracs.forEachIndexed { idx, frac ->
            val w = CONTENT_W * frac
            if (idx > 0) canvas.drawLine(x, y, x, y + h, borderP)
            when (idx) {
                0 -> {
                    pReg.textAlign = Paint.Align.CENTER
                    canvas.drawText("$sNo", x + w / 2f, y + 18f, pReg)
                }
                1 -> {
                    pReg.textAlign = Paint.Align.LEFT
                    canvas.drawText(item.description.take(28), x + 5f, y + 18f, pReg)
                }
                2 -> {
                    pReg.textAlign = Paint.Align.LEFT
                    canvas.drawText(item.sizeLine.take(30), x + 5f, y + 12.5f, pReg)
                    canvas.drawText("Section: ${item.sectionLabel}", x + 5f, y + 23.5f, pSub)
                }
                3 -> {
                    pReg.textAlign = Paint.Align.CENTER
                    canvas.drawText("${item.qty}", x + w / 2f, y + 18f, pReg)
                }
                4 -> {
                    pReg.textAlign = Paint.Align.RIGHT
                    canvas.drawText(formatInr(item.unitPrice), x + w - 5f, y + 18f, pReg)
                }
                5 -> {
                    pAmt.textAlign = Paint.Align.RIGHT
                    canvas.drawText(formatInr(item.amount), x + w - 5f, y + 18f, pAmt)
                }
            }
            x += w
        }
        return y + h
    }

    private fun drawElevationCard(
        canvas: Canvas,
        rect: RectF,
        itemNo: Int,
        item: QuotationItem,
        regular: Typeface,
        bold: Typeface,
    ) {
        // Outer card border
        canvas.drawRoundRect(rect, 5f, 5f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(
            rect, 5f, 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = COLOR_BORDER
                strokeWidth = 0.8f
            }
        )

        // Clean header band inside card (clearly separates Frame Qty from line count!)
        val headerH = 24f
        val headerRect = RectF(rect.left + 0.5f, rect.top + 0.5f, rect.right - 0.5f, rect.top + headerH)
        canvas.drawRect(headerRect, Paint().apply { color = COLOR_HEADER_BG })
        canvas.drawLine(rect.left, rect.top + headerH, rect.right, rect.top + headerH, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })

        canvas.drawText(
            "$itemNo. ${item.description.uppercase().take(34)}",
            rect.left + 12f,
            rect.top + 15.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 8.6f
                color = COLOR_WOOD_DARK
                textAlign = Paint.Align.LEFT
            }
        )
        val totalLenStr = if (item.bars.isNotEmpty()) formatFeetInches(CadEngine.totalLengthInches(item.bars)) else item.sizeLine
        canvas.drawText(
            "Section: ${item.sectionLabel}   •   Total Wood Len: $totalLenStr   •   Frame Qty: ${item.qty}",
            rect.right - 12f,
            rect.top + 15.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 7.6f
                color = COLOR_MUTED
                textAlign = Paint.Align.RIGHT
            }
        )

        // Non-drawn item fallback (clean symbolic single-line U-frame + size summary)
        if (item.bars.isEmpty()) {
            val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = COLOR_WOOD_DARK
                strokeWidth = 1.8f
                strokeCap = Paint.Cap.ROUND
            }
            val cx = rect.left + 72f
            val fy1 = rect.top + headerH + 14f
            val fy2 = rect.bottom - 14f
            canvas.drawLine(cx - 24f, fy2, cx - 24f, fy1, pLine)
            canvas.drawLine(cx - 24f, fy1, cx + 24f, fy1, pLine)
            canvas.drawLine(cx + 24f, fy1, cx + 24f, fy2, pLine)
            canvas.drawText(
                item.sizeLine,
                rect.left + 132f,
                rect.centerY() + 10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = bold
                    textSize = 9.0f
                    color = COLOR_INK
                }
            )
            return
        }

        // FULL-WIDTH spacious drawing viewport (generous padding so every line label & outer dim fits cleanly!)
        val drawRect = RectF(
            rect.left + 78f,
            rect.top + headerH + 34f,
            rect.right - 82f,
            rect.bottom - 44f,
        )

        val pts = item.bars.flatMap { it.geometryPoints }
        val (minPt, maxPt, _) = CadMath.boundsOf(pts)
        val spanW = max(12.0, maxPt.x - minPt.x)
        val spanH = max(12.0, maxPt.y - minPt.y)
        val scale = min(drawRect.width() / spanW.toFloat(), drawRect.height() / spanH.toFloat())

        val cx = (minPt.x + maxPt.x) / 2.0
        val cy = (minPt.y + maxPt.y) / 2.0
        fun toX(wx: Double) = drawRect.centerX() + ((wx - cx) * scale).toFloat()
        fun toY(wy: Double) = drawRect.centerY() - ((wy - cy) * scale).toFloat()

        // 1. CRISP SINGLE-LINE DRAWING (straight bars dark brown, curved arches accent orange)
        val pSingleLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_WOOD_DARK
            strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val pSingleCurve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_ACCENT
            strokeWidth = 2.15f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (b in item.bars) {
            val sampled = b.samplePoints(if (b.isCurved) 32 else 2)
            val path = Path().apply {
                sampled.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(toX(pt.x), toY(pt.y)) else lineTo(toX(pt.x), toY(pt.y))
                }
            }
            canvas.drawPath(path, if (b.isCurved) pSingleCurve else pSingleLine)
        }

        // Tiny clean endpoint/corner ticks so straight joints read crisply without bulky dots
        val pJointDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_WOOD_DARK }
        for (b in item.bars) {
            canvas.drawCircle(toX(b.start.x), toY(b.start.y), 1.9f, pJointDot)
            canvas.drawCircle(toX(b.end.x), toY(b.end.y), 1.9f, pJointDot)
        }

        // 2. ON-LINE SIZE LABELS (placed directly near each bar, with automatic anti-overlap nudging!)
        val textSize = if (item.bars.size > 7) 7.4f else 8.4f
        val pLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            this.textSize = textSize
            color = COLOR_INK
            textAlign = Paint.Align.CENTER
        }
        val pLblCurve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            this.textSize = textSize
            color = COLOR_ACCENT
            textAlign = Paint.Align.CENTER
        }
        val pPillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFAFFFFFF.toInt() }
        val pPillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.55f
            color = COLOR_BORDER
        }
        val pPillCurveBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
            color = COLOR_ACCENT
        }
        val placedBoxes = mutableListOf<RectF>()

        fun makeBox(centerX: Float, centerY: Float, w: Float, h: Float): RectF =
            RectF(centerX - w / 2f, centerY - h / 2f, centerX + w / 2f, centerY + h / 2f)

        fun collides(candidate: RectF): Boolean =
            placedBoxes.any { RectF.intersects(candidate, it) }

        val frameMidX = (minPt.x + maxPt.x) / 2.0
        val frameMidY = (minPt.y + maxPt.y) / 2.0

        for (b in item.bars) {
            val labelText = if (b.isCurved) {
                "${formatBarLength(b)} (Rise ${formatFeetInches(abs(b.effectiveCurveHeightIn))})"
            } else {
                formatBarLength(b)
            }
            val paintToUse = if (b.isCurved) pLblCurve else pLbl
            val tw = paintToUse.measureText(labelText)
            val padX = 4.2f
            val pillW = tw + padX * 2f
            val pillH = textSize + 5.2f

            val mx = toX(b.midpoint.x)
            val my = toY(b.midpoint.y)

            val candidates = mutableListOf<Pair<Float, Float>>()
            when {
                b.isCurved -> {
                    val pushUp = if (b.effectiveCurveHeightIn >= 0) -1f else 1f
                    candidates += mx to (my + pushUp * (pillH / 2f + 9f))
                    candidates += mx to (my + pushUp * (pillH / 2f + 22f))
                    candidates += mx to (my - pushUp * (pillH / 2f + 12f))
                }
                b.isHorizontal -> {
                    // Top bars place above; bottom bars place below; inner rails place slightly above
                    val preferUp = b.start.y >= frameMidY - 0.5
                    val dir = if (preferUp) -1f else 1f
                    candidates += mx to (my + dir * (pillH / 2f + 7f))
                    candidates += mx to (my - dir * (pillH / 2f + 7f))
                    candidates += mx to (my + dir * (pillH / 2f + 21f))
                    candidates += (mx - pillW * 0.65f) to (my + dir * (pillH / 2f + 7f))
                    candidates += (mx + pillW * 0.65f) to (my + dir * (pillH / 2f + 7f))
                }
                b.isVertical -> {
                    // Left jambs label outside left; right jambs label outside right; center mullions right then left
                    val isLeftEdge = abs(b.start.x - minPt.x) < 1.0
                    val isRightEdge = abs(b.start.x - maxPt.x) < 1.0
                    val dir = when {
                        isLeftEdge -> -1f
                        isRightEdge -> 1f
                        b.start.x < frameMidX -> -1f
                        else -> 1f
                    }
                    candidates += (mx + dir * (pillW / 2f + 8f)) to my
                    candidates += (mx - dir * (pillW / 2f + 8f)) to my
                    candidates += (mx + dir * (pillW / 2f + 8f)) to (my - pillH - 4f)
                    candidates += (mx + dir * (pillW / 2f + 8f)) to (my + pillH + 4f)
                    candidates += (mx + dir * (pillW / 2f + 8f)) to (my - pillH * 2f - 6f)
                    candidates += (mx + dir * (pillW / 2f + 8f)) to (my + pillH * 2f + 6f)
                }
                else -> {
                    candidates += mx to (my - pillH / 2f - 8f)
                    candidates += mx to (my + pillH / 2f + 8f)
                    candidates += (mx + pillW / 2f + 8f) to my
                    candidates += (mx - pillW / 2f - 8f) to my
                }
            }

            var chosen = candidates.first()
            var chosenBox = makeBox(chosen.first, chosen.second, pillW, pillH)
            for (c in candidates) {
                val testBox = makeBox(c.first, c.second, pillW, pillH)
                if (!collides(testBox)) {
                    chosen = c
                    chosenBox = testBox
                    break
                }
            }
            // Clamp cleanly inside card bounds
            val minCx = rect.left + pillW / 2f + 6f
            val maxCx = rect.right - pillW / 2f - 6f
            val minCy = rect.top + headerH + pillH / 2f + 4f
            val maxCy = rect.bottom - pillH / 2f - 18f
            val fx = chosen.first.coerceIn(minCx, maxCx)
            val fy = chosen.second.coerceIn(minCy, maxCy)
            chosenBox = makeBox(fx, fy, pillW, pillH)
            placedBoxes += chosenBox

            canvas.drawRoundRect(chosenBox, 3f, 3f, pPillBg)
            canvas.drawRoundRect(chosenBox, 3f, 3f, if (b.isCurved) pPillCurveBorder else pPillBorder)
            canvas.drawText(labelText, fx, fy + textSize * 0.34f, paintToUse)
        }

        // 3. Clean OUTER Overall Dimensions (pushed cleanly past the line labels!)
        val leftX = toX(minPt.x)
        val rightX = toX(maxPt.x)
        val topY = toY(maxPt.y)
        val botY = toY(minPt.y)
        val dimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MUTED; strokeWidth = 0.7f }
        val dimTxtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            this.textSize = 7.4f
            color = COLOR_WOOD_DARK
            textAlign = Paint.Align.CENTER
        }

        // Bottom overall Width (well below frame & bottom label)
        val wy = max(botY + 24f, (placedBoxes.filter { it.centerY() >= botY - 2f }.maxOfOrNull { it.bottom } ?: botY) + 10f)
            .coerceAtMost(rect.bottom - 16f)
        if (abs(rightX - leftX) > 12f) {
            canvas.drawLine(leftX, wy, rightX, wy, dimP)
            canvas.drawLine(leftX, wy - 3.5f, leftX, wy + 3.5f, dimP)
            canvas.drawLine(rightX, wy - 3.5f, rightX, wy + 3.5f, dimP)
            canvas.drawText("Total W: ${formatFeetInches(maxPt.x - minPt.x)}", (leftX + rightX) / 2f, wy + 10f, dimTxtP)
        }

        // Left overall Height (well left of frame & left label)
        val hx = min(leftX - 38f, (placedBoxes.filter { it.centerX() <= leftX + 2f }.minOfOrNull { it.left } ?: leftX) - 10f)
            .coerceAtLeast(rect.left + 16f)
        if (abs(botY - topY) > 12f) {
            canvas.drawLine(hx, topY, hx, botY, dimP)
            canvas.drawLine(hx - 3.5f, topY, hx + 3.5f, topY, dimP)
            canvas.drawLine(hx - 3.5f, botY, hx + 3.5f, botY, dimP)
            canvas.save()
            canvas.rotate(-90f, hx - 5f, (topY + botY) / 2f)
            canvas.drawText("Total H: ${formatFeetInches(maxPt.y - minPt.y)}", hx - 5f, (topY + botY) / 2f, dimTxtP)
            canvas.restore()
        }

        // Right-side clear vertical gaps between horizontal rails (pushed cleanly outside right labels!)
        val hYs = item.bars.filter { it.isHorizontal }.map { it.start.y }
            .sorted()
            .fold(mutableListOf<Double>()) { acc, yVal ->
                if (acc.none { abs(it - yVal) < 0.5 }) acc += yVal
                acc
            }
        if (hYs.size >= 2) {
            val gx = max(rightX + 38f, (placedBoxes.filter { it.centerX() >= rightX - 2f }.maxOfOrNull { it.right } ?: rightX) + 10f)
                .coerceAtMost(rect.right - 42f)
            val pGap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0284C7.toInt(); strokeWidth = 0.7f }
            val pGapTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                this.textSize = 6.8f
                color = 0xFF0284C7.toInt()
                textAlign = Paint.Align.LEFT
            }
            for (i in 0 until hYs.size - 1) {
                val yLow = toY(hYs[i])
                val yHigh = toY(hYs[i + 1])
                if (abs(yLow - yHigh) < 12f) continue
                canvas.drawLine(gx, yHigh, gx, yLow, pGap)
                canvas.drawLine(gx - 3f, yHigh, gx + 3f, yHigh, pGap)
                canvas.drawLine(gx - 3f, yLow, gx + 3f, yLow, pGap)
                canvas.drawText("Gap ${formatFeetInches(hYs[i + 1] - hYs[i])}", gx + 4f, (yHigh + yLow) / 2f + 2.4f, pGapTxt)
            }
        }
    }

    private fun drawFooter(canvas: Canvas, pageNo: Int, regular: Typeface) {
        canvas.drawLine(
            MARGIN, PAGE_H - MARGIN - 10f, PAGE_W - MARGIN, PAGE_H - MARGIN - 10f,
            Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }
        )
        canvas.drawText(
            "Generated by Sakhu Wood CAD App • Original Desi Sakhu (Sal) Timber",
            MARGIN,
            PAGE_H - MARGIN + 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 7f; color = COLOR_MUTED }
        )
        canvas.drawText(
            "Page $pageNo",
            PAGE_W - MARGIN,
            PAGE_H - MARGIN + 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 7f
                color = COLOR_MUTED
                textAlign = Paint.Align.RIGHT
            }
        )
    }
}
