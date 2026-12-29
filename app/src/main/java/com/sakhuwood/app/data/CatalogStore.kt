package com.sakhuwood.app.data

import android.content.Context
import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.CatalogDesign
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.Point2D
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.model.ShutterDesign
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class CatalogMergeSummary(
    val added: Int,
    val updated: Int,
    val skipped: Int,
) {
    val totalChanged: Int get() = added + updated
}

/**
 * Lightweight local JSON persistence + portable Export/Import for the vector Design Catalogue.
 * Zero bundled images — every catalogue entry stores pure real-scale CAD bars.
 */
object CatalogStore {
    private const val PREFS_NAME = "sakhu_design_catalogue"
    private const val KEY_DESIGNS = "custom_designs_json"
    const val EXPORT_FORMAT = "sakhu_catalogue"
    const val EXPORT_VERSION = 1

    fun builtInDesigns(): List<CatalogDesign> {
        fun bar(id: String, x1: Double, y1: Double, x2: Double, y2: Double, label: String, curve: Double = 0.0) =
            CadBar(id, Point2D(x1, y1), Point2D(x2, y2), label = label, curveHeightIn = curve)

        fun uDoorBars(p: String, w: Double, h: Double) = listOf(
            bar("$p-1", 0.0, 0.0, 0.0, h, "Left Jamb"),
            bar("$p-2", 0.0, h, w, h, "Top Head"),
            bar("$p-3", w, h, w, 0.0, "Right Jamb"),
        )

        fun boxBars(p: String, w: Double, h: Double) = listOf(
            bar("$p-1", 0.0, 0.0, 0.0, h, "Left Side"),
            bar("$p-2", 0.0, h, w, h, "Top Rail"),
            bar("$p-3", w, h, w, 0.0, "Right Side"),
            bar("$p-4", w, 0.0, 0.0, 0.0, "Bottom Sill"),
        )

        fun windowBars(p: String, w: Double, h: Double, mullions: List<Double>) =
            boxBars(p, w, h) + mullions.mapIndexed { idx, x ->
                bar("$p-m$idx", x, 0.0, x, h, "Mullion ${idx + 1}")
            }

        val tplEntries = listOf(
            FrameTemplateType.U_DOOR to "Doors",
            FrameTemplateType.DOOR_BOX to "Doors",
            FrameTemplateType.DOUBLE_DOOR to "Doors",
            FrameTemplateType.ARCH_DOOR to "Curves",
            FrameTemplateType.HALF_ROUND_DOOR to "Curves",
            FrameTemplateType.ARCH_WINDOW to "Curves",
            FrameTemplateType.WINDOW_1BAR to "Windows",
            FrameTemplateType.WINDOW_2BAR to "Windows",
            FrameTemplateType.VENT_CROSS to "Vents",
        ).map { (tpl, category) ->
            val spec = CadEngine.templateSpec(tpl, "cat-${tpl.name.lowercase()}")
            val defaultFills = when (tpl) {
                FrameTemplateType.U_DOOR -> listOf(SectionFill(21.0, 42.0, ShutterDesign.PALLA_ARCH_PANEL, 1))
                FrameTemplateType.DOOR_BOX -> listOf(SectionFill(21.0, 42.0, ShutterDesign.PALLA_6_PANEL, 1))
                FrameTemplateType.DOUBLE_DOOR -> listOf(
                    SectionFill(15.0, 42.0, ShutterDesign.PALLA_CNC_MANDALA, 1),
                    SectionFill(45.0, 42.0, ShutterDesign.PALLA_CNC_MANDALA, 1),
                )
                FrameTemplateType.ARCH_DOOR -> listOf(SectionFill(21.0, 36.0, ShutterDesign.PALLA_ARCH_PANEL, 1))
                FrameTemplateType.HALF_ROUND_DOOR -> listOf(SectionFill(21.0, 31.5, ShutterDesign.PALLA_4_PANEL, 1))
                FrameTemplateType.ARCH_WINDOW -> listOf(
                    SectionFill(12.0, 21.0, ShutterDesign.KHIDKI_ARCH_FANLIGHT, 1),
                    SectionFill(36.0, 21.0, ShutterDesign.KHIDKI_ARCH_FANLIGHT, 1),
                )
                FrameTemplateType.WINDOW_1BAR -> listOf(
                    SectionFill(12.0, 24.0, ShutterDesign.KHIDKI_GRID, 1),
                    SectionFill(36.0, 24.0, ShutterDesign.KHIDKI_GRID, 1),
                )
                FrameTemplateType.WINDOW_2BAR -> listOf(
                    SectionFill(10.0, 24.0, ShutterDesign.KHIDKI_CASEMENT_MESH, 1),
                    SectionFill(30.0, 24.0, ShutterDesign.KHIDKI_GLASS, 1),
                    SectionFill(50.0, 24.0, ShutterDesign.KHIDKI_CASEMENT_MESH, 1),
                )
                FrameTemplateType.VENT_CROSS -> listOf(
                    SectionFill(6.0, 18.0, ShutterDesign.KHIDKI_JALI, 1),
                    SectionFill(18.0, 18.0, ShutterDesign.KHIDKI_JALI, 1),
                    SectionFill(6.0, 6.0, ShutterDesign.KHIDKI_JALI, 1),
                    SectionFill(18.0, 6.0, ShutterDesign.KHIDKI_JALI, 1),
                )
                else -> emptyList()
            }
            CatalogDesign(
                id = "builtin-${tpl.name.lowercase()}",
                name = spec.title,
                category = category,
                widthIn = spec.widthIn,
                breadthIn = spec.breadthIn,
                bars = spec.bars,
                isBuiltIn = true,
                fills = defaultFills,
            )
        }

        // Researched Indian architectural standards (IS 4021 chaukhats, CNC/jaali pallas, casement/bay khidkis)
        val archDesigns = listOf(
            // Doors
            CatalogDesign(
                id = "builtin-door-main-std",
                name = "Main Door (3'-2\" × 7'-1\")",
                category = "Doors",
                widthIn = 5.0, breadthIn = 3.0,
                bars = uDoorBars("dms", 38.0, 85.0),
                fills = listOf(SectionFill(19.0, 42.5, ShutterDesign.PALLA_CNC_MANDALA, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-door-kothi-double",
                name = "Kothi Double Door (5'-2\" × 7'-1\")",
                category = "Doors",
                widthIn = 6.0, breadthIn = 3.0,
                bars = uDoorBars("dkd", 62.0, 85.0) + bar("dkd-m", 31.0, 0.0, 31.0, 85.0, "Center Mullion"),
                fills = listOf(
                    SectionFill(15.5, 42.5, ShutterDesign.PALLA_CNC_JAALI, 1),
                    SectionFill(46.5, 42.5, ShutterDesign.PALLA_CNC_JAALI, 1),
                ),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-door-transom",
                name = "Transom Top Door (3'-6\" × 8'-0\")",
                category = "Doors",
                widthIn = 5.0, breadthIn = 3.0,
                bars = uDoorBars("dtr", 42.0, 96.0) + bar("dtr-t", 0.0, 80.0, 42.0, 80.0, "Transom Rail"),
                fills = listOf(
                    SectionFill(21.0, 40.0, ShutterDesign.PALLA_3_PANEL, 1),
                    SectionFill(21.0, 88.0, ShutterDesign.KHIDKI_ARCH_FANLIGHT, 1),
                ),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-door-kitchen-glass",
                name = "Kitchen Glass Door (2'-10\" × 7'-1\")",
                category = "Doors",
                widthIn = 4.0, breadthIn = 2.5,
                bars = uDoorBars("dkg", 34.0, 85.0),
                fills = listOf(SectionFill(17.0, 42.5, ShutterDesign.PALLA_HALF_GLASS, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-door-bath-slim",
                name = "Bathroom Door (2'-8\" × 7'-1\")",
                category = "Doors",
                widthIn = 3.0, breadthIn = 2.0,
                bars = boxBars("dbs", 32.0, 85.0),
                fills = listOf(SectionFill(16.0, 42.5, ShutterDesign.PALLA_PLAIN, 1)),
                isBuiltIn = true,
            ),
            // Dedicated Palla Showcase (every architectural palla style)
            CatalogDesign(
                id = "builtin-palla-modern-slat",
                name = "Palla: Indo-Modern Slat",
                category = "Palla",
                widthIn = 5.0, breadthIn = 3.0,
                bars = uDoorBars("pms", 38.0, 84.0),
                fills = listOf(SectionFill(19.0, 42.0, ShutterDesign.PALLA_SLAT_MODERN, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-palla-cnc-jaali",
                name = "Palla: Half CNC Jaali",
                category = "Palla",
                widthIn = 5.0, breadthIn = 3.0,
                bars = uDoorBars("pcj", 38.0, 84.0),
                fills = listOf(SectionFill(19.0, 42.0, ShutterDesign.PALLA_CNC_JAALI, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-palla-mandala",
                name = "Palla: CNC Mandala Carved",
                category = "Palla",
                widthIn = 5.0, breadthIn = 3.0,
                bars = uDoorBars("pmn", 38.0, 84.0),
                fills = listOf(SectionFill(19.0, 42.0, ShutterDesign.PALLA_CNC_MANDALA, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-palla-arch-panel",
                name = "Palla: Arch-Top Raised",
                category = "Palla",
                widthIn = 5.0, breadthIn = 3.0,
                bars = uDoorBars("pap", 38.0, 84.0),
                fills = listOf(SectionFill(19.0, 42.0, ShutterDesign.PALLA_ARCH_PANEL, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-palla-louvre",
                name = "Palla: Full Louvred",
                category = "Palla",
                widthIn = 4.0, breadthIn = 2.5,
                bars = uDoorBars("plv", 36.0, 84.0),
                fills = listOf(SectionFill(18.0, 42.0, ShutterDesign.PALLA_LOUVRE, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-palla-2panel",
                name = "Palla: 2-Panel Classic",
                category = "Palla",
                widthIn = 4.0, breadthIn = 2.5,
                bars = uDoorBars("p2p", 36.0, 84.0),
                fills = listOf(SectionFill(18.0, 42.0, ShutterDesign.PALLA_2_PANEL, 1)),
                isBuiltIn = true,
            ),
            // Dedicated Windows / Khidki
            CatalogDesign(
                id = "builtin-khidki-3bay",
                name = "Bay Living Window (6'-0\" × 4'-6\")",
                category = "Windows",
                widthIn = 4.0, breadthIn = 3.0,
                bars = windowBars("k3b", 72.0, 54.0, listOf(24.0, 48.0)),
                fills = listOf(
                    SectionFill(12.0, 27.0, ShutterDesign.KHIDKI_GLASS, 1),
                    SectionFill(36.0, 27.0, ShutterDesign.KHIDKI_CASEMENT_MESH, 1),
                    SectionFill(60.0, 27.0, ShutterDesign.KHIDKI_GLASS, 1),
                ),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-khidki-french",
                name = "French Patio Window (5'-0\" × 6'-6\")",
                category = "Windows",
                widthIn = 5.0, breadthIn = 3.0,
                bars = windowBars("kfr", 60.0, 78.0, listOf(30.0)),
                fills = listOf(
                    SectionFill(15.0, 39.0, ShutterDesign.KHIDKI_GRID, 1),
                    SectionFill(45.0, 39.0, ShutterDesign.KHIDKI_GRID, 1),
                ),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-khidki-kitchen",
                name = "Kitchen Khidki (3'-0\" × 3'-0\")",
                category = "Khidki",
                widthIn = 4.0, breadthIn = 2.5,
                bars = windowBars("kkc", 36.0, 36.0, listOf(18.0)),
                fills = listOf(
                    SectionFill(9.0, 18.0, ShutterDesign.KHIDKI_LOUVRE, 1),
                    SectionFill(27.0, 18.0, ShutterDesign.KHIDKI_JALI, 1),
                ),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-khidki-fluted",
                name = "Khidki: Fluted Privacy",
                category = "Khidki",
                widthIn = 3.0, breadthIn = 2.0,
                bars = boxBars("kfl", 30.0, 30.0),
                fills = listOf(SectionFill(15.0, 15.0, ShutterDesign.KHIDKI_FLUTED_GLASS, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-khidki-grill",
                name = "Khidki: Diamond Security Grill",
                category = "Khidki",
                widthIn = 4.0, breadthIn = 3.0,
                bars = windowBars("kgr", 48.0, 48.0, listOf(24.0)),
                fills = listOf(
                    SectionFill(12.0, 24.0, ShutterDesign.KHIDKI_GRILL_ORNAMENT, 1),
                    SectionFill(36.0, 24.0, ShutterDesign.KHIDKI_GRILL_ORNAMENT, 1),
                ),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-khidki-sariya",
                name = "Khidki: Sariya Bars",
                category = "Khidki",
                widthIn = 4.0, breadthIn = 3.0,
                bars = windowBars("ksb", 48.0, 48.0, listOf(24.0)),
                fills = listOf(
                    SectionFill(12.0, 24.0, ShutterDesign.KHIDKI_BARS, 1),
                    SectionFill(36.0, 24.0, ShutterDesign.KHIDKI_BARS, 1),
                ),
                isBuiltIn = true,
            ),
            // Vents
            CatalogDesign(
                id = "builtin-vent-exhaust",
                name = "Exhaust Duct Vent (2'-0\" × 1'-6\")",
                category = "Vents",
                widthIn = 3.0, breadthIn = 2.0,
                bars = boxBars("vex", 24.0, 18.0),
                fills = listOf(SectionFill(12.0, 9.0, ShutterDesign.KHIDKI_LOUVRE, 1)),
                isBuiltIn = true,
            ),
            CatalogDesign(
                id = "builtin-vent-stairwell",
                name = "Stairwell Tall Vent (2'-0\" × 4'-0\")",
                category = "Vents",
                widthIn = 4.0, breadthIn = 2.5,
                bars = boxBars("vst", 24.0, 48.0) + bar("vst-r", 0.0, 24.0, 24.0, 24.0, "Mid Rail"),
                fills = listOf(
                    SectionFill(12.0, 36.0, ShutterDesign.KHIDKI_FLUTED_GLASS, 1),
                    SectionFill(12.0, 12.0, ShutterDesign.KHIDKI_FLUTED_GLASS, 1),
                ),
                isBuiltIn = true,
            ),
        )

        return tplEntries + archDesigns
    }

    /** Serializes designs into a portable versioned JSON string (works across devices). */
    fun serializeDesignsToJson(designs: List<CatalogDesign>, pretty: Boolean = false): String {
        val arr = JSONArray()
        for (d in designs) {
            val obj = JSONObject()
            obj.put("id", d.id)
            obj.put("name", d.name)
            obj.put("category", d.category)
            obj.put("widthIn", d.widthIn)
            obj.put("breadthIn", d.breadthIn)
            val barsArr = JSONArray()
            for (b in d.bars) {
                val bo = JSONObject()
                bo.put("id", b.id)
                bo.put("x1", b.start.x)
                bo.put("y1", b.start.y)
                bo.put("x2", b.end.x)
                bo.put("y2", b.end.y)
                if (b.label != null) bo.put("label", b.label)
                bo.put("curve", b.curveHeightIn)
                barsArr.put(bo)
            }
            obj.put("bars", barsArr)
            val fillsArr = JSONArray()
            for (f in d.fills) {
                fillsArr.put(
                    JSONObject().put("x", f.x).put("y", f.y).put("design", f.design.name).put("leaves", f.leaves)
                )
            }
            obj.put("fills", fillsArr)
            arr.put(obj)
        }
        val root = JSONObject()
        root.put("format", EXPORT_FORMAT)
        root.put("version", EXPORT_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("count", arr.length())
        root.put("designs", arr)
        return if (pretty) root.toString(2) else root.toString()
    }

    /**
     * Parses a portable catalogue JSON string (accepts both versioned envelope objects
     * and raw JSON arrays from older exports). Always marks imported entries as custom.
     */
    fun parseDesignsFromJson(rawJson: String): List<CatalogDesign> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val arr = if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            root.optJSONArray("designs") ?: JSONArray()
        } else {
            JSONArray(trimmed)
        }
        val out = mutableListOf<CatalogDesign>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val barsArr = obj.optJSONArray("bars") ?: continue
            val bars = mutableListOf<CadBar>()
            for (j in 0 until barsArr.length()) {
                val b = barsArr.optJSONObject(j) ?: continue
                val x1 = b.optDouble("x1", Double.NaN)
                val y1 = b.optDouble("y1", Double.NaN)
                val x2 = b.optDouble("x2", Double.NaN)
                val y2 = b.optDouble("y2", Double.NaN)
                if (x1.isNaN() || y1.isNaN() || x2.isNaN() || y2.isNaN()) continue
                bars += CadBar(
                    id = b.optString("id", "imp-$i-$j"),
                    start = Point2D(x1, y1),
                    end = Point2D(x2, y2),
                    label = if (b.has("label") && !b.isNull("label")) b.optString("label") else null,
                    curveHeightIn = b.optDouble("curve", 0.0),
                )
            }
            val fillsArr = obj.optJSONArray("fills") ?: JSONArray()
            val fills = (0 until fillsArr.length()).mapNotNull { j ->
                val f = fillsArr.optJSONObject(j) ?: return@mapNotNull null
                val design = ShutterDesign.entries.firstOrNull { it.name == f.optString("design") }
                    ?: return@mapNotNull null
                SectionFill(f.optDouble("x"), f.optDouble("y"), design, f.optInt("leaves", 1).coerceIn(1, 2))
            }
            if (bars.isNotEmpty()) {
                val rawId = obj.optString("id", "").trim()
                val safeId = when {
                    rawId.isEmpty() -> "imp-${System.nanoTime()}-$i"
                    rawId.startsWith("builtin-") -> "imp-${rawId.removePrefix("builtin-")}"
                    else -> rawId
                }
                out += CatalogDesign(
                    id = safeId,
                    name = obj.optString("name", "Imported Design").trim().ifEmpty { "Imported Design" },
                    category = obj.optString("category", "Custom").trim().ifEmpty { "Custom" },
                    widthIn = obj.optDouble("widthIn", 5.0).coerceAtLeast(0.5),
                    breadthIn = obj.optDouble("breadthIn", 3.0).coerceAtLeast(0.5),
                    bars = bars,
                    isBuiltIn = false,
                    fills = fills,
                )
            }
        }
        return out
    }

    /**
     * Pure-Kotlin duplicate-safe merge:
     * - Matching ID -> updates existing entry in place (counts as `updated` if content changed, else `skipped`).
     * - Matching name + section + bar geometry -> skipped to avoid duplicate copies.
     * - New design -> prepended to the custom list (`added`).
     */
    fun mergeDesigns(
        existing: List<CatalogDesign>,
        incoming: List<CatalogDesign>,
    ): Pair<List<CatalogDesign>, CatalogMergeSummary> {
        val result = existing.toMutableList()
        var added = 0
        var updated = 0
        var skipped = 0

        for (item in incoming) {
            val clean = item.copy(isBuiltIn = false)
            val byIdIdx = result.indexOfFirst { it.id == clean.id }
            if (byIdIdx >= 0) {
                val old = result[byIdIdx]
                if (designsEquivalent(old, clean) && old.name == clean.name && old.category == clean.category) {
                    skipped++
                } else {
                    result[byIdIdx] = clean
                    updated++
                }
                continue
            }
            val dupExists = result.any {
                it.name.equals(clean.name, ignoreCase = true) && designsEquivalent(it, clean)
            }
            if (dupExists) {
                skipped++
            } else {
                result.add(0, clean)
                added++
            }
        }
        return result to CatalogMergeSummary(added, updated, skipped)
    }

    private fun designsEquivalent(a: CatalogDesign, b: CatalogDesign): Boolean {
        if (abs(a.widthIn - b.widthIn) > 0.05 || abs(a.breadthIn - b.breadthIn) > 0.05) return false
        if (a.bars.size != b.bars.size || a.fills != b.fills) return false
        return a.bars.zip(b.bars).all { (ba, bb) ->
            ba.start.distanceTo(bb.start) < 0.1 &&
                ba.end.distanceTo(bb.end) < 0.1 &&
                abs(ba.curveHeightIn - bb.curveHeightIn) < 0.1
        }
    }

    fun exportFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        return "Sakhu_Catalogue_$stamp.json"
    }

    fun writeExportFile(context: Context, designs: List<CatalogDesign>): File {
        val outDir = File(context.cacheDir, "catalogue").apply { mkdirs() }
        val file = File(outDir, exportFileName())
        file.writeText(serializeDesignsToJson(designs, pretty = true), Charsets.UTF_8)
        return file
    }

    fun loadCustomDesigns(context: Context): List<CatalogDesign> {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_DESIGNS, null) ?: return emptyList()
            parseDesignsFromJson(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomDesigns(context: Context, designs: List<CatalogDesign>) {
        try {
            val raw = serializeDesignsToJson(designs.filterNot { it.isBuiltIn }, pretty = false)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DESIGNS, raw)
                .apply()
        } catch (_: Exception) {
            // ignore storage errors gracefully
        }
    }
}
