package com.sakhuwood.app.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * World coordinate in REAL INCHES.
 * X increases to the right; Y increases upward from the floor baseline (0'-0").
 */
data class Point2D(
    val x: Double,
    val y: Double,
) {
    operator fun plus(other: Point2D) = Point2D(x + other.x, y + other.y)
    operator fun minus(other: Point2D) = Point2D(x - other.x, y - other.y)
    operator fun times(scalar: Double) = Point2D(x * scalar, y * scalar)

    fun distanceTo(other: Point2D): Double = hypot(other.x - x, other.y - y)
}

/**
 * A single timber member in real inches.
 * [curveHeightIn] is the signed circular-arc sagitta (bulge) perpendicular to start -> end.
 * - 0.0 = straight bar
 * - Positive = bulges toward (-dy, dx) (UPWARD for left-to-right horizontal bars)
 * - Negative = bulges the opposite side
 * Always capped to ±(chordLengthIn / 2) so arches stay true hemispheres (<= 180° semicircle)
 * and never bulge outward into an awkward circle.
 */
data class CadBar(
    val id: String,
    val start: Point2D,
    val end: Point2D,
    val label: String? = null,
    val curveHeightIn: Double = 0.0,
) {
    val chordLengthIn: Double get() = start.distanceTo(end)
    /** Maximum allowed sagitta for a clean hemisphere / semicircle (half the chord span). */
    val maxCurveHeightIn: Double get() = chordLengthIn / 2.0
    /** Signed sagitta clamped to a true hemisphere so arcs never exceed 180°. */
    val effectiveCurveHeightIn: Double
        get() = if (chordLengthIn < 1.0) 0.0 else curveHeightIn.coerceIn(-maxCurveHeightIn, maxCurveHeightIn)

    val isCurved: Boolean get() = abs(effectiveCurveHeightIn) >= 0.25 && chordLengthIn >= 1.0

    val chordMidpoint: Point2D get() = Point2D((start.x + end.x) / 2.0, (start.y + end.y) / 2.0)

    /** Unit normal perpendicular to start -> end: points UP for a left-to-right horizontal bar. */
    val chordNormal: Point2D
        get() {
            val c = chordLengthIn
            if (c < 1e-6) return Point2D(0.0, 1.0)
            val dx = (end.x - start.x) / c
            val dy = (end.y - start.y) / c
            return Point2D(-dy, dx)
        }

    /** Crown / peak point of the circular arc (equals midpoint when straight). */
    val arcApex: Point2D
        get() = if (!isCurved) chordMidpoint else chordMidpoint + chordNormal * effectiveCurveHeightIn

    /** Exact arc radius for curved bars, null when straight. */
    val arcRadiusIn: Double?
        get() {
            if (!isCurved) return null
            val c = chordLengthIn
            val s = abs(effectiveCurveHeightIn)
            return ((c * c) / 4.0 + s * s) / (2.0 * s)
        }

    /** Exact circular-arc length in inches (or straight length if uncurved). */
    val lengthIn: Double
        get() {
            val c = chordLengthIn
            if (!isCurved) return c
            val s = abs(effectiveCurveHeightIn)
            val r = ((c * c) / 4.0 + s * s) / (2.0 * s)
            val halfAngle = atan2(c / 2.0, r - s)
            return 2.0 * r * halfAngle
        }

    val lengthFt: Double get() = lengthIn / 12.0

    /** Used by OSNAP MID and dimension callout placement (sits at the arch apex when curved). */
    val midpoint: Point2D get() = arcApex

    /** Samples polyline points along the exact circular arc (or [start, end] if straight). */
    fun samplePoints(segments: Int = 28): List<Point2D> {
        if (!isCurved || segments < 2) return listOf(start, end)
        val c = chordLengthIn
        val h = effectiveCurveHeightIn
        val s = abs(h)
        val sign = if (h >= 0) 1.0 else -1.0
        val r = ((c * c) / 4.0 + s * s) / (2.0 * s)
        val mid = chordMidpoint
        val n = chordNormal
        // Center lies along normal from chord midpoint by sign * (s - R)
        val center = mid + n * (sign * (s - r))
        val aStart = atan2(start.y - center.y, start.x - center.x)
        val aEnd = atan2(end.y - center.y, end.x - center.x)
        var sweep = aEnd - aStart
        // Choose sweep direction so the midpoint angle passes through the apex!
        val apex = mid + n * h
        val aApex = atan2(apex.y - center.y, apex.x - center.x)
        fun norm(a: Double): Double {
            var res = a % (2.0 * PI)
            if (res < 0) res += 2.0 * PI
            return res
        }
        val sweepCCW = norm(aEnd - aStart)
        val apexCCW = norm(aApex - aStart)
        sweep = if (apexCCW <= sweepCCW) sweepCCW else sweepCCW - 2.0 * PI

        return List(segments + 1) { i ->
            val t = i.toDouble() / segments.toDouble()
            val ang = aStart + sweep * t
            Point2D(center.x + r * cos(ang), center.y + r * sin(ang))
        }
    }

    /** Bounding sample points (includes arc apex / curve points so bounds reflect true arch height). */
    val geometryPoints: List<Point2D>
        get() = if (isCurved) samplePoints(16) else listOf(start, end)

    val ftPart: Int get() = floor((lengthIn + 1e-4) / 12.0).toInt()
    val inPart: Double
        get() {
            val rem = lengthIn - ftPart * 12.0
            val rounded = (rem * 4.0).roundToInt() / 4.0 // quarter-inch precision
            return if (rounded >= 12.0) 0.0 else if (rounded < 0.0) 0.0 else rounded
        }

    val normalizedFtIn: Pair<Int, Double>
        get() {
            val totalQuarter = (lengthIn * 4.0).roundToInt()
            val ft = totalQuarter / 48
            val inches = (totalQuarter % 48) / 4.0
            return ft to inches
        }

    val angleDeg: Double
        get() {
            var deg = atan2(end.y - start.y, end.x - start.x) * 180.0 / PI
            if (deg < 0) deg += 360.0
            return deg
        }

    val isHorizontal: Boolean get() = !isCurved && abs(end.y - start.y) <= 0.25 && abs(end.x - start.x) > 0.25
    val isVertical: Boolean get() = !isCurved && abs(end.x - start.x) <= 0.25 && abs(end.y - start.y) > 0.25

    val orientationName: String
        get() = label ?: when {
            isCurved -> "Arch / Curve"
            isHorizontal -> "Horizontal"
            isVertical -> "Vertical"
            else -> "Angled"
        }
}

enum class CadTool { LINE, ARC, SELECT, PAN }

enum class SnapType { NONE, GRID, ENDPOINT, MIDPOINT, INTERSECTION, ON_BAR }

enum class JointKind { OPEN, CORNER, JUNCTION }

enum class OffsetDirection(val label: String) {
    BELOW("↓ Below"),
    ABOVE("↑ Above"),
    LEFT("← Left"),
    RIGHT("→ Right"),
}

data class TrackingGuide(
    val from: Point2D,
    val to: Point2D,
    val axisLabel: String, // "H" or "V"
)

/**
 * Perpendicular distance / clear-spacing guide shown between parallel bars
 * or live from the drafting cursor to the nearest horizontal/vertical bar.
 */
data class SpacingGuide(
    val from: Point2D,
    val to: Point2D,
    val distanceIn: Double,
    val isVerticalGap: Boolean, // true = vertical gap between horizontal lines
    val isLive: Boolean = false,
)

data class SnapResult(
    val point: Point2D,
    val type: SnapType = SnapType.NONE,
    val targetBarId: String? = null,
    val trackingGuides: List<TrackingGuide> = emptyList(),
)

data class JointNode(
    val point: Point2D,
    val degree: Int,
    val kind: JointKind,
    val connectedBarIds: List<String>,
)

data class RectRegion(
    val minX: Double,
    val minY: Double,
    val maxX: Double,
    val maxY: Double,
)

data class ConnectivityInfo(
    val nodes: List<JointNode>,
    val connectedJointCount: Int,
    val openEndCount: Int,
    val startConnectedBarIds: Set<String>,
    val endConnectedBarIds: Set<String>,
    val closedRegions: List<RectRegion>,
) {
    val isFullyConnected: Boolean get() = nodes.isNotEmpty() && openEndCount == 0
}

enum class FrameTemplateType(val label: String) {
    BLANK("Blank"),
    U_DOOR("U-Door"),
    DOOR_BOX("Full Box"),
    DOUBLE_DOOR("Double Door"),
    WINDOW_1BAR("Win 1-Bar"),
    WINDOW_2BAR("Win 2-Bar"),
    VENT_CROSS("Vent Grid"),
    ARCH_DOOR("Arch Door"),
    HALF_ROUND_DOOR("Round Door"),
    ARCH_WINDOW("Arch Win"),
}

data class WoodSectionPreset(
    val label: String,
    val widthIn: Double,
    val breadthIn: Double,
) {
    val shortLabel: String get() = "${fmtDim(widthIn)}\"×${fmtDim(breadthIn)}\""
}

data class WoodProduct(
    val id: String,
    val title: String,
    val subtitle: String,
    val widthIn: Double,
    val breadthIn: Double,
    val template: FrameTemplateType,
    val openSingleCalc: Boolean,
)

/**
 * Lightweight vector design entry in the Catalogue (zero photo assets needed).
 */
data class CatalogDesign(
    val id: String,
    val name: String,
    val category: String,
    val widthIn: Double,
    val breadthIn: Double,
    val bars: List<CadBar>,
    val isBuiltIn: Boolean = false,
    val fills: List<SectionFill> = emptyList(),
)

/** A door shutter (palla) priced by face area. [widthIn] is the whole opening across all leaves. */
data class PallaSpec(
    val widthIn: Double,
    val heightIn: Double,
    val leaves: Int,
    val panels: Int,
    val ratePerSqFt: Double,
) {
    val areaSqFt: Double get() = widthIn * heightIn / 144.0
    val leafWidthIn: Double get() = widthIn / leaves.coerceAtLeast(1)
}

data class QuotationItem(
    val id: String,
    val description: String,
    val sizeLine: String,
    val sectionLabel: String,
    val widthIn: Double = 5.0,
    val breadthIn: Double = 3.0,
    val qty: Int,
    val unitPrice: Double,
    val cftOne: Double = 0.0,
    val bars: List<CadBar> = emptyList(),
    val widthLabel: String? = null,
    val heightLabel: String? = null,
    val isLive: Boolean = false,
    val remark: String = "",
    val palla: PallaSpec? = null,
    val fills: List<SectionFill> = emptyList(),
    val timberUnitPrice: Double = 0.0,
    val pallaRate: Double = 0.0,
    val khidkiRate: Double = 0.0,
) {
    val amount: Double get() = unitPrice * qty
}

data class QuotationMeta(
    val quotationNo: String = "",
    val date: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val discountPct: Double = 0.0,
    val gstPct: Double = 0.0,
    val labourCharge: Double = 0.0,
    val transportCharge: Double = 0.0,
    val advancePaid: Double = 0.0,
    val notes: String = "",
    val includeDrawings: Boolean = true,
    val includeCuttingList: Boolean = true,
    val includeBankDetails: Boolean = true,
)

/** Money breakdown of a quotation. Every extra defaults to zero, so total == subtotal. */
data class QuotationTotals(
    val subtotal: Double,
    val discount: Double,
    val labour: Double,
    val transport: Double,
    val gst: Double,
    val total: Double,
    val advance: Double,
) {
    val balance: Double get() = total - advance
    val hasAdjustments: Boolean get() = discount > 0 || labour > 0 || transport > 0 || gst > 0

    companion object {
        /** Discount applies to timber only; GST applies to (discounted timber + labour + transport). */
        fun of(items: List<QuotationItem>, meta: QuotationMeta): QuotationTotals {
            fun paise(v: Double) = (v * 100.0).roundToInt() / 100.0
            val sub = paise(items.sumOf { it.amount })
            val discount = paise(sub * meta.discountPct.coerceIn(0.0, 100.0) / 100.0)
            val labour = paise(meta.labourCharge.coerceAtLeast(0.0))
            val transport = paise(meta.transportCharge.coerceAtLeast(0.0))
            val taxable = sub - discount + labour + transport
            val gst = paise(taxable * meta.gstPct.coerceIn(0.0, 100.0) / 100.0)
            return QuotationTotals(
                subtotal = sub,
                discount = discount,
                labour = labour,
                transport = transport,
                gst = gst,
                total = paise(taxable + gst),
                advance = paise(meta.advancePaid.coerceAtLeast(0.0)),
            )
        }
    }
}

enum class AppScreen { HOME, DRAW, QUOTE, CATALOGUE, MAP, SETTINGS }

fun fmtDim(v: Double): String {
    val r = (v * 100.0).roundToInt() / 100.0
    return if (abs(r - r.roundToInt()) < 1e-4) {
        r.roundToInt().toString()
    } else {
        r.toString().trimEnd('0').trimEnd('.')
    }
}

/** Formats real inches cleanly as architectural feet-inches, e.g. 42.0 -> 3'-6". */
fun formatFeetInches(inches: Double): String {
    val clamped = if (inches < 0) 0.0 else inches
    val totalQuarter = (clamped * 4.0).roundToInt()
    val ft = totalQuarter / 48
    val remIn = (totalQuarter % 48) / 4.0
    return "${ft}'-${fmtDim(remIn)}\""
}

/** Compact length string, e.g. 7'-0" or 3'-6". */
fun formatBarLength(bar: CadBar): String = formatFeetInches(bar.lengthIn)
