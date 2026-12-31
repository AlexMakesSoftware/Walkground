package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs

/** How far from the middle of a path its trodden part ends, and then its worn verge. */
const val PATH_EDGE_METRES = 0.8
const val VERGE_EDGE_METRES = 1.4

/** Anything this near a cutting line counts as on it, so that no slivers come of rounding. */
private const val ON_THE_LINE_METRES = 1e-6

/** Where the ground is cut, in widths squarely across the side path. */
private val CUT_LINES =
    listOf(-VERGE_EDGE_METRES, -PATH_EDGE_METRES, 0.0, PATH_EDGE_METRES, VERGE_EDGE_METRES)

/**
 * A corner of a piece being cut. [fromMiddle] is metres to the side of the side path's middle. Both it and
 * [sidewaysScale] are worked out at the triangle's own corners, and blended in a straight line in between, so that
 * two triangles cut the edge they share at the same place.
 */
private class CutCorner(val corner: GroundCorner, val fromMiddle: Double, val sidewaysScale: Double) {
    /** How far to the side of a cutting line it is, and 0 if it's on it. */
    fun metresBeyond(line: Double): Double {
        val metres = fromMiddle - line * sidewaysScale
        return if (abs(metres) < ON_THE_LINE_METRES) 0.0 else metres
    }
}

/**
 * The triangle in pieces, none of them lying across the side path's middle, edges or verges. They lie flat in the
 * triangle, so the ground is the same shape as before. One that no line crosses comes back as it was.
 */
fun GroundTriangle.cutAlong(sidePath: SidePath): List<GroundTriangle> {
    val whole = listOf(first, second, third).map {
        val fromMiddle = it.offset - sidePath.centreOffset(it.distance)
        CutCorner(it, fromMiddle, sidePath.sidewaysScale(it.distance))
    }
    // Most triangles are clear of both verges, so no line between them can cross either.
    if (whole.all { it.metresBeyond(VERGE_EDGE_METRES) > 0 } || whole.all { it.metresBeyond(-VERGE_EDGE_METRES) < 0 }) {
        return listOf(this)
    }
    val pieces = CUT_LINES.fold(listOf(whole)) { pieces, line -> pieces.flatMap { it.cutAlongLine(line) } }
    if (pieces.size == 1) return listOf(this)
    // Each piece is convex, with no three corners in a line, so a fan of triangles fills it.
    return pieces.flatMap { piece ->
        (1 until piece.size - 1).map { GroundTriangle(piece[0].corner, piece[it].corner, piece[it + 1].corner) }
    }
}

/** A convex piece, its corners in order, as the one or two pieces either side of the line. */
private fun List<CutCorner>.cutAlongLine(line: Double): List<List<CutCorner>> {
    val beyond = map { it.metresBeyond(line) }
    if (beyond.none { it > 0 } || beyond.none { it < 0 }) return listOf(this)
    val below = mutableListOf<CutCorner>()
    val above = mutableListOf<CutCorner>()
    for (index in indices) {
        val next = (index + 1) % size
        if (beyond[index] <= 0) below.add(this[index])
        if (beyond[index] >= 0) above.add(this[index])
        if (beyond[index] * beyond[next] < 0) {
            // Always from the lower side to the higher, so that rounding is the same for both triangles on an edge.
            val (lower, higher) = if (beyond[index] < 0) index to next else next to index
            val progress = beyond[lower] / (beyond[lower] - beyond[higher])
            val crossing = between(this[lower], this[higher], progress)
            below.add(crossing)
            above.add(crossing)
        }
    }
    return listOf(below, above)
}

private fun between(start: CutCorner, end: CutCorner, progress: Double): CutCorner {
    fun blend(valueOf: (CutCorner) -> Double) = lerp(valueOf(start), valueOf(end), progress)
    val corner = GroundCorner(
        offset = blend { it.corner.offset },
        distance = blend { it.corner.distance },
        point = Point(blend { it.corner.point.x }, blend { it.corner.point.y }, blend { it.corner.point.z }),
    )
    return CutCorner(corner, blend { it.fromMiddle }, blend { it.sidewaysScale })
}
