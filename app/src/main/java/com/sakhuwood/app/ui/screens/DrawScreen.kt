package com.sakhuwood.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Grid4x4
import androidx.compose.material.icons.outlined.Height
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.CadMath
import com.sakhuwood.app.cad.calculateTimberPrice
import com.sakhuwood.app.cad.fittedSections
import com.sakhuwood.app.cad.formatCft
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.data.CommonWoodSections
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.CadTool
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.OffsetDirection
import com.sakhuwood.app.model.Point2D
import com.sakhuwood.app.model.SnapType
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.model.formatBarLength
import com.sakhuwood.app.model.formatFeetInches
import com.sakhuwood.app.state.AppUiState
import com.sakhuwood.app.state.AppViewModel
import com.sakhuwood.app.ui.components.CadCanvas
import com.sakhuwood.app.ui.components.CompactNumberField
import com.sakhuwood.app.ui.components.LiveCursorHud
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.StatusChip
import com.sakhuwood.app.ui.theme.AppColors
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Full-page AutoCAD-style real-scale drawing workspace.
 * ZERO vertical scrolling — the entire screen is dedicated to the drawing plane!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenQuote: () -> Unit,
) {
    val cad = state.cad
    val calc = state.liveCalc

    var cursorHud by remember { mutableStateOf<LiveCursorHud?>(null) }
    var editingBarId by remember { mutableStateOf<String?>(null) }
    var offsettingBarId by remember { mutableStateOf<String?>(null) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showSpecsSheet by remember { mutableStateOf(false) }
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showSaveCatalogDialog by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var showShutterSheet by remember { mutableStateOf(false) }
    var shutterInitialSection by remember { mutableStateOf(0) }
    var show3DSheet by remember { mutableStateOf(false) }
    var directLengthReq by remember { mutableStateOf<Pair<Point2D, Point2D>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.CadBg),
    ) {
        // ---- 1. Compact Single-Row Top Header (50dp) ----
        Surface(
            color = AppColors.Surface,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(2f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppColors.Bg,
                    border = BorderStroke(1.dp, AppColors.Border),
                    onClick = onBack,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = AppColors.WoodDark,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSpecsSheet = true },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = cad.frameTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = AppColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Outlined.Tune,
                            contentDescription = "Specs",
                            tint = AppColors.Accent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = "${cad.bars.size} ${if (cad.bars.size == 1) "line" else "lines"} • ${formatFeetInches(cad.totalLengthIn)} • ₹${formatInr(calc.priceTotal + state.frameShutterCost * cad.qty, false)}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppColors.Warm,
                    border = BorderStroke(1.dp, AppColors.Border),
                    onClick = { showSaveCatalogDialog = true },
                    enabled = cad.bars.isNotEmpty(),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.BookmarkAdd,
                            contentDescription = "Save to Catalogue",
                            tint = if (cad.bars.isNotEmpty()) AppColors.WoodDark else AppColors.Muted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(5.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppColors.WoodDark,
                    onClick = onOpenQuote,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = AppColors.Peach,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${state.combinedItems.size}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // ---- 2. FULL-PAGE REAL-SCALE CAD CANVAS ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds(),
        ) {
            CadCanvas(
                cad = cad,
                modifier = Modifier.fillMaxSize(),
                onSetAnchor = { vm.setChainAnchor(it) },
                onAddBar = { s, e, closed, curveH -> vm.addDrawnBar(s, e, closed, curveH) },
                onSelectBar = { vm.selectBar(it) },
                onOpenBarEditor = { editingBarId = it },
                onBeginGripDrag = { vm.snapshotUndoBeforeGripDrag() },
                onMoveGripLive = { id, start, pt -> vm.moveBarEndpointLive(id, start, pt) },
                onCurveGripLive = { id, h -> vm.setBarCurveHeightLive(id, h) },
                onHudUpdate = { cursorHud = it },
                onRequestDirectLength = { s, d -> directLengthReq = s to d },
                onTapSection = { idx ->
                    shutterInitialSection = idx
                    showShutterSheet = true
                },
            )

            // Top-left floating quick CAD pills (offset clear of top/left rulers!)
            val shutterCount = remember(cad.bars, cad.fills) { fittedSections(cad.bars, cad.fills).size }
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 34.dp, top = 34.dp, end = 52.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    FloatingPill(
                        label = "Shape ▾",
                        icon = Icons.Outlined.ViewQuilt,
                        onClick = { showTemplatesSheet = true },
                    )
                    FloatingPill(
                        label = if (shutterCount > 0) "Palla / Khidki ($shutterCount)" else "Palla / Khidki",
                        icon = Icons.Outlined.DoorFront,
                        onClick = {
                            shutterInitialSection = 0
                            showShutterSheet = true
                        },
                    )
                    FloatingPill(
                        label = "3D View",
                        icon = Icons.Outlined.Layers,
                        onClick = { show3DSheet = true },
                    )
                    FloatingPill(
                        label = "${cad.sectionShort} ▾",
                        onClick = { showSpecsSheet = true },
                    )
                    val conn = cad.connectivity
                    when {
                        cad.bars.isEmpty() -> Unit
                        conn.isFullyConnected -> StatusChip(
                            label = "Linked (${conn.connectedJointCount})",
                            background = Color(0xFFDCFCE7),
                            foreground = Color(0xFF166534),
                            dotColor = AppColors.CadJointConnected,
                        )
                        else -> StatusChip(
                            label = "${conn.openEndCount} Open • ${conn.connectedJointCount} Joint",
                            background = Color(0xFFFFEDD5),
                            foreground = Color(0xFF9A3412),
                            dotColor = AppColors.CadJointOpen,
                        )
                    }
                }

                // Live coordinate & snap HUD when interacting
                val hud = cursorHud
                if (hud != null) {
                    val snapName = when (hud.snapType) {
                        SnapType.ENDPOINT -> "END □"
                        SnapType.MIDPOINT -> "MID △"
                        SnapType.INTERSECTION -> "INT ✕"
                        SnapType.ON_BAR -> "TEE ◇"
                        SnapType.GRID -> "GRID"
                        SnapType.NONE -> "FREE"
                    }
                    Surface(
                        color = AppColors.WoodDark.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val customLbl = hud.customLabel
                            if (customLbl != null) {
                                Text(
                                    text = customLbl,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF7DD3FC),
                                )
                            } else {
                                Text(
                                    text = "X ${formatFeetInches(hud.worldPt.x)}  Y ${formatFeetInches(hud.worldPt.y)}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = snapName,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = if (hud.isConnectedSnap) Color(0xFF86EFAC) else AppColors.Peach,
                                )
                            }
                        }
                    }
                }
            }

            // Right-edge compact CAD drafting toggle rail
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CadRailIcon(Icons.Outlined.FitScreen, "FIT", false) { vm.triggerZoomFit() }
                CadRailIcon(Icons.Outlined.Straighten, "90°", cad.orthoLock) { vm.toggleOrtho() }
                CadRailIcon(Icons.Outlined.MyLocation, "SNAP", cad.osnapEnabled) { vm.toggleOsnap() }
                CadRailIcon(Icons.Outlined.Grid4x4, "${fmtDim(cad.gridStepIn)}\"", cad.gridSnapEnabled) { vm.cycleGridStep() }
                CadRailIcon(Icons.Outlined.Height, "DIM", cad.showSpacingGuides) { vm.toggleSpacingGuides() }
                CadRailIcon(Icons.Outlined.Link, "CHAIN", cad.chainMode) { vm.toggleChainMode() }
                CadRailIcon(Icons.Outlined.Layers, "3D", show3DSheet) { show3DSheet = true }
                CadRailIcon(Icons.AutoMirrored.Filled.Undo, "UNDO", false, enabled = cad.canUndo) { vm.undo() }
                CadRailIcon(Icons.AutoMirrored.Filled.Redo, "REDO", false, enabled = cad.canRedo) { vm.redo() }
            }

            // Active chain bar helper pill (bottom-center inside canvas): Finish Chain OR Enter Exact Length!
            val anchor = cad.chainAnchor
            if (anchor != null && (cad.activeTool == CadTool.LINE || cad.activeTool == CadTool.ARC)) {
                Surface(
                    color = AppColors.CadPreview,
                    shape = RoundedCornerShape(99.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (cad.activeTool == CadTool.ARC) {
                                "Tap end point for Curve"
                            } else {
                                "Chain (${formatFeetInches(anchor.x)}, ${formatFeetInches(anchor.y)})"
                            },
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(99.dp),
                            onClick = {
                                val dir = cursorHud?.previewDirection ?: Point2D(1.0, 0.0)
                                directLengthReq = anchor to dir
                            },
                        ) {
                            Text(
                                text = "Type Len",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = AppColors.CadPreview,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(99.dp),
                            onClick = { vm.setChainAnchor(null) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("End", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            } else if (cad.selectedBarId != null) {
                val sel = cad.bars.firstOrNull { it.id == cad.selectedBarId }
                if (sel != null) {
                    Surface(
                        color = AppColors.WoodDark,
                        shape = RoundedCornerShape(99.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Text(
                                text = "${if (sel.isCurved) "⌒ " else ""}${sel.orientationName}: ${formatBarLength(sel)}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.Peach,
                            )
                            Surface(
                                color = AppColors.CadSnapInt,
                                shape = RoundedCornerShape(99.dp),
                                onClick = { offsettingBarId = sel.id },
                            ) {
                                Text(
                                    text = "Offset",
                                    fontSize = 10.2.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Surface(
                                color = AppColors.Accent,
                                shape = RoundedCornerShape(99.dp),
                                onClick = { editingBarId = sel.id },
                            ) {
                                Text(
                                    text = "Edit / Curve",
                                    fontSize = 10.2.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete",
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { vm.deleteBar(sel.id) },
                            )
                        }
                    }
                }
            }
        }

        // ---- 3. Compact Single-Row Bottom Tool Dock (60dp) ----
        Surface(
            color = AppColors.Surface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(2f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockToolBtn(
                    icon = Icons.Outlined.Timeline,
                    label = "Line",
                    active = cad.activeTool == CadTool.LINE,
                    modifier = Modifier.weight(1f),
                ) { vm.setTool(CadTool.LINE) }

                DockToolBtn(
                    icon = Icons.Outlined.RoundedCorner,
                    label = "Curve",
                    active = cad.activeTool == CadTool.ARC,
                    modifier = Modifier.weight(1f),
                ) { vm.setTool(CadTool.ARC) }

                DockToolBtn(
                    icon = Icons.Outlined.OpenWith,
                    label = "Select",
                    active = cad.activeTool == CadTool.SELECT,
                    modifier = Modifier.weight(1f),
                ) { vm.setTool(CadTool.SELECT) }

                DockToolBtn(
                    icon = Icons.Outlined.PanTool,
                    label = "Pan",
                    active = cad.activeTool == CadTool.PAN,
                    modifier = Modifier.weight(1f),
                ) { vm.setTool(CadTool.PAN) }

                DockToolBtn(
                    icon = Icons.Outlined.Add,
                    label = "More",
                    active = false,
                    modifier = Modifier.weight(1f),
                ) { showQuickAddSheet = true }

                PillButton(
                    label = "Save",
                    icon = Icons.Outlined.Save,
                    enabled = cad.bars.isNotEmpty(),
                    background = AppColors.Accent,
                    height = 44.dp,
                    modifier = Modifier.weight(1.38f),
                    onClick = { showSaveSheet = true },
                )
            }
        }
    }

    // ---------------- Modal Bottom Sheets ----------------

    val barToEdit = editingBarId?.let { id -> cad.bars.firstOrNull { it.id == id } }
    if (barToEdit != null) {
        BarDimensionSheet(
            bar = barToEdit,
            barIndex = cad.bars.indexOfFirst { it.id == barToEdit.id } + 1,
            startConnected = barToEdit.id in cad.connectivity.startConnectedBarIds,
            endConnected = barToEdit.id in cad.connectivity.endConnectedBarIds,
            onDismiss = { editingBarId = null },
            onApplyLength = { inches, stretch ->
                vm.resizeBar(barToEdit.id, inches, stretch)
                editingBarId = null
            },
            onApplyCurve = { curveH ->
                vm.setBarCurveHeight(barToEdit.id, curveH)
            },
            onOpenOffset = {
                editingBarId = null
                offsettingBarId = barToEdit.id
            },
            onSplit = {
                vm.splitBar(barToEdit.id)
                editingBarId = null
            },
            onDelete = {
                vm.deleteBar(barToEdit.id)
                editingBarId = null
            },
        )
    }

    val barToOffset = offsettingBarId?.let { id -> cad.bars.firstOrNull { it.id == id } }
    if (barToOffset != null) {
        OffsetBarSheet(
            bar = barToOffset,
            onApply = { dir, distIn ->
                vm.offsetBar(barToOffset.id, dir, distIn)
                offsettingBarId = null
            },
            onDismiss = { offsettingBarId = null },
        )
    }

    if (showSaveCatalogDialog) {
        SaveToCatalogDialog(
            defaultName = cad.frameTitle,
            defaultCategory = if (cad.bars.any { it.isCurved }) "Curves" else "Custom",
            onSave = { name, category ->
                vm.saveCurrentFrameToCatalog(name, category)
                showSaveCatalogDialog = false
            },
            onDismiss = { showSaveCatalogDialog = false },
        )
    }

    if (show3DSheet) {
        View3DSheet(
            cad = cad,
            onSelectSection = { idx ->
                show3DSheet = false
                shutterInitialSection = idx
                showShutterSheet = true
            },
            onDismiss = { show3DSheet = false },
        )
    }

    if (showShutterSheet) {
        ShutterSheet(
            cad = cad,
            pallaRate = state.pallaRate,
            khidkiRate = state.khidkiRate,
            initialSectionIndex = shutterInitialSection,
            onApply = { fills, palla, khidki ->
                vm.setShutters(fills, palla, khidki)
                showShutterSheet = false
            },
            onDismiss = { showShutterSheet = false },
        )
    }

    if (showSaveSheet) {
        SaveFrameSheet(
            title = cad.frameTitle,
            initialRemark = cad.remark,
            onSave = { remark ->
                showSaveSheet = false
                vm.setRemark(remark)
                vm.saveCurrentFrameToQuote(navigateToQuote = true)
            },
            onDismiss = { showSaveSheet = false },
        )
    }

    if (showTemplatesSheet) {
        TemplatesSheet(
            current = cad.currentTemplate,
            onSelect = { tpl ->
                vm.loadTemplate(tpl)
                showTemplatesSheet = false
            },
            onDismiss = { showTemplatesSheet = false },
        )
    }

    if (showSpecsSheet) {
        FrameSpecsSheet(
            state = state,
            onApply = { w, b, q, rate, name ->
                vm.setRate(rate)
                vm.updateFrameSpecs(w, b, q, name)
                showSpecsSheet = false
            },
            onSaveToCatalog = { name ->
                vm.saveCurrentFrameToCatalog(name)
                showSpecsSheet = false
            },
            onDismiss = { showSpecsSheet = false },
        )
    }

    if (showQuickAddSheet) {
        QuickAddMemberSheet(
            onAdd = { kind ->
                vm.quickAddMember(kind)
                showQuickAddSheet = false
            },
            onSingleCalc = {
                showQuickAddSheet = false
                vm.openSingleCalcModal()
            },
            onSaveToCatalog = {
                showQuickAddSheet = false
                showSaveCatalogDialog = true
            },
            onClearAll = {
                vm.loadTemplate(FrameTemplateType.BLANK)
                showQuickAddSheet = false
            },
            onDismiss = { showQuickAddSheet = false },
        )
    }

    val directReq = directLengthReq
    if (directReq != null) {
        DirectLengthSheet(
            initialDir = directReq.second,
            onPlace = { lengthIn, dir ->
                vm.addBarByExactLength(directReq.first, dir, lengthIn)
                directLengthReq = null
            },
            onDismiss = { directLengthReq = null },
        )
    }

    if (state.showSingleCalcOnDraw) {
        SingleWoodCalcSheet(
            ratePerCft = state.ratePerCft,
            initialW = cad.widthIn,
            initialB = cad.breadthIn,
            onAdd = { ft, inch, w, b, q -> vm.addSingleWoodItem(ft, inch, w, b, q) },
            onDismiss = { vm.dismissSingleCalcModal() },
        )
    }
}

@Composable
private fun FloatingPill(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Surface(
        color = Color.White.copy(alpha = 0.94f),
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, AppColors.Border),
        shadowElevation = 2.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = AppColors.WoodDark, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AppColors.WoodDark,
            )
        }
    }
}

@Composable
private fun CadRailIcon(
    icon: ImageVector,
    tag: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = when {
            active -> AppColors.WoodDark
            else -> Color.White.copy(alpha = if (enabled) 0.92f else 0.5f)
        },
        border = BorderStroke(1.dp, if (active) AppColors.WoodDark else AppColors.Border),
        shadowElevation = if (active) 3.dp else 1.dp,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(width = 44.dp, height = 40.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Icon(
                icon,
                contentDescription = tag,
                tint = when {
                    active -> AppColors.Peach
                    enabled -> AppColors.WoodDark
                    else -> AppColors.Muted.copy(alpha = 0.45f)
                },
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = tag,
                fontSize = 7.8.sp,
                fontWeight = FontWeight.Black,
                color = when {
                    active -> Color.White
                    enabled -> AppColors.Muted
                    else -> AppColors.Muted.copy(alpha = 0.45f)
                },
            )
        }
    }
}

@Composable
private fun DockToolBtn(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (active) AppColors.Warm else Color.Transparent,
        border = if (active) BorderStroke(1.5.dp, AppColors.WoodDark) else null,
        onClick = onClick,
        modifier = modifier.height(46.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) AppColors.Accent else AppColors.Muted,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (active) AppColors.WoodDark else AppColors.Muted,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarDimensionSheet(
    bar: CadBar,
    barIndex: Int,
    startConnected: Boolean,
    endConnected: Boolean,
    onDismiss: () -> Unit,
    onApplyLength: (Double, Boolean) -> Unit,
    onApplyCurve: (Double) -> Unit,
    onOpenOffset: () -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit,
) {
    val (initFt, initIn) = bar.normalizedFtIn
    var ftTxt by remember(bar.id) { mutableStateOf(initFt.toString()) }
    var inTxt by remember(bar.id) { mutableStateOf(fmtDim(initIn)) }
    var stretchConnected by remember { mutableStateOf(true) }
    var curveRiseIn by remember(bar.id, bar.curveHeightIn) { mutableStateOf(bar.effectiveCurveHeightIn) }

    val totalIn = max(1.0, (ftTxt.toIntOrNull() ?: 0) * 12.0 + CadMath.parseDoubleOr(inTxt, 0.0))
    val previewCurved = bar.copy(curveHeightIn = curveRiseIn)

    fun adjustBy(deltaIn: Double) {
        val next = max(1.0, totalIn + deltaIn)
        val totalQ = (next * 4.0).roundToInt()
        ftTxt = (totalQ / 48).toString()
        inTxt = fmtDim((totalQ % 48) / 4.0)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Piece #$barIndex — ${bar.orientationName}",
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 3.dp)) {
                        StatusChip(
                            label = if (startConnected) "Start Linked" else "Start Open",
                            background = if (startConnected) Color(0xFFDCFCE7) else Color(0xFFFFEDD5),
                            foreground = if (startConnected) Color(0xFF166534) else Color(0xFF9A3412),
                            dotColor = if (startConnected) AppColors.CadJointConnected else AppColors.CadJointOpen,
                        )
                        StatusChip(
                            label = if (endConnected) "End Linked" else "End Open",
                            background = if (endConnected) Color(0xFFDCFCE7) else Color(0xFFFFEDD5),
                            foreground = if (endConnected) Color(0xFF166534) else Color(0xFF9A3412),
                            dotColor = if (endConnected) AppColors.CadJointConnected else AppColors.CadJointOpen,
                        )
                    }
                }
                Text(
                    text = formatFeetInches(if (kotlin.math.abs(curveRiseIn) >= 0.25) previewCurved.lengthIn else totalIn),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    color = AppColors.Accent,
                )
            }

            // ---- Curve / Arch Controls (capped to true hemisphere: max rise = half width) ----
            val maxRise = (bar.chordLengthIn / 2.0).coerceAtLeast(1.0)
            Surface(
                color = AppColors.WarmCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AppColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.RoundedCorner, null, tint = AppColors.CadSnapMid, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (kotlin.math.abs(curveRiseIn) < 0.25) "Curve: Flat  (Max Hemi: ${formatFeetInches(maxRise)})"
                            else "Curve: ${formatFeetInches(kotlin.math.abs(curveRiseIn))} / ${formatFeetInches(maxRise)}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.WoodDark,
                            modifier = Modifier.weight(1f),
                        )
                        if (kotlin.math.abs(curveRiseIn) >= 0.25) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AppColors.Border),
                                onClick = {
                                    curveRiseIn = -curveRiseIn
                                    onApplyCurve(curveRiseIn)
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Outlined.Flip, null, tint = AppColors.CadSnapMid, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Flip", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.CadSnapMid)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        val sign = if (curveRiseIn < 0) -1.0 else if (bar.end.x < bar.start.x - 0.5 && kotlin.math.abs(bar.end.y - bar.start.y) < 1.0) -1.0 else 1.0
                        val lowRise = (bar.chordLengthIn * 0.25).coerceAtLeast(1.0)
                        val midRise = (bar.chordLengthIn * 0.375).coerceAtLeast(1.5)
                        val curvePresets = listOf(
                            "Flat" to 0.0,
                            "Low" to lowRise * sign,
                            "Mid" to midRise * sign,
                            "Hemi" to maxRise * sign,
                        )
                        curvePresets.forEach { (lbl, valIn) ->
                            val sel = kotlin.math.abs(curveRiseIn - valIn) < 0.4
                            Surface(
                                color = if (sel) AppColors.CadSnapMid else Color.White,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (sel) AppColors.CadSnapMid else AppColors.Border),
                                onClick = {
                                    curveRiseIn = valIn
                                    onApplyCurve(valIn)
                                },
                                modifier = Modifier.weight(1f).height(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) Color.White else AppColors.WoodDark)
                                }
                            }
                        }
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AppColors.Border),
                            onClick = {
                                val next = (kotlin.math.abs(curveRiseIn) - 2.0).coerceIn(0.0, maxRise)
                                curveRiseIn = if (next < 0.25) 0.0 else next * sign
                                onApplyCurve(curveRiseIn)
                            },
                            modifier = Modifier.size(width = 34.dp, height = 32.dp),
                        ) { Box(contentAlignment = Alignment.Center) { Text("-2\"", fontSize = 10.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark) } }
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AppColors.Border),
                            onClick = {
                                val next = (kotlin.math.abs(curveRiseIn) + 2.0).coerceIn(0.0, maxRise)
                                curveRiseIn = next * sign
                                onApplyCurve(curveRiseIn)
                            },
                            modifier = Modifier.size(width = 34.dp, height = 32.dp),
                        ) { Box(contentAlignment = Alignment.Center) { Text("+2\"", fontSize = 10.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark) } }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactNumberField(
                    value = ftTxt,
                    onValueChange = { ftTxt = it },
                    label = "Feet (ft)",
                    integer = true,
                    modifier = Modifier.weight(1f),
                )
                CompactNumberField(
                    value = inTxt,
                    onValueChange = { inTxt = it },
                    label = "Inches (in)",
                    modifier = Modifier.weight(1f),
                )
            }

            // Quick nudge buttons
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                for (step in listOf(-6.0 to "-6\"", -1.0 to "-1\"", 1.0 to "+1\"", 6.0 to "+6\"")) {
                    Surface(
                        color = AppColors.Bg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AppColors.Border),
                        onClick = { adjustBy(step.first) },
                        modifier = Modifier.weight(1f).height(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(step.second, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = AppColors.WoodDark)
                        }
                    }
                }
            }

            // Common length presets
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val presets = listOf(24 to "2'-0\"", 30 to "2'-6\"", 36 to "3'-0\"", 42 to "3'-6\"", 48 to "4'-0\"", 60 to "5'-0\"", 78 to "6'-6\"", 84 to "7'-0\"", 96 to "8'-0\"")
                items(presets) { (inches, lbl) ->
                    Surface(
                        color = AppColors.Warm,
                        shape = RoundedCornerShape(99.dp),
                        onClick = {
                            ftTxt = (inches / 12).toString()
                            inTxt = (inches % 12).toString()
                        },
                    ) {
                        Text(
                            lbl,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.WoodDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Stretch Connected Bars", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, color = AppColors.Ink)
                    Text("Keeps frame corners locked & real-scaled", fontSize = 10.sp, color = AppColors.Muted)
                }
                Switch(
                    checked = stretchConnected,
                    onCheckedChange = { stretchConnected = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AppColors.Accent),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                PillButton(
                    label = "Offset Copy",
                    icon = Icons.Outlined.ContentCopy,
                    background = Color(0xFFECFDF5),
                    foreground = AppColors.CadSnapInt,
                    borderColor = AppColors.CadSnapInt.copy(alpha = 0.4f),
                    fontSize = 11.5f,
                    onClick = onOpenOffset,
                    modifier = Modifier.weight(1.25f),
                )
                PillButton(
                    label = "Split",
                    icon = Icons.Outlined.CallSplit,
                    background = AppColors.Bg,
                    foreground = AppColors.WoodDark,
                    borderColor = AppColors.Border,
                    fontSize = 11.5f,
                    onClick = onSplit,
                    modifier = Modifier.weight(0.85f),
                )
                PillButton(
                    label = "Delete",
                    icon = Icons.Outlined.DeleteOutline,
                    background = Color(0xFFFEE2E2),
                    foreground = AppColors.Danger,
                    fontSize = 11.5f,
                    onClick = onDelete,
                    modifier = Modifier.weight(0.9f),
                )
                PillButton(
                    label = "Apply",
                    icon = Icons.Outlined.Check,
                    background = AppColors.Accent,
                    fontSize = 11.8f,
                    onClick = { onApplyLength(totalIn, stretchConnected) },
                    modifier = Modifier.weight(1.05f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OffsetBarSheet(
    bar: CadBar,
    onApply: (OffsetDirection, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val isHoriz = bar.isHorizontal || kotlin.math.abs(bar.end.x - bar.start.x) >= kotlin.math.abs(bar.end.y - bar.start.y)
    var dir by remember(bar.id) { mutableStateOf(if (isHoriz) OffsetDirection.BELOW else OffsetDirection.RIGHT) }
    var ftTxt by remember(bar.id) { mutableStateOf("2") }
    var inTxt by remember(bar.id) { mutableStateOf("6") }

    val distIn = max(0.5, (ftTxt.toIntOrNull() ?: 0) * 12.0 + CadMath.parseDoubleOr(inTxt, 0.0))

    val coordSummary = when (dir) {
        OffsetDirection.BELOW -> "Y = ${formatFeetInches(bar.start.y - distIn)} (${formatFeetInches(distIn)} below Y = ${formatFeetInches(bar.start.y)})"
        OffsetDirection.ABOVE -> "Y = ${formatFeetInches(bar.start.y + distIn)} (${formatFeetInches(distIn)} above Y = ${formatFeetInches(bar.start.y)})"
        OffsetDirection.LEFT -> "X = ${formatFeetInches(bar.start.x - distIn)} (${formatFeetInches(distIn)} left of X = ${formatFeetInches(bar.start.x)})"
        OffsetDirection.RIGHT -> "X = ${formatFeetInches(bar.start.x + distIn)} (${formatFeetInches(distIn)} right of X = ${formatFeetInches(bar.start.x)})"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Place Parallel Line at Exact Distance",
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Black,
                color = AppColors.WoodDark,
            )
            Text(
                "Copy \"${bar.orientationName}\" parallel — exact gap from this line.",
                fontSize = 11.5.sp,
                color = AppColors.Muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val options = if (isHoriz) {
                    listOf(OffsetDirection.BELOW, OffsetDirection.ABOVE, OffsetDirection.LEFT, OffsetDirection.RIGHT)
                } else {
                    listOf(OffsetDirection.RIGHT, OffsetDirection.LEFT, OffsetDirection.BELOW, OffsetDirection.ABOVE)
                }
                options.forEach { d ->
                    val sel = d == dir
                    Surface(
                        color = if (sel) AppColors.CadSnapInt else AppColors.Bg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) AppColors.CadSnapInt else AppColors.Border),
                        onClick = { dir = d },
                        modifier = Modifier.weight(1f).height(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                d.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (sel) Color.White else AppColors.WoodDark,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactNumberField(ftTxt, { ftTxt = it }, "Feet (ft)", Modifier.weight(1f), integer = true)
                CompactNumberField(inTxt, { inTxt = it }, "Inches (in)", Modifier.weight(1f))
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val presets = listOf(6 to "6\"", 12 to "1'-0\"", 18 to "1'-6\"", 24 to "2'-0\"", 30 to "2'-6\"", 36 to "3'-0\"", 42 to "3'-6\"", 48 to "4'-0\"")
                items(presets) { (inches, lbl) ->
                    val sel = kotlin.math.abs(distIn - inches) < 0.2
                    Surface(
                        color = if (sel) AppColors.WoodDark else AppColors.Warm,
                        shape = RoundedCornerShape(99.dp),
                        onClick = {
                            ftTxt = (inches / 12).toString()
                            inTxt = (inches % 12).toString()
                        },
                    ) {
                        Text(
                            lbl,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (sel) AppColors.Peach else AppColors.WoodDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Surface(
                color = Color(0xFFF0FDFA),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AppColors.CadSnapInt.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "New bar at $coordSummary",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.CadSnapInt,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
            PillButton(
                label = "Place Line ${formatFeetInches(distIn)} ${dir.label}",
                icon = Icons.Outlined.Check,
                background = AppColors.CadSnapInt,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onApply(dir, distIn) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToCatalogDialog(
    defaultName: String,
    defaultCategory: String = "Custom",
    onSave: (name: String, category: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var nameTxt by remember { mutableStateOf(defaultName) }
    var category by remember { mutableStateOf(defaultCategory) }
    val categories = listOf("Custom", "Doors", "Curves", "Windows", "Vents")

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Add to Design Catalogue", fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            OutlinedTextField(
                value = nameTxt,
                onValueChange = { nameTxt = it },
                label = { Text("Design Name") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(categories) { cat ->
                    val sel = category == cat
                    Surface(
                        color = if (sel) AppColors.WoodDark else AppColors.Warm,
                        shape = RoundedCornerShape(99.dp),
                        onClick = { category = cat },
                    ) {
                        Text(
                            cat,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (sel) AppColors.Peach else AppColors.WoodDark,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            PillButton(
                label = "Save Design",
                icon = Icons.Outlined.BookmarkAdd,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSave(nameTxt, category) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplatesSheet(
    current: FrameTemplateType,
    onSelect: (FrameTemplateType) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Real-Scale Templates", fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            val rows = FrameTemplateType.entries.chunked(3)
            rows.forEach { chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    chunk.forEach { tpl ->
                        val spec = CadEngine.templateSpec(tpl)
                        val active = tpl == current
                        Surface(
                            color = if (active) AppColors.Warm else AppColors.Bg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(if (active) 2.dp else 1.dp, if (active) AppColors.Accent else AppColors.Border),
                            onClick = { onSelect(tpl) },
                            modifier = Modifier.weight(1f).height(88.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(6.dp),
                            ) {
                                Canvas(modifier = Modifier.size(44.dp)) {
                                    if (spec.bars.isEmpty()) {
                                        drawRect(AppColors.Border, style = Stroke(2f))
                                    } else {
                                        val pts = spec.bars.flatMap { it.geometryPoints }
                                        val (minP, maxP, _) = CadMath.boundsOf(pts)
                                        val sw = max(12.0, maxP.x - minP.x).toFloat()
                                        val sh = max(12.0, maxP.y - minP.y).toFloat()
                                        val sc = kotlin.math.min(size.width / sw, size.height / sh) * 0.85f
                                        val cx = (minP.x + maxP.x) / 2.0
                                        val cy = (minP.y + maxP.y) / 2.0
                                        for (b in spec.bars) {
                                            val sampled = b.samplePoints(if (b.isCurved) 18 else 2)
                                            val path = Path()
                                            sampled.forEachIndexed { idx, pt ->
                                                val sx = size.width / 2f + ((pt.x - cx) * sc).toFloat()
                                                val sy = size.height / 2f - ((pt.y - cy) * sc).toFloat()
                                                if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                                            }
                                            drawPath(path, AppColors.WoodDark, style = Stroke(width = 4.2f, cap = StrokeCap.Square))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(tpl.label, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark, maxLines = 1)
                            }
                        }
                    }
                    repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrameSpecsSheet(
    state: AppUiState,
    onApply: (widthIn: Double, breadthIn: Double, qty: Int, rate: Double, name: String) -> Unit,
    onSaveToCatalog: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cad = state.cad
    var wTxt by remember { mutableStateOf(fmtDim(cad.widthIn)) }
    var bTxt by remember { mutableStateOf(fmtDim(cad.breadthIn)) }
    var qtyTxt by remember { mutableStateOf(cad.qty.toString()) }
    var rateTxt by remember { mutableStateOf(fmtDim(state.ratePerCft)) }
    var nameTxt by remember { mutableStateOf(cad.frameTitle) }

    val w = max(0.5, CadMath.parseDoubleOr(wTxt, cad.widthIn))
    val b = max(0.5, CadMath.parseDoubleOr(bTxt, cad.breadthIn))
    val q = max(1, qtyTxt.toIntOrNull() ?: cad.qty)
    val r = max(1.0, CadMath.parseDoubleOr(rateTxt, state.ratePerCft))
    val previewCalc = calculateTimberPrice(cad.totalLengthFt, w, b, r, q)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Frame Section & Pricing", fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)

            OutlinedTextField(
                value = nameTxt,
                onValueChange = { nameTxt = it },
                label = { Text("Frame Name / Description") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CommonWoodSections) { preset ->
                    val selected = w == preset.widthIn && b == preset.breadthIn
                    Surface(
                        color = if (selected) AppColors.WoodDark else AppColors.Warm,
                        shape = RoundedCornerShape(99.dp),
                        onClick = {
                            wTxt = fmtDim(preset.widthIn)
                            bTxt = fmtDim(preset.breadthIn)
                        },
                    ) {
                        Text(
                            text = preset.shortLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) AppColors.Peach else AppColors.WoodDark,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumberField(wTxt, { wTxt = it }, "Width (in)", Modifier.weight(1f))
                CompactNumberField(bTxt, { bTxt = it }, "Breadth (in)", Modifier.weight(1f))
                CompactNumberField(qtyTxt, { qtyTxt = it }, "Qty", Modifier.weight(0.8f), integer = true)
                CompactNumberField(rateTxt, { rateTxt = it }, "Rate ₹", Modifier.weight(1.1f))
            }

            Surface(
                color = AppColors.WoodDark,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Total: ${formatFeetInches(cad.totalLengthIn)} • ${formatCft(previewCalc.cftTotal)} CFT",
                            fontSize = 11.sp,
                            color = AppColors.Gold,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "(L × W × B) ÷ 144 × Rate",
                            fontSize = 9.5.sp,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }
                    Text(
                        "₹${formatInr(previewCalc.priceTotal)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PillButton(
                    label = "To Catalogue",
                    icon = Icons.Outlined.BookmarkAdd,
                    background = AppColors.Warm,
                    foreground = AppColors.WoodDark,
                    borderColor = AppColors.Border,
                    height = 46.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { onSaveToCatalog(nameTxt) },
                )
                PillButton(
                    label = "Apply Specs",
                    icon = Icons.Outlined.Check,
                    height = 46.dp,
                    modifier = Modifier.weight(1.2f),
                    onClick = { onApply(w, b, q, r, nameTxt) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddMemberSheet(
    onAdd: (String) -> Unit,
    onSingleCalc: () -> Unit,
    onSaveToCatalog: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Quick Add & Drawing Actions", fontSize = 16.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(label = "Center Vertical", icon = Icons.Outlined.Add, background = AppColors.WoodDark, modifier = Modifier.weight(1f), onClick = { onAdd("vertical") })
                PillButton(label = "Cross Horizontal", icon = Icons.Outlined.Add, background = AppColors.WoodMid, modifier = Modifier.weight(1f), onClick = { onAdd("horizontal") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(label = "Top Arch Curve", icon = Icons.Outlined.RoundedCorner, background = AppColors.CadSnapMid, modifier = Modifier.weight(1f), onClick = { onAdd("arch") })
                PillButton(label = "Extra Side Post", icon = Icons.Outlined.Add, background = AppColors.Bg, foreground = AppColors.WoodDark, borderColor = AppColors.Border, modifier = Modifier.weight(1f), onClick = { onAdd("side") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(label = "Save to Catalogue", icon = Icons.Outlined.BookmarkAdd, background = AppColors.Warm, foreground = AppColors.WoodDark, borderColor = AppColors.Border, modifier = Modifier.weight(1f), onClick = onSaveToCatalog)
                PillButton(label = "Single Wood Calc", icon = Icons.Outlined.Calculate, background = Color(0xFFECFDF5), foreground = AppColors.CadSnapInt, borderColor = AppColors.CadSnapInt.copy(alpha = 0.35f), modifier = Modifier.weight(1f), onClick = onSingleCalc)
            }
            PillButton(label = "Clear Canvas", icon = Icons.Outlined.DeleteOutline, background = Color(0xFFFEE2E2), foreground = AppColors.Danger, modifier = Modifier.fillMaxWidth(), onClick = onClearAll)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectLengthSheet(
    initialDir: Point2D,
    onPlace: (Double, Point2D) -> Unit,
    onDismiss: () -> Unit,
) {
    var ftTxt by remember { mutableStateOf("3") }
    var inTxt by remember { mutableStateOf("6") }
    var chosenDir by remember { mutableStateOf(initialDir) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("AutoCAD Exact Length Input", fontSize = 16.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactNumberField(ftTxt, { ftTxt = it }, "Feet (ft)", Modifier.weight(1f), integer = true)
                CompactNumberField(inTxt, { inTxt = it }, "Inches (in)", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val dirs = listOf(
                    "← Left" to Point2D(-1.0, 0.0),
                    "→ Right" to Point2D(1.0, 0.0),
                    "↑ Up" to Point2D(0.0, 1.0),
                    "↓ Down" to Point2D(0.0, -1.0),
                )
                dirs.forEach { (lbl, vec) ->
                    val sel = kotlin.math.abs(chosenDir.x - vec.x) < 0.2 && kotlin.math.abs(chosenDir.y - vec.y) < 0.2
                    Surface(
                        color = if (sel) AppColors.WoodDark else AppColors.Bg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) AppColors.WoodDark else AppColors.Border),
                        onClick = { chosenDir = vec },
                        modifier = Modifier.weight(1f).height(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) Color.White else AppColors.WoodDark)
                        }
                    }
                }
            }
            PillButton(
                label = "Place Line",
                icon = Icons.Outlined.Check,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val total = (ftTxt.toIntOrNull() ?: 0) * 12.0 + CadMath.parseDoubleOr(inTxt, 0.0)
                    onPlace(total, chosenDir)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleWoodCalcSheet(
    ratePerCft: Double,
    initialW: Double,
    initialB: Double,
    onAdd: (ft: Double, inch: Double, w: Double, b: Double, qty: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var ftTxt by remember { mutableStateOf("7") }
    var inTxt by remember { mutableStateOf("0") }
    var wTxt by remember { mutableStateOf(fmtDim(initialW)) }
    var bTxt by remember { mutableStateOf(fmtDim(initialB)) }
    var qtyTxt by remember { mutableStateOf("1") }

    val ft = max(0.0, CadMath.parseDoubleOr(ftTxt, 0.0))
    val inch = max(0.0, CadMath.parseDoubleOr(inTxt, 0.0))
    val w = max(0.5, CadMath.parseDoubleOr(wTxt, 5.0))
    val b = max(0.5, CadMath.parseDoubleOr(bTxt, 3.0))
    val q = max(1, qtyTxt.toIntOrNull() ?: 1)
    val calc = calculateTimberPrice((ft * 12.0 + inch) / 12.0, w, b, ratePerCft, q)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Single Wood Calculator", fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumberField(ftTxt, { ftTxt = it }, "Length (ft)", Modifier.weight(1f))
                CompactNumberField(inTxt, { inTxt = it }, "Inches (in)", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumberField(wTxt, { wTxt = it }, "Width (in)", Modifier.weight(1f))
                CompactNumberField(bTxt, { bTxt = it }, "Breadth (in)", Modifier.weight(1f))
                CompactNumberField(qtyTxt, { qtyTxt = it }, "Qty", Modifier.weight(0.8f), integer = true)
            }
            Surface(color = AppColors.WoodDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${formatCft(calc.cftTotal)} CFT @ ₹${formatInr(ratePerCft, false)}", fontSize = 11.sp, color = AppColors.Gold)
                        Text("Qty: $q", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                    Text("₹${formatInr(calc.priceTotal)}", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                }
            }
            PillButton(
                label = "Add to Quotation",
                icon = Icons.Outlined.Add,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAdd(ft, inch, w, b, q) },
            )
        }
    }
}
