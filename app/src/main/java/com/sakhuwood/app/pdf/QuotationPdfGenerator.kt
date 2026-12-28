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

            // ---- Clean Single-Line CAD Elevation Drawings + Cut Schedule ----
            if (items.isNotEmpty()) {
                newPageIfNeeded(190f)
                canvas.drawText(
                    "FRAME ELEVATION (SINGLE-LINE) & CUT LIST",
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
                    val rows = max(1, item.bars.size)
                    val cardH = if (item.bars.isEmpty()) 96f else max(168f, 64f + min(rows, 14) * 14f)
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

        // Clean header band inside card
        val headerH = 22f
        val headerRect = RectF(rect.left + 0.5f, rect.top + 0.5f, rect.right - 0.5f, rect.top + headerH)
        canvas.drawRect(headerRect, Paint().apply { color = COLOR_HEADER_BG })
        canvas.drawLine(rect.left, rect.top + headerH, rect.right, rect.top + headerH, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })

        canvas.drawText(
            "$itemNo. ${item.description.uppercase().take(36)}",
            rect.left + 10f,
            rect.top + 14.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 8.4f
                color = COLOR_WOOD_DARK
                textAlign = Paint.Align.LEFT
            }
        )
        canvas.drawText(
            "Section: ${item.sectionLabel}   •   Qty: ${item.qty}   •   ${item.sizeLine}",
            rect.right - 10f,
            rect.top + 14.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 7.6f
                color = COLOR_MUTED
                textAlign = Paint.Align.RIGHT
            }
        )

        // Non-drawn item fallback (clean symbolic single-line U-frame + text summary)
        if (item.bars.isEmpty()) {
            val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = COLOR_WOOD_DARK
                strokeWidth = 1.6f
                strokeCap = Paint.Cap.ROUND
            }
            val cx = rect.left + 68f
            val fy1 = rect.top + headerH + 14f
            val fy2 = rect.bottom - 14f
            canvas.drawLine(cx - 22f, fy2, cx - 22f, fy1, pLine)
            canvas.drawLine(cx - 22f, fy1, cx + 22f, fy1, pLine)
            canvas.drawLine(cx + 22f, fy1, cx + 22f, fy2, pLine)
            canvas.drawText(
                item.sizeLine,
                rect.left + 128f,
                rect.centerY() + 10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = bold
                    textSize = 8.5f
                    color = COLOR_INK
                }
            )
            return
        }

        // Split card cleanly: LEFT = Single-line blueprint elevation | RIGHT = Cut list schedule
        val splitX = rect.left + rect.width() * 0.50f
        canvas.drawLine(
            splitX, rect.top + headerH, splitX, rect.bottom,
            Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }
        )

        // Generous margins inside left viewport so outer W, H, and right-side gaps NEVER touch the drawing
        val drawRect = RectF(
            rect.left + 38f,
            rect.top + headerH + 18f,
            splitX - 38f,
            rect.bottom - 26f,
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

        // 1. CRISP SINGLE-LINE DRAWING (no thick filled bars, no dashed centerlines, no joint blobs!)
        val pSingleLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_WOOD_DARK
            strokeWidth = 1.65f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val pSingleCurve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_ACCENT
            strokeWidth = 1.75f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (b in item.bars) {
            val sampled = b.samplePoints(if (b.isCurved) 28 else 2)
            val path = Path().apply {
                sampled.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(toX(pt.x), toY(pt.y)) else lineTo(toX(pt.x), toY(pt.y))
                }
            }
            canvas.drawPath(path, if (b.isCurved) pSingleCurve else pSingleLine)
        }

        // 2. Clean numbered reference circles ONLY on each line (maps directly to Cut List on the right!)
        val badgeR = 6.2f
        val pBadgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val pBadgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_WOOD_DARK
            strokeWidth = 0.85f
        }
        val pBadgeCurveStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_ACCENT
            strokeWidth = 0.95f
        }
        val pBadgeNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 6.4f
            color = COLOR_INK
            textAlign = Paint.Align.CENTER
        }
        item.bars.forEachIndexed { idx, b ->
            val mx = toX(b.midpoint.x)
            val my = toY(b.midpoint.y)
            canvas.drawCircle(mx, my, badgeR, pBadgeFill)
            canvas.drawCircle(mx, my, badgeR, if (b.isCurved) pBadgeCurveStroke else pBadgeStroke)
            canvas.drawText("${idx + 1}", mx, my + 2.2f, pBadgeNum)
        }

        // 3. Clean OUTER Overall Dimensions (Width bottom, Height left — completely clear of the frame!)
        val leftX = toX(minPt.x)
        val rightX = toX(maxPt.x)
        val topY = toY(maxPt.y)
        val botY = toY(minPt.y)
        val dimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MUTED; strokeWidth = 0.65f }
        val dimTxtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 6.8f
            color = COLOR_WOOD_DARK
            textAlign = Paint.Align.CENTER
        }

        // Bottom overall Width
        val wy = botY + 12f
        if (abs(rightX - leftX) > 12f) {
            canvas.drawLine(leftX, wy, rightX, wy, dimP)
            canvas.drawLine(leftX, wy - 3f, leftX, wy + 3f, dimP)
            canvas.drawLine(rightX, wy - 3f, rightX, wy + 3f, dimP)
            canvas.drawText("W: ${formatFeetInches(maxPt.x - minPt.x)}", (leftX + rightX) / 2f, wy + 9f, dimTxtP)
        }

        // Left overall Height
        val hx = leftX - 12f
        if (abs(botY - topY) > 12f) {
            canvas.drawLine(hx, topY, hx, botY, dimP)
            canvas.drawLine(hx - 3f, topY, hx + 3f, topY, dimP)
            canvas.drawLine(hx - 3f, botY, hx + 3f, botY, dimP)
            canvas.save()
            canvas.rotate(-90f, hx - 4.5f, (topY + botY) / 2f)
            canvas.drawText("H: ${formatFeetInches(maxPt.y - minPt.y)}", hx - 4.5f, (topY + botY) / 2f, dimTxtP)
            canvas.restore()
        }

        // Right-side clear vertical gaps between horizontal rails (placed OUTSIDE the drawing so zero hindrance!)
        val hYs = item.bars.filter { it.isHorizontal }.map { it.start.y }
            .sorted()
            .fold(mutableListOf<Double>()) { acc, yVal ->
                if (acc.none { abs(it - yVal) < 0.5 }) acc += yVal
                acc
            }
        if (hYs.size >= 2) {
            val gx = rightX + 12f
            val pGap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0284C7.toInt(); strokeWidth = 0.65f }
            val pGapTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 6.0f
                color = 0xFF0284C7.toInt()
                textAlign = Paint.Align.LEFT
            }
            for (i in 0 until hYs.size - 1) {
                val yLow = toY(hYs[i])
                val yHigh = toY(hYs[i + 1])
                if (abs(yLow - yHigh) < 12f) continue
                canvas.drawLine(gx, yHigh, gx, yLow, pGap)
                canvas.drawLine(gx - 2.5f, yHigh, gx + 2.5f, yHigh, pGap)
                canvas.drawLine(gx - 2.5f, yLow, gx + 2.5f, yLow, pGap)
                canvas.drawText(formatFeetInches(hYs[i + 1] - hYs[i]), gx + 4f, (yHigh + yLow) / 2f + 2f, pGapTxt)
            }
        }

        // 4. RIGHT HALF: Clean Cut List / Piece Schedule (exact length for every numbered line!)
        val listLeft = splitX + 10f
        val listRight = rect.right - 10f
        var ly = rect.top + headerH + 14f

        canvas.drawText(
            "CUT LIST (LINE NUMBER → LENGTH)",
            listLeft,
            ly,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 7.0f
                color = COLOR_MUTED
                letterSpacing = 0.03f
            }
        )
        ly += 5f
        canvas.drawLine(listLeft, ly, listRight, ly, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })
        ly += 11f

        val pRowNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 7.4f
            color = COLOR_WOOD_DARK
            textAlign = Paint.Align.CENTER
        }
        val pRowName = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 7.5f
            color = COLOR_INK
            textAlign = Paint.Align.LEFT
        }
        val pRowNote = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 6.3f
            color = COLOR_ACCENT
            textAlign = Paint.Align.LEFT
        }
        val pRowLen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 7.8f
            color = COLOR_WOOD_DARK
            textAlign = Paint.Align.RIGHT
        }

        val maxRows = min(item.bars.size, 14)
        for (idx in 0 until maxRows) {
            val b = item.bars[idx]
            val cyRow = ly - 2.3f
            // Tiny matching badge
            canvas.drawCircle(listLeft + 6f, cyRow, 5.2f, pBadgeFill)
            canvas.drawCircle(listLeft + 6f, cyRow, 5.2f, if (b.isCurved) pBadgeCurveStroke else pBadgeStroke)
            canvas.drawText("${idx + 1}", listLeft + 6f, cyRow + 2.1f, pRowNum)

            val note = if (b.isCurved) " (Rise ${formatFeetInches(abs(b.effectiveCurveHeightIn))})" else ""
            canvas.drawText(b.orientationName.take(20), listLeft + 16f, ly, pRowName)
            if (note.isNotEmpty()) {
                val nameW = pRowName.measureText(b.orientationName.take(20))
                canvas.drawText(note, listLeft + 16f + nameW, ly, pRowNote)
            }
            canvas.drawText(formatBarLength(b), listRight, ly, pRowLen)
            if (idx < maxRows - 1) {
                canvas.drawLine(listLeft, ly + 4f, listRight, ly + 4f, Paint().apply { color = 0xFFEDE4D7.toInt(); strokeWidth = 0.5f })
            }
            ly += 13.5f
        }
        if (item.bars.size > maxRows) {
            canvas.drawText("... +${item.bars.size - maxRows} more pieces", listLeft + 16f, ly, pRowNote)
        }

        // Bottom summary line inside right panel
        val totalLen = CadEngine.totalLengthInches(item.bars)
        val sumY = rect.bottom - 9f
        canvas.drawLine(listLeft, sumY - 10f, listRight, sumY - 10f, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })
        canvas.drawText(
            "Total: ${item.bars.size} pcs  •  Running Length: ${formatFeetInches(totalLen)}",
            listLeft,
            sumY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 7.2f
                color = COLOR_ACCENT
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
