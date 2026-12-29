package com.sakhuwood.app.cad

import com.sakhuwood.app.model.QuotationItem
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** One line of the workshop cutting list: identical pieces of one timber section. */
data class CutRow(
    val section: String,
    val lengthIn: Double,
    val pieces: Int,
    val curved: Boolean,
)

/** Groups every drawn member (times frame quantity) by section, shape and quarter-inch length. */
fun buildCuttingList(items: List<QuotationItem>): List<CutRow> =
    items.flatMap { item ->
        item.bars.map { bar ->
            CutRow(item.sectionLabel, (bar.lengthIn * 4.0).roundToInt() / 4.0, item.qty, bar.isCurved)
        }
    }
        .groupBy { Triple(it.section, it.lengthIn, it.curved) }
        .map { (_, rows) -> rows.first().copy(pieces = rows.sumOf { it.pieces }) }
        .sortedWith(compareBy<CutRow> { it.section }.thenByDescending { it.lengthIn })

private val ONES = listOf(
    "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
    "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen",
)
private val TENS = listOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

private fun words(n: Long): String {
    fun join(head: String, rest: Long) = if (rest == 0L) head else "$head ${words(rest)}"
    return when {
        n < 20 -> ONES[n.toInt()]
        n < 100 -> "${TENS[(n / 10).toInt()]} ${ONES[(n % 10).toInt()]}".trim()
        n < 1_000 -> join("${words(n / 100)} Hundred", n % 100)
        n < 100_000 -> join("${words(n / 1_000)} Thousand", n % 1_000)
        n < 10_000_000 -> join("${words(n / 100_000)} Lakh", n % 100_000)
        else -> join("${words(n / 10_000_000)} Crore", n % 10_000_000)
    }
}

/** Indian-system wording, e.g. "Rupees One Lakh Five and Fifty Paise Only". */
fun amountInWords(amount: Double): String {
    val paise = (amount.coerceAtLeast(0.0) * 100.0).roundToLong()
    val rupees = paise / 100
    val rest = paise % 100
    val main = if (rupees == 0L) "Zero" else words(rupees)
    val tail = if (rest == 0L) "" else " and ${words(rest)} Paise"
    return "Rupees $main$tail Only"
}
