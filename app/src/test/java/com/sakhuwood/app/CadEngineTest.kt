package com.sakhuwood.app

import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.calculateTimberPrice
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.data.CatalogStore
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.CatalogDesign
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.JointKind
import com.sakhuwood.app.model.OffsetDirection
import com.sakhuwood.app.model.Point2D
import com.sakhuwood.app.model.SnapType
import com.sakhuwood.app.model.formatFeetInches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class CadEngineTest {

    @Test
    fun uDoorTemplateHasCorrectRealScaleAndConnectivity() {
        val spec = CadEngine.templateSpec(FrameTemplateType.U_DOOR)
        assertEquals(3, spec.bars.size)

        // 7' + 3'6" + 7' = 17'-6" = 210"
        assertEquals(210.0, CadEngine.totalLengthInches(spec.bars), 0.01)

        val (w, h) = CadEngine.overallDimensions(spec.bars)
        assertEquals(42.0, w, 0.01) // 3'-6"
        assertEquals(84.0, h, 0.01) // 7'-0"

        val conn = CadEngine.analyzeConnectivity(spec.bars)
        assertEquals(2, conn.connectedJointCount) // top-left & top-right corners
        assertEquals(2, conn.openEndCount)        // bottom-left & bottom-right floor ends
        assertFalse(conn.isFullyConnected)
    }

    @Test
    fun windowWithCenterBarDetectsTJunctionsAndClosedRegions() {
        val spec = CadEngine.templateSpec(FrameTemplateType.WINDOW_1BAR)
        val conn = CadEngine.analyzeConnectivity(spec.bars)

        assertTrue(conn.isFullyConnected)
        assertEquals(0, conn.openEndCount)
        assertEquals(2, conn.nodes.count { it.kind == JointKind.JUNCTION }) // top & bottom center bar T-joints
        assertEquals(2, conn.closedRegions.size) // left & right panes shaded
    }

    @Test
    fun osnapFindsEndpointAndMidpoint() {
        val bars = CadEngine.templateSpec(FrameTemplateType.U_DOOR).bars

        val endSnap = CadEngine.findSnap(
            rawWorld = Point2D(1.0, 83.2),
            bars = bars,
            pxPerInch = 6f,
        )
        assertEquals(SnapType.ENDPOINT, endSnap.type)
        assertEquals(0.0, endSnap.point.x, 0.01)
        assertEquals(84.0, endSnap.point.y, 0.01)

        val midSnap = CadEngine.findSnap(
            rawWorld = Point2D(21.5, 83.4),
            bars = bars,
            pxPerInch = 6f,
        )
        assertEquals(SnapType.MIDPOINT, midSnap.type)
        assertEquals(21.0, midSnap.point.x, 0.01)
        assertEquals(84.0, midSnap.point.y, 0.01)
    }

    @Test
    fun resizeHorizontalBarStretchesConnectedJambAndStaysLinked() {
        val bars = CadEngine.templateSpec(FrameTemplateType.U_DOOR).bars
        val topId = bars[1].id // 42" top head

        val resized = CadEngine.resizeBar(bars, topId, newLengthIn = 48.0, stretchConnected = true)
        val (w, h) = CadEngine.overallDimensions(resized)
        assertEquals(48.0, w, 0.01)
        assertEquals(84.0, h, 0.01)

        val conn = CadEngine.analyzeConnectivity(resized)
        assertEquals(2, conn.connectedJointCount)
        assertEquals(2, conn.openEndCount)
    }

    @Test
    fun moveEndpointKeepsConnectedCornerLocked() {
        val bars = listOf(
            CadBar("a", Point2D(0.0, 0.0), Point2D(0.0, 40.0)),
            CadBar("b", Point2D(0.0, 40.0), Point2D(30.0, 40.0)),
        )
        val moved = CadEngine.moveEndpoint(bars, "a", moveStart = false, newPoint = Point2D(6.0, 48.0), keepJointsConnected = true)
        assertEquals(6.0, moved[1].start.x, 0.01)
        assertEquals(48.0, moved[1].start.y, 0.01)
        assertEquals(1, CadEngine.analyzeConnectivity(moved).connectedJointCount)
    }

    @Test
    fun timberCalculationAndFormattingAreExact() {
        // 17.5 ft * 5" * 3" / 144 = 1.822916... CFT * 4500 = 8203.125
        val calc = calculateTimberPrice(17.5, 5.0, 3.0, 4500.0, qty = 2)
        assertEquals(1.8229, calc.cftOne, 0.001)
        assertEquals(8203.125, calc.priceOne, 0.01)
        assertEquals(16406.25, calc.priceTotal, 0.01)

        assertEquals("3'-6\"", formatFeetInches(42.0))
        assertEquals("12,34,567.50", formatInr(1234567.5))
    }

    @Test
    fun curvedSemicircleBarComputesExactArcLengthAndApex() {
        val arch = CadBar(
            id = "arch1",
            start = Point2D(0.0, 63.0),
            end = Point2D(42.0, 63.0),
            curveHeightIn = 21.0, // exact semicircle (radius 21")
        )
        assertTrue(arch.isCurved)
        assertEquals(21.0, arch.arcRadiusIn!!, 0.01)
        assertEquals(21.0, arch.arcApex.x, 0.01)
        assertEquals(84.0, arch.arcApex.y, 0.01)
        // Semicircle circumference = pi * radius = pi * 21
        assertEquals(PI * 21.0, arch.lengthIn, 0.05)

        val archDoor = CadEngine.templateSpec(FrameTemplateType.ARCH_DOOR)
        val (w, h) = CadEngine.overallDimensions(archDoor.bars)
        assertEquals(42.0, w, 0.01)
        assertEquals(84.0, h, 0.5)
    }

    @Test
    fun offsetBarAndSpacingGuidesMeasureExactTwoAndHalfFeetBelowHorizontalLine() {
        val top = CadBar("top", Point2D(0.0, 84.0), Point2D(42.0, 84.0))
        val updated = CadEngine.offsetBar(
            bars = listOf(top),
            barId = "top",
            direction = OffsetDirection.BELOW,
            distanceIn = 30.0, // 2'-6"
            newId = "rail",
        )
        assertEquals(2, updated.size)
        assertEquals(54.0, updated[1].start.y, 0.01)
        assertEquals(54.0, updated[1].end.y, 0.01)

        val parallel = CadEngine.computeParallelSpacings(updated)
        assertEquals(1, parallel.size)
        assertTrue(parallel[0].isVerticalGap)
        assertEquals(30.0, parallel[0].distanceIn, 0.01)

        val live = CadEngine.computeLiveCursorSpacings(Point2D(21.0, 54.0), listOf(top))
        assertEquals(1, live.size)
        assertEquals(30.0, live[0].distanceIn, 0.01)
    }

    @Test
    fun curveGripDragConvertsStraightBarToArch() {
        val bar = CadBar("b", Point2D(0.0, 72.0), Point2D(42.0, 72.0))
        val rise = CadEngine.curveHeightFromDragPoint(bar, Point2D(21.0, 84.0))
        assertEquals(12.0, rise, 0.01)
        assertTrue(CadEngine.hitTestCurveGrip(Point2D(21.0, 72.0), bar, pxPerInch = 6f))
    }

    @Test
    fun curveClampsToCleanHemisphereEvenIfRiseExceedsHalfWidth() {
        // 2'-6" (30") wide bar given an excessive 30" curve rise must clamp to 15" (exact hemisphere)
        val arch = CadBar(
            id = "tall",
            start = Point2D(0.0, 60.0),
            end = Point2D(30.0, 60.0),
            curveHeightIn = 30.0,
        )
        assertEquals(15.0, arch.effectiveCurveHeightIn, 0.01)
        assertEquals(15.0, arch.arcRadiusIn!!, 0.01)
        assertEquals(75.0, arch.arcApex.y, 0.01) // 60 + 15, NOT 90!
        assertEquals(PI * 15.0, arch.lengthIn, 0.05)

        // Dragging far above midpoint also clamps to hemisphere (15")
        val dragged = CadEngine.curveHeightFromDragPoint(arch, Point2D(15.0, 100.0))
        assertEquals(15.0, dragged, 0.01)

        // Setting excessive curve height clamps cleanly
        val clamped = CadEngine.setBarCurveHeight(listOf(arch), "tall", 40.0).first()
        assertEquals(15.0, clamped.curveHeightIn, 0.01)
    }

    @Test
    fun builtInCatalogueIncludesCurvesWithoutPhotos() {
        val designs = CatalogStore.builtInDesigns()
        assertTrue(designs.size >= 9)
        assertTrue(designs.all { it.bars.isNotEmpty() })
        assertTrue(designs.any { it.category == "Curves" && it.bars.any { b -> b.isCurved } })
    }

    @Test
    fun catalogMergeAddsNewUpdatesMatchingIdAndSkipsDuplicates() {
        val barA = CadBar("b1", Point2D(0.0, 0.0), Point2D(30.0, 0.0), curveHeightIn = 15.0)
        val existing = listOf(
            CatalogDesign("d1", "Arch 2-6", "Curves", 5.0, 3.0, listOf(barA), isBuiltIn = false),
        )
        val incoming = listOf(
            // Exact duplicate with different id -> should be skipped
            CatalogDesign("d-dup", "Arch 2-6", "Curves", 5.0, 3.0, listOf(barA), isBuiltIn = false),
            // Same id with renamed title -> should update in place
            CatalogDesign("d1", "Arch Door 2-6 Pro", "Curves", 5.0, 3.0, listOf(barA), isBuiltIn = false),
            // Brand new design -> should be added
            CatalogDesign("d2", "Wide Window", "Windows", 4.0, 3.0, listOf(CadBar("w1", Point2D(0.0, 0.0), Point2D(48.0, 0.0))), isBuiltIn = false),
        )
        val (merged, summary) = CatalogStore.mergeDesigns(existing, incoming)
        assertEquals(2, merged.size)
        assertEquals(1, summary.added)
        assertEquals(1, summary.updated)
        assertEquals(1, summary.skipped)
        assertTrue(merged.any { it.id == "d1" && it.name == "Arch Door 2-6 Pro" })
        assertTrue(merged.any { it.id == "d2" && it.name == "Wide Window" })
    }
}
