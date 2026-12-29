package com.sakhuwood.app.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.sakhuwood.app.cad.fittedSections
import com.sakhuwood.app.cad.findSections
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.model.ShutterDesign
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The one place shutters are drawn, so the drawing screen, the design thumbnails and the PDF
 * always show the same thing. [unit] is the size of one inch in canvas units.
 */
object ShutterPainter {
    private const val WOOD = 0xFFA86B38.toInt()
    private const val PANEL = 0xFFC08550.toInt()
    private const val EDGE = 0xFF4A2A14.toInt()
    private const val GLASS = 0xFFCBE3EF.toInt()
    private const val FLUTED = 0xFFD9ECF2.toInt()
    private const val SHINE = 0xCCFFFFFF.toInt()
    private const val DARK = 0xFF2B1B10.toInt()
    private const val GOLD = 0xFFD4A054.toInt()
    private const val METAL = 0xFF5F6670.toInt()

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun line(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = color
        strokeWidth = width
    }

    private fun box(c: Canvas, r: RectF, color: Int, unit: Float) {
        c.drawRect(r, fill(color))
        c.drawRect(r, line(EDGE, max(0.6f, unit * 0.3f)))
    }

    /** One leaf filling [r]. */
    fun leaf(c: Canvas, r: RectF, design: ShutterDesign, unit: Float, hingeLeft: Boolean = true) {
        box(c, r, WOOD, unit)
        // Stiles and rails: 3", but never more than a sixth of the leaf.
        val rail = min(3f * unit, min(r.width(), r.height()) / 6f)
        val inner = RectF(r.left + rail, r.top + rail, r.right - rail, r.bottom - rail)
        if (inner.width() <= 0f || inner.height() <= 0f) return

        fun cells(area: RectF, cols: Int, rows: Int, draw: (RectF) -> Unit) {
            val w = (area.width() - rail * (cols - 1)) / cols
            val h = (area.height() - rail * (rows - 1)) / rows
            for (i in 0 until cols) for (j in 0 until rows) {
                val x = area.left + i * (w + rail)
                val y = area.top + j * (h + rail)
                draw(RectF(x, y, x + w, y + h))
            }
        }
        fun panel(a: RectF) {
            box(c, a, PANEL, unit)
            val inset = min(rail * 0.7f, min(a.width(), a.height()) / 4f)
            c.drawRect(a.left + inset, a.top + inset, a.right - inset, a.bottom - inset, line(EDGE, max(0.5f, unit * 0.2f)))
        }
        fun glass(a: RectF) {
            box(c, a, GLASS, unit)
            c.drawLine(a.left + a.width() * 0.18f, a.top + a.height() * 0.45f, a.left + a.width() * 0.55f, a.top + a.height() * 0.12f, line(SHINE, max(1f, unit * 0.7f)))
        }
        fun louvres(a: RectF) {
            box(c, a, DARK, unit)
            val step = max(3f, 3f * unit)
            var y = a.top + step * 0.15f
            while (y < a.bottom - step * 0.3f) {
                c.drawRect(a.left, y, a.right, min(a.bottom, y + step * 0.65f), fill(PANEL))
                y += step
            }
        }

        when (design) {
            ShutterDesign.PALLA_PLAIN -> {
                var x = inner.left
                while (x < inner.right) {
                    c.drawLine(x, inner.top, x, inner.bottom, line(EDGE, max(0.5f, unit * 0.15f)))
                    x += max(4f, inner.width() / 5f)
                }
            }
            ShutterDesign.PALLA_2_PANEL -> cells(inner, 1, 2, ::panel)
            ShutterDesign.PALLA_3_PANEL -> cells(inner, 1, 3, ::panel)
            ShutterDesign.PALLA_4_PANEL -> cells(inner, 2, 2, ::panel)
            ShutterDesign.PALLA_6_PANEL -> cells(inner, 2, 3, ::panel)
            ShutterDesign.PALLA_HALF_GLASS -> {
                val mid = inner.centerY()
                glass(RectF(inner.left, inner.top, inner.right, mid - rail / 2))
                panel(RectF(inner.left, mid + rail / 2, inner.right, inner.bottom))
            }
            ShutterDesign.PALLA_LOUVRE, ShutterDesign.KHIDKI_LOUVRE -> louvres(inner)
            ShutterDesign.PALLA_ARCH_PANEL -> {
                val topH = inner.height() * 0.62f
                val topArea = RectF(inner.left, inner.top, inner.right, inner.top + topH - rail * 0.4f)
                val botArea = RectF(inner.left, topArea.bottom + rail * 0.8f, inner.right, inner.bottom)
                // Raised arch-top panel inspired by classic Sagwan main doors.
                box(c, topArea, PANEL, unit)
                val archPath = Path().apply {
                    val pad = min(rail * 0.55f, topArea.width() * 0.12f)
                    val al = topArea.left + pad
                    val ar = topArea.right - pad
                    val ab = topArea.bottom - pad
                    val rArc = (ar - al) / 2f
                    val spring = (topArea.top + pad + rArc).coerceAtMost(ab)
                    moveTo(al, ab)
                    lineTo(al, spring)
                    arcTo(RectF(al, topArea.top + pad, ar, topArea.top + pad + rArc * 2f), 180f, 180f, false)
                    lineTo(ar, ab)
                    close()
                }
                c.drawPath(archPath, fill(WOOD))
                c.drawPath(archPath, line(GOLD, max(0.8f, unit * 0.35f)))
                panel(botArea)
            }
            ShutterDesign.PALLA_CNC_MANDALA -> {
                panel(inner)
                val cx = inner.centerX()
                val cy = inner.centerY()
                val outerR = min(inner.width(), inner.height()) * 0.36f
                c.drawCircle(cx, cy, outerR, fill(DARK))
                c.drawCircle(cx, cy, outerR * 0.92f, line(GOLD, max(0.8f, unit * 0.38f)))
                c.drawCircle(cx, cy, outerR * 0.56f, line(GOLD, max(0.6f, unit * 0.25f)))
                c.drawCircle(cx, cy, outerR * 0.2f, fill(GOLD))
                val spoke = line(GOLD, max(0.6f, unit * 0.28f))
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    c.drawLine(
                        cx + (cos(ang) * outerR * 0.24f).toFloat(),
                        cy + (sin(ang) * outerR * 0.24f).toFloat(),
                        cx + (cos(ang) * outerR * 0.88f).toFloat(),
                        cy + (sin(ang) * outerR * 0.88f).toFloat(),
                        spoke,
                    )
                }
            }
            ShutterDesign.PALLA_CNC_JAALI -> {
                val mid = inner.top + inner.height() * 0.54f
                val top = RectF(inner.left, inner.top, inner.right, mid - rail * 0.4f)
                val bot = RectF(inner.left, mid + rail * 0.4f, inner.right, inner.bottom)
                box(c, top, DARK, unit)
                val step = max(5f, 4.2f * unit)
                val wire = line(GOLD, max(0.9f, unit * 0.45f))
                c.save()
                c.clipRect(top)
                var d = -top.height()
                while (d < top.width()) {
                    c.drawLine(top.left + d, top.top, top.left + d + top.height(), top.bottom, wire)
                    c.drawLine(top.left + d, top.bottom, top.left + d + top.height(), top.top, wire)
                    d += step
                }
                c.restore()
                panel(bot)
            }
            ShutterDesign.PALLA_SLAT_MODERN -> {
                box(c, inner, PANEL, unit)
                val slatLine = line(DARK, max(0.7f, unit * 0.25f))
                val slatCount = 5
                for (i in 1 until slatCount) {
                    val sx = inner.left + inner.width() * i / slatCount
                    c.drawLine(sx, inner.top, sx, inner.bottom, slatLine)
                }
                // Horizontal brushed-brass inlay strips for Indo-Modern look.
                val inlay = line(GOLD, max(1f, unit * 0.45f))
                c.drawLine(inner.left, inner.top + inner.height() * 0.28f, inner.right, inner.top + inner.height() * 0.28f, inlay)
                c.drawLine(inner.left, inner.top + inner.height() * 0.72f, inner.right, inner.top + inner.height() * 0.72f, inlay)
            }
            ShutterDesign.KHIDKI_GLASS -> glass(inner)
            ShutterDesign.KHIDKI_GRID -> cells(inner, 2, 3, ::glass)
            ShutterDesign.KHIDKI_JALI -> {
                box(c, inner, DARK, unit)
                val step = max(4f, 3.5f * unit)
                val wire = line(PANEL, max(1f, unit * 0.6f))
                c.save()
                c.clipRect(inner)
                var d = -inner.height()
                while (d < inner.width()) {
                    c.drawLine(inner.left + d, inner.top, inner.left + d + inner.height(), inner.bottom, wire)
                    c.drawLine(inner.left + d, inner.bottom, inner.left + d + inner.height(), inner.top, wire)
                    d += step
                }
                c.restore()
            }
            ShutterDesign.KHIDKI_BARS -> {
                glass(inner)
                val n = max(2, (inner.width() / max(1f, 4f * unit)).toInt())
                for (i in 1 until n) {
                    val x = inner.left + inner.width() * i / n
                    c.drawLine(x, inner.top, x, inner.bottom, line(METAL, max(1f, unit * 0.6f)))
                }
            }
            ShutterDesign.KHIDKI_CASEMENT_MESH -> {
                val mid = inner.centerY()
                val top = RectF(inner.left, inner.top, inner.right, mid - rail * 0.35f)
                val bot = RectF(inner.left, mid + rail * 0.35f, inner.right, inner.bottom)
                glass(top)
                box(c, bot, DARK, unit)
                val step = max(3.5f, 3f * unit)
                val mesh = line(PANEL, max(0.7f, unit * 0.35f))
                c.save()
                c.clipRect(bot)
                var d = -bot.height()
                while (d < bot.width()) {
                    c.drawLine(bot.left + d, bot.top, bot.left + d + bot.height(), bot.bottom, mesh)
                    c.drawLine(bot.left + d, bot.bottom, bot.left + d + bot.height(), bot.top, mesh)
                    d += step
                }
                c.restore()
            }
            ShutterDesign.KHIDKI_ARCH_FANLIGHT -> {
                glass(inner)
                val cx = inner.centerX()
                val cy = inner.bottom
                val rad = min(inner.width() * 0.48f, inner.height() * 0.9f)
                val bar = line(WOOD, max(0.9f, unit * 0.45f))
                c.drawCircle(cx, cy, rad * 0.42f, bar)
                c.save()
                c.clipRect(inner)
                for (deg in listOf(30.0, 60.0, 90.0, 120.0, 150.0)) {
                    val a = Math.toRadians(deg)
                    c.drawLine(cx, cy, cx + (cos(a) * inner.width()).toFloat(), cy - (sin(a) * inner.height() * 1.2f).toFloat(), bar)
                }
                c.restore()
            }
            ShutterDesign.KHIDKI_FLUTED_GLASS -> {
                box(c, inner, FLUTED, unit)
                val rib = line(SHINE, max(0.8f, unit * 0.35f))
                val darkRib = line(0x44608090, max(0.5f, unit * 0.18f))
                val step = max(3f, 2.2f * unit)
                var x = inner.left + step * 0.5f
                while (x < inner.right) {
                    c.drawLine(x, inner.top, x, inner.bottom, rib)
                    c.drawLine(x + step * 0.35f, inner.top, x + step * 0.35f, inner.bottom, darkRib)
                    x += step
                }
            }
            ShutterDesign.KHIDKI_GRILL_ORNAMENT -> {
                glass(inner)
                val iron = line(METAL, max(0.9f, unit * 0.45f))
                val step = max(6f, 5.5f * unit)
                c.save()
                c.clipRect(inner)
                var d = -inner.height()
                while (d < inner.width()) {
                    c.drawLine(inner.left + d, inner.top, inner.left + d + inner.height(), inner.bottom, iron)
                    c.drawLine(inner.left + d, inner.bottom, inner.left + d + inner.height(), inner.top, iron)
                    d += step
                }
                c.restore()
                c.drawCircle(inner.centerX(), inner.centerY(), min(inner.width(), inner.height()) * 0.16f, iron)
            }
        }
        // Handle on the side away from the hinge.
        val hx = if (hingeLeft) r.right - rail / 2 else r.left + rail / 2
        c.drawCircle(hx, r.centerY(), max(1.2f, unit * 0.9f), fill(DARK))
    }

    /** All leaves of a shutter side by side inside [r]. */
    fun shutter(c: Canvas, r: RectF, design: ShutterDesign, leaves: Int, unit: Float) {
        val n = leaves.coerceIn(1, 2)
        val w = r.width() / n
        for (i in 0 until n) {
            leaf(c, RectF(r.left + i * w, r.top, r.left + (i + 1) * w, r.bottom), design, unit, hingeLeft = i == 0)
        }
    }

    /** Flat shutters for every fitted opening; [toX]/[toY] map world inches to the canvas. */
    fun front(
        c: Canvas,
        bars: List<CadBar>,
        fills: List<SectionFill>,
        face: Double,
        unit: Float,
        toX: (Double) -> Float,
        toY: (Double) -> Float,
    ) {
        fittedSections(bars, fills).forEach { (_, s, f) ->
            val h = face / 2
            shutter(c, RectF(toX(s.minX + h), toY(s.maxY - h), toX(s.maxX - h), toY(s.minY + h)), f.design, f.leaves, unit)
        }
    }

    // ---------------- 3D (oblique) view ----------------

    private const val SIDE_X = 0.5f
    private const val SIDE_Y = 0.35f
    private const val SWING_DEGREES = 32.0

    /**
     * Draws the frame as solid timber [depth] deep with its shutters swung partly open, fitted
     * inside [area]. Returns where each opening's centre landed, keyed by opening number.
     */
    fun view3d(
        c: Canvas,
        area: RectF,
        bars: List<CadBar>,
        fills: List<SectionFill>,
        face: Double,
        depth: Double,
    ): Map<Int, Pair<Float, Float>> {
        if (bars.isEmpty()) return emptyMap()
        val pts = bars.flatMap { it.geometryPoints }
        val minX = pts.minOf { it.x } - face / 2
        val maxX = pts.maxOf { it.x } + face / 2
        val minY = pts.minOf { it.y } - face / 2
        val maxY = pts.maxOf { it.y } + face / 2
        // Room for the extrusion (up and right) and for leaves swinging out (down and left).
        val swing = findSections(bars).maxOfOrNull { it.width } ?: 0.0
        val reach = swing * sin(Math.toRadians(SWING_DEGREES))
        val totalW = (maxX - minX) + depth * SIDE_X + reach * SIDE_X
        val totalH = (maxY - minY) + depth * SIDE_Y + reach * SIDE_Y
        val s = min(area.width() / totalW.toFloat(), area.height() / totalH.toFloat())
        val left = area.centerX() - (totalW * s).toFloat() / 2 + (reach * SIDE_X * s).toFloat()
        val top = area.centerY() - (totalH * s).toFloat() / 2 + (depth * SIDE_Y * s).toFloat()
        fun toX(x: Double) = left + ((x - minX) * s).toFloat()
        fun toY(y: Double) = top + ((maxY - y) * s).toFloat()
        val dx = (depth * SIDE_X * s).toFloat()
        val dy = -(depth * SIDE_Y * s).toFloat()

        // Each member is a band of screen points: its two long edges plus end caps.
        val half = (face / 2 * s).toFloat()
        val outlines = bars.map { bar ->
            val p = bar.samplePoints(if (bar.isCurved) 36 else 2).map { toX(it.x) to toY(it.y) }
            val a = mutableListOf<Pair<Float, Float>>()
            val b = mutableListOf<Pair<Float, Float>>()
            p.indices.forEach { i ->
                val from = p[max(0, i - 1)]
                val to = p[min(p.lastIndex, i + 1)]
                val len = kotlin.math.hypot(to.first - from.first, to.second - from.second).coerceAtLeast(0.001f)
                val ux = (to.first - from.first) / len
                val uy = (to.second - from.second) / len
                // Square the ends so members meet in full corners.
                val ext = if (i == 0) -half else if (i == p.lastIndex) half else 0f
                val x = p[i].first + ux * ext
                val y = p[i].second + uy * ext
                a += (x - uy * half) to (y + ux * half)
                b += (x + uy * half) to (y - ux * half)
            }
            a + b.reversed()
        }

        fun polygon(points: List<Pair<Float, Float>>, color: Int) {
            val path = Path()
            points.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            path.close()
            c.drawPath(path, fill(color))
            c.drawPath(path, line(EDGE, 0.5f))
        }

        outlines.forEach { ring ->
            val cx = ring.map { it.first }.average().toFloat()
            val cy = ring.map { it.second }.average().toFloat()
            ring.indices.forEach { i ->
                val p = ring[i]
                val q = ring[(i + 1) % ring.size]
                var nx = q.second - p.second
                var ny = p.first - q.first
                if (nx * ((p.first + q.first) / 2 - cx) + ny * ((p.second + q.second) / 2 - cy) < 0) {
                    nx = -nx
                    ny = -ny
                }
                // Only faces turned toward the viewer's side (up or right) are visible.
                if (nx * dx + ny * dy > 0) {
                    val color = if (kotlin.math.abs(ny) > kotlin.math.abs(nx)) 0xFFD09A63.toInt() else 0xFF6E421F.toInt()
                    polygon(listOf(p, q, (q.first + dx) to (q.second + dy), (p.first + dx) to (p.second + dy)), color)
                }
            }
        }
        outlines.forEach { polygon(it, 0xFF96592C.toInt()) }

        val a = Math.toRadians(SWING_DEGREES)
        val cosA = cos(a).toFloat()
        val sinA = sin(a).toFloat()
        val centres = findSections(bars).mapIndexed { i, sec -> (i + 1) to (toX(sec.centreX) to toY(sec.centreY)) }.toMap()
        fittedSections(bars, fills).forEach { (_, sec, f) ->
            val h = face / 2
            val l = toX(sec.minX + h)
            val r = toX(sec.maxX - h)
            val t = toY(sec.maxY - h)
            val b = toY(sec.minY + h)
            val n = f.leaves.coerceIn(1, 2)
            val w = (r - l) / n
            for (i in 0 until n) {
                val hingeLeft = i == 0
                // Affine map from flat leaf space (hinge at x = 0) to the swung-open position.
                val m = android.graphics.Matrix()
                val kx = if (hingeLeft) cosA - SIDE_X * sinA else cosA + SIDE_X * sinA
                val ky = if (hingeLeft) SIDE_Y * sinA else -SIDE_Y * sinA
                m.setValues(floatArrayOf(kx, 0f, if (hingeLeft) l else r, ky, 1f, t, 0f, 0f, 1f))
                c.save()
                c.concat(m)
                val rect = if (hingeLeft) RectF(0f, 0f, w, b - t) else RectF(-w, 0f, 0f, b - t)
                // A darker copy offset behind gives the leaf its thickness.
                c.drawRect(RectF(rect).apply { offset(1.4f * s, -0.9f * s) }, fill(EDGE))
                leaf(c, rect, f.design, s, hingeLeft)
                c.restore()
            }
        }
        return centres
    }
}
