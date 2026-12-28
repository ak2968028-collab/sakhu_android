package com.sakhuwood.app.cad

import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.ConnectivityInfo
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.JointKind
import com.sakhuwood.app.model.JointNode
import com.sakhuwood.app.model.OffsetDirection
import com.sakhuwood.app.model.Point2D
import com.sakhuwood.app.model.RectRegion
import com.sakhuwood.app.model.SnapResult
import com.sakhuwood.app.model.SnapType
import com.sakhuwood.app.model.SpacingGuide
import com.sakhuwood.app.model.TrackingGuide
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

data class TemplateSpec(
    val type: FrameTemplateType,
    val title: String,
    val widthIn: Double,
    val breadthIn: Double,
    val bars: List<CadBar>,
)

/**
 * Pure Kotlin AutoCAD-style real-scale 2D drafting engine.
 * All coordinates are REAL INCHES (12" = 1'-0"), origin (0,0) = bottom-left floor corner.
 */
object CadEngine {

    /** Tolerance (in real inches) for considering two bar endpoints connected. */
    const val JOINT_TOLERANCE_IN = 0.35

    /** Default real-scale carpentry templates. */
    fun templateSpec(type: FrameTemplateType, idPrefix: String = type.name.lowercase()): TemplateSpec {
        fun bar(
            idx: Int,
            x1: Double,
            y1: Double,
            x2: Double,
            y2: Double,
            label: String,
            curveHeightIn: Double = 0.0,
        ) = CadBar(
            id = "$idPrefix-$idx",
            start = Point2D(x1, y1),
            end = Point2D(x2, y2),
            label = label,
            curveHeightIn = curveHeightIn,
        )

        return when (type) {
            FrameTemplateType.BLANK -> TemplateSpec(type, "Custom Frame", 5.0, 3.0, emptyList())

            // Classic Indian U-Type Door Chaukhat: 3'-6" wide × 7'-0" tall (42" × 84")
            FrameTemplateType.U_DOOR -> TemplateSpec(
                type,
                "Wooden Door (U-Type)",
                5.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 84.0, "Left Jamb"),
                    bar(2, 0.0, 84.0, 42.0, 84.0, "Top Head"),
                    bar(3, 42.0, 84.0, 42.0, 0.0, "Right Jamb"),
                ),
            )

