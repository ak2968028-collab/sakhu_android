package com.sakhuwood.app.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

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
 */
data class CadBar(
    val id: String,
    val start: Point2D,
    val end: Point2D,
    val label: String? = null,
) {
    val lengthIn: Double get() = start.distanceTo(end)
    val lengthFt: Double get() = lengthIn / 12.0
    val midpoint: Point2D get() = Point2D((start.x + end.x) / 2.0, (start.y + end.y) / 2.0)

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

    val isHorizontal: Boolean get() = abs(end.y - start.y) <= 0.25 && abs(end.x - start.x) > 0.25
    val isVertical: Boolean get() = abs(end.x - start.x) <= 0.25 && abs(end.y - start.y) > 0.25

    val orientationName: String
        get() = label ?: when {
            isHorizontal -> "Horizontal"
            isVertical -> "Vertical"
            else -> "Angled"
        }
}

enum class CadTool { LINE, SELECT, PAN }

enum class SnapType { NONE, GRID, ENDPOINT, MIDPOINT, INTERSECTION, ON_BAR }

enum class JointKind { OPEN, CORNER, JUNCTION }

data class TrackingGuide(
    val from: Point2D,
    val to: Point2D,
    val axisLabel: String, // "H" or "V"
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

data class ShopPhoto(
    val assetPath: String,
    val caption: String,
    val category: String,
)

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
) {
    val amount: Double get() = unitPrice * qty
}

data class QuotationMeta(
    val quotationNo: String = "",
    val date: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
)

enum class AppScreen { HOME, DRAW, QUOTE, PHOTOS, MAP }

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
