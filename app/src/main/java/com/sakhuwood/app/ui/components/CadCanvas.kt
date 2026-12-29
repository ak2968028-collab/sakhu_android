package com.sakhuwood.app.ui.components

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import com.sakhuwood.app.cad.findSections
import com.sakhuwood.app.render.ShutterPainter
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.CadMath
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.CadTool
import com.sakhuwood.app.model.JointKind
import com.sakhuwood.app.model.Point2D
import com.sakhuwood.app.model.SnapResult
import com.sakhuwood.app.model.SnapType
import com.sakhuwood.app.model.SpacingGuide
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.model.formatBarLength
import com.sakhuwood.app.model.formatFeetInches
import com.sakhuwood.app.state.CadWorkspaceState
import com.sakhuwood.app.ui.theme.AppColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class LiveCursorHud(
    val worldPt: Point2D,
    val snapType: SnapType,
    val previewLengthIn: Double? = null,
    val previewAngleDeg: Double? = null,
    val previewDirection: Point2D? = null,
    val isConnectedSnap: Boolean = false,
    val customLabel: String? = null,
)

private enum class GripKind { START, END, CURVE }

/**
 * Full-page interactive AutoCAD-style real-scale 2D drafting canvas.
 *
 * Key features:
 * - True real-world scale in inches (12" = 1'-0"), origin at bottom-left floor corner.
 * - Top & Left architectural rulers with dynamic tick spacing (`1"`, `3"`, `6"`, `1'`, `2'`, ...).
 * - Multi-touch pinch-to-zoom & two-finger pan available in EVERY tool mode.
 * - Straight Line AND Curved Arch (`ARC`) drafting + draggable curve apex grip on any bar.
 * - AutoCAD OSNAP indicators: END □ (green), MID △ (cyan), INT ✕ (teal), T-JOINT ◇ (amber).
 * - AutoCAD OTRACK dashed alignment guide rays lining up with existing vertices.
 * - Persistent & live perpendicular clear-spacing dimensions (e.g. `2'-6"` below any horizontal line).
 * - Connected joint indicators: Corner (green halo), T-Junction (teal double-ring), Open End (amber hollow ring).
 * - Closed-frame rectangular shading fill.
 * - Proportional timber cross-section thickness OR crisp hairline wireframe.
 */