            // Full 4-side Door Box: 3'-6" × 7'-0"
            FrameTemplateType.DOOR_BOX -> TemplateSpec(
                type,
                "Full Door Frame",
                5.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 84.0, "Left Jamb"),
                    bar(2, 0.0, 84.0, 42.0, 84.0, "Top Head"),
                    bar(3, 42.0, 84.0, 42.0, 0.0, "Right Jamb"),
                    bar(4, 42.0, 0.0, 0.0, 0.0, "Bottom Sill"),
                ),
            )

            // Double Main Door: 5'-0" × 7'-0" with transom / center divider (60" × 84")
            FrameTemplateType.DOUBLE_DOOR -> TemplateSpec(
                type,
                "Main Double Door",
                6.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 84.0, "Left Jamb"),
                    bar(2, 0.0, 84.0, 60.0, 84.0, "Top Head"),
                    bar(3, 60.0, 84.0, 60.0, 0.0, "Right Jamb"),
                    bar(4, 30.0, 0.0, 30.0, 84.0, "Center Mullion"),
                ),
            )

            // Standard Window 1-Bar: 4'-0" × 4'-0" (48" × 48")
            FrameTemplateType.WINDOW_1BAR -> TemplateSpec(
                type,
                "Window (1-Bar)",
                4.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 48.0, "Left Side"),
                    bar(2, 0.0, 48.0, 48.0, 48.0, "Top Rail"),
                    bar(3, 48.0, 48.0, 48.0, 0.0, "Right Side"),
                    bar(4, 48.0, 0.0, 0.0, 0.0, "Bottom Sill"),
                    bar(5, 24.0, 0.0, 24.0, 48.0, "Center Bar"),
                ),
            )

            // Wide Window 2-Bar: 5'-0" × 4'-0" (60" × 48")
            FrameTemplateType.WINDOW_2BAR -> TemplateSpec(
                type,
                "Window (2-Bar)",
                4.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 48.0, "Left Side"),
                    bar(2, 0.0, 48.0, 60.0, 48.0, "Top Rail"),
                    bar(3, 60.0, 48.0, 60.0, 0.0, "Right Side"),
                    bar(4, 60.0, 0.0, 0.0, 0.0, "Bottom Sill"),
                    bar(5, 20.0, 0.0, 20.0, 48.0, "Mullion 1"),
                    bar(6, 40.0, 0.0, 40.0, 48.0, "Mullion 2"),
                ),
            )

            // Ventilator Cross Grid: 3'-0" × 2'-0" (36" × 24")
            FrameTemplateType.VENT_CROSS -> TemplateSpec(
                type,
                "Ventilator Grid",
                4.0,
                2.5,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 24.0, "Left Side"),
                    bar(2, 0.0, 24.0, 36.0, 24.0, "Top Rail"),
                    bar(3, 36.0, 24.0, 36.0, 0.0, "Right Side"),
                    bar(4, 36.0, 0.0, 0.0, 0.0, "Bottom Sill"),
                    bar(5, 18.0, 0.0, 18.0, 24.0, "Center Post"),
                    bar(6, 0.0, 12.0, 36.0, 12.0, "Middle Bar"),
                ),
            )

            // Arch Door Frame: 3'-6" × 7'-0" total (6'-0" straight jambs + 1'-0" gentle arch top)
            FrameTemplateType.ARCH_DOOR -> TemplateSpec(
                type,
                "Arch Door Frame",
                5.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 72.0, "Left Jamb"),
                    bar(2, 0.0, 72.0, 42.0, 72.0, "Top Arch", curveHeightIn = 12.0),
                    bar(3, 42.0, 72.0, 42.0, 0.0, "Right Jamb"),
                ),
            )

            // Half-Round Semicircle Top Door: 3'-6" × 7'-0" total (5'-3" jambs + 1'-9" semicircle arch)
            FrameTemplateType.HALF_ROUND_DOOR -> TemplateSpec(
                type,
                "Round Top Door",
                5.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 63.0, "Left Jamb"),
                    bar(2, 0.0, 63.0, 42.0, 63.0, "Round Arch", curveHeightIn = 21.0),
                    bar(3, 42.0, 63.0, 42.0, 0.0, "Right Jamb"),
                    bar(4, 0.0, 63.0, 42.0, 63.0, "Transom Rail"),
                ),
            )

            // Arch Window: 4'-0" × 4'-6" total (3'-6" sides + 1'-0" top arch + center mullion)
            FrameTemplateType.ARCH_WINDOW -> TemplateSpec(
                type,
                "Arch Window",
                4.0,
                3.0,
                listOf(
                    bar(1, 0.0, 0.0, 0.0, 42.0, "Left Side"),
                    bar(2, 0.0, 42.0, 48.0, 42.0, "Top Arch", curveHeightIn = 12.0),
                    bar(3, 48.0, 42.0, 48.0, 0.0, "Right Side"),
                    bar(4, 48.0, 0.0, 0.0, 0.0, "Bottom Sill"),
                    bar(5, 24.0, 0.0, 24.0, 54.0, "Center Bar"),
                ),
            )
        }
    }

    /**
     * AutoCAD-style Object Snap (OSNAP) + Object Snap Tracking (OTRACK) + Ortho/Polar + Real Grid Snap.
     */
    fun findSnap(
        rawWorld: Point2D,
        bars: List<CadBar>,
        pxPerInch: Float,
        anchor: Point2D? = null,
        osnapEnabled: Boolean = true,
        gridSnapEnabled: Boolean = true,
        gridStepIn: Double = 3.0,
        orthoLock: Boolean = true,
        excludeBarId: String? = null,
        snapRadiusDp: Float = 24f,
        density: Float = 2.75f,
    ): SnapResult {
        val snapRadiusIn = ((snapRadiusDp * density) / max(pxPerInch, 1f)).toDouble().coerceIn(0.8, 12.0)
        val filteredBars = if (excludeBarId == null) bars else bars.filterNot { it.id == excludeBarId }

        val trackingGuides = mutableListOf<TrackingGuide>()

        // 1. OSNAP: Endpoint (highest priority — guarantees clean corner connections)
        if (osnapEnabled && filteredBars.isNotEmpty()) {
            var bestPt: Point2D? = null
            var bestDist = snapRadiusIn
            var bestBarId: String? = null
            for (b in filteredBars) {
                for (pt in arrayOf(b.start, b.end)) {
                    if (anchor != null && pt.distanceTo(anchor) < 0.1) continue
                    val d = rawWorld.distanceTo(pt)
                    if (d < bestDist) {
                        bestDist = d
                        bestPt = pt
                        bestBarId = b.id
                    }
                }
            }
            if (bestPt != null) {
                return SnapResult(bestPt, SnapType.ENDPOINT, bestBarId, buildAlignmentGuides(bestPt, filteredBars))
            }

            // 2. OSNAP: Midpoint (perfect for center mullions / bars)
            bestPt = null
            bestDist = snapRadiusIn * 0.92
            bestBarId = null
            for (b in filteredBars) {
                val mid = b.midpoint
                if (anchor != null && mid.distanceTo(anchor) < 0.1) continue
                val d = rawWorld.distanceTo(mid)
                if (d < bestDist) {
                    bestDist = d
                    bestPt = mid
                    bestBarId = b.id
                }
            }
            if (bestPt != null) {
                return SnapResult(bestPt, SnapType.MIDPOINT, bestBarId, buildAlignmentGuides(bestPt, filteredBars))
            }

            // 3. OSNAP: Bar-bar Intersection
            bestPt = null
            bestDist = snapRadiusIn * 0.88
            for (i in filteredBars.indices) {
                for (j in i + 1 until filteredBars.size) {
                    val inter = CadMath.segmentIntersection(
                        filteredBars[i].start, filteredBars[i].end,
                        filteredBars[j].start, filteredBars[j].end,
                    ) ?: continue
                    if (anchor != null && inter.distanceTo(anchor) < 0.1) continue
                    val d = rawWorld.distanceTo(inter)
                    if (d < bestDist) {
                        bestDist = d
                        bestPt = inter
                    }
                }
            }
            if (bestPt != null) {
                return SnapResult(bestPt, SnapType.INTERSECTION, null, buildAlignmentGuides(bestPt, filteredBars))
            }

            // 4. OSNAP: Nearest point on bar interior (supports curves & T-Joint connections!)
            bestPt = null
            bestDist = snapRadiusIn * 0.72
            bestBarId = null
            for (b in filteredBars) {
                val (proj, d) = CadMath.projectOntoBar(rawWorld, b)
                if (anchor != null && proj.distanceTo(anchor) < 0.25) continue
                if (d < bestDist) {
                    // Snap projection along grid along the bar if convenient, else pure foot
                    val candidate = if (gridSnapEnabled && !b.isCurved) snapAlongBarIfClose(proj, b, gridStepIn, snapRadiusIn * 0.35) else proj
                    bestDist = d
                    bestPt = candidate
                    bestBarId = b.id
                }
            }
            if (bestPt != null) {
                return SnapResult(bestPt, SnapType.ON_BAR, bestBarId, buildAlignmentGuides(bestPt, filteredBars))
            }
        }

        // 5. Grid Snap + Ortho/Polar Lock + Object Snap Tracking (OTRACK)
        var candidate = if (gridSnapEnabled) {
            Point2D(
                CadMath.snapToGrid(rawWorld.x, gridStepIn),
                CadMath.snapToGrid(rawWorld.y, gridStepIn),
            )
        } else {
            rawWorld
        }

        if (anchor != null) {
            val dx = rawWorld.x - anchor.x
            val dy = rawWorld.y - anchor.y
            if (orthoLock) {
                candidate = if (abs(dx) >= abs(dy)) {
                    Point2D(candidate.x, anchor.y)
                } else {
                    Point2D(anchor.x, candidate.y)
                }
            } else {
                // Soft polar magnet at 0/45/90/135/180/225/270/315° (within 4°)
                val len = hypot(dx, dy)
                if (len > 1.0) {
                    val deg = atan2(dy, dx) * 180.0 / PI
                    val snappedDeg = round(deg / 45.0) * 45.0
                    if (abs(deg - snappedDeg) <= 4.0) {
                        val rad = snappedDeg * PI / 180.0
                        val snappedLen = if (gridSnapEnabled) CadMath.snapToGrid(len, gridStepIn) else len
                        candidate = Point2D(
                            anchor.x + cos(rad) * snappedLen,
                            anchor.y + sin(rad) * snappedLen,
                        )
                    }
                }
            }

            // OTRACK: align free axis directly with any existing vertex's X or Y!
            if (osnapEnabled && filteredBars.isNotEmpty()) {
                val trackTol = snapRadiusIn * 0.55
                val isHorizontalRun = abs(candidate.y - anchor.y) < 0.05
                val isVerticalRun = abs(candidate.x - anchor.x) < 0.05
                for (b in filteredBars) {
                    for (pt in arrayOf(b.start, b.end)) {
                        if (pt.distanceTo(anchor) < 0.25) continue
                        if (isHorizontalRun && abs(candidate.x - pt.x) <= trackTol) {
                            candidate = Point2D(pt.x, anchor.y)
                            trackingGuides += TrackingGuide(pt, candidate, "V")
                            break
                        }
                        if (isVerticalRun && abs(candidate.y - pt.y) <= trackTol) {
                            candidate = Point2D(anchor.x, pt.y)
                            trackingGuides += TrackingGuide(pt, candidate, "H")
                            break
                        }
                    }
                    if (trackingGuides.isNotEmpty()) break
                }
            }
        } else if (osnapEnabled && filteredBars.isNotEmpty()) {
            // Even before first click, show soft H/V alignment guides to existing vertices
            val alignTol = snapRadiusIn * 0.45
            for (b in filteredBars) {
                for (pt in arrayOf(b.start, b.end)) {
                    if (abs(candidate.x - pt.x) <= alignTol) {
                        candidate = Point2D(pt.x, candidate.y)
                        trackingGuides += TrackingGuide(pt, candidate, "V")
                    } else if (abs(candidate.y - pt.y) <= alignTol) {
                        candidate = Point2D(candidate.x, pt.y)
                        trackingGuides += TrackingGuide(pt, candidate, "H")
                    }
                }
            }
        }

        val snapType = if (gridSnapEnabled) SnapType.GRID else SnapType.NONE
        return SnapResult(candidate, snapType, null, trackingGuides.take(2))
    }

    private fun snapAlongBarIfClose(proj: Point2D, bar: CadBar, gridStep: Double, tol: Double): Point2D {
        if (bar.isHorizontal) {
            val sx = CadMath.snapToGrid(proj.x, gridStep)
            val minX = min(bar.start.x, bar.end.x)
            val maxX = max(bar.start.x, bar.end.x)
            if (sx in minX..maxX && abs(sx - proj.x) <= tol) return Point2D(sx, bar.start.y)
        } else if (bar.isVertical) {
            val sy = CadMath.snapToGrid(proj.y, gridStep)
            val minY = min(bar.start.y, bar.end.y)
            val maxY = max(bar.start.y, bar.end.y)
            if (sy in minY..maxY && abs(sy - proj.y) <= tol) return Point2D(bar.start.x, sy)
        }
        return proj
    }

    private fun buildAlignmentGuides(pt: Point2D, bars: List<CadBar>): List<TrackingGuide> {
        val guides = mutableListOf<TrackingGuide>()
        for (b in bars) {
            for (v in arrayOf(b.start, b.end)) {
                if (v.distanceTo(pt) < 0.25) continue
                if (abs(v.x - pt.x) < 0.15 && guides.none { it.axisLabel == "V" }) {
                    guides += TrackingGuide(v, pt, "V")
                } else if (abs(v.y - pt.y) < 0.15 && guides.none { it.axisLabel == "H" }) {
                    guides += TrackingGuide(v, pt, "H")
                }
            }
            if (guides.size >= 2) break
        }
        return guides
    }

    /**
     * Graph topology & joint analyzer.
     * Detects:
     * - OPEN endpoints (degree 1) -> Amber indicator
     * - CORNER joints (degree 2) -> Emerald indicator
     * - T-JUNCTION / CROSS joints (degree >= 3 or endpoint hitting bar interior) -> Teal double-ring indicator
     * - Enclosed rectangular frame panels (for subtle architectural shading)
     */
    fun analyzeConnectivity(bars: List<CadBar>): ConnectivityInfo {
        if (bars.isEmpty()) {
            return ConnectivityInfo(emptyList(), 0, 0, emptySet(), emptySet(), emptyList())
        }

        class Cluster(var sumX: Double, var sumY: Double, var count: Int) {
            val barIds = mutableSetOf<String>()
            var extraTeeCount = 0
            val point: Point2D get() = Point2D(sumX / count, sumY / count)
        }

        val clusters = mutableListOf<Cluster>()

        fun addVertex(pt: Point2D, barId: String): Int {
            for ((i, c) in clusters.withIndex()) {
                if (c.point.distanceTo(pt) <= JOINT_TOLERANCE_IN) {
                    c.sumX += pt.x
                    c.sumY += pt.y
                    c.count += 1
                    c.barIds += barId
                    return i
                }
            }
            val c = Cluster(pt.x, pt.y, 1)
            c.barIds += barId
            clusters += c
            return clusters.lastIndex
        }

        val startCluster = IntArray(bars.size)
        val endCluster = IntArray(bars.size)

        for ((i, b) in bars.withIndex()) {
            startCluster[i] = addVertex(b.start, b.id)
            endCluster[i] = addVertex(b.end, b.id)
        }

        // Detect T-junctions: an endpoint landing on the interior of another bar (straight or curved)
        for (c in clusters) {
            val p = c.point
            for (b in bars) {
                if (b.id in c.barIds) continue
                val onBar = if (b.isCurved) {
                    p.distanceTo(b.start) > JOINT_TOLERANCE_IN &&
                        p.distanceTo(b.end) > JOINT_TOLERANCE_IN &&
                        CadMath.projectOntoBar(p, b).second <= JOINT_TOLERANCE_IN
                } else {
                    CadMath.isPointOnSegmentInterior(p, b.start, b.end, JOINT_TOLERANCE_IN)
                }
                if (onBar) {
                    c.barIds += b.id
                    c.extraTeeCount += 1
                }
            }
        }

        val nodes = clusters.map { c ->
            val deg = c.barIds.size + c.extraTeeCount
            val kind = when {
                c.extraTeeCount > 0 || c.barIds.size >= 3 -> JointKind.JUNCTION
                c.barIds.size == 2 -> JointKind.CORNER
                else -> JointKind.OPEN
            }
            JointNode(c.point, deg, kind, c.barIds.toList())
        }

        val connectedStarts = mutableSetOf<String>()
        val connectedEnds = mutableSetOf<String>()
        for ((i, b) in bars.withIndex()) {
            if (nodes[startCluster[i]].kind != JointKind.OPEN) connectedStarts += b.id
            if (nodes[endCluster[i]].kind != JointKind.OPEN) connectedEnds += b.id
        }

        val connectedJointCount = nodes.count { it.kind != JointKind.OPEN }
        val openEndCount = nodes.count { it.kind == JointKind.OPEN }
        val closedRegions = detectClosedRectRegions(bars)

        return ConnectivityInfo(
            nodes = nodes,
            connectedJointCount = connectedJointCount,
            openEndCount = openEndCount,
            startConnectedBarIds = connectedStarts,
            endConnectedBarIds = connectedEnds,
            closedRegions = closedRegions,
        )
    }

    /** Detects clean closed rectangular panels formed by horizontal + vertical bars. */
    private fun detectClosedRectRegions(bars: List<CadBar>): List<RectRegion> {
        val hBars = bars.filter { it.isHorizontal }
        val vBars = bars.filter { it.isVertical }
        if (hBars.size < 2 || vBars.size < 2) return emptyList()

        val tol = JOINT_TOLERANCE_IN + 0.1
        val xs = vBars.map { it.start.x }.distinctBy { round(it * 2.0) }.sorted()
        val ys = hBars.map { it.start.y }.distinctBy { round(it * 2.0) }.sorted()
        if (xs.size < 2 || ys.size < 2) return emptyList()

        fun coveredH(y: Double, x1: Double, x2: Double): Boolean = hBars.any { b ->
            abs(b.start.y - y) <= tol &&
                min(b.start.x, b.end.x) <= x1 + tol &&
                max(b.start.x, b.end.x) >= x2 - tol
        }

        fun coveredV(x: Double, y1: Double, y2: Double): Boolean = vBars.any { b ->
            abs(b.start.x - x) <= tol &&
                min(b.start.y, b.end.y) <= y1 + tol &&
                max(b.start.y, b.end.y) >= y2 - tol
        }

        val regions = mutableListOf<RectRegion>()
        for (i in 0 until xs.size - 1) {
            val x1 = xs[i]
            val x2 = xs[i + 1]
            if (x2 - x1 < 2.0) continue
            for (j in 0 until ys.size - 1) {
                val y1 = ys[j]
                val y2 = ys[j + 1]
                if (y2 - y1 < 2.0) continue
                if (coveredH(y1, x1, x2) && coveredH(y2, x1, x2) &&
                    coveredV(x1, y1, y2) && coveredV(x2, y1, y2)
                ) {
                    regions += RectRegion(x1, y1, x2, y2)
                }
            }
        }
        return regions
    }

    /**
     * Hit-test the closest bar (straight or curved) to [worldPt] within screen-space tolerance [hitRadiusDp].
     */
    fun hitTestBar(
        worldPt: Point2D,
        bars: List<CadBar>,
        pxPerInch: Float,
        hitRadiusDp: Float = 22f,
        density: Float = 2.75f,
    ): CadBar? {
        val tol = ((hitRadiusDp * density) / max(pxPerInch, 1f)).toDouble().coerceIn(1.0, 10.0)
        var best: CadBar? = null
        var bestDist = tol
        for (b in bars.asReversed()) {
            val (_, d) = CadMath.projectOntoBar(worldPt, b)
            if (d <= bestDist) {
                bestDist = d
                best = b
            }
        }
        return best
    }

    /** True if cursor hits a selected bar's center curve/arch grip handle. */
    fun hitTestCurveGrip(
        worldPt: Point2D,
        bar: CadBar,
        pxPerInch: Float,
        gripRadiusDp: Float = 24f,
        density: Float = 2.75f,
    ): Boolean {
        val tol = ((gripRadiusDp * density) / max(pxPerInch, 1f)).toDouble().coerceIn(1.5, 12.0)
        return worldPt.distanceTo(bar.arcApex) <= tol
    }

    /** Computes signed curve height (sagitta in inches) from a dragged apex point, capped to a clean hemisphere. */
    fun curveHeightFromDragPoint(bar: CadBar, dragPt: Point2D, snapHalfInch: Boolean = true): Double {
        val mid = bar.chordMidpoint
        val n = bar.chordNormal
        val raw = (dragPt.x - mid.x) * n.x + (dragPt.y - mid.y) * n.y
        val maxBulge = bar.chordLengthIn / 2.0 // exact hemisphere / semicircle limit
        val clamped = raw.coerceIn(-maxBulge, maxBulge)
        val snapped = if (snapHalfInch) round(clamped * 2.0) / 2.0 else clamped
        val finalClamped = snapped.coerceIn(-maxBulge, maxBulge)
        return if (abs(finalClamped) < 0.75) 0.0 else finalClamped
    }

    /** Updates the signed curve/arch sagitta of a bar, clamped to a clean hemisphere (±chord/2). */
    fun setBarCurveHeight(bars: List<CadBar>, barId: String, curveHeightIn: Double): List<CadBar> {
        return bars.map { b ->
            if (b.id != barId) b
            else {
                val maxBulge = b.chordLengthIn / 2.0
                val clamped = curveHeightIn.coerceIn(-maxBulge, maxBulge)
                b.copy(curveHeightIn = if (abs(clamped) < 0.25) 0.0 else clamped)
            }
        }
    }

    /**
     * Places a parallel copy of [barId] at an exact perpendicular distance in real inches!
     * Solves carpentry layouts like "put a horizontal line 2'-6" below the top rail".
     */
    fun offsetBar(
        bars: List<CadBar>,
        barId: String,
        direction: OffsetDirection,
        distanceIn: Double,
        newId: String,
    ): List<CadBar> {
        val src = bars.firstOrNull { it.id == barId } ?: return bars
        val d = max(0.5, distanceIn)
        val shift = when (direction) {
            OffsetDirection.BELOW -> Point2D(0.0, -d)
            OffsetDirection.ABOVE -> Point2D(0.0, d)
            OffsetDirection.LEFT -> Point2D(-d, 0.0)
            OffsetDirection.RIGHT -> Point2D(d, 0.0)
        }
        val copy = CadBar(
            id = newId,
            start = src.start + shift,
            end = src.end + shift,
            label = when (direction) {
                OffsetDirection.BELOW, OffsetDirection.ABOVE -> "Rail"
                OffsetDirection.LEFT, OffsetDirection.RIGHT -> "Post"
            },
            curveHeightIn = src.curveHeightIn,
        )
        return bars + copy
    }

    /**
     * Persistent clear-spacing dimensions between adjacent parallel horizontal bars
     * and adjacent parallel vertical bars (so carpenters always see exact bay gaps like 2'-6").
     */
    fun computeParallelSpacings(bars: List<CadBar>): List<SpacingGuide> {
        if (bars.size < 2) return emptyList()
        val guides = mutableListOf<SpacingGuide>()

        // 1. Horizontal bars sorted top-to-bottom / bottom-to-top
        val hBars = bars.filter { it.isHorizontal }.sortedBy { it.start.y }
        val hYs = mutableListOf<Double>()
        for (hb in hBars) {
            if (hYs.none { abs(it - hb.start.y) < 0.5 }) hYs += hb.start.y
        }
        for (i in 0 until hYs.size - 1) {
            val y1 = hYs[i]
            val y2 = hYs[i + 1]
            val gap = y2 - y1
            if (gap < 1.5) continue
            val group1 = hBars.filter { abs(it.start.y - y1) < 0.5 }
            val group2 = hBars.filter { abs(it.start.y - y2) < 0.5 }
            val x1Min = group1.minOf { min(it.start.x, it.end.x) }
            val x1Max = group1.maxOf { max(it.start.x, it.end.x) }
            val x2Min = group2.minOf { min(it.start.x, it.end.x) }
            val x2Max = group2.maxOf { max(it.start.x, it.end.x) }
            val ovMin = max(x1Min, x2Min)
            val ovMax = min(x1Max, x2Max)
            if (ovMax - ovMin >= 2.0) {
                val drawX = if (ovMax - ovMin >= 20.0) ovMax - 7.0 else (ovMin + ovMax) / 2.0
                guides += SpacingGuide(
                    from = Point2D(drawX, y1),
                    to = Point2D(drawX, y2),
                    distanceIn = gap,
                    isVerticalGap = true,
                    isLive = false,
                )
            }
        }

        // 2. Vertical bars sorted left-to-right
        val vBars = bars.filter { it.isVertical }.sortedBy { it.start.x }
        val vXs = mutableListOf<Double>()
        for (vb in vBars) {
            if (vXs.none { abs(it - vb.start.x) < 0.5 }) vXs += vb.start.x
        }
        for (i in 0 until vXs.size - 1) {
            val x1 = vXs[i]
            val x2 = vXs[i + 1]
            val gap = x2 - x1
            if (gap < 1.5) continue
            val group1 = vBars.filter { abs(it.start.x - x1) < 0.5 }
            val group2 = vBars.filter { abs(it.start.x - x2) < 0.5 }
            val y1Min = group1.minOf { min(it.start.y, it.end.y) }
            val y1Max = group1.maxOf { max(it.start.y, it.end.y) }
            val y2Min = group2.minOf { min(it.start.y, it.end.y) }
            val y2Max = group2.maxOf { max(it.start.y, it.end.y) }
            val ovMin = max(y1Min, y2Min)
            val ovMax = min(y1Max, y2Max)
            if (ovMax - ovMin >= 2.0) {
                val drawY = if (ovMax - ovMin >= 22.0) ovMin + 10.0 else (ovMin + ovMax) / 2.0
                guides += SpacingGuide(
                    from = Point2D(x1, drawY),
                    to = Point2D(x2, drawY),
                    distanceIn = gap,
                    isVerticalGap = false,
                    isLive = false,
                )
            }
        }

        return guides
    }

    /**
     * Live perpendicular gap guides from cursor/preview point to the nearest horizontal bars
     * ABOVE & BELOW and vertical bars LEFT & RIGHT.
     * Lets a carpenter place a line exactly 2'-6" below any horizontal line by sight!
     */
    fun computeLiveCursorSpacings(
        cursorPt: Point2D,
        bars: List<CadBar>,
        excludeBarId: String? = null,
    ): List<SpacingGuide> {
        val active = if (excludeBarId == null) bars else bars.filterNot { it.id == excludeBarId }
        if (active.isEmpty()) return emptyList()
        val guides = mutableListOf<SpacingGuide>()

        // Nearest horizontal bar strictly ABOVE and strictly BELOW cursor (with generous X proximity)
        val hBars = active.filter { it.isHorizontal }.filter { hb ->
            val minX = min(hb.start.x, hb.end.x) - 18.0
            val maxX = max(hb.start.x, hb.end.x) + 18.0
            cursorPt.x in minX..maxX
        }
        val nearestAbove = hBars.filter { it.start.y - cursorPt.y > 0.75 }.minByOrNull { it.start.y - cursorPt.y }
        val nearestBelow = hBars.filter { cursorPt.y - it.start.y > 0.75 }.minByOrNull { cursorPt.y - it.start.y }
        nearestAbove?.let { hb ->
            val gap = hb.start.y - cursorPt.y
            guides += SpacingGuide(cursorPt, Point2D(cursorPt.x, hb.start.y), gap, isVerticalGap = true, isLive = true)
        }
        nearestBelow?.let { hb ->
            val gap = cursorPt.y - hb.start.y
            guides += SpacingGuide(Point2D(cursorPt.x, hb.start.y), cursorPt, gap, isVerticalGap = true, isLive = true)
        }

        // Nearest vertical bar strictly LEFT and strictly RIGHT of cursor
        val vBars = active.filter { it.isVertical }.filter { vb ->
            val minY = min(vb.start.y, vb.end.y) - 18.0
            val maxY = max(vb.start.y, vb.end.y) + 18.0
            cursorPt.y in minY..maxY
        }
        val nearestRight = vBars.filter { it.start.x - cursorPt.x > 0.75 }.minByOrNull { it.start.x - cursorPt.x }
        val nearestLeft = vBars.filter { cursorPt.x - it.start.x > 0.75 }.minByOrNull { cursorPt.x - it.start.x }
        nearestRight?.let { vb ->
            val gap = vb.start.x - cursorPt.x
            guides += SpacingGuide(cursorPt, Point2D(vb.start.x, cursorPt.y), gap, isVerticalGap = false, isLive = true)
        }
        nearestLeft?.let { vb ->
            val gap = cursorPt.x - vb.start.x
            guides += SpacingGuide(Point2D(vb.start.x, cursorPt.y), cursorPt, gap, isVerticalGap = false, isLive = true)
        }

        return guides
    }

    /** Returns pair (barId, isStart) if cursor hits a selected bar's grip handle. */
    fun hitTestGrip(
        worldPt: Point2D,
        bar: CadBar,
        pxPerInch: Float,
        gripRadiusDp: Float = 24f,
        density: Float = 2.75f,
    ): Boolean? {
        val tol = ((gripRadiusDp * density) / max(pxPerInch, 1f)).toDouble().coerceIn(1.5, 12.0)
        val ds = worldPt.distanceTo(bar.start)
        val de = worldPt.distanceTo(bar.end)
        return when {
            ds <= tol && ds <= de -> true // start grip
            de <= tol -> false // end grip
            else -> null
        }
    }

    /**
     * Move a bar endpoint, optionally dragging all coincident connected endpoints along so joints stay locked!
     */
    fun moveEndpoint(
        bars: List<CadBar>,
        barId: String,
        moveStart: Boolean,
        newPoint: Point2D,
        keepJointsConnected: Boolean = true,
    ): List<CadBar> {
        val target = bars.firstOrNull { it.id == barId } ?: return bars
        val oldPt = if (moveStart) target.start else target.end
        if (oldPt.distanceTo(newPoint) < 1e-4) return bars

        return bars.map { b ->
            val updated = if (!keepJointsConnected) {
                if (b.id != barId) b
                else if (moveStart) b.copy(start = newPoint) else b.copy(end = newPoint)
            } else {
                val s = if (b.start.distanceTo(oldPt) <= JOINT_TOLERANCE_IN) newPoint else b.start
                val e = if (b.end.distanceTo(oldPt) <= JOINT_TOLERANCE_IN) newPoint else b.end
                if (s == b.start && e == b.end) b else b.copy(start = s, end = e)
            }
            if (updated !== b && updated.isCurved) {
                val maxH = updated.chordLengthIn / 2.0
                if (abs(updated.curveHeightIn) > maxH) {
                    updated.copy(curveHeightIn = updated.curveHeightIn.coerceIn(-maxH, maxH))
                } else updated
            } else updated
        }
    }

    /**
     * Parametric real-scale bar resize.
     * When [stretchConnected] is true:
     * - Horizontal bar: keeps left edge anchored, moves right side's vertical members horizontally by delta.
     * - Vertical bar: keeps lower edge anchored (floor), moves upper horizontal members vertically by delta.
     * - Angled bar: shifts end point along direction and drags directly attached endpoints.
     */
    fun resizeBar(
        bars: List<CadBar>,
        barId: String,
        newLengthIn: Double,
        stretchConnected: Boolean = true,
    ): List<CadBar> {
        val target = bars.firstOrNull { it.id == barId } ?: return bars
        val targetLen = newLengthIn.coerceAtLeast(1.0)
        val curLen = target.lengthIn
        if (curLen < 1e-4) return bars
        val delta = targetLen - curLen
        if (abs(delta) < 1e-4) return bars

        fun clampCurve(b: CadBar): CadBar {
            val maxH = b.chordLengthIn / 2.0
            return if (abs(b.curveHeightIn) > maxH) {
                b.copy(curveHeightIn = b.curveHeightIn.coerceIn(-maxH, maxH))
            } else b
        }

        if (!stretchConnected) {
            val u = CadMath.unitVector(target.start, target.end)
            val newEnd = target.start + u * targetLen
            return bars.map { if (it.id == barId) clampCurve(it.copy(end = newEnd)) else it }
        }

        // Smart carpentry stretch for horizontal bars (also handles horizontal curved arches cleanly)
        if (target.isHorizontal || (target.isCurved && abs(target.end.y - target.start.y) <= 0.25)) {
            val chordDelta = if (target.isCurved) targetLen - target.chordLengthIn else delta
            val oldLeft = min(target.start.x, target.end.x)
            val oldRight = max(target.start.x, target.end.x)
            return bars.map { b ->
                val sx = when {
                    b.id == target.id && b.start.x > b.end.x -> b.start.x + chordDelta
                    abs(b.start.x - oldRight) <= JOINT_TOLERANCE_IN -> b.start.x + chordDelta
                    (b.isHorizontal || abs(b.end.y - b.start.y) <= 0.25) && b.start.x > oldRight - JOINT_TOLERANCE_IN -> b.start.x + chordDelta
                    else -> b.start.x
                }
                val ex = when {
                    b.id == target.id && b.end.x >= b.start.x -> b.end.x + chordDelta
                    abs(b.end.x - oldRight) <= JOINT_TOLERANCE_IN -> b.end.x + chordDelta
                    (b.isHorizontal || abs(b.end.y - b.start.y) <= 0.25) && b.end.x > oldRight - JOINT_TOLERANCE_IN -> b.end.x + chordDelta
                    else -> b.end.x
                }
                val finalSx = if (b.id == target.id && abs(b.start.x - oldLeft) <= JOINT_TOLERANCE_IN) oldLeft else sx
                val finalEx = if (b.id == target.id && abs(b.end.x - oldLeft) <= JOINT_TOLERANCE_IN) oldLeft else ex
                if (finalSx == b.start.x && finalEx == b.end.x) b
                else clampCurve(b.copy(start = Point2D(finalSx, b.start.y), end = Point2D(finalEx, b.end.y)))
            }
        }

        // Smart carpentry stretch for vertical bars (keep floor / lower end anchored!)
        if (target.isVertical) {
            val oldBottom = min(target.start.y, target.end.y)
            val oldTop = max(target.start.y, target.end.y)
            return bars.map { b ->
                val sy = when {
                    b.id == target.id && b.start.y > b.end.y -> b.start.y + delta
                    abs(b.start.y - oldTop) <= JOINT_TOLERANCE_IN -> b.start.y + delta
                    b.isVertical && b.start.y > oldTop - JOINT_TOLERANCE_IN -> b.start.y + delta
                    else -> b.start.y
                }
                val ey = when {
                    b.id == target.id && b.end.y >= b.start.y -> b.end.y + delta
                    abs(b.end.y - oldTop) <= JOINT_TOLERANCE_IN -> b.end.y + delta
                    b.isVertical && b.end.y > oldTop - JOINT_TOLERANCE_IN -> b.end.y + delta
                    else -> b.end.y
                }
                val finalSy = if (b.id == target.id && abs(b.start.y - oldBottom) <= JOINT_TOLERANCE_IN) oldBottom else sy
                val finalEy = if (b.id == target.id && abs(b.end.y - oldBottom) <= JOINT_TOLERANCE_IN) oldBottom else ey
                if (finalSy == b.start.y && finalEy == b.end.y) b
                else b.copy(start = Point2D(b.start.x, finalSy), end = Point2D(b.end.x, finalEy))
            }
        }

        // Angled bar fallback: shift end + directly connected endpoints
        val u = CadMath.unitVector(target.start, target.end)
        val newEnd = target.start + u * targetLen
        val shift = newEnd - target.end
        return bars.map { b ->
            val s = if (b.id != target.id && b.start.distanceTo(target.end) <= JOINT_TOLERANCE_IN) b.start + shift else b.start
            val e = if (b.id == target.id) newEnd else if (b.end.distanceTo(target.end) <= JOINT_TOLERANCE_IN) b.end + shift else b.end
            b.copy(start = s, end = e)
        }
    }

    /** Split a bar into two equal connected bars right at its midpoint. */
    fun splitBarInHalf(bars: List<CadBar>, barId: String, newIdA: String, newIdB: String): List<CadBar> {
        val out = mutableListOf<CadBar>()
        for (b in bars) {
            if (b.id == barId) {
                val mid = b.midpoint
                out += CadBar(newIdA, b.start, mid, b.label?.let { "$it A" })
                out += CadBar(newIdB, mid, b.end, b.label?.let { "$it B" })
            } else {
                out += b
            }
        }
        return out
    }

    /** Generates a human-friendly title based on bar count / curves. */
    fun autoFrameTitle(bars: List<CadBar>, templateHint: FrameTemplateType? = null): String {
        if (templateHint != null && templateHint != FrameTemplateType.BLANK && bars.isNotEmpty()) {
            return templateSpec(templateHint).title
        }
        val hasCurve = bars.any { it.isCurved }
        return when {
            bars.isEmpty() -> "Wood Frame"
            hasCurve && bars.size == 3 -> "Arch Door Frame"
            hasCurve -> "Curved Frame (${bars.size} pcs)"
            bars.size == 3 -> "Wooden Door (U-Type)"
            bars.size == 4 -> "Full Frame (4 pcs)"
            else -> "Wood Frame (${bars.size} pcs)"
        }
    }

    /** Total bounding box (width, height) in real inches (includes curved arch crowns). */
    fun overallDimensions(bars: List<CadBar>): Pair<Double, Double> {
        if (bars.isEmpty()) return 0.0 to 0.0
        val pts = bars.flatMap { it.geometryPoints }
        val (minPt, maxPt, _) = CadMath.boundsOf(pts)
        return (maxPt.x - minPt.x) to (maxPt.y - minPt.y)
    }

    /** Computes total length across all bars in real inches. */
    fun totalLengthInches(bars: List<CadBar>): Double = bars.sumOf { it.lengthIn }
}
