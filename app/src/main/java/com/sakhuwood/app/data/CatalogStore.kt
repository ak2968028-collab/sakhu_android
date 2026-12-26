package com.sakhuwood.app.data

import android.content.Context
import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.CatalogDesign
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.Point2D
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local JSON persistence for the vector Design Catalogue.
 * Zero bundled images — every catalogue entry stores pure real-scale CAD bars.
 */
object CatalogStore {
    private const val PREFS_NAME = "sakhu_design_catalogue"
    private const val KEY_DESIGNS = "custom_designs_json"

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

    fun loadCustomDesigns(context: Context): List<CatalogDesign> {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_DESIGNS, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val out = mutableListOf<CatalogDesign>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val barsArr = obj.optJSONArray("bars") ?: JSONArray()
                val bars = mutableListOf<CadBar>()
                for (j in 0 until barsArr.length()) {
                    val b = barsArr.getJSONObject(j)
                    bars += CadBar(
                        id = b.optString("id", "b-$i-$j"),
                        start = Point2D(b.getDouble("x1"), b.getDouble("y1")),
                        end = Point2D(b.getDouble("x2"), b.getDouble("y2")),
                        label = if (b.has("label") && !b.isNull("label")) b.optString("label") else null,
                        curveHeightIn = b.optDouble("curve", 0.0),
                    )
                }
                if (bars.isNotEmpty()) {
                    out += CatalogDesign(
                        id = obj.getString("id"),
                        name = obj.optString("name", "Custom Design"),
                        category = obj.optString("category", "Custom"),
                        widthIn = obj.optDouble("widthIn", 5.0),
                        breadthIn = obj.optDouble("breadthIn", 3.0),
                        bars = bars,
                        isBuiltIn = false,
                    )
                }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomDesigns(context: Context, designs: List<CatalogDesign>) {
        try {
            val arr = JSONArray()
            for (d in designs.filterNot { it.isBuiltIn }) {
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
                arr.put(obj)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DESIGNS, arr.toString())
                .apply()
        } catch (_: Exception) {
            // ignore storage errors gracefully
        }
    }
}
