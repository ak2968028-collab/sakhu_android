package com.sakhuwood.app

import com.sakhuwood.app.cad.CadEngine
import com.sakhuwood.app.cad.amountInWords
import com.sakhuwood.app.cad.buildCuttingList
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.model.QuotationItem
import com.sakhuwood.app.model.QuotationMeta
import com.sakhuwood.app.model.QuotationTotals
import org.junit.Assert.assertEquals
import org.junit.Test

class QuotationMathTest {

    private fun item(qty: Int, price: Double) = QuotationItem(
        id = "i", description = "Frame", sizeLine = "", sectionLabel = "5\" × 3\"",
        qty = qty, unitPrice = price,
        bars = CadEngine.templateSpec(FrameTemplateType.U_DOOR, "t").bars,
    )

    @Test
    fun totalEqualsSubtotalWithoutExtras() {
        val t = QuotationTotals.of(listOf(item(2, 1000.0)), QuotationMeta())
        assertEquals(2000.0, t.total, 0.001)
        assertEquals(false, t.hasAdjustments)
    }

    @Test
    fun discountChargesGstAndAdvance() {
        val meta = QuotationMeta(
            discountPct = 10.0, labourCharge = 500.0, transportCharge = 100.0,
            gstPct = 18.0, advancePaid = 1000.0,
        )
        val t = QuotationTotals.of(listOf(item(1, 10_000.0)), meta)
        assertEquals(1000.0, t.discount, 0.001)
        assertEquals(1728.0, t.gst, 0.001)
        assertEquals(11_328.0, t.total, 0.001)
        assertEquals(10_328.0, t.balance, 0.001)
    }

    @Test
    fun indianAmountWords() {
        assertEquals("Rupees Zero Only", amountInWords(0.0))
        assertEquals("Rupees One Lakh Five and Fifty Paise Only", amountInWords(100_005.50))
        assertEquals("Rupees Two Crore Three Thousand Twelve Only", amountInWords(20_003_012.0))
    }

    @Test
    fun cuttingListGroupsEqualMembersAndMultipliesQty() {
        val rows = buildCuttingList(listOf(item(3, 1.0)))
        val bars = CadEngine.templateSpec(FrameTemplateType.U_DOOR, "t").bars
        assertEquals(bars.size * 3, rows.sumOf { it.pieces })
        assertEquals(6, rows.first { it.lengthIn == rows.maxOf { r -> r.lengthIn } }.pieces)
    }
}
