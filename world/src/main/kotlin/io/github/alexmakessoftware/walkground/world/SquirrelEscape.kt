package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

internal const val SQUIRREL_LEAVES_WITHIN_METRES = 12.0

/** How far off a tree may be to hide behind, measured straight across from the path's middle to the tree's. */
private const val FURTHEST_TREE_FROM_PATH_METRES = 6.0

/** How many places to wait are tried beside one tree before moving on to another tree. */
private const val SPOTS_TRIED_PER_TREE = 5

/** How near its tree the squirrel may wait, and how far off, measured from the tree's middle to where it waits. */
private const val LEAST_FROM_TREE_METRES = 2.5
private const val MOST_FROM_TREE_METRES = 6.5

/**
 * How far round its tree the squirrel may wait, either way. It's the angle at the tree, between the way straight across
 * to the path and the way to where the squirrel waits.
 */
private const val MOST_TURN_FROM_PATH_RADIANS = 1.0

// The usual limits and distances for planEscapeBehind, which says what each one measures.
private const val LEAST_METRES_FROM_LINE_OF_SIGHT = 1.5
private const val MOST_METRES_BACK_TOWARDS_WALKER = 3.0

/** Enough for a straight run to get to the rear past the trunk. */
private const val METRES_BEHIND_CLEARANCE = 0.5
private const val METRES_RUN_PAST_REAR = 1.0

/** Something solid. [clearance] is how near its middle an animal may run, in metres. */
internal class Obstacle(val position: Point, val clearance: Double)

/** Runs straight from [start] to [end], just past the rear of [tree]. */
internal class SquirrelEscape(val start: Point, val end: Point, val tree: Point)

/** Null when nothing suitable is near. Positions are as in the mesh of the strip, and heights are left at 0. */
internal fun World.planSquirrelEscape(
    strip: Int,
    trees: List<Obstacle>,
    otherObstacles: List<Obstacle>,
    random: Randomiser,
    furthestTreeFromPathMetres: Double = FURTHEST_TREE_FROM_PATH_METRES,
): SquirrelEscape? {
    val stripStart = strip * STRIP_METRES
    fun metresFromPath(point: Point) = point.x - pathCentre(stripStart + point.z)
    val solid = trees + otherObstacles
    val untried = trees.filter { abs(metresFromPath(it.position)) <= furthestTreeFromPathMetres }.toMutableList()
    while (untried.isNotEmpty()) {
        val cover = untried.takeAnyOne(random)
        repeat(SPOTS_TRIED_PER_TREE) {
            val turnTowardsWalkerRadians = (random.nextFraction() * 2 - 1) * MOST_TURN_FROM_PATH_RADIANS
            val metresFromTree = lerp(LEAST_FROM_TREE_METRES, MOST_FROM_TREE_METRES, random.nextFraction())
            planEscapeBehind(cover, strip, solid, turnTowardsWalkerRadians, metresFromTree)?.let { return it }
        }
    }
    return null
}

/**
 * Plans the escape behind the tree [cover], from the spot where the squirrel waits to the tree's rear and a
 * little further. The rear is the side that the walker can't see. Null when the spot doesn't suit.
 *
 * @param solid everything that could block the run, [cover] included.
 * @param turnTowardsWalkerRadians which way the spot is from the tree. At 0 it's straight across towards the path. A
 * positive angle swings it round the tree towards the walker, and a negative one swings it away, whichever side of the
 * path the tree is on.
 * @param metresFromTree how far the spot is from the middle of the tree.
 * @param leastMetresFromLineOfSight the spot doesn't suit if it's nearer than this to the walker's line of sight, which
 * goes through the middle of the tree. This keeps the squirrel clearly to one side of the tree, as the walker sees it.
 * @param mostMetresBackTowardsWalker the spot doesn't suit if it's further along the walk than the tree by more than
 * this, because the squirrel would have to run back towards the walker.
 * @param metresBehindClearance how far the rear is beyond the tree's clearance, straight away from the walker.
 * @param metresRunPastRear how far the squirrel runs on after reaching the rear, in the same straight line.
 */
internal fun World.planEscapeBehind(
    cover: Obstacle,
    strip: Int,
    solid: List<Obstacle>,
    turnTowardsWalkerRadians: Double,
    metresFromTree: Double,
    leastMetresFromLineOfSight: Double = LEAST_METRES_FROM_LINE_OF_SIGHT,
    mostMetresBackTowardsWalker: Double = MOST_METRES_BACK_TOWARDS_WALKER,
    metresBehindClearance: Double = METRES_BEHIND_CLEARANCE,
    metresRunPastRear: Double = METRES_RUN_PAST_REAR,
): SquirrelEscape? {
    val stripStart = strip * STRIP_METRES
    val tree = cover.position
    val sideTowardsPath = if (tree.x > pathCentre(stripStart + tree.z)) -1 else 1
    val start = Point(
        tree.x + sideTowardsPath * cos(turnTowardsWalkerRadians) * metresFromTree,
        0.0,
        tree.z - sin(turnTowardsWalkerRadians) * metresFromTree,
    )
    val eyeZ = start.z - SQUIRREL_LEAVES_WITHIN_METRES
    val eye = Point(pathCentre(stripStart + eyeZ), 0.0, eyeZ)
    val rear = pointBehind(tree, seenFrom = eye, metres = cover.clearance + metresBehindClearance)
    val suits = floor(start.z / STRIP_METRES) == 0.0 &&
        metresFromLineOfSight(start, eye, tree) >= leastMetresFromLineOfSight &&
        start.z - tree.z <= mostMetresBackTowardsWalker &&
        solid.none { metresFromRun(it.position, start, rear) < it.clearance }
    if (!suits) return null
    val run = hypot(rear.x - start.x, rear.z - start.z)
    return SquirrelEscape(start, rear + (rear - start) * (metresRunPastRear / run), tree)
}

private fun <T> MutableList<T>.takeAnyOne(random: Randomiser): T {
    val index = (random.nextFraction() * size).toInt()
    return set(index, last()).also { removeAt(lastIndex) }
}

private fun pointBehind(tree: Point, seenFrom: Point, metres: Double): Point {
    val apart = hypot(tree.x - seenFrom.x, tree.z - seenFrom.z)
    return Point(
        tree.x + (tree.x - seenFrom.x) / apart * metres,
        0.0,
        tree.z + (tree.z - seenFrom.z) / apart * metres,
    )
}

/**
 * How far it is from [start], where the squirrel waits, to the nearest point on the walker's line of sight, which runs
 * from the walker's [eye] through the middle of the [tree]. Seen from above, so heights don't count.
 */
private fun metresFromLineOfSight(start: Point, eye: Point, tree: Point): Double {
    val dx = tree.x - eye.x
    val dz = tree.z - eye.z
    return abs(dx * (start.z - eye.z) - dz * (start.x - eye.x)) / hypot(dx, dz)
}

/** How near the straight line from [runStart] to [runEnd] comes to [point], seen from above. */
private fun metresFromRun(point: Point, runStart: Point, runEnd: Point): Double {
    val dx = runEnd.x - runStart.x
    val dz = runEnd.z - runStart.z
    val share = (((point.x - runStart.x) * dx + (point.z - runStart.z) * dz) / (dx * dx + dz * dz)).coerceIn(0.0, 1.0)
    return hypot(runStart.x + dx * share - point.x, runStart.z + dz * share - point.z)
}