@Composable
fun CadCanvas(
    cad: CadWorkspaceState,
    modifier: Modifier = Modifier,
    onSetAnchor: (Point2D?) -> Unit,
    onAddBar: (start: Point2D, end: Point2D, closedOntoExisting: Boolean, curveHeightIn: Double) -> Unit,
    onSelectBar: (String?) -> Unit,
    onOpenBarEditor: (String) -> Unit,
    onBeginGripDrag: () -> Unit,
    onMoveGripLive: (barId: String, moveStart: Boolean, newPoint: Point2D) -> Unit,
    onCurveGripLive: (barId: String, curveHeightIn: Double) -> Unit,
    onHudUpdate: (LiveCursorHud?) -> Unit,
    onRequestDirectLength: (start: Point2D, direction: Point2D) -> Unit,
    onTapSection: (sectionIndex: Int) -> Unit = {},
) {
    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    val rulerSizePx = with(LocalDensity.current) { 26.dp.toPx() }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    // Camera state: screenX = ruler + originX + worldX * pxPerInch
    //               screenY = ruler + originY - worldY * pxPerInch  (Y points UP!)
    var pxPerInch by remember { mutableFloatStateOf(6.2f) }
    var originX by remember { mutableFloatStateOf(80f) }
    var originY by remember { mutableFloatStateOf(600f) }

    // Live interactive gesture state
    var hoverSnap by remember { mutableStateOf<SnapResult?>(null) }
    var dragPreviewStart by remember { mutableStateOf<Point2D?>(null) }
    var lastSnapType by remember { mutableStateOf(SnapType.NONE) }
    var activeGrip by remember { mutableStateOf<Pair<String, GripKind>?>(null) }

    val latestCad by rememberUpdatedState(cad)
    val latestPxPerInch by rememberUpdatedState(pxPerInch)
    val latestOriginX by rememberUpdatedState(originX)
    val latestOriginY by rememberUpdatedState(originY)

    fun worldToScreen(pt: Point2D, scale: Float = pxPerInch, ox: Float = originX, oy: Float = originY): Offset =
        Offset(
            x = rulerSizePx + ox + (pt.x * scale).toFloat(),
            y = rulerSizePx + oy - (pt.y * scale).toFloat(),
        )

    fun screenToWorld(pos: Offset, scale: Float = latestPxPerInch, ox: Float = latestOriginX, oy: Float = latestOriginY): Point2D =
        Point2D(
            x = ((pos.x - rulerSizePx - ox) / scale).toDouble(),
            y = ((oy - (pos.y - rulerSizePx)) / scale).toDouble(),
        )

    fun fitToView(bars: List<CadBar>, size: IntSize) {
        if (size.width <= 0 || size.height <= 0) return
        val drawW = (size.width - rulerSizePx).coerceAtLeast(100f)
        // Leave clear breathing room below floating pills at top AND above bottom dock
        val topClearPx = 68f * density
        val botClearPx = 28f * density
        val rightClearPx = 46f * density
        val availW = (drawW - rightClearPx).coerceAtLeast(80f)
        val availH = (size.height - rulerSizePx - topClearPx - botClearPx).coerceAtLeast(80f)
        val (minPt, maxPt, hasBars) = CadMath.boundsOf(bars.flatMap { it.geometryPoints })
        val spanW = if (hasBars) max(24.0, maxPt.x - minPt.x) else 48.0
        val spanH = if (hasBars) max(24.0, maxPt.y - minPt.y) else 84.0
        val padFactor = 0.72f
        val newScale = min(availW * padFactor / spanW.toFloat(), availH * padFactor / spanH.toFloat())
            .coerceIn(1.5f, 36f)
        val cx = if (hasBars) (minPt.x + maxPt.x) / 2.0 else 24.0
        val cy = if (hasBars) (minPt.y + maxPt.y) / 2.0 else 42.0
        pxPerInch = newScale
        originX = (availW / 2f) - (cx * newScale).toFloat()
        originY = topClearPx + (availH / 2f) + (cy * newScale).toFloat()
    }

    // Auto-fit when canvas first measures or user presses Fit / loads a template
    LaunchedEffect(cad.fitTrigger, canvasSize) {
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            fitToView(cad.bars, canvasSize)
        }
    }

    // Native text paints remembered for smooth 60fps canvas rendering
    val textPaints = remember(density) { CadPaints(density) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val curCad = latestCad
                    val downPos = down.position
                    val downWorld = screenToWorld(downPos)
                    val startMs = System.currentTimeMillis()
                    var maxDragPx = 0f
                    var isMultiTouch = false
                    var lastPos = downPos
                    var startedGrip = false
                    var tapAnchorStart: Point2D? = null

                    // Detect if user grabbed a selected bar's endpoint OR center curve grip
                    val selectedBar = curCad.selectedBarId?.let { id -> curCad.bars.firstOrNull { it.id == id } }
                    if (selectedBar != null && curCad.activeTool != CadTool.PAN) {
                        val endGrip = CadEngine.hitTestGrip(downWorld, selectedBar, latestPxPerInch, 24f, density)
                        val curveGrip = endGrip == null && CadEngine.hitTestCurveGrip(downWorld, selectedBar, latestPxPerInch, 26f, density)
                        if (endGrip != null) {
                            activeGrip = selectedBar.id to if (endGrip) GripKind.START else GripKind.END
                            startedGrip = true
                            onBeginGripDrag()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } else if (curveGrip) {
                            activeGrip = selectedBar.id to GripKind.CURVE
                            startedGrip = true
                            onBeginGripDrag()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }

                    val isDrawTool = curCad.activeTool == CadTool.LINE || curCad.activeTool == CadTool.ARC

                    // For LINE / ARC tool, remember snap point at finger down
                    val downSnap = if (isDrawTool && !startedGrip) {
                        CadEngine.findSnap(
                            rawWorld = downWorld,
                            bars = curCad.bars,
                            pxPerInch = latestPxPerInch,
                            anchor = curCad.chainAnchor,
                            osnapEnabled = curCad.osnapEnabled,
                            gridSnapEnabled = curCad.gridSnapEnabled,
                            gridStepIn = curCad.gridStepIn,
                            orthoLock = curCad.orthoLock,
                            density = density,
                        )
                    } else null

                    if (isDrawTool && !startedGrip && downSnap != null) {
                        tapAnchorStart = curCad.chainAnchor ?: downSnap.point
                        dragPreviewStart = tapAnchorStart
                        hoverSnap = downSnap
                        val isConn = downSnap.type == SnapType.ENDPOINT || downSnap.type == SnapType.MIDPOINT ||
                            downSnap.type == SnapType.ON_BAR || downSnap.type == SnapType.INTERSECTION
                        val anchorPt = curCad.chainAnchor
                        onHudUpdate(
                            LiveCursorHud(
                                worldPt = downSnap.point,
                                snapType = downSnap.type,
                                previewLengthIn = anchorPt?.distanceTo(downSnap.point),
                                previewAngleDeg = anchorPt?.let { angleDeg(it, downSnap.point) },
                                previewDirection = anchorPt?.let { downSnap.point - it },
                                isConnectedSnap = isConn,
                            )
                        )
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedPointers = event.changes.filter { it.pressed }
                        if (pressedPointers.isEmpty()) break

                        if (pressedPointers.size >= 2) {
                            // Two-finger pinch-zoom + pan ALWAYS works in any tool!
                            isMultiTouch = true
                            if (startedGrip) {
                                activeGrip = null
                                startedGrip = false
                            }
                            dragPreviewStart = null
                            hoverSnap = null
                            onHudUpdate(null)

                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid()
                            val oldScale = pxPerInch
                            val newScale = (oldScale * zoom).coerceIn(1.2f, 48f)
                            val appliedZoom = newScale / oldScale

                            val cx = centroid.x - rulerSizePx
                            val cy = centroid.y - rulerSizePx
                            originX = cx - (cx - originX) * appliedZoom + pan.x
                            originY = cy - (cy - originY) * appliedZoom + pan.y
                            pxPerInch = newScale

                            event.changes.forEach { it.consume() }
                            continue
                        }

                        if (isMultiTouch) {
                            // Ignore tail of pinch gesture
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        val change = pressedPointers.first()
                        val pos = change.position
                        maxDragPx = max(maxDragPx, (pos - downPos).getDistance())
                        val delta = pos - lastPos
                        lastPos = pos
                        change.consume()

                        when {
                            startedGrip && activeGrip != null -> {
                                val (bId, gripKind) = activeGrip!!
                                val bar = latestCad.bars.firstOrNull { it.id == bId }
                                if (gripKind == GripKind.CURVE && bar != null) {
                                    val aimPos = Offset(pos.x, pos.y - 10f * density)
                                    val aimWorld = screenToWorld(aimPos)
                                    val h = CadEngine.curveHeightFromDragPoint(bar, aimWorld, snapHalfInch = true)
                                    val updatedBar = bar.copy(curveHeightIn = h)
                                    hoverSnap = null
                                    onCurveGripLive(bId, h)
                                    onHudUpdate(
                                        LiveCursorHud(
                                            worldPt = updatedBar.arcApex,
                                            snapType = SnapType.NONE,
                                            previewLengthIn = updatedBar.lengthIn,
                                            customLabel = if (kotlin.math.abs(h) < 0.25) "STRAIGHT • ${formatFeetInches(updatedBar.lengthIn)}"
                                            else "CURVE ${formatFeetInches(kotlin.math.abs(h))} / ${formatFeetInches(updatedBar.maxCurveHeightIn)} • LEN ${formatFeetInches(updatedBar.lengthIn)}",
                                        )
                                    )
                                } else {
                                    val isStart = gripKind == GripKind.START
                                    val otherEnd = if (bar == null) null else if (isStart) bar.end else bar.start
                                    // Offset slightly above finger for clear visibility
                                    val aimPos = Offset(pos.x, pos.y - 16f * density)
                                    val snap = CadEngine.findSnap(
                                        rawWorld = screenToWorld(aimPos),
                                        bars = latestCad.bars,
                                        pxPerInch = latestPxPerInch,
                                        anchor = otherEnd,
                                        osnapEnabled = latestCad.osnapEnabled,
                                        gridSnapEnabled = latestCad.gridSnapEnabled,
                                        gridStepIn = latestCad.gridStepIn,
                                        orthoLock = latestCad.orthoLock,
                                        excludeBarId = bId,
                                        density = density,
                                    )
                                    if (snap.type != lastSnapType && snap.type != SnapType.NONE && snap.type != SnapType.GRID) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    lastSnapType = snap.type
                                    hoverSnap = snap
                                    onMoveGripLive(bId, isStart, snap.point)
                                    onHudUpdate(
                                        LiveCursorHud(
                                            worldPt = snap.point,
                                            snapType = snap.type,
                                            previewLengthIn = otherEnd?.distanceTo(snap.point),
                                            previewAngleDeg = otherEnd?.let { angleDeg(it, snap.point) },
                                            isConnectedSnap = snap.type == SnapType.ENDPOINT || snap.type == SnapType.ON_BAR,
                                        )
                                    )
                                }
                            }

                            latestCad.activeTool == CadTool.PAN -> {
                                originX += delta.x
                                originY += delta.y
                            }

                            latestCad.activeTool == CadTool.LINE || latestCad.activeTool == CadTool.ARC -> {
                                // Offset aim slightly upward only once user drags clearly so finger doesn't hide crosshair
                                val aimPos = if (maxDragPx > 14f * density) {
                                    Offset(pos.x, pos.y - 22f * density)
                                } else pos
                                val anchor = latestCad.chainAnchor ?: tapAnchorStart
                                val snap = CadEngine.findSnap(
                                    rawWorld = screenToWorld(aimPos),
                                    bars = latestCad.bars,
                                    pxPerInch = latestPxPerInch,
                                    anchor = anchor,
                                    osnapEnabled = latestCad.osnapEnabled,
                                    gridSnapEnabled = latestCad.gridSnapEnabled,
                                    gridStepIn = latestCad.gridStepIn,
                                    orthoLock = latestCad.orthoLock,
                                    density = density,
                                )
                                if (snap.type != lastSnapType && snap.type != SnapType.NONE && snap.type != SnapType.GRID) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                lastSnapType = snap.type
                                hoverSnap = snap
                                dragPreviewStart = anchor
                                val isConn = snap.type == SnapType.ENDPOINT || snap.type == SnapType.MIDPOINT ||
                                    snap.type == SnapType.ON_BAR || snap.type == SnapType.INTERSECTION
                                onHudUpdate(
                                    LiveCursorHud(
                                        worldPt = snap.point,
                                        snapType = snap.type,
                                        previewLengthIn = anchor?.distanceTo(snap.point),
                                        previewAngleDeg = anchor?.let { angleDeg(it, snap.point) },
                                        previewDirection = anchor?.let { snap.point - it },
                                        isConnectedSnap = isConn,
                                    )
                                )
                            }

                            latestCad.activeTool == CadTool.SELECT -> {
                                // Pan canvas smoothly when dragging empty space in Select mode
                                if (maxDragPx > 8f * density) {
                                    originX += delta.x
                                    originY += delta.y
                                }
                            }
                        }
                    }

                    // Pointer UP
                    val wasTap = !isMultiTouch && maxDragPx < 14f * density && (System.currentTimeMillis() - startMs) < 550
                    if (startedGrip) {
                        activeGrip = null
                        hoverSnap = null
                        onHudUpdate(null)
                        return@awaitEachGesture
                    }

                    if (isMultiTouch) return@awaitEachGesture

                    val endSnap = hoverSnap
                    val latest = latestCad

                    when (latest.activeTool) {
                        CadTool.LINE, CadTool.ARC -> {
                            val isArc = latest.activeTool == CadTool.ARC
                            val activeAnchor = latest.chainAnchor
                            if (wasTap) {
                                val pt = endSnap?.point ?: downSnap?.point ?: screenToWorld(downPos)
                                val hitBarIfNoAnchor = if (activeAnchor == null) {
                                    CadEngine.hitTestBar(downWorld, latest.bars, latestPxPerInch, 18f, density)
                                } else null

                                // If user taps near middle of a bar (not its endpoint) with no anchor, open its editor!
                                if (activeAnchor == null && hitBarIfNoAnchor != null &&
                                    downSnap?.type != SnapType.ENDPOINT && downSnap?.type != SnapType.MIDPOINT
                                ) {
                                    onSelectBar(hitBarIfNoAnchor.id)
                                    onOpenBarEditor(hitBarIfNoAnchor.id)
                                    dragPreviewStart = null
                                    hoverSnap = null
                                    onHudUpdate(null)
                                } else if (activeAnchor == null) {
                                    onSetAnchor(pt)
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dragPreviewStart = pt
                                } else {
                                    val closed = endSnap?.type == SnapType.ENDPOINT || endSnap?.type == SnapType.ON_BAR
                                    val chord = activeAnchor.distanceTo(pt)
                                    if (chord >= 0.75) {
                                        val curveH = if (isArc) defaultCurveRise(activeAnchor, pt) else 0.0
                                        onAddBar(activeAnchor, pt, closed, curveH)
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else {
                                        // Tapping same anchor ends chain cleanly
                                        onSetAnchor(null)
                                    }
                                    dragPreviewStart = null
                                    hoverSnap = null
                                }
                            } else {
                                // Click-and-drag draw: place line/arc immediately from anchor/start to released snap!
                                val p1 = activeAnchor ?: tapAnchorStart
                                val p2 = endSnap?.point
                                if (p1 != null && p2 != null && p1.distanceTo(p2) >= 1.0) {
                                    val closed = endSnap.type == SnapType.ENDPOINT || endSnap.type == SnapType.ON_BAR
                                    val curveH = if (isArc) defaultCurveRise(p1, p2) else 0.0
                                    onAddBar(p1, p2, closed, curveH)
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                dragPreviewStart = null
                                hoverSnap = null
                            }
                            lastSnapType = SnapType.NONE
                        }

                        CadTool.SELECT -> {
                            if (wasTap) {
                                val hit = CadEngine.hitTestBar(downWorld, latest.bars, latestPxPerInch, 22f, density)
                                if (hit != null) {
                                    if (hit.id == latest.selectedBarId) {
                                        onOpenBarEditor(hit.id)
                                    } else {
                                        onSelectBar(hit.id)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else {
                                    val secIdx = findSections(latest.bars).indexOfFirst { it.contains(downWorld.x, downWorld.y) }
                                    if (secIdx >= 0) {
                                        onSelectBar(null)
                                        onTapSection(secIdx)
                                    } else {
                                        onSelectBar(null)
                                    }
                                }
                            }
                        }

                        CadTool.PAN -> Unit
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height

        // 1. Drafting paper background
        drawRect(color = AppColors.CadBg, size = size)

        // 2..12: Strictly clip all drafting geometry & labels inside the ruler frame so nothing EVER bleeds over header or rulers!
        clipRect(left = rulerSizePx, top = rulerSizePx, right = w, bottom = h) {

        // 2. Adaptive real-scale grid (clipped inside ruler frame)
        drawRealScaleGrid(
            w = w,
            h = h,
            rulerSize = rulerSizePx,
            pxPerInch = pxPerInch,
            originX = originX,
            originY = originY,
            preferredMinorIn = cad.gridStepIn,
        )

        // 3. Closed rectangular frame panel shading
        for (region in cad.connectivity.closedRegions) {
            val tl = worldToScreen(Point2D(region.minX, region.maxY))
            val br = worldToScreen(Point2D(region.maxX, region.minY))
            drawRect(
                color = AppColors.CadClosedFill,
                topLeft = tl,
                size = Size(br.x - tl.x, br.y - tl.y),
            )
        }

        // 3b. Palla / khidki fitted in the openings (behind the timber members)
        if (cad.fills.isNotEmpty()) {
            drawIntoCanvas { canvas ->
                ShutterPainter.front(
                    canvas.nativeCanvas, cad.bars, cad.fills, cad.breadthIn, pxPerInch,
                    toX = { worldToScreen(Point2D(it, 0.0)).x },
                    toY = { worldToScreen(Point2D(0.0, it)).y },
                )
            }
        }

        // 4. Overall bounding-box auto-dimensions (Total Width & Total Height)
        if (cad.bars.isNotEmpty()) {
            drawOverallDimensions(cad.bars, ::worldToScreen, textPaints, density)
        }

        // 4b. Persistent clear-spacing dimensions between parallel horizontal & vertical bars
        if (cad.showSpacingGuides && cad.bars.size >= 2) {
            val spacings = CadEngine.computeParallelSpacings(cad.bars)
            for (g in spacings) {
                drawSpacingGuide(g, ::worldToScreen, textPaints, density)
            }
        }

        // 5. Timber bars (real-scale section thickness OR clean hairline CAD mode, straight OR curved!)
        val woodPx = (cad.breadthIn.toFloat() * pxPerInch).coerceIn(6f * density / 2.75f, 34f * density / 2.75f)
        if (cad.showRealThickness) {
            // Outline pass first for crisp mitered corners
            for (bar in cad.bars) {
                val isSel = bar.id == cad.selectedBarId
                val path = buildBarPath(bar, ::worldToScreen)
                drawPath(
                    path = path,
                    color = if (isSel) AppColors.CadSelected else AppColors.WoodDark,
                    style = Stroke(width = woodPx + 2.2f * density / 2.75f, cap = StrokeCap.Square, join = StrokeJoin.Round),
                )
            }
            // Timber fill pass
            for (bar in cad.bars) {
                val isSel = bar.id == cad.selectedBarId
                val path = buildBarPath(bar, ::worldToScreen)
                drawPath(
                    path = path,
                    color = if (isSel) Color(0xFFFFD8B5) else AppColors.WoodFill,
                    style = Stroke(width = (woodPx - 1.2f * density / 2.75f).coerceAtLeast(2f), cap = StrokeCap.Square, join = StrokeJoin.Round),
                )
            }
            // Architectural dashed centerline
            val dashCenter = PathEffect.dashPathEffect(floatArrayOf(6f * density / 2f, 4f * density / 2f), 0f)
            for (bar in cad.bars) {
                drawPath(
                    path = buildBarPath(bar, ::worldToScreen),
                    color = AppColors.WoodDark.copy(alpha = 0.45f),
                    style = Stroke(width = 0.8f * density / 2f, pathEffect = dashCenter),
                )
            }
        } else {
            for (bar in cad.bars) {
                val isSel = bar.id == cad.selectedBarId
                drawPath(
                    path = buildBarPath(bar, ::worldToScreen),
                    color = if (isSel) AppColors.CadSelected else AppColors.WoodDark,
                    style = Stroke(width = if (isSel) 4.2f * density / 2f else 2.8f * density / 2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }

        // 6. Connected Line & Joint Indicators!
        for (node in cad.connectivity.nodes) {
            val sp = worldToScreen(node.point)
            when (node.kind) {
                JointKind.JUNCTION -> {
                    drawCircle(color = AppColors.CadJointJunction.copy(alpha = 0.22f), radius = 9.5f * density, center = sp)
                    drawCircle(color = AppColors.CadJointJunction, radius = 5.6f * density, center = sp)
                    drawCircle(color = Color.White, radius = 2.4f * density, center = sp)
                }
                JointKind.CORNER -> {
                    drawCircle(color = AppColors.CadJointConnected.copy(alpha = 0.22f), radius = 8f * density, center = sp)
                    drawCircle(color = AppColors.CadJointConnected, radius = 4.6f * density, center = sp)
                    drawCircle(color = Color.White, radius = 1.9f * density, center = sp)
                }
                JointKind.OPEN -> {
                    drawCircle(color = AppColors.CadJointOpen.copy(alpha = 0.16f), radius = 8.5f * density, center = sp)
                    drawCircle(color = Color.White, radius = 4.5f * density, center = sp)
                    drawCircle(
                        color = AppColors.CadJointOpen,
                        radius = 4.5f * density,
                        center = sp,
                        style = Stroke(width = 2.0f * density),
                    )
                }
            }
        }

        // 7. Per-bar dimension pill labels (#1: 7'-0")
        cad.bars.forEachIndexed { idx, bar ->
            drawBarDimensionPill(
                idx = idx + 1,
                bar = bar,
                selected = bar.id == cad.selectedBarId,
                offsetPx = (if (cad.showRealThickness) woodPx / 2f else 4f * density) + 15f * density,
                worldToScreen = ::worldToScreen,
                paints = textPaints,
                density = density,
            )
        }

        // 8. Selected bar AutoCAD endpoint grip handles + CENTER CURVE/ARCH DRAG DIAMOND!
        val selBar = cad.selectedBarId?.let { id -> cad.bars.firstOrNull { it.id == id } }
        if (selBar != null) {
            for (pt in listOf(selBar.start, selBar.end)) {
                val sp = worldToScreen(pt)
                val box = 12f * density
                drawRect(
                    color = AppColors.CadSelected,
                    topLeft = Offset(sp.x - box / 2f, sp.y - box / 2f),
                    size = Size(box, box),
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset(sp.x - box / 2f + 2.2f * density, sp.y - box / 2f + 2.2f * density),
                    size = Size(box - 4.4f * density, box - 4.4f * density),
                    style = Stroke(width = 1.6f * density),
                )
            }
            // Center curve/arch grip diamond (drag to bend straight bar into curve or resize arch!)
            val apexPx = worldToScreen(selBar.arcApex)
            val dr = 8f * density
            val diamond = Path().apply {
                moveTo(apexPx.x, apexPx.y - dr)
                lineTo(apexPx.x + dr, apexPx.y)
                lineTo(apexPx.x, apexPx.y + dr)
                lineTo(apexPx.x - dr, apexPx.y)
                close()
            }
            drawPath(diamond, AppColors.CadSnapMid)
            drawPath(diamond, Color.White, style = Stroke(width = 2.0f * density))
            // Subtle hint arrow from chord midpoint to apex when curved
            if (selBar.isCurved) {
                val cm = worldToScreen(selBar.chordMidpoint)
                drawLine(
                    color = AppColors.CadSnapMid.copy(alpha = 0.6f),
                    start = cm,
                    end = apexPx,
                    strokeWidth = 1.2f * density,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * density, 3f * density), 0f),
                )
            }
        }

        // 9. OTRACK Alignment Guide Rays
        val snap = hoverSnap
        if (snap != null && snap.trackingGuides.isNotEmpty()) {
            val rayDash = PathEffect.dashPathEffect(floatArrayOf(7f * density, 4f * density), 0f)
            for (g in snap.trackingGuides) {
                drawLine(
                    color = AppColors.CadTrackGuide,
                    start = worldToScreen(g.from),
                    end = worldToScreen(g.to),
                    strokeWidth = 1.4f * density,
                    pathEffect = rayDash,
                )
            }
        }

        // 10. Active Chain Anchor (pulsing ring waiting for next AutoCAD line!)
        val anchor = cad.chainAnchor
        if (anchor != null) {
            val ap = worldToScreen(anchor)
            drawCircle(color = AppColors.CadPreview.copy(alpha = 0.22f), radius = 12f * density, center = ap)
            drawCircle(color = AppColors.CadPreview, radius = 5.5f * density, center = ap)
            drawCircle(color = Color.White, radius = 2.2f * density, center = ap)
        }

        // 11. Live Rubber-Band Line/Arc Preview + Live Spacing Guides + Dynamic Dimension Bubble + Crosshair
        val previewStart = dragPreviewStart ?: anchor
        if (snap != null) {
            val cursorPx = worldToScreen(snap.point)

            // Live perpendicular distance guides to nearest horizontal/vertical bars!
            // (Instantly shows exact distance like `2'-6"` below any horizontal line!)
            if (cad.bars.isNotEmpty()) {
                val exclId = activeGrip?.first
                val liveSpacings = CadEngine.computeLiveCursorSpacings(snap.point, cad.bars, excludeBarId = exclId)
                for (lg in liveSpacings) {
                    drawSpacingGuide(lg, ::worldToScreen, textPaints, density)
                }
            }

            // Full-span subtle crosshair
            val crossColor = AppColors.CadPreview.copy(alpha = 0.30f)
            drawLine(crossColor, Offset(rulerSizePx, cursorPx.y), Offset(w, cursorPx.y), strokeWidth = 0.9f * density)
            drawLine(crossColor, Offset(cursorPx.x, rulerSizePx), Offset(cursorPx.x, h), strokeWidth = 0.9f * density)

            if (previewStart != null && previewStart.distanceTo(snap.point) >= 0.4) {
                val p1 = worldToScreen(previewStart)
                val previewDash = PathEffect.dashPathEffect(floatArrayOf(9f * density, 5f * density), 0f)
                val isArcPreview = cad.activeTool == CadTool.ARC
                val previewBar = CadBar(
                    id = "_preview",
                    start = previewStart,
                    end = snap.point,
                    curveHeightIn = if (isArcPreview) defaultCurveRise(previewStart, snap.point) else 0.0,
                )
                drawPath(
                    path = buildBarPath(previewBar, ::worldToScreen),
                    color = AppColors.CadPreview,
                    style = Stroke(width = 2.8f * density, pathEffect = previewDash, cap = StrokeCap.Round),
                )

                // Live Dynamic Dimension Bubble along preview segment
                val len = previewBar.lengthIn
                val deg = angleDeg(previewStart, snap.point).roundToInt()
                val label = if (isArcPreview) {
                    "HEMI ${formatFeetInches(len)} • Rise ${formatFeetInches(abs(previewBar.effectiveCurveHeightIn))}"
                } else {
                    "${formatFeetInches(len)}  ∠$deg°" +
                        if (snap.type == SnapType.ENDPOINT || snap.type == SnapType.ON_BAR) "  ● LINK" else ""
                }
                val midWorld = previewBar.arcApex
                val midScreen = worldToScreen(midWorld)
                val mid = Offset(midScreen.x, midScreen.y - 22f * density)
                drawDynamicBubble(mid, label, textPaints, density, w, h)
            }

            // OSNAP Indicator Glyph
            drawOsnapGlyph(cursorPx, snap.type, textPaints, density)
        }

        // 12. Empty canvas hint
        if (cad.bars.isEmpty() && cad.chainAnchor == null && hoverSnap == null) {
            val cx = rulerSizePx + (w - rulerSizePx) / 2f
            val cy = rulerSizePx + (h - rulerSizePx) / 2f
            drawContext.canvas.nativeCanvas.apply {
                drawText("TAP OR DRAG TO DRAW REAL-SCALE LINES", cx, cy - 8f * density, textPaints.hintTitle)
                drawText("Origin (0', 0') at orange floor line • Pinch to zoom", cx, cy + 12f * density, textPaints.hintSub)
            }
        }
        } // end clipRect

        // 13. Top & Left Architectural Real-Scale Rulers (drawn on top so grid never bleeds over!)
        drawRulers(
            w = w,
            h = h,
            rulerSize = rulerSizePx,
            pxPerInch = pxPerInch,
            originX = originX,
            originY = originY,
            paints = textPaints,
            density = density,
        )
    }
}

private fun angleDeg(a: Point2D, b: Point2D): Double {
    var d = atan2(b.y - a.y, b.x - a.x) * 180.0 / PI
    if (d < 0) d += 360.0
    return d
}

private fun DrawScope.drawRealScaleGrid(
    w: Float,
    h: Float,
    rulerSize: Float,
    pxPerInch: Float,
    originX: Float,
    originY: Float,
    preferredMinorIn: Double,
) {
    val minWorldX = floor((-originX / pxPerInch).toDouble())
    val maxWorldX = ceil(((w - rulerSize - originX) / pxPerInch).toDouble())
    val minWorldY = floor(((originY - (h - rulerSize)) / pxPerInch).toDouble())
    val maxWorldY = ceil((originY / pxPerInch).toDouble())

    val minorStep = CadMath.chooseMinorGridInches(preferredMinorIn, pxPerInch)
    val startX = floor(minWorldX / minorStep) * minorStep
    val startY = floor(minWorldY / minorStep) * minorStep

    var wx = startX
    var safety = 0
    while (wx <= maxWorldX && safety < 240) {
        val sx = rulerSize + originX + (wx * pxPerInch).toFloat()
        if (sx >= rulerSize) {
            val isMajor = abs(wx % 12.0) < 0.01 || abs(abs(wx % 12.0) - 12.0) < 0.01
            val isOrigin = abs(wx) < 0.01
            drawLine(
                color = when {
                    isOrigin -> AppColors.CadFloorLine.copy(alpha = 0.7f)
                    isMajor -> AppColors.CadGridMajor
                    else -> AppColors.CadGridMinor
                },
                start = Offset(sx, rulerSize),
                end = Offset(sx, h),
                strokeWidth = if (isOrigin) 1.6f else if (isMajor) 1.1f else 0.7f,
            )
        }
        wx += minorStep
        safety++
    }

    var wy = startY
    safety = 0
    while (wy <= maxWorldY && safety < 240) {
        val sy = rulerSize + originY - (wy * pxPerInch).toFloat()
        if (sy >= rulerSize) {
            val isMajor = abs(wy % 12.0) < 0.01 || abs(abs(wy % 12.0) - 12.0) < 0.01
            val isFloor = abs(wy) < 0.01
            drawLine(
                color = when {
                    isFloor -> AppColors.CadFloorLine
                    isMajor -> AppColors.CadGridMajor
                    else -> AppColors.CadGridMinor
                },
                start = Offset(rulerSize, sy),
                end = Offset(w, sy),
                strokeWidth = if (isFloor) 2.2f else if (isMajor) 1.1f else 0.7f,
            )
        }
        wy += minorStep
        safety++
    }
}

private fun DrawScope.drawRulers(
    w: Float,
    h: Float,
    rulerSize: Float,
    pxPerInch: Float,
    originX: Float,
    originY: Float,
    paints: CadPaints,
    density: Float,
) {
    // Ruler strips background
    drawRect(AppColors.CadRulerBg, Offset(0f, 0f), Size(w, rulerSize))
    drawRect(AppColors.CadRulerBg, Offset(0f, 0f), Size(rulerSize, h))

    val stepIn = CadMath.chooseRulerStepInches(pxPerInch)
    val minWorldX = floor((-originX / pxPerInch) / stepIn).toInt() * stepIn
    val maxWorldX = ceil(((w - rulerSize - originX) / pxPerInch) / stepIn).toInt() * stepIn
    val minWorldY = floor(((originY - (h - rulerSize)) / pxPerInch) / stepIn).toInt() * stepIn
    val maxWorldY = ceil((originY / pxPerInch) / stepIn).toInt() * stepIn

    val native = drawContext.canvas.nativeCanvas

    // Top X-axis ticks
    var tx = minWorldX
    var safety = 0
    while (tx <= maxWorldX && safety < 80) {
        val sx = rulerSize + originX + tx * pxPerInch
        if (sx >= rulerSize + 4f) {
            drawLine(AppColors.WoodDark.copy(alpha = 0.55f), Offset(sx, rulerSize - 6f * density), Offset(sx, rulerSize), 1f * density)
            val label = formatRulerTick(tx)
            native.drawText(label, sx, rulerSize - 9f * density, paints.rulerTextX)
        }
        tx += stepIn
        safety++
    }

    // Left Y-axis ticks
    var ty = minWorldY
    safety = 0
    while (ty <= maxWorldY && safety < 80) {
        val sy = rulerSize + originY - ty * pxPerInch
        if (sy >= rulerSize + 4f) {
            drawLine(AppColors.WoodDark.copy(alpha = 0.55f), Offset(rulerSize - 6f * density, sy), Offset(rulerSize, sy), 1f * density)
            val label = formatRulerTick(ty)
            native.save()
            native.rotate(-90f, rulerSize - 9f * density, sy)
            native.drawText(label, rulerSize - 9f * density, sy, paints.rulerTextY)
            native.restore()
        }
        ty += stepIn
        safety++
    }

    // Corner origin box
    drawRect(AppColors.WoodDark, Offset(0f, 0f), Size(rulerSize, rulerSize))
    native.drawText("FT", rulerSize / 2f, rulerSize / 2f + 3f * density, paints.cornerUnit)

    // Borders
    drawLine(AppColors.CadRulerBorder, Offset(0f, rulerSize), Offset(w, rulerSize), 1.2f * density)
    drawLine(AppColors.CadRulerBorder, Offset(rulerSize, 0f), Offset(rulerSize, h), 1.2f * density)
}

private fun formatRulerTick(inches: Int): String {
    val absIn = abs(inches)
    val sign = if (inches < 0) "-" else ""
    return if (absIn % 12 == 0) {
        "$sign${absIn / 12}'"
    } else {
        "$sign${absIn / 12}'${absIn % 12}\""
    }
}

private fun buildBarPath(bar: CadBar, worldToScreen: (Point2D) -> Offset): Path {
    val pts = bar.samplePoints(if (bar.isCurved) 28 else 2)
    val path = Path()
    val first = worldToScreen(pts.first())
    path.moveTo(first.x, first.y)
    for (i in 1 until pts.size) {
        val sp = worldToScreen(pts[i])
        path.lineTo(sp.x, sp.y)
    }
    return path
}

/** Default arch rise: exact hemisphere (semicircle, half the chord width) curving UPWARD for horizontal bars. */
private fun defaultCurveRise(start: Point2D, end: Point2D): Double {
    val chord = start.distanceTo(end)
    val mag = (chord / 2.0).coerceAtLeast(0.5)
    // If drawing right-to-left horizontally, negate so the hemisphere STILL rises upward naturally!
    return if (end.x < start.x - 0.5 && abs(end.y - start.y) < abs(end.x - start.x)) -mag else mag
}

private fun DrawScope.drawSpacingGuide(
    guide: SpacingGuide,
    worldToScreen: (Point2D) -> Offset,
    paints: CadPaints,
    density: Float,
) {
    val p1 = worldToScreen(guide.from)
    val p2 = worldToScreen(guide.to)
    if ((p2 - p1).getDistance() < 16f * density) return

    val col = if (guide.isLive) AppColors.CadSnapInt else AppColors.CadSnapMid.copy(alpha = 0.85f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(5f * density, 3.5f * density), 0f)
    drawLine(
        color = col,
        start = p1,
        end = p2,
        strokeWidth = if (guide.isLive) 1.8f * density else 1.15f * density,
        pathEffect = dash,
    )
    // End ticks perpendicular to guide line
    val tick = 4.5f * density
    if (guide.isVerticalGap) {
        drawLine(col, Offset(p1.x - tick, p1.y), Offset(p1.x + tick, p1.y), strokeWidth = 1.4f * density)
        drawLine(col, Offset(p2.x - tick, p2.y), Offset(p2.x + tick, p2.y), strokeWidth = 1.4f * density)
    } else {
        drawLine(col, Offset(p1.x, p1.y - tick), Offset(p1.x, p1.y + tick), strokeWidth = 1.4f * density)
        drawLine(col, Offset(p2.x, p2.y - tick), Offset(p2.x, p2.y + tick), strokeWidth = 1.4f * density)
    }

    val mx = (p1.x + p2.x) / 2f
    val my = (p1.y + p2.y) / 2f
    val txt = (if (guide.isVerticalGap) "↕ " else "↔ ") + formatFeetInches(guide.distanceIn)
    val tp = if (guide.isLive) paints.spacingLiveText else paints.spacingText
    val bgP = if (guide.isLive) paints.spacingLiveBg else paints.spacingBg
    val tw = tp.measureText(txt)
    val rect = RectF(mx - tw / 2f - 5f * density, my - 7.5f * density, mx + tw / 2f + 5f * density, my + 5.8f * density)
    val native = drawContext.canvas.nativeCanvas
    native.drawRoundRect(rect, 4f * density, 4f * density, bgP)
    native.drawRoundRect(rect, 4f * density, 4f * density, if (guide.isLive) paints.spacingLiveBorder else paints.spacingBorder)
    native.drawText(txt, mx, my + 2.4f * density, tp)
}

private fun DrawScope.drawOverallDimensions(
    bars: List<CadBar>,
    worldToScreen: (Point2D) -> Offset,
    paints: CadPaints,
    density: Float,
) {
    val (minPt, maxPt, ok) = CadMath.boundsOf(bars.flatMap { it.geometryPoints })
    if (!ok) return
    val tl = worldToScreen(Point2D(minPt.x, maxPt.y))
    val br = worldToScreen(Point2D(maxPt.x, minPt.y))
    val spanW = maxPt.x - minPt.x
    val spanH = maxPt.y - minPt.y
    val native = drawContext.canvas.nativeCanvas
    val dimColor = AppColors.Accent
    val tick = 6f * density

    // Bottom Total Width dimension line
    if (spanW > 1.0) {
        val y = br.y + 30f * density
        drawLine(dimColor.copy(alpha = 0.45f), Offset(tl.x, br.y + 6f * density), Offset(tl.x, y + tick), 0.9f * density)
        drawLine(dimColor.copy(alpha = 0.45f), Offset(br.x, br.y + 6f * density), Offset(br.x, y + tick), 0.9f * density)
        drawLine(dimColor, Offset(tl.x, y), Offset(br.x, y), 1.5f * density)
        drawLine(dimColor, Offset(tl.x, y - tick), Offset(tl.x, y + tick), 1.8f * density)
        drawLine(dimColor, Offset(br.x, y - tick), Offset(br.x, y + tick), 1.8f * density)
        val txt = "W: ${formatFeetInches(spanW)}"
        val tw = paints.overallDim.measureText(txt)
        val midX = (tl.x + br.x) / 2f
        val rect = RectF(midX - tw / 2f - 6f * density, y - 9f * density, midX + tw / 2f + 6f * density, y + 7f * density)
        native.drawRoundRect(rect, 4f * density, 4f * density, paints.overallDimBg)
        native.drawText(txt, midX, y + 3f * density, paints.overallDim)
    }

    // Left Total Height dimension line
    if (spanH > 1.0) {
        val x = tl.x - 32f * density
        drawLine(dimColor.copy(alpha = 0.45f), Offset(tl.x - 6f * density, tl.y), Offset(x - tick, tl.y), 0.9f * density)
        drawLine(dimColor.copy(alpha = 0.45f), Offset(tl.x - 6f * density, br.y), Offset(x - tick, br.y), 0.9f * density)
        drawLine(dimColor, Offset(x, tl.y), Offset(x, br.y), 1.5f * density)
        drawLine(dimColor, Offset(x - tick, tl.y), Offset(x + tick, tl.y), 1.8f * density)
        drawLine(dimColor, Offset(x - tick, br.y), Offset(x + tick, br.y), 1.8f * density)
        val txt = "H: ${formatFeetInches(spanH)}"
        val tw = paints.overallDim.measureText(txt)
        val midY = (tl.y + br.y) / 2f
        native.save()
        native.rotate(-90f, x, midY)
        val rect = RectF(x - tw / 2f - 6f * density, midY - 9f * density, x + tw / 2f + 6f * density, midY + 7f * density)
        native.drawRoundRect(rect, 4f * density, 4f * density, paints.overallDimBg)
        native.drawText(txt, x, midY + 3f * density, paints.overallDim)
        native.restore()
    }
}

private fun DrawScope.drawBarDimensionPill(
    idx: Int,
    bar: CadBar,
    selected: Boolean,
    offsetPx: Float,
    worldToScreen: (Point2D) -> Offset,
    paints: CadPaints,
    density: Float,
) {
    val mid = worldToScreen(bar.midpoint)
    val p1 = worldToScreen(bar.start)
    val p2 = worldToScreen(bar.end)
    val angle = atan2(p2.y - p1.y, p2.x - p1.x)
    val nx = if (bar.isCurved) -bar.chordNormal.x.toFloat() * (if (bar.effectiveCurveHeightIn >= 0) -1f else 1f) else -sin(angle)
    val ny = if (bar.isCurved) bar.chordNormal.y.toFloat() * (if (bar.effectiveCurveHeightIn >= 0) -1f else 1f) else cos(angle)
    val lx = mid.x + nx * offsetPx
    val ly = mid.y + ny * offsetPx
    val txt = if (bar.isCurved) {
        "#$idx ⌒${formatBarLength(bar)}"
    } else {
        "#$idx ${formatBarLength(bar)}"
    }
    val tw = paints.barLabel.measureText(txt)
    val rect = RectF(lx - tw / 2f - 5.5f * density, ly - 8.5f * density, lx + tw / 2f + 5.5f * density, ly + 6f * density)
    val native = drawContext.canvas.nativeCanvas
    native.drawRoundRect(rect, 5f * density, 5f * density, if (selected) paints.barLabelBgSelected else paints.barLabelBg)
    native.drawRoundRect(rect, 5f * density, 5f * density, if (selected) paints.barLabelBorderSel else paints.barLabelBorder)
    native.drawText(txt, lx, ly + 2.5f * density, if (selected) paints.barLabelSelected else paints.barLabel)
}

private fun DrawScope.drawDynamicBubble(
    pos: Offset,
    text: String,
    paints: CadPaints,
    density: Float,
    canvasW: Float,
    canvasH: Float,
) {
    val tw = paints.bubbleText.measureText(text)
    val padX = 8f * density
    val halfW = tw / 2f + padX
    val cx = pos.x.coerceIn(halfW + 12f * density, canvasW - halfW - 12f * density)
    val cy = pos.y.coerceIn(58f * density, canvasH - 36f * density)
    val rect = RectF(cx - halfW, cy - 11f * density, cx + halfW, cy + 9f * density)
    val native = drawContext.canvas.nativeCanvas
    native.drawRoundRect(rect, 99f, 99f, paints.bubbleBg)
    native.drawText(text, cx, cy + 3.2f * density, paints.bubbleText)
}

private fun DrawScope.drawOsnapGlyph(
    center: Offset,
    type: SnapType,
    paints: CadPaints,
    density: Float,
) {
    val r = 9f * density
    val stroke = Stroke(width = 2.4f * density)
    val native = drawContext.canvas.nativeCanvas
    when (type) {
        SnapType.ENDPOINT -> {
            drawRect(AppColors.CadSnapEnd.copy(alpha = 0.22f), Offset(center.x - r, center.y - r), Size(r * 2, r * 2))
            drawRect(AppColors.CadSnapEnd, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = stroke)
            native.drawText("END", center.x + r + 5f * density, center.y - r, paints.snapEnd)
        }
        SnapType.MIDPOINT -> {
            val tri = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r, center.y + r * 0.85f)
                lineTo(center.x - r, center.y + r * 0.85f)
                close()
            }
            drawPath(tri, AppColors.CadSnapMid.copy(alpha = 0.2f))
            drawPath(tri, AppColors.CadSnapMid, style = stroke)
            native.drawText("MID", center.x + r + 5f * density, center.y - r, paints.snapMid)
        }
        SnapType.INTERSECTION -> {
            drawLine(AppColors.CadSnapInt, Offset(center.x - r, center.y - r), Offset(center.x + r, center.y + r), 2.5f * density)
            drawLine(AppColors.CadSnapInt, Offset(center.x + r, center.y - r), Offset(center.x - r, center.y + r), 2.5f * density)
            native.drawText("INT", center.x + r + 5f * density, center.y - r, paints.snapInt)
        }
        SnapType.ON_BAR -> {
            val d = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r, center.y)
                lineTo(center.x, center.y + r)
                lineTo(center.x - r, center.y)
                close()
            }
            drawPath(d, AppColors.CadSnapOnBar.copy(alpha = 0.2f))
            drawPath(d, AppColors.CadSnapOnBar, style = stroke)
            native.drawText("TEE", center.x + r + 5f * density, center.y - r, paints.snapOnBar)
        }
        SnapType.GRID -> {
            drawCircle(AppColors.CadPreview.copy(alpha = 0.5f), radius = 4.5f * density, center = center)
            drawCircle(AppColors.CadPreview, radius = 2.2f * density, center = center)
        }
        SnapType.NONE -> {
            drawCircle(AppColors.CadPreview, radius = 3.2f * density, center = center)
        }
    }
}

private class CadPaints(density: Float) {
    val rulerTextX = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.WoodDark.toArgb()
        textSize = 9.2f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val rulerTextY = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.WoodDark.toArgb()
        textSize = 9.2f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val cornerUnit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.Peach.toArgb()
        textSize = 8.5f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val overallDim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.Accent.toArgb()
        textSize = 10.5f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val overallDimBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xF5FFF7ED.toInt()
    }
    val barLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.WoodDark.toArgb()
        textSize = 9.6f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val barLabelSelected = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 9.8f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val barLabelBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xECFFFFFF.toInt()
    }
    val barLabelBgSelected = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.CadSelected.toArgb()
    }
    val barLabelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f * density
        color = AppColors.Border.toArgb()
    }
    val barLabelBorderSel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = AppColors.CadSelected.toArgb()
    }
    val bubbleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.WoodDark.toArgb()
    }
    val bubbleText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 10.5f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val hintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.WoodDark.toArgb()
        textSize = 12f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val hintSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.Muted.toArgb()
        textSize = 10.2f * density
        textAlign = Paint.Align.CENTER
    }
    val snapEnd = snapLabelPaint(AppColors.CadSnapEnd.toArgb(), density)
    val snapMid = snapLabelPaint(AppColors.CadSnapMid.toArgb(), density)
    val snapInt = snapLabelPaint(AppColors.CadSnapInt.toArgb(), density)
    val snapOnBar = snapLabelPaint(AppColors.CadSnapOnBar.toArgb(), density)

    val spacingText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppColors.CadSnapMid.toArgb()
        textSize = 9.0f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val spacingBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEEF0F9FF.toInt() }
    val spacingBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f * density
        color = 0xAA0284C7.toInt()
    }
    val spacingLiveText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 9.6f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val spacingLiveBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AppColors.CadSnapInt.toArgb() }
    val spacingLiveBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * density
        color = android.graphics.Color.WHITE
    }

    private fun snapLabelPaint(col: Int, density: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = col
        textSize = 9.5f * density
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
}
