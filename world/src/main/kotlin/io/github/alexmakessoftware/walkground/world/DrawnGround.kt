package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

private const val ROW_METRES = 2.0
private const val ROWS_PER_STRIP = 8

/** Where the ground's corners are across the path, closer together near it. */
private val COLUMN_OFFSETS = doubleArrayOf(
    -80.0, -58.0, -42.0, -31.0, -23.0, -17.0, -12.5, -9.0, -6.4, -4.4, -2.6, -1.6, -0.85, 0.0,
    0.85, 1.6, 2.6, 4.4, 6.4, 9.0, 12.5, 17.0, 23.0, 31.0, 42.0, 58.0, 80.0,
)

private const val NEAR_PATH_METRES = 2.0
private const val NEAR_PATH_JITTER = 0.35
private const val JITTER = 0.7
private const val FIRST_COLUMN_WIDTH = 20.0
private const val MOST_JITTER_WIDTH = 6.0
private const val JITTER_SHARE_ACROSS = 0.5
private const val JITTER_SHARE_ALONG = 0.6
private const val ACROSS_SEED_OFFSET = 20
private const val ALONG_SEED_OFFSET = 21

/** How far outside a column's own edges its jittered and bending triangles can reach. */
private const val COLUMN_REACH_METRES = 2.5

/** Lets a point on an edge between two triangles count as inside them. */
private const val EDGE_SLACK = 1e-6

/** [point] is the corner as it goes in the mesh; [offset] and [distance] say where it is along the walk. */
class GroundCorner(val offset: Double, val distance: Double, val point: Point)

/** One flat, three-cornered piece of the ground as drawn. */
data class GroundTriangle(val first: GroundCorner, val second: GroundCorner, val third: GroundCorner)

/** Where the two halves of the ground meet: a side path starts and ends at one of these. */
internal fun World.middleCornerAtStartOf(strip: Int): GroundCorner =
    groundCorner(strip * ROWS_PER_STRIP, COLUMN_OFFSETS.size / 2, strip * STRIP_METRES)

private fun World.groundCorner(row: Int, column: Int, stripStart: Double): GroundCorner {
    val jitter = if (abs(COLUMN_OFFSETS[column]) < NEAR_PATH_METRES) NEAR_PATH_JITTER else JITTER
    val width = if (column == 0) FIRST_COLUMN_WIDTH else COLUMN_OFFSETS[column] - COLUMN_OFFSETS[column - 1]
    val offset = COLUMN_OFFSETS[column] + (hashNoise(row, column, seed + ACROSS_SEED_OFFSET) - 0.5) *
        min(width, MOST_JITTER_WIDTH) * JITTER_SHARE_ACROSS * jitter
    val distance = (row + (hashNoise(row, column, seed + ALONG_SEED_OFFSET) - 0.5) * JITTER_SHARE_ALONG) * ROW_METRES
    val point = Point(pathCentre(distance) + offset, groundHeight(offset, distance), distance - stripStart)
    return GroundCorner(offset, distance, point)
}

/** The flat faces of one strip's ground, a row at a time. */
fun World.groundTrianglesIn(strip: Int): List<GroundTriangle> {
    val firstRow = strip * ROWS_PER_STRIP
    val corners = List(ROWS_PER_STRIP + 1) { row ->
        List(COLUMN_OFFSETS.size) { column -> groundCorner(firstRow + row, column, strip * STRIP_METRES) }
    }
    return (0 until ROWS_PER_STRIP).flatMap { row ->
        (0 until COLUMN_OFFSETS.size - 1).flatMap { column ->
            val a = corners[row][column]
            val b = corners[row][column + 1]
            val d = corners[row + 1][column]
            val e = corners[row + 1][column + 1]
            trianglesOfCell(firstRow + row, column, a, b, d, e)
        }
    }
}

/**
 * The height of the ground as it's drawn, in flat faces, which [World.groundHeight] can be 4 cm off. [distance] is
 * along the walk.
 */
internal fun World.drawnGroundHeight(x: Double, distance: Double): Double {
    val offset = x - pathCentre(distance)
    val nearestRow = floor(distance / ROW_METRES).toInt()
    // Jitter can push a neighbouring row's triangles over the point.
    for (row in intArrayOf(nearestRow, nearestRow - 1, nearestRow + 1)) {
        for (column in 0 until COLUMN_OFFSETS.size - 1) {
            if (offset < COLUMN_OFFSETS[column] - COLUMN_REACH_METRES) continue
            if (offset > COLUMN_OFFSETS[column + 1] + COLUMN_REACH_METRES) continue
            val a = groundCorner(row, column, stripStart = 0.0)
            val b = groundCorner(row, column + 1, stripStart = 0.0)
            val d = groundCorner(row + 1, column, stripStart = 0.0)
            val e = groundCorner(row + 1, column + 1, stripStart = 0.0)
            for ((first, second, third) in trianglesOfCell(row, column, a, b, d, e)) {
                heightOn(first.point, second.point, third.point, x, distance)?.let { return it }
            }
        }
    }
    return groundHeight(offset, distance)
}

/** The two triangles of the cell between corners [a] and [b] of one row and [d] and [e] of the next. */
private fun trianglesOfCell(
    row: Int,
    column: Int,
    a: GroundCorner,
    b: GroundCorner,
    d: GroundCorner,
    e: GroundCorner,
): List<GroundTriangle> =
    // The diagonals alternate. The remainder is -1 for some negative rows.
    if ((row + column) % 2 != 0) {
        listOf(GroundTriangle(a, d, b), GroundTriangle(b, d, e))
    } else {
        listOf(GroundTriangle(a, e, b), GroundTriangle(a, d, e))
    }

/** The height at [x] and [z] of the flat triangle given, or null outside it. */
private fun heightOn(a: Point, b: Point, c: Point, x: Double, z: Double): Double? {
    val area = (b.z - c.z) * (a.x - c.x) + (c.x - b.x) * (a.z - c.z)
    val shareOfA = ((b.z - c.z) * (x - c.x) + (c.x - b.x) * (z - c.z)) / area
    val shareOfB = ((c.z - a.z) * (x - c.x) + (a.x - c.x) * (z - c.z)) / area
    val shareOfC = 1 - shareOfA - shareOfB
    if (shareOfA < -EDGE_SLACK || shareOfB < -EDGE_SLACK || shareOfC < -EDGE_SLACK) return null
    return shareOfA * a.y + shareOfB * b.y + shareOfC * c.y
}
