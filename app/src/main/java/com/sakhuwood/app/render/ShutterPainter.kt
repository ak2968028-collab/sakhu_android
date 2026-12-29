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
    private const val SHINE = 0xCCFFFFFF.toInt()
    private const val DARK = 0xFF2B1B10.toInt()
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
