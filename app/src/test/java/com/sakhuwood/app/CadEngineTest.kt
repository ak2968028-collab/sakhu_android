package com.sakhuwood.app

import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.calculateTimberPrice
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.JointKind
import com.sakhuwood.app.model.Point2D
import com.sakhuwood.app.model.SnapType
import com.sakhuwood.app.model.formatFeetInches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
