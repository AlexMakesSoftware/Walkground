package io.github.alexmakessoftware.walkground.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

internal const val SQUIRREL_LEAVES_WITHIN_METRES = 12.0

private const val FURTHEST_TREE_FROM_PATH_METRES = 6.0
private const val SPOTS_TRIED_PER_TREE = 5
private const val LEAST_FROM_TREE_METRES = 2.5
private const val MOST_FROM_TREE_METRES = 6.5
private const val MOST_TURN_FROM_PATH_RADIANS = 1.0
private const val LEAST_SIDEWAYS_METRES = 1.5
private const val MOST_NEARER_METRES = 3.0

/** How far behind a tree's clearance its rear is, so that a straight run can get there past the trunk. */
private const val BEHIND_METRES = 0.5
private const val RUN_PAST_METRES = 1.0

/** Something solid. [clearance] is how near its middle an animal may run, in metres. */
internal class Obstacle(val position: Point, val clearance: Double)

/** Runs straight from [start] to [end], just past the rear of [tree]. */
internal class SquirrelEscape(val start: Point, val end: Point, val tree: Point)

/** Null when nothing suitable is near. Positions are as in the mesh of the strip, and heights are left at 0. */
internal fun World.squirrelEscapeFrom(
    strip: Int,
    trees: List<Obstacle>,
    otherObstacles: List<Obstacle>,
    random: SeededRandom,
): SquirrelEscape? {
    val stripStart = strip * STRIP_METRES
    fun fromPath(point: Point) = point.x - pathCentre(stripStart + point.z)
    val solid = trees + otherObstacles
    val untried = trees.filter { abs(fromPath(it.position)) <= FURTHEST_TREE_FROM_PATH_METRES }.toMutableList()
    while (untried.isNotEmpty()) {
        val cover = untried.takeAnyOne(random)
        val tree = cover.position
        val towardsPath = if (fromPath(tree) > 0) PI else 0.0
        repeat(SPOTS_TRIED_PER_TREE) {
            val direction = towardsPath + (random.nextFraction() * 2 - 1) * MOST_TURN_FROM_PATH_RADIANS
            val out = lerp(LEAST_FROM_TREE_METRES, MOST_FROM_TREE_METRES, random.nextFraction())
            val start = Point(tree.x + cos(direction) * out, 0.0, tree.z + sin(direction) * out)
            val eyeZ = start.z - SQUIRREL_LEAVES_WITHIN_METRES
            val eye = Point(pathCentre(stripStart + eyeZ), 0.0, eyeZ)
            val rear = behind(tree, seenFrom = eye, metres = cover.clearance + BEHIND_METRES)
            val suits = floor(start.z / STRIP_METRES) == 0.0 &&
                metresToOneSide(start, eye, tree) >= LEAST_SIDEWAYS_METRES &&
                start.z - tree.z <= MOST_NEARER_METRES &&
                solid.none { metresFromRun(it.position, start, rear) < it.clearance }
            if (suits) {
                val run = hypot(rear.x - start.x, rear.z - start.z)
                return SquirrelEscape(start, rear + (rear - start) * (RUN_PAST_METRES / run), tree)
            }
        }
    }
    return null
}

private fun <T> MutableList<T>.takeAnyOne(random: SeededRandom): T {
    val index = (random.nextFraction() * size).toInt()
    return set(index, last()).also { removeAt(lastIndex) }
}

private fun behind(tree: Point, seenFrom: Point, metres: Double): Point {
    val apart = hypot(tree.x - seenFrom.x, tree.z - seenFrom.z)
    return Point(
        tree.x + (tree.x - seenFrom.x) / apart * metres,
        0.0,
        tree.z + (tree.z - seenFrom.z) / apart * metres,
    )
}

/** How far [point] is from the line through [eye] and [tree], seen from above. */
private fun metresToOneSide(point: Point, eye: Point, tree: Point): Double {
    val dx = tree.x - eye.x
    val dz = tree.z - eye.z
    return abs(dx * (point.z - eye.z) - dz * (point.x - eye.x)) / hypot(dx, dz)
}

/** How near the straight line from [from] to [to] comes to [point], seen from above. */
private fun metresFromRun(point: Point, from: Point, to: Point): Double {
    val dx = to.x - from.x
    val dz = to.z - from.z
    val share = (((point.x - from.x) * dx + (point.z - from.z) * dz) / (dx * dx + dz * dz)).coerceIn(0.0, 1.0)
    return hypot(from.x + dx * share - point.x, from.z + dz * share - point.z)
}
