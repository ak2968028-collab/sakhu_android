package com.sakhuwood.app.cad

import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.Point2D
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

object CadMath {

    /** Distance from point [p] to a [CadBar] (handles both straight and curved circular-arc bars). */
    fun projectOntoBar(p: Point2D, bar: CadBar): Pair<Point2D, Double> {
        if (!bar.isCurved) return projectOntoSegment(p, bar.start, bar.end)
        val pts = bar.samplePoints(28)
        var bestPt = pts.first()
        var bestDist = Double.POSITIVE_INFINITY
        for (i in 0 until pts.size - 1) {
            val (proj, d) = projectOntoSegment(p, pts[i], pts[i + 1])
            if (d < bestDist) {
                bestDist = d
                bestPt = proj
            }
        }
        return bestPt to bestDist
    }

    /** Distance from point [p] to line segment [a]-[b], plus the closest point on the segment. */
    fun projectOntoSegment(p: Point2D, a: Point2D, b: Point2D): Pair<Point2D, Double> {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val lenSq = abx * abx + aby * aby
        if (lenSq < 1e-9) return a to p.distanceTo(a)
        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0.0, 1.0)
        val proj = Point2D(a.x + abx * t, a.y + aby * t)
        return proj to p.distanceTo(proj)
    }

    /** True if point [p] lies on the interior (excluding endpoints) of segment [a]-[b] within [tol]. */
    fun isPointOnSegmentInterior(p: Point2D, a: Point2D, b: Point2D, tol: Double): Boolean {
        if (p.distanceTo(a) <= tol || p.distanceTo(b) <= tol) return false
        val (_, dist) = projectOntoSegment(p, a, b)
        return dist <= tol
    }

    /** Segment-segment intersection point (excluding shared endpoints). */
    fun segmentIntersection(a1: Point2D, a2: Point2D, b1: Point2D, b2: Point2D): Point2D? {
        val dax = a2.x - a1.x
        val day = a2.y - a1.y
        val dbx = b2.x - b1.x
        val dby = b2.y - b1.y
        val denom = dax * dby - day * dbx
        if (abs(denom) < 1e-7) return null

        val rx = b1.x - a1.x
        val ry = b1.y - a1.y
        val t = (rx * dby - ry * dbx) / denom
        val u = (rx * day - ry * dax) / denom
        if (t in 0.001..0.999 && u in 0.001..0.999) {
            return Point2D(a1.x + t * dax, a1.y + t * day)
        }
        return null
    }

    /** Snap scalar to nearest multiple of [step]. */
    fun snapToGrid(value: Double, step: Double): Double {
        if (step <= 0.0) return value
        return round(value / step) * step
    }

    /** Clean architectural ruler step (in real inches) given pixels-per-inch zoom factor. */
    fun chooseRulerStepInches(pxPerInch: Float): Int {
        val targetMinPx = 56f
        val candidates = intArrayOf(1, 2, 3, 6, 12, 18, 24, 36, 48, 60, 120)
        for (c in candidates) {
            if (c * pxPerInch >= targetMinPx) return c
        }
        return 120
    }

    /** Clean minor grid step (in real inches) given pixels-per-inch. */
    fun chooseMinorGridInches(preferredStep: Double, pxPerInch: Float): Double {
        if (preferredStep * pxPerInch >= 18f) return preferredStep
        val fallbacks = doubleArrayOf(3.0, 6.0, 12.0, 24.0)
        return fallbacks.firstOrNull { it >= preferredStep && it * pxPerInch >= 18f } ?: 24.0
    }

    /** Returns normalized unit vector from [a] to [b], or (1, 0) if degenerate. */
    fun unitVector(a: Point2D, b: Point2D): Point2D {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy)
        return if (len < 1e-9) Point2D(1.0, 0.0) else Point2D(dx / len, dy / len)
    }

    /** Compute bounding box of a list of points. */
    fun boundsOf(points: List<Point2D>): Triple<Point2D, Point2D, Boolean> {
        if (points.isEmpty()) return Triple(Point2D(0.0, 0.0), Point2D(48.0, 84.0), false)
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        for (p in points) {
            minX = min(minX, p.x)
            minY = min(minY, p.y)
            maxX = max(maxX, p.x)
            maxY = max(maxY, p.y)
        }
        return Triple(Point2D(minX, minY), Point2D(maxX, maxY), true)
    }

    /** Safe parse for feet/inches decimals. */
    fun parseDoubleOr(text: String, fallback: Double): Double =
        text.trim().toDoubleOrNull() ?: fallback
}
