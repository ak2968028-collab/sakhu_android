package com.sakhuwood.app.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import java.io.File
import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.TimberCalculation
import com.sakhuwood.app.cad.calculateTimberPrice
import com.sakhuwood.app.cad.round2
import com.sakhuwood.app.data.AppSettings
import com.sakhuwood.app.data.CatalogStore
import com.sakhuwood.app.data.SettingsStore
import com.sakhuwood.app.data.ShopInfo
import com.sakhuwood.app.model.AppScreen
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.CadTool
import com.sakhuwood.app.model.CatalogDesign
import com.sakhuwood.app.model.ConnectivityInfo
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.OffsetDirection
import com.sakhuwood.app.model.Point2D
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.model.PallaSpec
import com.sakhuwood.app.model.QuotationItem
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.cad.shutterCost
import com.sakhuwood.app.model.QuotationMeta
import com.sakhuwood.app.model.QuotationTotals
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.model.formatFeetInches
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class CadWorkspaceState(
    val bars: List<CadBar> = emptyList(),
    val connectivity: ConnectivityInfo = CadEngine.analyzeConnectivity(emptyList()),
    val undoStack: List<List<CadBar>> = emptyList(),
    val redoStack: List<List<CadBar>> = emptyList(),
    val activeTool: CadTool = CadTool.LINE,
    val chainAnchor: Point2D? = null,
    val selectedBarId: String? = null,
    val currentTemplate: FrameTemplateType = FrameTemplateType.U_DOOR,
    val widthIn: Double = 5.0,
    val breadthIn: Double = 3.0,
    val qty: Int = 1,
    val orthoLock: Boolean = true,
    val osnapEnabled: Boolean = true,
    val gridSnapEnabled: Boolean = true,
    val gridStepIn: Double = 3.0,
    val chainMode: Boolean = true,
    val showRealThickness: Boolean = true,
    val showSpacingGuides: Boolean = true,
    val userInteracted: Boolean = false,
    val fitTrigger: Int = 0,
    val frameNameOverride: String? = null,
    val remark: String = "",
    val fills: List<SectionFill> = emptyList(),
) {
    val totalLengthIn: Double get() = CadEngine.totalLengthInches(bars)
    val totalLengthFt: Double get() = totalLengthIn / 12.0
    val sectionLabel: String get() = "${fmtDim(widthIn)}\" × ${fmtDim(breadthIn)}\""
    val sectionShort: String get() = "${fmtDim(widthIn)}\"×${fmtDim(breadthIn)}\""
    val overallDims: Pair<Double, Double> get() = CadEngine.overallDimensions(bars)
    val frameTitle: String get() = frameNameOverride ?: CadEngine.autoFrameTitle(bars, currentTemplate)
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

data class AppUiState(
    val screen: AppScreen = AppScreen.HOME,
    val ratePerCft: Double = ShopInfo.DEFAULT_RATE,
    val cad: CadWorkspaceState = CadWorkspaceState(),
    val savedItems: List<QuotationItem> = emptyList(),
    val showLiveInQuote: Boolean = false,
    val meta: QuotationMeta = QuotationMeta(date = todayString()),
    val customDesigns: List<CatalogDesign> = emptyList(),
    val builtInDesigns: List<CatalogDesign> = CatalogStore.builtInDesigns(),
    val showSingleCalcOnDraw: Boolean = false,
    val toastMessage: String? = null,
    val pallaRate: Double = 0.0,
    val khidkiRate: Double = 0.0,
    val settings: AppSettings = AppSettings(),
) {
    /** Shutter price for one frame of the current drawing. */
    val frameShutterCost: Double
        get() = shutterCost(cad.bars, cad.fills, cad.breadthIn, pallaRate, khidkiRate)

    val allCatalogDesigns: List<CatalogDesign> get() = customDesigns + builtInDesigns

    val liveCalc: TimberCalculation
        get() = calculateTimberPrice(
            lengthFt = cad.totalLengthFt,
            widthIn = cad.widthIn,
            breadthIn = cad.breadthIn,
            ratePerCft = ratePerCft,
            qty = cad.qty,
        )

    val combinedItems: List<QuotationItem>
        get() {
            if (!showLiveInQuote || cad.bars.isEmpty() || cad.totalLengthIn <= 0.1) return savedItems
            val calc = liveCalc
            val (w, h) = cad.overallDims
            val live = QuotationItem(
                id = LIVE_ITEM_ID,
                description = cad.frameTitle,
                sizeLine = "Total Len: ${formatFeetInches(cad.totalLengthIn)}",
                sectionLabel = cad.sectionLabel,
                widthIn = cad.widthIn,
                breadthIn = cad.breadthIn,
                qty = cad.qty,
                unitPrice = round2(calc.priceOne + frameShutterCost),
                cftOne = calc.cftOne,
                bars = cad.bars,
                fills = cad.fills,
                timberUnitPrice = round2(calc.priceOne),
                pallaRate = pallaRate,
                khidkiRate = khidkiRate,
                widthLabel = if (w > 0.1) formatFeetInches(w) else null,
                heightLabel = if (h > 0.1) formatFeetInches(h) else null,
                isLive = true,
                remark = cad.remark,
            )
            return savedItems + live
        }

    val totals: QuotationTotals get() = QuotationTotals.of(combinedItems, meta)
    val grandTotal: Double get() = totals.total
    val totalCft: Double get() = combinedItems.sumOf { it.cftOne * it.qty }
}

const val LIVE_ITEM_ID = "live-current-frame"

private fun todayString(): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private var seq = 1
    private fun nextId(prefix: String = "b"): String = "$prefix-${System.nanoTime()}-${seq++}"

    private val initialBars = CadEngine.templateSpec(FrameTemplateType.U_DOOR, "init").bars
    private val loadedSettings = SettingsStore.load(application.applicationContext)
    private val _state = MutableStateFlow(
        AppUiState(
            ratePerCft = loadedSettings.ratePerCft,
            pallaRate = loadedSettings.pallaRate,
            khidkiRate = loadedSettings.khidkiRate,
            meta = QuotationMeta(date = todayString(), gstPct = loadedSettings.defaultGstPct),
            settings = loadedSettings,
            cad = CadWorkspaceState(
                bars = initialBars,
                connectivity = CadEngine.analyzeConnectivity(initialBars),
                currentTemplate = FrameTemplateType.U_DOOR,
                widthIn = loadedSettings.defaultWidthIn,
                breadthIn = loadedSettings.defaultBreadthIn,
                gridStepIn = loadedSettings.defaultGridStepIn,
                orthoLock = loadedSettings.defaultOrthoLock,
                osnapEnabled = loadedSettings.defaultOsnapEnabled,
                showRealThickness = loadedSettings.defaultRealThickness,
                fitTrigger = 1,
            ),
            customDesigns = CatalogStore.loadCustomDesigns(application.applicationContext),
        )
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    fun saveSettings(newSettings: AppSettings) {
        SettingsStore.save(getApplication(), newSettings)
        _state.update { s ->
            s.copy(
                settings = newSettings,
                ratePerCft = newSettings.ratePerCft,
                pallaRate = newSettings.pallaRate,
                khidkiRate = newSettings.khidkiRate,
                meta = s.meta.copy(gstPct = newSettings.defaultGstPct),
                cad = s.cad.copy(
                    gridStepIn = newSettings.defaultGridStepIn,
                    orthoLock = newSettings.defaultOrthoLock,
                    osnapEnabled = newSettings.defaultOsnapEnabled,
                    showRealThickness = newSettings.defaultRealThickness,
                ),
                toastMessage = "Settings saved",
            )
        }
    }

    fun resetSettings() {
        SettingsStore.reset(getApplication())
        val defaults = AppSettings()
        _state.update { s ->
            s.copy(
                settings = defaults,
                ratePerCft = defaults.ratePerCft,
                pallaRate = defaults.pallaRate,
                khidkiRate = defaults.khidkiRate,
                meta = s.meta.copy(gstPct = defaults.defaultGstPct),
                cad = s.cad.copy(
                    widthIn = defaults.defaultWidthIn,
                    breadthIn = defaults.defaultBreadthIn,
                    gridStepIn = defaults.defaultGridStepIn,
                    orthoLock = defaults.defaultOrthoLock,
                    osnapEnabled = defaults.defaultOsnapEnabled,
                    showRealThickness = defaults.defaultRealThickness,
                ),
                toastMessage = "Settings reset to defaults",
            )
        }
    }

    // ---------------- Navigation ----------------

    fun navigate(screen: AppScreen) {
        _state.update { it.copy(screen = screen) }
    }

    fun openPresetInDraw(
        template: FrameTemplateType,
        widthIn: Double,
        breadthIn: Double,
        openSingleCalc: Boolean = false,
    ) {
        val spec = CadEngine.templateSpec(template, "tpl-${seq++}")
        _state.update { s ->
            s.copy(
                screen = AppScreen.DRAW,
                showSingleCalcOnDraw = openSingleCalc,
                cad = s.cad.copy(
                    bars = spec.bars,
                    connectivity = CadEngine.analyzeConnectivity(spec.bars),
                    undoStack = (s.cad.undoStack + listOf(s.cad.bars)).takeLast(40),
                    redoStack = emptyList(),
                    currentTemplate = template,
                    widthIn = widthIn,
                    breadthIn = breadthIn,
                    chainAnchor = null,
                    selectedBarId = null,
                    activeTool = CadTool.LINE,
                    fitTrigger = s.cad.fitTrigger + 1,
                    frameNameOverride = null,
                    remark = "",
                    fills = emptyList(),
                ),
            )
        }
    }

    fun dismissSingleCalcModal() {
        _state.update { it.copy(showSingleCalcOnDraw = false) }
    }

    fun openSingleCalcModal() {
        _state.update { it.copy(showSingleCalcOnDraw = true) }
    }

    fun setRate(rate: Double) {
        _state.update { it.copy(ratePerCft = max(1.0, rate)) }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
    }

    // ---------------- CAD Drafting Actions ----------------

    private fun pushBars(
        newBars: List<CadBar>,
        pushUndo: Boolean = true,
        newAnchor: Point2D? = _state.value.cad.chainAnchor,
        newSelected: String? = _state.value.cad.selectedBarId,
        template: FrameTemplateType? = null,
        fit: Boolean = false,
    ) {
        _state.update { s ->
            val undo = if (pushUndo) (s.cad.undoStack + listOf(s.cad.bars)).takeLast(40) else s.cad.undoStack
            s.copy(
                showLiveInQuote = true,
                cad = s.cad.copy(
                    bars = newBars,
                    connectivity = CadEngine.analyzeConnectivity(newBars),
                    undoStack = undo,
                    redoStack = if (pushUndo) emptyList() else s.cad.redoStack,
                    chainAnchor = newAnchor,
                    selectedBarId = newSelected?.takeIf { id -> newBars.any { it.id == id } },
                    currentTemplate = template ?: s.cad.currentTemplate,
                    userInteracted = true,
                    fitTrigger = if (fit) s.cad.fitTrigger + 1 else s.cad.fitTrigger,
                ),
            )
        }
    }

    fun setTool(tool: CadTool) {
        _state.update { s ->
            s.copy(
                cad = s.cad.copy(
                    activeTool = tool,
                    chainAnchor = if (tool == CadTool.LINE || tool == CadTool.ARC) s.cad.chainAnchor else null,
                    selectedBarId = if (tool == CadTool.SELECT) s.cad.selectedBarId else null,
                )
            )
        }
    }

    fun setChainAnchor(pt: Point2D?) {
        _state.update { it.copy(cad = it.cad.copy(chainAnchor = pt)) }
    }

    fun selectBar(barId: String?) {
        _state.update { it.copy(cad = it.cad.copy(selectedBarId = barId)) }
    }

    /** Adds a drawn real-scale bar (straight or curved arc); automatically continues chain if chainMode is ON. */
    fun addDrawnBar(
        start: Point2D,
        end: Point2D,
        closedOntoExisting: Boolean = false,
        curveHeightIn: Double = 0.0,
    ): CadBar? {
        if (start.distanceTo(end) < 0.75) return null
        val bar = CadBar(id = nextId(), start = start, end = end, curveHeightIn = curveHeightIn)
        val newBars = _state.value.cad.bars + bar
        val isArcTool = _state.value.cad.activeTool == CadTool.ARC
        val nextAnchor = if (_state.value.cad.chainMode && !closedOntoExisting && !isArcTool) end else null
        pushBars(
            newBars = newBars,
            pushUndo = true,
            newAnchor = nextAnchor,
            newSelected = if (isArcTool) bar.id else null,
            template = FrameTemplateType.BLANK,
        )
        return bar
    }

    /** Direct AutoCAD dynamic length entry from active anchor along given direction. */
    fun addBarByExactLength(start: Point2D, direction: Point2D, lengthIn: Double): CadBar? {
        if (lengthIn < 0.5) return null
        val len = kotlin.math.hypot(direction.x, direction.y).let { if (it < 1e-6) 1.0 else it }
        val end = Point2D(
            start.x + (direction.x / len) * lengthIn,
            start.y + (direction.y / len) * lengthIn,
        )
        return addDrawnBar(start, end, closedOntoExisting = false)
    }

    fun resizeBar(barId: String, newLengthIn: Double, stretchConnected: Boolean) {
        val updated = CadEngine.resizeBar(_state.value.cad.bars, barId, newLengthIn, stretchConnected)
        pushBars(updated, pushUndo = true, newSelected = barId, template = _state.value.cad.currentTemplate)
    }

    /** Sets curve / arch height (signed sagitta in inches) for a bar, with undo history. */
    fun setBarCurveHeight(barId: String, curveHeightIn: Double) {
        val updated = CadEngine.setBarCurveHeight(_state.value.cad.bars, barId, curveHeightIn)
        pushBars(updated, pushUndo = true, newSelected = barId, template = FrameTemplateType.BLANK)
    }

    /** Updates curve height smoothly while dragging the apex grip. */
    fun setBarCurveHeightLive(barId: String, curveHeightIn: Double) {
        val updated = CadEngine.setBarCurveHeight(_state.value.cad.bars, barId, curveHeightIn)
        _state.update { s ->
            s.copy(
                showLiveInQuote = true,
                cad = s.cad.copy(
                    bars = updated,
                    connectivity = CadEngine.analyzeConnectivity(updated),
                    userInteracted = true,
                ),
            )
        }
    }

    /** Copies a bar at an exact perpendicular offset (e.g., 2'-6" below a horizontal line). */
    fun offsetBar(barId: String, direction: OffsetDirection, distanceIn: Double) {
        val newId = nextId("off")
        val updated = CadEngine.offsetBar(_state.value.cad.bars, barId, direction, distanceIn, newId)
        pushBars(updated, pushUndo = true, newSelected = newId, template = FrameTemplateType.BLANK)
        showToast("Placed ${formatFeetInches(distanceIn)} ${direction.label.substringAfter(' ')}")
    }

    fun moveBarEndpointLive(barId: String, moveStart: Boolean, newPoint: Point2D, keepConnected: Boolean = true) {
        val updated = CadEngine.moveEndpoint(_state.value.cad.bars, barId, moveStart, newPoint, keepConnected)
        _state.update { s ->
            s.copy(
                showLiveInQuote = true,
                cad = s.cad.copy(
                    bars = updated,
                    connectivity = CadEngine.analyzeConnectivity(updated),
                    userInteracted = true,
                ),
            )
        }
    }

    fun snapshotUndoBeforeGripDrag() {
        _state.update { s ->
            s.copy(
                cad = s.cad.copy(
                    undoStack = (s.cad.undoStack + listOf(s.cad.bars)).takeLast(40),
                    redoStack = emptyList(),
                )
            )
        }
    }

    fun deleteBar(barId: String) {
        val updated = _state.value.cad.bars.filterNot { it.id == barId }
        pushBars(updated, pushUndo = true, newSelected = null, template = FrameTemplateType.BLANK)
    }

    fun splitBar(barId: String) {
        val updated = CadEngine.splitBarInHalf(_state.value.cad.bars, barId, nextId(), nextId())
        pushBars(updated, pushUndo = true, newSelected = null, template = FrameTemplateType.BLANK)
    }

    fun quickAddMember(kind: String) {
        val bars = _state.value.cad.bars
        val (w, h) = CadEngine.overallDimensions(bars)
        val minX = bars.minOfOrNull { minOf(it.start.x, it.end.x) } ?: 0.0
        val minY = bars.minOfOrNull { minOf(it.start.y, it.end.y) } ?: 0.0
        val spanW = if (w >= 12.0) w else 42.0
        val spanH = if (h >= 12.0) h else 84.0

        val bar = when (kind) {
            "vertical" -> {
                val x = minX + spanW / 2.0
                CadBar(nextId(), Point2D(x, minY), Point2D(x, minY + spanH), "Center Bar")
            }
            "horizontal" -> {
                val y = minY + spanH / 2.0
                CadBar(nextId(), Point2D(minX, y), Point2D(minX + spanW, y), "Cross Rail")
            }
            "arch" -> {
                val y = minY + spanH
                CadBar(nextId(), Point2D(minX, y), Point2D(minX + spanW, y), "Top Arch", curveHeightIn = spanW / 2.0)
            }
            else -> {
                val x = minX + spanW + 12.0
                CadBar(nextId(), Point2D(x, minY), Point2D(x, minY + spanH), "Side Post")
            }
        }
        pushBars(bars + bar, pushUndo = true, newSelected = bar.id, template = FrameTemplateType.BLANK)
    }

    fun loadTemplate(template: FrameTemplateType) {
        val spec = CadEngine.templateSpec(template, "tpl-${seq++}")
        _state.update { s ->
            s.copy(
                showLiveInQuote = spec.bars.isNotEmpty(),
                cad = s.cad.copy(
                    bars = spec.bars,
                    connectivity = CadEngine.analyzeConnectivity(spec.bars),
                    undoStack = (s.cad.undoStack + listOf(s.cad.bars)).takeLast(40),
                    redoStack = emptyList(),
                    currentTemplate = template,
                    widthIn = if (template == FrameTemplateType.BLANK) s.cad.widthIn else spec.widthIn,
                    breadthIn = if (template == FrameTemplateType.BLANK) s.cad.breadthIn else spec.breadthIn,
                    chainAnchor = null,
                    selectedBarId = null,
                    userInteracted = true,
                    fitTrigger = s.cad.fitTrigger + 1,
                    frameNameOverride = null,
                    remark = "",
                    fills = emptyList(),
                ),
            )
        }
    }

    fun undo() {
        _state.update { s ->
            val prev = s.cad.undoStack.lastOrNull() ?: return@update s
            s.copy(
                cad = s.cad.copy(
                    bars = prev,
                    connectivity = CadEngine.analyzeConnectivity(prev),
                    undoStack = s.cad.undoStack.dropLast(1),
                    redoStack = (s.cad.redoStack + listOf(s.cad.bars)).takeLast(40),
                    chainAnchor = null,
                    selectedBarId = null,
                )
            )
        }
    }

    fun redo() {
        _state.update { s ->
            val next = s.cad.redoStack.lastOrNull() ?: return@update s
            s.copy(
                cad = s.cad.copy(
                    bars = next,
                    connectivity = CadEngine.analyzeConnectivity(next),
                    undoStack = (s.cad.undoStack + listOf(s.cad.bars)).takeLast(40),
                    redoStack = s.cad.redoStack.dropLast(1),
                    chainAnchor = null,
                    selectedBarId = null,
                )
            )
        }
    }

    fun triggerZoomFit() {
        _state.update { it.copy(cad = it.cad.copy(fitTrigger = it.cad.fitTrigger + 1)) }
    }

    fun toggleOrtho() = _state.update { it.copy(cad = it.cad.copy(orthoLock = !it.cad.orthoLock)) }
    fun toggleOsnap() = _state.update { it.copy(cad = it.cad.copy(osnapEnabled = !it.cad.osnapEnabled)) }
    fun toggleGridSnap() = _state.update { it.copy(cad = it.cad.copy(gridSnapEnabled = !it.cad.gridSnapEnabled)) }
    fun toggleChainMode() = _state.update {
        val next = !it.cad.chainMode
        it.copy(cad = it.cad.copy(chainMode = next, chainAnchor = if (next) it.cad.chainAnchor else null))
    }
    fun toggleRealThickness() = _state.update { it.copy(cad = it.cad.copy(showRealThickness = !it.cad.showRealThickness)) }
    fun toggleSpacingGuides() = _state.update { it.copy(cad = it.cad.copy(showSpacingGuides = !it.cad.showSpacingGuides)) }

    fun cycleGridStep() {
        val steps = listOf(1.0, 3.0, 6.0, 12.0)
        _state.update { s ->
            val idx = steps.indexOf(s.cad.gridStepIn)
            val next = steps[(idx + 1) % steps.size]
            s.copy(cad = s.cad.copy(gridStepIn = next, gridSnapEnabled = true))
        }
    }

    fun updateFrameSpecs(widthIn: Double, breadthIn: Double, qty: Int, nameOverride: String?) {
        _state.update { s ->
            s.copy(
                showLiveInQuote = true,
                cad = s.cad.copy(
                    widthIn = widthIn.coerceAtLeast(0.5),
                    breadthIn = breadthIn.coerceAtLeast(0.5),
                    qty = qty.coerceAtLeast(1),
                    frameNameOverride = nameOverride?.takeIf { it.isNotBlank() },
                    userInteracted = true,
                ),
            )
        }
    }

    // ---------------- Design Catalogue Actions ----------------

    private fun persistCustomDesigns(list: List<CatalogDesign>) {
        CatalogStore.saveCustomDesigns(getApplication<Application>().applicationContext, list)
    }

    fun saveCurrentFrameToCatalog(name: String, category: String = "Custom") {
        val cad = _state.value.cad
        if (cad.bars.isEmpty()) {
            showToast("Draw a frame first to save in catalogue")
            return
        }
        val design = CatalogDesign(
            id = nextId("design"),
            name = name.trim().ifEmpty { cad.frameTitle },
            category = category.trim().ifEmpty { if (cad.bars.any { it.isCurved }) "Curves" else "Custom" },
            widthIn = cad.widthIn,
            breadthIn = cad.breadthIn,
            bars = cad.bars.mapIndexed { idx, b -> b.copy(id = "c-${seq++}-$idx") },
            fills = cad.fills,
            isBuiltIn = false,
        )
        _state.update { s ->
            val updated = listOf(design) + s.customDesigns
            persistCustomDesigns(updated)
            s.copy(customDesigns = updated, toastMessage = "Saved \"${design.name}\" to catalogue")
        }
    }

    fun saveQuoteItemToCatalog(item: QuotationItem, nameOverride: String? = null, category: String = "Custom") {
        if (item.bars.isEmpty()) {
            showToast("Only drawn frames can be saved to catalogue")
            return
        }
        val design = CatalogDesign(
            id = nextId("design"),
            name = nameOverride?.trim()?.ifEmpty { item.description } ?: item.description,
            category = category.trim().ifEmpty { if (item.bars.any { it.isCurved }) "Curves" else "Custom" },
            widthIn = item.widthIn,
            breadthIn = item.breadthIn,
            bars = item.bars.mapIndexed { idx, b -> b.copy(id = "c-${seq++}-$idx") },
            fills = item.fills,
            isBuiltIn = false,
        )
        _state.update { s ->
            val updated = listOf(design) + s.customDesigns
            persistCustomDesigns(updated)
            s.copy(customDesigns = updated, toastMessage = "Added \"${design.name}\" to catalogue")
        }
    }

    fun duplicateCatalogDesign(source: CatalogDesign, newName: String, category: String = source.category) {
        val design = CatalogDesign(
            id = nextId("design"),
            name = newName.trim().ifEmpty { "${source.name} Copy" },
            category = category.trim().ifEmpty { "Custom" },
            widthIn = source.widthIn,
            breadthIn = source.breadthIn,
            bars = source.bars.mapIndexed { idx, b -> b.copy(id = "c-${seq++}-$idx") },
            fills = source.fills,
            isBuiltIn = false,
        )
        _state.update { s ->
            val updated = listOf(design) + s.customDesigns
            persistCustomDesigns(updated)
            s.copy(customDesigns = updated, toastMessage = "Added \"${design.name}\" to catalogue")
        }
    }

    fun deleteCatalogDesign(designId: String) {
        _state.update { s ->
            val updated = s.customDesigns.filterNot { it.id == designId }
            persistCustomDesigns(updated)
            s.copy(customDesigns = updated, toastMessage = "Removed from catalogue")
        }
    }

    /** Returns the list of designs to export (custom only, or custom + built-in). */
    fun designsForExport(includeBuiltIn: Boolean): List<CatalogDesign> {
        val s = _state.value
        return if (includeBuiltIn) s.allCatalogDesigns else s.customDesigns
    }

    /** Writes a portable `.json` catalogue file ready to share via WhatsApp / Bluetooth / Drive. */
    fun createCatalogExportFile(includeBuiltIn: Boolean): File? {
        val list = designsForExport(includeBuiltIn)
        if (list.isEmpty()) {
            showToast("No saved custom designs to export yet")
            return null
        }
        return try {
            CatalogStore.writeExportFile(getApplication<Application>().applicationContext, list)
        } catch (_: Exception) {
            showToast("Could not create export file")
            null
        }
    }

    /** Writes exported catalogue JSON straight to a user-chosen document URI. */
    fun writeCatalogToUri(uri: Uri, includeBuiltIn: Boolean) {
        val list = designsForExport(includeBuiltIn)
        if (list.isEmpty()) {
            showToast("No saved custom designs to export yet")
            return
        }
        try {
            val json = CatalogStore.serializeDesignsToJson(list, pretty = true)
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Cannot open file")
            showToast("Exported ${list.size} ${if (list.size == 1) "design" else "designs"}")
        } catch (_: Exception) {
            showToast("Failed to save catalogue file")
        }
    }

    /** Imports & merges a `.json` catalogue file from another device into this phone's catalogue. */
    fun importCatalogFromUri(uri: Uri) {
        try {
            val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: run {
                showToast("Could not read selected file")
                return
            }
            val parsed = CatalogStore.parseDesignsFromJson(raw)
            if (parsed.isEmpty()) {
                showToast("No valid designs found in file")
                return
            }
            _state.update { s ->
                val (merged, summary) = CatalogStore.mergeDesigns(s.customDesigns, parsed)
                persistCustomDesigns(merged)
                val msg = when {
                    summary.added > 0 && summary.updated > 0 ->
                        "Loaded ${summary.added} new, ${summary.updated} updated"
                    summary.added > 0 ->
                        "Loaded ${summary.added} ${if (summary.added == 1) "design" else "designs"} into catalogue"
                    summary.updated > 0 ->
                        "Updated ${summary.updated} existing ${if (summary.updated == 1) "design" else "designs"}"
                    else ->
                        "All ${parsed.size} designs already in catalogue"
                }
                s.copy(customDesigns = merged, toastMessage = msg)
            }
        } catch (_: Exception) {
            showToast("Invalid catalogue file (select a Sakhu .json file)")
        }
    }

    fun openCatalogDesignInDraw(design: CatalogDesign) {
        val cloned = design.bars.mapIndexed { idx, b -> b.copy(id = "cat-${seq++}-$idx") }
        _state.update { s ->
            s.copy(
                screen = AppScreen.DRAW,
                showLiveInQuote = cloned.isNotEmpty(),
                cad = s.cad.copy(
                    bars = cloned,
                    connectivity = CadEngine.analyzeConnectivity(cloned),
                    undoStack = (s.cad.undoStack + listOf(s.cad.bars)).takeLast(40),
                    redoStack = emptyList(),
                    currentTemplate = FrameTemplateType.BLANK,
                    widthIn = design.widthIn,
                    breadthIn = design.breadthIn,
                    chainAnchor = null,
                    selectedBarId = null,
                    activeTool = CadTool.SELECT,
                    fitTrigger = s.cad.fitTrigger + 1,
                    frameNameOverride = design.name,
                    remark = "",
                    fills = design.fills,
                ),
            )
        }
    }

    fun addCatalogDesignToQuote(design: CatalogDesign, qty: Int = 1) {
        val totalIn = CadEngine.totalLengthInches(design.bars)
        val (w, h) = CadEngine.overallDimensions(design.bars)
        val calc = calculateTimberPrice(
            lengthFt = totalIn / 12.0,
            widthIn = design.widthIn,
            breadthIn = design.breadthIn,
            ratePerCft = _state.value.ratePerCft,
            qty = qty,
        )
        val item = QuotationItem(
            id = nextId("item"),
            description = design.name,
            sizeLine = "Total Len: ${formatFeetInches(totalIn)}",
            sectionLabel = "${fmtDim(design.widthIn)}\" × ${fmtDim(design.breadthIn)}\"",
            widthIn = design.widthIn,
            breadthIn = design.breadthIn,
            qty = qty.coerceAtLeast(1),
            unitPrice = round2(
                calc.priceOne + shutterCost(
                    design.bars, design.fills, design.breadthIn, _state.value.pallaRate, _state.value.khidkiRate,
                )
            ),
            cftOne = calc.cftOne,
            fills = design.fills,
            timberUnitPrice = round2(calc.priceOne),
            pallaRate = _state.value.pallaRate,
            khidkiRate = _state.value.khidkiRate,
            bars = design.bars.mapIndexed { idx, b -> b.copy(id = "q-${seq++}-$idx") },
            widthLabel = if (w > 0.1) formatFeetInches(w) else null,
            heightLabel = if (h > 0.1) formatFeetInches(h) else null,
            isLive = false,
        )
        _state.update { s ->
            s.copy(
                savedItems = s.savedItems + item,
                toastMessage = "Added \"${design.name}\" to quotation",
            )
        }
    }

    // ---------------- Quotation Actions ----------------

    fun saveCurrentFrameToQuote(navigateToQuote: Boolean = true) {
        val s = _state.value
        if (s.cad.bars.isEmpty() || s.cad.totalLengthIn <= 0.1) {
            showToast("Draw at least one line first")
            return
        }
        val calc = s.liveCalc
        val (w, h) = s.cad.overallDims
        val item = QuotationItem(
            id = nextId("item"),
            description = s.cad.frameTitle,
            sizeLine = "Total Len: ${formatFeetInches(s.cad.totalLengthIn)}",
            sectionLabel = s.cad.sectionLabel,
            widthIn = s.cad.widthIn,
            breadthIn = s.cad.breadthIn,
            qty = s.cad.qty,
            unitPrice = round2(calc.priceOne + s.frameShutterCost),
            cftOne = calc.cftOne,
            bars = s.cad.bars,
            fills = s.cad.fills,
            timberUnitPrice = round2(calc.priceOne),
            pallaRate = s.pallaRate,
            khidkiRate = s.khidkiRate,
            remark = s.cad.remark,
            widthLabel = if (w > 0.1) formatFeetInches(w) else null,
            heightLabel = if (h > 0.1) formatFeetInches(h) else null,
            isLive = false,
        )
        _state.update { cur ->
            cur.copy(
                savedItems = cur.savedItems + item,
                showLiveInQuote = false,
                cad = cur.cad.copy(remark = ""),
                screen = if (navigateToQuote) AppScreen.QUOTE else cur.screen,
                toastMessage = "Frame saved to quotation",
            )
        }
    }

    fun addSingleWoodItem(ft: Double, inch: Double, widthIn: Double, breadthIn: Double, qty: Int) {
        val totalIn = max(0.0, ft) * 12.0 + max(0.0, inch)
        if (totalIn <= 0.1) {
            showToast("Enter a valid wood length")
            return
        }
        val calc = calculateTimberPrice(totalIn / 12.0, widthIn, breadthIn, _state.value.ratePerCft, qty)
        val item = QuotationItem(
            id = nextId("wood"),
            description = "Desi Sakhu Wood",
            sizeLine = "${formatFeetInches(totalIn)} Length",
            sectionLabel = "${fmtDim(widthIn)}\" × ${fmtDim(breadthIn)}\"",
            widthIn = widthIn,
            breadthIn = breadthIn,
            qty = qty.coerceAtLeast(1),
            unitPrice = round2(calc.priceOne),
            cftOne = calc.cftOne,
        )
        _state.update { cur ->
            cur.copy(
                savedItems = cur.savedItems + item,
                showSingleCalcOnDraw = false,
                screen = AppScreen.QUOTE,
                toastMessage = "Single wood added to quotation",
            )
        }
    }

    fun addCustomRow(description: String, size: String, section: String, qty: Int, rate: Double) {
        val item = QuotationItem(
            id = nextId("row"),
            description = description.trim().ifEmpty { "Wooden Frame" },
            sizeLine = size.trim().ifEmpty { "Custom Size" },
            sectionLabel = section.trim().ifEmpty { "5\" × 3\"" },
            qty = qty.coerceAtLeast(1),
            unitPrice = rate.coerceAtLeast(0.0),
        )
        _state.update { it.copy(savedItems = it.savedItems + item, toastMessage = "Row added") }
    }

    fun setShutters(fills: List<SectionFill>, pallaRate: Double, khidkiRate: Double) {
        _state.update {
            it.copy(
                showLiveInQuote = true,
                pallaRate = pallaRate,
                khidkiRate = khidkiRate,
                cad = it.cad.copy(fills = fills, userInteracted = true),
            )
        }
    }

    fun setRemark(remark: String) {
        _state.update { it.copy(cad = it.cad.copy(remark = remark.trim())) }
    }

    fun addPalla(spec: PallaSpec, qty: Int, remark: String) {
        if (spec.areaSqFt <= 0.0 || spec.ratePerSqFt <= 0.0) {
            showToast("Enter palla size and rate")
            return
        }
        val item = QuotationItem(
            id = nextId("palla"),
            description = if (spec.leaves > 1) "Door Palla (Double Leaf)" else "Door Palla (Single Leaf)",
            sizeLine = "${formatFeetInches(spec.widthIn)} × ${formatFeetInches(spec.heightIn)} • " +
                "${round2(spec.areaSqFt)} sq ft @ ₹${formatInr(spec.ratePerSqFt, false)}",
            sectionLabel = "Palla",
            qty = qty.coerceAtLeast(1),
            unitPrice = round2(spec.areaSqFt * spec.ratePerSqFt),
            remark = remark.trim(),
            palla = spec,
        )
        _state.update {
            it.copy(
                savedItems = it.savedItems + item,
                pallaRate = spec.ratePerSqFt,
                screen = AppScreen.QUOTE,
                toastMessage = "Palla added to quotation",
            )
        }
    }

    fun updateItemRemark(id: String, remark: String) {
        if (id == LIVE_ITEM_ID) {
            setRemark(remark)
            return
        }
        _state.update { s ->
            s.copy(savedItems = s.savedItems.map { if (it.id == id) it.copy(remark = remark.trim()) else it })
        }
    }

    fun updateItemQty(id: String, qty: Int) {
        val q = qty.coerceAtLeast(1)
        if (id == LIVE_ITEM_ID) {
            freezeLiveItem(qtyOverride = q, rateOverride = null)
            return
        }
        _state.update { s ->
            s.copy(savedItems = s.savedItems.map { if (it.id == id) it.copy(qty = q) else it })
        }
    }

    fun updateItemRate(id: String, rate: Double) {
        val r = rate.coerceAtLeast(0.0)
        if (id == LIVE_ITEM_ID) {
            freezeLiveItem(qtyOverride = null, rateOverride = r)
            return
        }
        _state.update { s ->
            s.copy(savedItems = s.savedItems.map { if (it.id == id) it.copy(unitPrice = r) else it })
        }
    }

    private fun freezeLiveItem(qtyOverride: Int?, rateOverride: Double?) {
        val s = _state.value
        val live = s.combinedItems.firstOrNull { it.id == LIVE_ITEM_ID } ?: return
        val frozen = live.copy(
            id = nextId("item"),
            qty = qtyOverride ?: live.qty,
            unitPrice = rateOverride ?: live.unitPrice,
            isLive = false,
        )
        _state.update { it.copy(savedItems = it.savedItems + frozen, showLiveInQuote = false) }
    }

    fun removeItem(id: String) {
        if (id == LIVE_ITEM_ID) {
            _state.update { it.copy(showLiveInQuote = false) }
        } else {
            _state.update { s -> s.copy(savedItems = s.savedItems.filterNot { it.id == id }) }
        }
    }

    fun clearQuotation() {
        _state.update { it.copy(savedItems = emptyList(), showLiveInQuote = false, toastMessage = "Quotation cleared") }
    }

    fun updateMeta(meta: QuotationMeta) {
        _state.update { it.copy(meta = meta) }
    }

    fun setTodayDate() {
        _state.update { it.copy(meta = it.meta.copy(date = todayString())) }
    }
}
