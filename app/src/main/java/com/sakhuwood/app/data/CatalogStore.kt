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
        val entries = listOf(
            FrameTemplateType.U_DOOR to "Doors",
            FrameTemplateType.DOOR_BOX to "Doors",
            FrameTemplateType.DOUBLE_DOOR to "Doors",
            FrameTemplateType.ARCH_DOOR to "Curves",
            FrameTemplateType.HALF_ROUND_DOOR to "Curves",
            FrameTemplateType.ARCH_WINDOW to "Curves",
            FrameTemplateType.WINDOW_1BAR to "Windows",
            FrameTemplateType.WINDOW_2BAR to "Windows",
            FrameTemplateType.VENT_CROSS to "Vents",
        )
        return entries.map { (tpl, category) ->
            val spec = CadEngine.templateSpec(tpl, "cat-${tpl.name.lowercase()}")
            CatalogDesign(
                id = "builtin-${tpl.name.lowercase()}",
                name = spec.title,
                category = category,
                widthIn = spec.widthIn,
                breadthIn = spec.breadthIn,
                bars = spec.bars,
                isBuiltIn = true,
            )
        }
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
