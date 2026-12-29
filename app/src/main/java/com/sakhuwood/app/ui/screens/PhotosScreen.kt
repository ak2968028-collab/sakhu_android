package com.sakhuwood.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.CadMath
import com.sakhuwood.app.data.CatalogStore
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.CatalogDesign
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.QuotationItem
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.model.formatFeetInches
import com.sakhuwood.app.pdf.ShareUtils
import com.sakhuwood.app.render.ShutterPainter
import com.sakhuwood.app.state.AppUiState
import com.sakhuwood.app.state.AppViewModel
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.StatusChip
import com.sakhuwood.app.ui.theme.AppColors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private const val DESIGNS_PER_PAGE = 6 // 2 × 3 grid — single screen, zero scroll!

/**
 * Lightweight Vector Design Catalogue (NO bundled photos — pure real-scale CAD previews!).
 * Supports:
 * - Browsing built-in doors, windows, vents & curved/arch designs + user's saved custom designs.
 * - Adding new designs from scratch, from current CAD canvas, from existing quoted frames,
 *   or by duplicating any existing catalogue design.
 * - Opening any design in CAD, adding directly to Quotation, duplicating, or deleting custom items.
 */
@Composable
fun CatalogueScreen(
    state: AppUiState,
    vm: AppViewModel,
) {
    val context = LocalContext.current
    val categories = listOf("All", "Doors", "Palla", "Windows", "Khidki", "Curves", "Vents", "Custom")
    var selectedCategory by remember { mutableStateOf("All") }
    var pageIndex by remember { mutableIntStateOf(0) }
    var selectedDesign by remember { mutableStateOf<CatalogDesign?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showTransferSheet by remember { mutableStateOf(false) }
    var includeBuiltInExport by remember { mutableStateOf(false) }
    var saveCurrentPrompt by remember { mutableStateOf(false) }
    var duplicateTarget by remember { mutableStateOf<CatalogDesign?>(null) }
    var quoteCopyTarget by remember { mutableStateOf<QuotationItem?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            vm.importCatalogFromUri(uri)
        }
    }

    val exportSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            vm.writeCatalogToUri(uri, includeBuiltInExport)
        }
    }

    val filtered = remember(state.allCatalogDesigns, selectedCategory) {
        when (selectedCategory) {
            "All" -> state.allCatalogDesigns
            "Custom" -> state.customDesigns
            else -> state.allCatalogDesigns.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
    }

    val pageCount = max(1, ceil(filtered.size.toDouble() / DESIGNS_PER_PAGE).toInt())
    val safePage = pageIndex.coerceIn(0, pageCount - 1)
    val visible = filtered.drop(safePage * DESIGNS_PER_PAGE).take(DESIGNS_PER_PAGE)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header row with Add button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Design Catalogue (${filtered.size})",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    color = AppColors.WoodDark,
                )
                Text(
                    text = "Vector CAD • No heavy photos • Tap any design",
                    fontSize = 10.2.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.Muted,
                )
            }
            Surface(
                color = AppColors.Warm,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AppColors.Border),
                onClick = { showTransferSheet = true },
                modifier = Modifier.height(36.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Outlined.SwapHoriz, "Export / Import", tint = AppColors.WoodDark, modifier = Modifier.size(16.dp))
                    Text("File", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark)
                }
            }
            Spacer(Modifier.width(6.dp))
            PillButton(
                label = "Add",
                icon = Icons.Outlined.Add,
                background = AppColors.Accent,
                height = 36.dp,
                fontSize = 12f,
                onClick = { showAddSheet = true },
            )
        }

        // Category Filter Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories) { cat ->
                val sel = cat == selectedCategory
                val count = if (cat == "Custom") state.customDesigns.size else null
                Surface(
                    color = if (sel) AppColors.WoodDark else Color.White,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, if (sel) AppColors.WoodDark else AppColors.Border),
                    onClick = {
                        selectedCategory = cat
                        pageIndex = 0
                    },
                ) {
                    Text(
                        text = if (count != null && count > 0) "$cat ($count)" else cat,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (sel) AppColors.Peach else AppColors.WoodDark,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.ViewQuilt, null, tint = AppColors.WoodLight, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No saved designs in $selectedCategory", fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                    Spacer(Modifier.height(6.dp))
                    PillButton(label = "Add from Existing or New", icon = Icons.Outlined.Add, onClick = { showAddSheet = true })
                }
            }
        } else {
            // 3 equal-weight rows × 2 equal-weight columns
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (rowIdx in 0 until 3) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (colIdx in 0 until 2) {
                            val localIdx = rowIdx * 2 + colIdx
                            if (localIdx < visible.size) {
                                val design = visible[localIdx]
                                DesignCard(
                                    design = design,
                                    modifier = Modifier.weight(1f),
                                    onClick = { selectedDesign = design },
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Bottom Pager Bar
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AppColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        color = if (safePage > 0) AppColors.Warm else AppColors.Bg,
                        shape = RoundedCornerShape(8.dp),
                        onClick = { if (safePage > 0) pageIndex = safePage - 1 },
                        enabled = safePage > 0,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = AppColors.WoodDark, modifier = Modifier.size(18.dp))
                            Text("Prev", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark)
                        }
                    }
                    Text(
                        text = "Page ${safePage + 1} of $pageCount",
                        fontSize = 11.8.sp,
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                    Surface(
                        color = if (safePage < pageCount - 1) AppColors.Warm else AppColors.Bg,
                        shape = RoundedCornerShape(8.dp),
                        onClick = { if (safePage < pageCount - 1) pageIndex = safePage + 1 },
                        enabled = safePage < pageCount - 1,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Next", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = AppColors.WoodDark, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    // ---- Design Actions Sheet ----
    val active = selectedDesign
    if (active != null) {
        DesignActionSheet(
            design = active,
            onOpenInCad = {
                selectedDesign = null
                vm.openCatalogDesignInDraw(active)
            },
            onAddToQuote = {
                selectedDesign = null
                vm.addCatalogDesignToQuote(active)
            },
            onDuplicate = {
                selectedDesign = null
                duplicateTarget = active
            },
            onDelete = {
                selectedDesign = null
                vm.deleteCatalogDesign(active.id)
            },
            onDismiss = { selectedDesign = null },
        )
    }

    // ---- Add to Catalogue Sheet (New OR From Existing!) ----
    if (showAddSheet) {
        AddToCatalogueSheet(
            hasLiveCanvas = state.cad.bars.isNotEmpty(),
            liveTitle = state.cad.frameTitle,
            existingQuoteFrames = state.combinedItems.filter { it.bars.isNotEmpty() },
            existingDesigns = state.allCatalogDesigns,
            onNewBlank = {
                showAddSheet = false
                vm.openPresetInDraw(FrameTemplateType.BLANK, 5.0, 3.0)
            },
            onFromLiveCanvas = {
                showAddSheet = false
                saveCurrentPrompt = true
            },
            onFromQuoteItem = { item ->
                showAddSheet = false
                quoteCopyTarget = item
            },
            onFromExistingDesign = { design ->
                showAddSheet = false
                duplicateTarget = design
            },
            onDismiss = { showAddSheet = false },
        )
    }

    if (saveCurrentPrompt) {
        SaveToCatalogDialog(
            defaultName = state.cad.frameTitle,
            defaultCategory = if (state.cad.bars.any { it.isCurved }) "Curves" else "Custom",
            onSave = { name, cat ->
                vm.saveCurrentFrameToCatalog(name, cat)
                saveCurrentPrompt = false
            },
            onDismiss = { saveCurrentPrompt = false },
        )
    }

    val dup = duplicateTarget
    if (dup != null) {
        SaveToCatalogDialog(
            defaultName = "${dup.name} Copy",
            defaultCategory = if (dup.isBuiltIn) "Custom" else dup.category,
            onSave = { name, cat ->
                vm.duplicateCatalogDesign(dup, name, cat)
                duplicateTarget = null
            },
            onDismiss = { duplicateTarget = null },
        )
    }

    val qItem = quoteCopyTarget
    if (qItem != null) {
        SaveToCatalogDialog(
            defaultName = qItem.description,
            defaultCategory = if (qItem.bars.any { it.isCurved }) "Curves" else "Custom",
            onSave = { name, cat ->
                vm.saveQuoteItemToCatalog(qItem, name, cat)
                quoteCopyTarget = null
            },
            onDismiss = { quoteCopyTarget = null },
        )
    }

    if (showTransferSheet) {
        CatalogTransferSheet(
            customCount = state.customDesigns.size,
            totalCount = state.allCatalogDesigns.size,
            includeBuiltIn = includeBuiltInExport,
            onToggleIncludeBuiltIn = { includeBuiltInExport = it },
            onShareExport = {
                val file = vm.createCatalogExportFile(includeBuiltInExport)
                if (file != null) {
                    showTransferSheet = false
                    val count = vm.designsForExport(includeBuiltInExport).size
                    ShareUtils.shareJsonFile(
                        context,
                        file,
                        "Sakhu Wood Catalogue ($count designs) — Import this file in the app.",
                    )
                }
            },
            onSaveExport = {
                val list = vm.designsForExport(includeBuiltInExport)
                if (list.isEmpty()) {
                    vm.showToast("No saved custom designs to export yet")
                } else {
                    showTransferSheet = false
                    exportSaveLauncher.launch(CatalogStore.exportFileName())
                }
            },
            onImport = {
                showTransferSheet = false
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onDismiss = { showTransferSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogTransferSheet(
    customCount: Int,
    totalCount: Int,
    includeBuiltIn: Boolean,
    onToggleIncludeBuiltIn: (Boolean) -> Unit,
    onShareExport: () -> Unit,
    onSaveExport: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val exportCount = if (includeBuiltIn) totalCount else customCount
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Export / Import Catalogue",
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                color = AppColors.WoodDark,
            )
            Text(
                "Share your catalogue as a tiny .json file (no internet or database needed) and upload it on any other phone to load all designs.",
                fontSize = 11.5.sp,
                color = AppColors.Muted,
            )

            Surface(
                color = AppColors.WarmCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AppColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Include Built-in Templates",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.Ink,
                        )
                        Text(
                            "Will export $exportCount ${if (exportCount == 1) "design" else "designs"} ($customCount custom saved)",
                            fontSize = 10.5.sp,
                            color = AppColors.Muted,
                        )
                    }
                    Switch(
                        checked = includeBuiltIn,
                        onCheckedChange = onToggleIncludeBuiltIn,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AppColors.Accent),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PillButton(
                    label = "Share File",
                    icon = Icons.Outlined.Share,
                    background = AppColors.Accent,
                    height = 44.dp,
                    enabled = exportCount > 0,
                    modifier = Modifier.weight(1f),
                    onClick = onShareExport,
                )
                PillButton(
                    label = "Save .json",
                    icon = Icons.Outlined.FileUpload,
                    background = AppColors.WoodDark,
                    height = 44.dp,
                    enabled = exportCount > 0,
                    modifier = Modifier.weight(1f),
                    onClick = onSaveExport,
                )
            }

            HorizontalDivider(color = AppColors.Warm, thickness = 1.dp)

            PillButton(
                label = "Import Catalogue File (.json)",
                icon = Icons.Outlined.FileDownload,
                background = Color(0xFFECFDF5),
                foreground = AppColors.CadSnapInt,
                borderColor = AppColors.CadSnapInt.copy(alpha = 0.45f),
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onImport,
            )
            Text(
                "Duplicate designs are skipped automatically; updated designs refresh cleanly without deleting your existing items.",
                fontSize = 10.2.sp,
                color = AppColors.Muted,
            )
        }
    }
}

@Composable
private fun DesignCard(
    design: CatalogDesign,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val (w, h) = remember(design.bars) { CadEngine.overallDimensions(design.bars) }
    val hasCurve = remember(design.bars) { design.bars.any { it.isCurved } }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (design.isBuiltIn) AppColors.Border else AppColors.Accent.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(AppColors.CadBg),
                contentAlignment = Alignment.Center,
            ) {
                CadMiniPreview(
                    bars = design.bars,
                    fills = design.fills,
                    breadthIn = design.breadthIn,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (hasCurve) {
                        StatusChip("Curve", Color(0xFFE0F2FE), AppColors.CadSnapMid)
                    }
                    if (!design.isBuiltIn) {
                        StatusChip("Saved", Color(0xFFFFEDD5), AppColors.Accent)
                    }
                }
            }
            HorizontalDivider(color = AppColors.Warm, thickness = 0.8.dp)
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                Text(
                    text = design.name,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatFeetInches(w)} × ${formatFeetInches(h)} • ${fmtDim(design.widthIn)}\"×${fmtDim(design.breadthIn)}\"",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.Muted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun CadMiniPreview(
    bars: List<CadBar>,
    modifier: Modifier = Modifier,
    fills: List<SectionFill> = emptyList(),
    breadthIn: Double = 3.0,
) {
    Canvas(modifier = modifier) {
        if (bars.isEmpty()) return@Canvas
        val pts = bars.flatMap { it.geometryPoints }
        val (minP, maxP, ok) = CadMath.boundsOf(pts)
        if (!ok) return@Canvas
        val sw = max(12.0, maxP.x - minP.x).toFloat()
        val sh = max(12.0, maxP.y - minP.y).toFloat()
        val sc = min(size.width / sw, size.height / sh) * 0.9f
        val cx = (minP.x + maxP.x) / 2.0
        val cy = (minP.y + maxP.y) / 2.0
        val wPx = (sc * 2.8f).coerceIn(3.5f, 9f)
        fun toX(wx: Double) = size.width / 2f + ((wx - cx) * sc).toFloat()
        fun toY(wy: Double) = size.height / 2f - ((wy - cy) * sc).toFloat()

        if (fills.isNotEmpty()) {
            drawIntoCanvas { canvas ->
                ShutterPainter.front(
                    canvas.nativeCanvas, bars, fills, breadthIn, sc,
                    toX = ::toX,
                    toY = ::toY,
                )
            }
        }

        for (b in bars) {
            val sampled = b.samplePoints(if (b.isCurved) 20 else 2)
            val path = Path()
            sampled.forEachIndexed { i, pt ->
                val sx = toX(pt.x)
                val sy = toY(pt.y)
                if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            drawPath(path, AppColors.WoodDark, style = Stroke(width = wPx + 1.4f, cap = StrokeCap.Square, join = StrokeJoin.Round))
        }
        for (b in bars) {
            val sampled = b.samplePoints(if (b.isCurved) 20 else 2)
            val path = Path()
            sampled.forEachIndexed { i, pt ->
                val sx = toX(pt.x)
                val sy = toY(pt.y)
                if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            drawPath(path, AppColors.WoodFill, style = Stroke(width = (wPx - 0.8f).coerceAtLeast(1.5f), cap = StrokeCap.Square, join = StrokeJoin.Round))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DesignActionSheet(
    design: CatalogDesign,
    onOpenInCad: () -> Unit,
    onAddToQuote: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val totalIn = CadEngine.totalLengthInches(design.bars)
    val (w, h) = CadEngine.overallDimensions(design.bars)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = AppColors.CadBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AppColors.Border),
                    modifier = Modifier.size(72.dp),
                ) {
                    CadMiniPreview(bars = design.bars, fills = design.fills, breadthIn = design.breadthIn, modifier = Modifier.fillMaxSize().padding(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(design.name, fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
                    Text(
                        "${formatFeetInches(w)} × ${formatFeetInches(h)} • ${design.bars.size} lines • ${formatFeetInches(totalIn)}",
                        fontSize = 11.5.sp,
                        color = AppColors.Muted,
                    )
                    Text(
                        "Section: ${fmtDim(design.widthIn)}\" × ${fmtDim(design.breadthIn)}\" • ${design.category}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Accent,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    label = "Open in CAD",
                    icon = Icons.Outlined.Edit,
                    background = AppColors.WoodDark,
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenInCad,
                )
                PillButton(
                    label = "Add to Quote",
                    icon = Icons.Outlined.ReceiptLong,
                    background = AppColors.Accent,
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                    onClick = onAddToQuote,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    label = "Save Copy / Variant",
                    icon = Icons.Outlined.ContentCopy,
                    background = AppColors.Warm,
                    foreground = AppColors.WoodDark,
                    borderColor = AppColors.Border,
                    height = 40.dp,
                    modifier = Modifier.weight(1f),
                    onClick = onDuplicate,
                )
                if (!design.isBuiltIn) {
                    PillButton(
                        label = "Delete",
                        icon = Icons.Outlined.DeleteOutline,
                        background = Color(0xFFFEE2E2),
                        foreground = AppColors.Danger,
                        height = 40.dp,
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToCatalogueSheet(
    hasLiveCanvas: Boolean,
    liveTitle: String,
    existingQuoteFrames: List<QuotationItem>,
    existingDesigns: List<CatalogDesign>,
    onNewBlank: () -> Unit,
    onFromLiveCanvas: () -> Unit,
    onFromQuoteItem: (QuotationItem) -> Unit,
    onFromExistingDesign: (CatalogDesign) -> Unit,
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
            Text("Add Design to Catalogue", fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasLiveCanvas) {
                    PillButton(
                        label = "Save Current",
                        icon = Icons.Outlined.BookmarkAdd,
                        background = AppColors.Accent,
                        height = 42.dp,
                        modifier = Modifier.weight(1f),
                        onClick = onFromLiveCanvas,
                    )
                }
                PillButton(
                    label = "Draw New",
                    icon = Icons.Outlined.Architecture,
                    background = AppColors.WoodDark,
                    height = 42.dp,
                    modifier = Modifier.weight(1f),
                    onClick = onNewBlank,
                )
            }
            if (hasLiveCanvas) {
                Text(
                    "Current canvas: \"$liveTitle\"",
                    fontSize = 10.5.sp,
                    color = AppColors.Muted,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (existingQuoteFrames.isNotEmpty()) {
                Text(
                    "FROM EXISTING QUOTATION ITEMS",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.Accent,
                )
                LazyColumn(
                    modifier = Modifier.height(min(130, existingQuoteFrames.size * 54).dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(existingQuoteFrames) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AppColors.WarmCard,
                            border = BorderStroke(1.dp, AppColors.Border),
                            onClick = { onFromQuoteItem(item) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CadMiniPreview(bars = item.bars, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.description, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.Ink, maxLines = 1)
                                    Text(item.sizeLine, fontSize = 10.sp, color = AppColors.Muted, maxLines = 1)
                                }
                                Icon(Icons.Outlined.BookmarkAdd, null, tint = AppColors.Accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Text(
                "COPY FROM EXISTING CATALOGUE DESIGN",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AppColors.Muted,
            )
            LazyColumn(
                modifier = Modifier.height(200.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(existingDesigns) { design ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AppColors.Bg,
                        border = BorderStroke(1.dp, AppColors.Border),
                        onClick = { onFromExistingDesign(design) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CadMiniPreview(bars = design.bars, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(design.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.Ink, maxLines = 1)
                                Text("${design.category} • ${design.bars.size} lines", fontSize = 10.sp, color = AppColors.Muted)
                            }
                            Icon(Icons.Outlined.ContentCopy, null, tint = AppColors.WoodDark, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}
