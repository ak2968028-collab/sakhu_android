package com.sakhuwood.app.cad

import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.model.ShutterKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A rectangular opening of a frame, measured between member centre lines. */
data class FrameSection(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double) {
    val width: Double get() = maxX - minX
    val height: Double get() = maxY - minY
    val centreX: Double get() = (minX + maxX) / 2
    val centreY: Double get() = (minY + maxY) / 2
    fun contains(x: Double, y: Double) = x > minX && x < maxX && y > minY && y < maxY

    /** Clear opening size once half a member of face width [face] is taken off each side. */
    fun clearAreaSqFt(face: Double) = max(0.0, width - face) * max(0.0, height - face) / 144.0
}

private const val TOL = 1.0
private const val MIN_SIDE = 6.0

/**
 * Finds every rectangular opening. A door frame without a bottom sill still counts: the floor
 * closes it. An arched head closes the opening at its spring line. Openings are returned left
 * to right, top to bottom.
 */
fun findSections(bars: List<CadBar>): List<FrameSection> {
    class Seg(val at: Double, val from: Double, val to: Double)

    val uprights = bars.filter { it.isVertical }
        .map { Seg(it.start.x, min(it.start.y, it.end.y), max(it.start.y, it.end.y)) }
    val flats = bars.filter { it.isHorizontal || (it.isCurved && abs(it.start.y - it.end.y) <= TOL) }
        .map { Seg(it.start.y, min(it.start.x, it.end.x), max(it.start.x, it.end.x)) }
    if (uprights.size < 2 || flats.isEmpty()) return emptyList()

    fun ticks(values: List<Double>): List<Double> =
        values.sorted().fold(mutableListOf()) { acc, v ->
            if (acc.isEmpty() || v - acc.last() > TOL) acc += v
            acc
        }

    val floor = uprights.minOf { it.from }
    val xs = ticks(uprights.map { it.at })
    val ys = ticks(flats.map { it.at } + floor)
    if (xs.size < 2 || ys.size < 2) return emptyList()

    fun covered(segs: List<Seg>, at: Double, from: Double, to: Double) =
        segs.any { abs(it.at - at) <= TOL && it.from <= from + TOL && it.to >= to - TOL }

    // Grid cells, merged wherever no member separates neighbours.
    val cols = xs.size - 1
    val rows = ys.size - 1
    val parent = IntArray(cols * rows) { it }
    fun root(i: Int): Int = if (parent[i] == i) i else root(parent[i]).also { parent[i] = it }
    for (i in 0 until cols) for (j in 0 until rows) {
        val cell = j * cols + i
        if (i + 1 < cols && !covered(uprights, xs[i + 1], ys[j], ys[j + 1])) parent[root(cell)] = root(cell + 1)
        if (j + 1 < rows && !covered(flats, ys[j + 1], xs[i], xs[i + 1])) parent[root(cell)] = root(cell + cols)
    }

    return (0 until cols * rows).groupBy { root(it) }.values.mapNotNull { cells ->
        val i0 = cells.minOf { it % cols }
        val i1 = cells.maxOf { it % cols }
        val j0 = cells.minOf { it / cols }
        val j1 = cells.maxOf { it / cols }
        if (cells.size != (i1 - i0 + 1) * (j1 - j0 + 1)) return@mapNotNull null
        val s = FrameSection(xs[i0], ys[j0], xs[i1 + 1], ys[j1 + 1])
        val closed = covered(uprights, s.minX, s.minY, s.maxY) &&
            covered(uprights, s.maxX, s.minY, s.maxY) &&
            covered(flats, s.maxY, s.minX, s.maxX) &&
            (abs(s.minY - floor) <= TOL || covered(flats, s.minY, s.minX, s.maxX))
        s.takeIf { closed && s.width >= MIN_SIDE && s.height >= MIN_SIDE }
    }.sortedWith(compareByDescending<FrameSection> { it.maxY }.thenBy { it.minX })
}

/** Openings that have a shutter, with their 1-based opening numbers. */
fun fittedSections(bars: List<CadBar>, fills: List<SectionFill>): List<Triple<Int, FrameSection, SectionFill>> =
    findSections(bars).mapIndexedNotNull { i, s ->
        fills.lastOrNull { s.contains(it.x, it.y) }?.let { Triple(i + 1, s, it) }
    }

/** Price of all shutters in one frame: clear opening area × the rate for its kind. */
fun shutterCost(
    bars: List<CadBar>,
    fills: List<SectionFill>,
    face: Double,
    pallaRate: Double,
    khidkiRate: Double,
): Double = round2(
    fittedSections(bars, fills).sumOf { (_, s, f) ->
        s.clearAreaSqFt(face) * if (f.design.kind == ShutterKind.PALLA) pallaRate else khidkiRate
    }
)
