package com.sakhuwood.app.cad

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class TimberCalculation(
    val cftOne: Double,
    val cftTotal: Double,
    val priceOne: Double,
    val priceTotal: Double,
)

/**
 * Standard Indian timber formula:
 * CFT = (Length_ft * Width_in * Breadth_in) / 144
 * Price = CFT * Rate_per_CFT
 */
fun calculateTimberPrice(
    lengthFt: Double,
    widthIn: Double,
    breadthIn: Double,
    ratePerCft: Double,
    qty: Int = 1,
): TimberCalculation {
    val l = max(0.0, lengthFt)
    val w = max(0.0, widthIn)
    val b = max(0.0, breadthIn)
    val q = max(1, qty)
    val r = max(0.0, ratePerCft)
    val cftOne = (l * w * b) / 144.0
    val cftTotal = cftOne * q
    return TimberCalculation(
        cftOne = cftOne,
        cftTotal = cftTotal,
        priceOne = cftOne * r,
        priceTotal = cftTotal * r,
    )
}

fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

/** Formats currency in Indian numbering style: 12,34,567.00 */
fun formatInr(amount: Double, forceDecimals: Boolean = true): String {
    val negative = amount < 0
    val absVal = if (negative) -amount else amount
    val rounded = round2(absVal)
    val whole = rounded.toLong()
    val frac = ((rounded - whole) * 100.0).roundToInt()

    val s = whole.toString()
    val formattedWhole = if (s.length <= 3) {
        s
    } else {
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        "$groupedRest,$last3"
    }

    val sign = if (negative) "-" else ""
    return if (forceDecimals || frac > 0) {
        "$sign$formattedWhole.${frac.toString().padStart(2, '0')}"
    } else {
        "$sign$formattedWhole"
    }
}

fun formatRate(amount: Double): String = formatInr(amount, forceDecimals = false)

private val cftFmt = DecimalFormat("0.000", DecimalFormatSymbols(Locale.US))
fun formatCft(cft: Double): String = cftFmt.format(max(0.0, cft))
