package com.sakhuwood.app.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.sakhuwood.app.cad.fittedSections
import com.sakhuwood.app.cad.findSections
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.model.formatFeetInches
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * True all-axis 3D renderer for wooden chaukhat frames and fitted palla/khidki shutters.
 * Uses depth-sorted solid timber faces + 3-point affine leaf mapping so it works identically
 * on Compose Canvas (interactive orbit) and Android PdfDocument Canvas (crisp vector PDF).
 */
object Frame3DRenderer {
    private data class V3(val x: Double, val y: Double, val z: Double) {
        operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
        operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
        operator fun times(k: Double) = V3(x * k, y * k, z * k)
        fun dot(o: V3) = x * o.x + y * o.y + z * o.z
        fun cross(o: V3) = V3(
            y * o.z - z * o.y,
            z * o.x - x * o.z,
            x * o.y - y * o.x,
        )
        fun normalized(): V3 {
            val l = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6)
            return V3(x / l, y / l, z / l)
        }
    }

    private data class P2(val x: Float, val y: Float, val depth: Double)

    private class DrawItem(val depth: Double, val draw: () -> Unit)

    private const val EDGE_COLOR = 0xFF3E2210.toInt()
    private val LIGHT_DIR = V3(-0.38, 0.56, 0.74).normalized()

    private fun shadeWood(normal: V3, baseR: Int = 172, baseG: Int = 109, baseB: Int = 56): Int {
        val d = abs(normal.dot(LIGHT_DIR))
        val f = 0.52 + 0.56 * d
        return Color.rgb(
            (baseR * f).toInt().coerceIn(30, 245),
            (baseG * f).toInt().coerceIn(22, 225),
            (baseB * f).toInt().coerceIn(14, 195),
        )
    }

    /**
     * Renders the frame + shutters rotated by [yawDeg] (around vertical Y axis) and [pitchDeg]
     * (around horizontal X axis). Returns each detected opening's 2D centre keyed by 1-based
     * opening index so callers can draw badges or hit-test taps directly on openings.
     */
    fun render(
        c: Canvas,
        area: RectF,
        bars: List<CadBar>,
        fills: List<SectionFill>,
        face: Double,
        depth: Double,
        yawDeg: Float = -28f,
        pitchDeg: Float = 16f,
        swingDeg: Float = 32f,
        zoom: Float = 1f,
        showDimensions: Boolean = false,
        showOpeningBadges: Boolean = false,
        highlightOpening: Int? = null,
    ): Map<Int, Pair<Float, Float>> {
        if (bars.isEmpty()) return emptyMap()
        val half = face / 2.0
        val halfZ = depth / 2.0

        val pts = bars.flatMap { it.geometryPoints }
        val minX = pts.minOf { it.x } - half
        val maxX = pts.maxOf { it.x } + half
        val minY = pts.minOf { it.y } - half
        val maxY = pts.maxOf { it.y } + half
        val cx = (minX + maxX) / 2.0
        val cy = (minY + maxY) / 2.0

        val yaw = Math.toRadians(yawDeg.toDouble())
        val pitch = Math.toRadians(pitchDeg.toDouble())
        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        fun rot(v: V3): V3 {
            val dx = v.x - cx
            val dy = v.y - cy
            val dz = v.z
            // Rotate around Y (yaw)
            val rx = dx * cosY + dz * sinY
            val rz1 = -dx * sinY + dz * cosY
            // Rotate around X (pitch)
            val ry = dy * cosP - rz1 * sinP
            val rz = dy * sinP + rz1 * cosP
            return V3(rx, ry, rz)
        }

        fun rotVec(v: V3): V3 {
            val rx = v.x * cosY + v.z * sinY
            val rz1 = -v.x * sinY + v.z * cosY
            val ry = v.y * cosP - rz1 * sinP
            val rz = v.y * sinP + rz1 * cosP
            return V3(rx, ry, rz)
        }

        // Compute scale using frame bounding box + depth + open leaf swing margin
        val spanW = max(12.0, maxX - minX)
        val spanH = max(12.0, maxY - minY)
        val diag = sqrt(spanW * spanW + spanH * spanH + depth * depth)
        val pad = if (showDimensions) 0.72f else 0.80f
        val baseScale = min(area.width(), area.height()) * pad / diag.toFloat()
        val scale = (baseScale * zoom.coerceIn(0.45f, 3.2f)).coerceAtLeast(0.1f)
        val ocx = area.centerX()
        val ocy = area.centerY()

        fun proj(v: V3): P2 {
            val r = rot(v)
            return P2(
                x = ocx + (r.x * scale).toFloat(),
                y = ocy - (r.y * scale).toFloat(),
                depth = r.z,
            )
        }

        val items = mutableListOf<DrawItem>()
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = EDGE_COLOR
            strokeWidth = max(0.55f, scale * 0.22f).coerceAtMost(1.4f)
            strokeJoin = Paint.Join.ROUND
        }

        fun addQuad(a: V3, b: V3, c3: V3, d: V3, color: Int, outline: Boolean = true) {
            val pa = proj(a)
            val pb = proj(b)
            val pc = proj(c3)
            val pd = proj(d)
            val avgZ = (pa.depth + pb.depth + pc.depth + pd.depth) / 4.0
            items += DrawItem(avgZ) {
                val path = Path().apply {
                    moveTo(pa.x, pa.y)
                    lineTo(pb.x, pb.y)
                    lineTo(pc.x, pc.y)
                    lineTo(pd.x, pd.y)
                    close()
                }
                fillPaint.color = color
                c.drawPath(path, fillPaint)
                if (outline) c.drawPath(path, edgePaint)
            }
        }

        // Solid extruded timber prism along each bar (straight or curved)
        for (bar in bars) {
            val sampled = bar.samplePoints(if (bar.isCurved) 24 else 2)
            val ringA = mutableListOf<V3>()
            val ringB = mutableListOf<V3>()
            for (i in sampled.indices) {
                val pPrev = sampled[max(0, i - 1)]
                val pNext = sampled[min(sampled.lastIndex, i + 1)]
                val dx = pNext.x - pPrev.x
                val dy = pNext.y - pPrev.y
                val len = hypot(dx, dy).coerceAtLeast(1e-4)
                val ux = dx / len
                val uy = dy / len
                // Square bar ends so straight corners meet cleanly
                val ext = if (!bar.isCurved) {
                    if (i == 0) -half else if (i == sampled.lastIndex) half else 0.0
                } else 0.0
                val px = sampled[i].x + ux * ext
                val py = sampled[i].y + uy * ext
                ringA += V3(px - uy * half, py + ux * half, 0.0)
                ringB += V3(px + uy * half, py - ux * half, 0.0)
            }

            val zFront = V3(0.0, 0.0, halfZ)
            val zBack = V3(0.0, 0.0, -halfZ)
            for (i in 0 until sampled.size - 1) {
                val a0 = ringA[i]
                val a1 = ringA[i + 1]
                val b0 = ringB[i]
                val b1 = ringB[i + 1]

                // Front (+Z) & Back (-Z) faces
                addQuad(a0 + zFront, a1 + zFront, b1 + zFront, b0 + zFront, shadeWood(rotVec(V3(0.0, 0.0, 1.0)), 178, 114, 59), !bar.isCurved)
                addQuad(a0 + zBack, a1 + zBack, b1 + zBack, b0 + zBack, shadeWood(rotVec(V3(0.0, 0.0, -1.0)), 162, 102, 52), !bar.isCurved)

                // Outer edge faces A and B
                val t = (a1 - a0).normalized()
                val nA = V3(-t.y, t.x, 0.0)
                val sideColA = shadeWood(rotVec(nA), 152, 95, 48)
                val sideColB = shadeWood(rotVec(nA * -1.0), 140, 86, 42)
                addQuad(a0 + zFront, a1 + zFront, a1 + zBack, a0 + zBack, sideColA, !bar.isCurved)
                addQuad(b0 + zFront, b1 + zFront, b1 + zBack, b0 + zBack, sideColB, !bar.isCurved)
            }
            // Start & End caps
            val capStartDir = (sampled.first() - sampled[1]).let { V3(it.x, it.y, 0.0).normalized() }
            val capEndDir = (sampled.last() - sampled[sampled.size - 2]).let { V3(it.x, it.y, 0.0).normalized() }
            addQuad(ringA.first() + zFront, ringB.first() + zFront, ringB.first() + zBack, ringA.first() + zBack, shadeWood(rotVec(capStartDir), 130, 79, 38))
            addQuad(ringA.last() + zFront, ringB.last() + zFront, ringB.last() + zBack, ringA.last() + zBack, shadeWood(rotVec(capEndDir), 130, 79, 38))

            // Draw clean dark outline around curved arch front/back profiles
            if (bar.isCurved) {
                val pFA = ringA.map { proj(it + zFront) }
                val pFB = ringB.map { proj(it + zFront) }
                val avgZ = (pFA.first().depth + pFA[pFA.size / 2].depth + pFA.last().depth) / 3.0 + 0.01
                items += DrawItem(avgZ) {
                    val pathA = Path().apply { pFA.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
                    val pathB = Path().apply { pFB.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
                    c.drawPath(pathA, edgePaint)
                    c.drawPath(pathB, edgePaint)
                }
            }
        }

        // Fitted Palla / Khidki leaves swung open toward +Z using exact 3-point affine mapping
        val swingRad = Math.toRadians(swingDeg.toDouble().coerceIn(0.0, 95.0))
        val cosS = cos(swingRad)
        val sinS = sin(swingRad)
        val leafThick = 1.4

        fittedSections(bars, fills).forEach { (_, sec, f) ->
            val l = sec.minX + half
            val r = sec.maxX - half
            val t = sec.maxY - half
            val b = sec.minY + half
            val n = f.leaves.coerceIn(1, 2)
            val leafW = (r - l) / n
            val leafH = (t - b).coerceAtLeast(1.0)
            for (i in 0 until n) {
                val hingeLeft = i == 0
                val hingeX = if (hingeLeft) l else r
                val hingeZ = 0.0
                // Free edge swings forward (+Z) out of the frame opening
                val dir = if (hingeLeft) {
                    V3(cosS, 0.0, sinS)
                } else {
                    V3(-cosS, 0.0, sinS)
                }
                val normal = if (hingeLeft) V3(-sinS, 0.0, cosS) else V3(sinS, 0.0, cosS)
                val thickOff = normal * -leafThick

                val p0 = V3(hingeX, t, hingeZ) // top-hinge
                val p1 = p0 + dir * leafW       // top-free
                val p2 = V3(hingeX, b, hingeZ) // bottom-hinge
                val p3 = p2 + dir * leafW       // bottom-free

                // Thickness edge faces
                val slabCol = shadeWood(rotVec(dir), 115, 68, 32)
                addQuad(p1, p1 + thickOff, p3 + thickOff, p3, slabCol)
                addQuad(p0, p0 + thickOff, p1 + thickOff, p1, shadeWood(rotVec(V3(0.0, 1.0, 0.0)), 145, 92, 46))
                addQuad(p2, p2 + thickOff, p3 + thickOff, p3, shadeWood(rotVec(V3(0.0, -1.0, 0.0)), 100, 60, 28))

                // Draw shutter artwork onto front face (or back face depending on which turns toward viewer)
                val frontFacing = rotVec(normal).z >= 0
                val faceOff = if (frontFacing) V3(0.0, 0.0, 0.0) else thickOff
                val sTopLeft = if (hingeLeft) p0 + faceOff else p1 + faceOff
                val sTopRight = if (hingeLeft) p1 + faceOff else p0 + faceOff
                val sBotLeft = if (hingeLeft) p2 + faceOff else p3 + faceOff

                val q0 = proj(sTopLeft)
                val q1 = proj(sTopRight)
                val q2 = proj(sBotLeft)
                val avgZ = (q0.depth + q1.depth + q2.depth + proj(sBotLeft + (sTopRight - sTopLeft)).depth) / 4.0 + 0.02

                val wPx = leafW.toFloat() * scale
                val hPx = leafH.toFloat() * scale
                items += DrawItem(avgZ) {
                    val m = Matrix()
                    m.setValues(
                        floatArrayOf(
                            (q1.x - q0.x) / wPx.coerceAtLeast(1f),
                            (q2.x - q0.x) / hPx.coerceAtLeast(1f),
                            q0.x,
                            (q1.y - q0.y) / wPx.coerceAtLeast(1f),
                            (q2.y - q0.y) / hPx.coerceAtLeast(1f),
                            q0.y,
                            0f,
                            0f,
                            1f,
                        )
                    )
                    c.save()
                    c.concat(m)
                    ShutterPainter.leaf(c, RectF(0f, 0f, wPx, hPx), f.design, scale, hingeLeft = hingeLeft)
                    c.restore()
                }
            }
        }

        // Paint everything from back to front!
        items.sortBy { it.depth }
        items.forEach { it.draw() }

        // Optional member length labels right along each 3D timber bar (used in PDF)
        if (showDimensions) {
            val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = (scale * 2.4f).coerceIn(6.8f, 9.2f)
                color = 0xFF1D4E89.toInt()
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val halo = Paint(txt).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.8f
                strokeJoin = Paint.Join.ROUND
                color = Color.WHITE
            }
            val dimLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.65f
                color = 0xFF1D4E89.toInt()
            }
            val seen = mutableListOf<Pair<Float, Float>>()
            for (bar in bars) {
                val pStart = proj(V3(bar.start.x, bar.start.y, halfZ))
                val pEnd = proj(V3(bar.end.x, bar.end.y, halfZ))
                val midPt = bar.samplePoints(if (bar.isCurved) 20 else 2).let { it[it.size / 2] }
                val pm = proj(V3(midPt.x, midPt.y, halfZ + 0.5))
                // Skip if another label is already right here
                if (seen.any { hypot(it.first - pm.x, it.second - pm.y) < 18f }) continue
                seen += pm.x to pm.y
                var angle = Math.toDegrees(atan2((pEnd.y - pStart.y).toDouble(), (pEnd.x - pStart.x).toDouble())).toFloat()
                if (angle > 90f) angle -= 180f
                if (angle < -90f) angle += 180f
                val label = formatFeetInches(bar.lengthIn)
                c.save()
                c.rotate(angle, pm.x, pm.y)
                val baseY = pm.y + txt.textSize * 0.32f
                c.drawText(label, pm.x, baseY, halo)
                c.drawText(label, pm.x, baseY, txt)
                c.restore()
            }
            // Overall Width & Height callouts along outer front edges
            val bl = proj(V3(minX, minY, halfZ))
            val br = proj(V3(maxX, minY, halfZ))
            val tl = proj(V3(minX, maxY, halfZ))
            val wOff = 14f
            c.drawLine(bl.x, bl.y + wOff, br.x, br.y + wOff, dimLine)
            c.drawText("W ${formatFeetInches(maxX - minX)}", (bl.x + br.x) / 2f, max(bl.y, br.y) + wOff + 10f, halo)
            c.drawText("W ${formatFeetInches(maxX - minX)}", (bl.x + br.x) / 2f, max(bl.y, br.y) + wOff + 10f, txt)
            val hOff = 18f
            c.drawLine(bl.x - hOff, bl.y, tl.x - hOff, tl.y, dimLine)
            val hx = min(bl.x, tl.x) - hOff - 6f
            val hy = (bl.y + tl.y) / 2f
            c.save()
            c.rotate(-90f, hx, hy)
            c.drawText("H ${formatFeetInches(maxY - minY)}", hx, hy + txt.textSize * 0.32f, halo)
            c.drawText("H ${formatFeetInches(maxY - minY)}", hx, hy + txt.textSize * 0.32f, txt)
            c.restore()
        }

        // Compute opening centers and draw optional clickable numbered badges
        val centres = findSections(bars).mapIndexed { i, sec ->
            val p = proj(V3(sec.centreX, sec.centreY, halfZ * 0.25))
            (i + 1) to (p.x to p.y)
        }.toMap()

        if (showOpeningBadges) {
            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = (area.height() * 0.045f).coerceIn(10f, 16f)
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            val bg = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                color = 0xFF3E2210.toInt()
            }
            centres.forEach { (num, at) ->
                val active = highlightOpening == num
                val radius = badgeText.textSize * 0.85f
                bg.color = if (active) 0xFFA64B1E.toInt() else 0xEEFFFFFF.toInt()
                c.drawCircle(at.first, at.second, radius, bg)
                if (!active) c.drawCircle(at.first, at.second, radius, stroke)
                badgeText.color = if (active) Color.WHITE else 0xFF3E2210.toInt()
                c.drawText("$num", at.first, at.second + badgeText.textSize * 0.35f, badgeText)
            }
        }
        return centres
    }
}
