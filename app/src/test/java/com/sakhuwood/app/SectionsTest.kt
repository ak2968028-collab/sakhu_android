package com.sakhuwood.app

import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.findSections
import com.sakhuwood.app.cad.shutterCost
import com.sakhuwood.app.data.CatalogStore
import com.sakhuwood.app.model.CatalogDesign
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.model.ShutterDesign
import org.junit.Assert.assertEquals
import org.junit.Test

class SectionsTest {
    private fun bars(t: FrameTemplateType) = CadEngine.templateSpec(t, "s").bars
    private fun count(t: FrameTemplateType) = findSections(bars(t)).size

    @Test
    fun openingsOfEachTemplate() {
        assertEquals(1, count(FrameTemplateType.U_DOOR)) // floor closes it
        assertEquals(1, count(FrameTemplateType.DOOR_BOX))
        assertEquals(2, count(FrameTemplateType.DOUBLE_DOOR))
        assertEquals(2, count(FrameTemplateType.WINDOW_1BAR))
        assertEquals(3, count(FrameTemplateType.WINDOW_2BAR))
        assertEquals(4, count(FrameTemplateType.VENT_CROSS))
        assertEquals(1, count(FrameTemplateType.ARCH_DOOR)) // up to the spring line
        assertEquals(0, count(FrameTemplateType.BLANK))
    }

    @Test
    fun costUsesClearAreaAndRatePerKind() {
        val b = bars(FrameTemplateType.U_DOOR) // 42" x 84", 3" face -> 39" x 81"
        val fill = SectionFill(21.0, 42.0, ShutterDesign.PALLA_3_PANEL)
        assertEquals(39.0 * 81.0 / 144.0 * 100, shutterCost(b, listOf(fill), 3.0, 100.0, 7.0), 0.01)
    }

    @Test
    fun catalogueKeepsShutters() {
        val design = CatalogDesign(
            "d", "Door", "Doors", 5.0, 3.0, bars(FrameTemplateType.U_DOOR),
            fills = listOf(SectionFill(21.0, 42.0, ShutterDesign.KHIDKI_JALI, 2)),
        )
        val back = CatalogStore.parseDesignsFromJson(CatalogStore.serializeDesignsToJson(listOf(design)))
        assertEquals(design.fills, back.single().fills)
    }
}
