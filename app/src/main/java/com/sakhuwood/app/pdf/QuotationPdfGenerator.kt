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
import com.sakhuwood.app.model.JointKind
import com.sakhuwood.app.model.QuotationItem
import com.sakhuwood.app.model.QuotationMeta
import com.sakhuwood.app.model.formatBarLength
import com.sakhuwood.app.model.formatFeetInches
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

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

            // ---- Real-Scale CAD Elevation Drawings ----
            if (items.isNotEmpty()) {
                newPageIfNeeded(215f)
                canvas.drawText(
                    "REAL-SCALE FRAME ELEVATION / CAD LAYOUT",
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

                val gap = 12f
                val cardW = (CONTENT_W - gap) / 2f
                val cardH = 192f

                items.chunked(2).forEach { pair ->
                    newPageIfNeeded(cardH + 10f)
                    pair.forEachIndexed { col, item ->
                        val left = MARGIN + col * (cardW + gap)
                        drawElevationCard(canvas, RectF(left, y, left + cardW, y + cardH), item, regular, bold)
                    }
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
        item: QuotationItem,
        regular: Typeface,
        bold: Typeface,
    ) {
        canvas.drawRoundRect(rect, 5f, 5f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(
            rect, 5f, 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = COLOR_BORDER
                strokeWidth = 0.8f
            }
        )

        // Title bar
        canvas.drawText(
            item.description.uppercase().take(28),
            rect.centerX(),
            rect.top + 13f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 7.8f
                color = COLOR_WOOD_DARK
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            "Section: ${item.sectionLabel}  •  Qty: ${item.qty}  •  ${item.sizeLine}",
            rect.centerX(),
            rect.top + 23f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 6.7f
                color = COLOR_MUTED
                textAlign = Paint.Align.CENTER
            }
        )

        // CAD Drawing viewport inside card
        val drawRect = RectF(rect.left + 30f, rect.top + 32f, rect.right - 22f, rect.bottom - 26f)
        if (item.bars.isEmpty()) {
            // Simple symbolic U-frame for non-drawn items
            val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = COLOR_WOOD_DARK
                strokeWidth = 2.6f
            }
            val fx1 = drawRect.centerX() - 42f
            val fx2 = drawRect.centerX() + 42f
            val fy1 = drawRect.top + 10f
            val fy2 = drawRect.bottom - 10f
            canvas.drawLine(fx1, fy2, fx1, fy1, pLine)
            canvas.drawLine(fx1, fy1, fx2, fy1, pLine)
            canvas.drawLine(fx2, fy1, fx2, fy2, pLine)
            canvas.drawText(
                item.sizeLine.take(22),
                drawRect.centerX(),
                drawRect.centerY() + 3f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = bold
                    textSize = 7f
                    color = COLOR_MUTED
                    textAlign = Paint.Align.CENTER
                }
            )
            return
        }

        val pts = item.bars.flatMap { it.geometryPoints }
        val (minPt, maxPt, _) = CadMath.boundsOf(pts)
        val spanW = max(12.0, maxPt.x - minPt.x)
        val spanH = max(12.0, maxPt.y - minPt.y)
        val scale = min(drawRect.width() / spanW.toFloat(), drawRect.height() / spanH.toFloat()) * 0.88f

        val cx = (minPt.x + maxPt.x) / 2.0
        val cy = (minPt.y + maxPt.y) / 2.0

        fun toX(wx: Double) = drawRect.centerX() + ((wx - cx) * scale).toFloat()
        fun toY(wy: Double) = drawRect.centerY() - ((wy - cy) * scale).toFloat() // Y goes up in CAD

        // Subtle graph background
        canvas.drawRect(drawRect, Paint().apply { color = 0xFFFFFDF9.toInt() })

        // Draw proportional timber bars (supports straight & curved circular arcs!)
        val woodPx = (item.breadthIn.toFloat() * scale).coerceIn(3.5f, 10f)
        val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_WOOD_FILL
            strokeWidth = woodPx
            strokeCap = Paint.Cap.SQUARE
            strokeJoin = Paint.Join.ROUND
        }
        val pOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_WOOD_DARK
            strokeWidth = woodPx + 1.4f
            strokeCap = Paint.Cap.SQUARE
            strokeJoin = Paint.Join.ROUND
        }
        val pCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_WOOD_DARK
            strokeWidth = 0.45f
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }
        val pLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 6.2f
            color = COLOR_INK
            textAlign = Paint.Align.CENTER
        }
        val pLabelBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xF0FFFFFF.toInt()
        }

        val paths = item.bars.map { b ->
            val sampled = b.samplePoints(if (b.isCurved) 24 else 2)
            Path().apply {
                sampled.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(toX(pt.x), toY(pt.y)) else lineTo(toX(pt.x), toY(pt.y))
                }
            }
        }

        // First outline pass, then fill pass so corners look cleanly mitered/joined
        for (path in paths) canvas.drawPath(path, pOutline)
        for (path in paths) canvas.drawPath(path, pFill)
        for (path in paths) canvas.drawPath(path, pCenter)

        // Clear-spacing gap dimensions between parallel horizontal & vertical bars
        val spacings = CadEngine.computeParallelSpacings(item.bars)
        val pSpaceLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0284C7.toInt()
            strokeWidth = 0.55f
            pathEffect = DashPathEffect(floatArrayOf(2.5f, 2f), 0f)
        }
        val pSpaceTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 5.4f
            color = 0xFF0284C7.toInt()
            textAlign = Paint.Align.CENTER
        }
        for (g in spacings) {
            val x1 = toX(g.from.x)
            val y1 = toY(g.from.y)
            val x2 = toX(g.to.x)
            val y2 = toY(g.to.y)
            if (hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()) < 16.0) continue
            canvas.drawLine(x1, y1, x2, y2, pSpaceLine)
            val txt = formatFeetInches(g.distanceIn)
            val mx = (x1 + x2) / 2f
            val my = (y1 + y2) / 2f
            val tw = pSpaceTxt.measureText(txt)
            canvas.drawRoundRect(RectF(mx - tw / 2f - 1.8f, my - 4.5f, mx + tw / 2f + 1.8f, my + 2.0f), 1.5f, 1.5f, pLabelBg)
            canvas.drawText(txt, mx, my + 0.6f, pSpaceTxt)
        }

        // Connectivity joint dots
        val conn = CadEngine.analyzeConnectivity(item.bars)
        for (node in conn.nodes) {
            val jx = toX(node.point.x)
            val jy = toY(node.point.y)
            val color = if (node.kind == JointKind.OPEN) COLOR_AMBER else COLOR_GREEN
            canvas.drawCircle(jx, jy, 2.3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
            canvas.drawCircle(jx, jy, 1.0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })
        }

        // Bar dimension callouts
        item.bars.forEachIndexed { idx, b ->
            val mx = toX(b.midpoint.x)
            val my = toY(b.midpoint.y)
            val text = if (b.isCurved) "#${idx + 1}: ⌒${formatBarLength(b)}" else "#${idx + 1}: ${formatBarLength(b)}"
            val tw = pLabel.measureText(text)
            val angle = atan2(-(b.end.y - b.start.y), b.end.x - b.start.x)
            val nx = if (b.isCurved) 0f else -sin(angle).toFloat() * (woodPx / 2f + 7f)
            val ny = if (b.isCurved) -(woodPx / 2f + 8f) else cos(angle).toFloat() * (woodPx / 2f + 7f)
            val lx = mx + nx
            val ly = my + ny
            val bg = RectF(lx - tw / 2f - 2f, ly - 5.5f, lx + tw / 2f + 2f, ly + 2.2f)
            canvas.drawRoundRect(bg, 2f, 2f, pLabelBg)
            canvas.drawText(text, lx, ly + 0.5f, pLabel)
        }

        // Overall Width & Height dimension lines outside frame
        val leftX = toX(minPt.x)
        val rightX = toX(maxPt.x)
        val topY = toY(maxPt.y)
        val botY = toY(minPt.y)
        val dimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT; strokeWidth = 0.7f }
        val dimTxtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 6.6f
            color = COLOR_ACCENT
            textAlign = Paint.Align.CENTER
        }

        // Bottom width dim
        val wy = botY + 11f
        if (abs(rightX - leftX) > 10f) {
            canvas.drawLine(leftX, wy, rightX, wy, dimP)
            canvas.drawLine(leftX, wy - 3f, leftX, wy + 3f, dimP)
            canvas.drawLine(rightX, wy - 3f, rightX, wy + 3f, dimP)
            canvas.drawText("W: ${formatFeetInches(maxPt.x - minPt.x)}", (leftX + rightX) / 2f, wy + 8f, dimTxtP)
        }

        // Left height dim
        val hx = leftX - 10f
        if (abs(botY - topY) > 10f) {
            canvas.drawLine(hx, topY, hx, botY, dimP)
            canvas.drawLine(hx - 3f, topY, hx + 3f, topY, dimP)
            canvas.drawLine(hx - 3f, botY, hx + 3f, botY, dimP)
            canvas.save()
            canvas.rotate(-90f, hx - 4f, (topY + botY) / 2f)
            canvas.drawText("H: ${formatFeetInches(maxPt.y - minPt.y)}", hx - 4f, (topY + botY) / 2f, dimTxtP)
            canvas.restore()
        }

        // Scale label
        canvas.drawText(
            "Scale Drawing • ${item.bars.size} pcs • ${conn.connectedJointCount} joints",
            rect.centerX(),
            rect.bottom - 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 5.9f
                color = COLOR_MUTED
                textAlign = Paint.Align.CENTER
            }
        )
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
