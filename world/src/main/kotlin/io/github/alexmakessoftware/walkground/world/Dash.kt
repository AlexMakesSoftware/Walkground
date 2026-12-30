package io.github.alexmakessoftware.walkground.world

import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/** How near the walker comes before an animal dashes away. */
internal const val STARTLE_PROXIMITY_METERS = 8.0

private const val STEP_METRES = 0.25
private const val MOST_RUN_METRES = 90.0

private const val NEAREST_WAIT_METRES = 0.25
private const val FURTHEST_WAIT_METRES = 1.2

private const val TURN_FROM_AHEAD_DEGREES = 35.0
private const val TURN_VARIES_DEGREES = 10.0

/** Turns tried in order, added to the usual one, to find a way with no tree in it. */
private val OTHER_TURNS_DEGREES = listOf(0, 4, -4, 8, -8, 12, -12, 16, -16, 20, -20)

private const val CLEAR_OF_TREES_METRES = 18.0
private const val TRUNK_REACH_METRES = 0.3
private const val TRUNK_REACH_PER_SIZE = 0.35

private const val FIRST_ZIG_METRES = 1.2
private const val LEAST_ZIG_METRES = 1.6
private const val ZIG_METRES_RANGE = 1.6
private const val LEAST_ZIG_SHARE = 0.6
private const val ZIG_SHARE_RANGE = 0.4
private const val TURNS_INTO_A_ZIG_SHARE = 0.45
private const val ZIGS_DRAWN = 60

private const val GETS_UP_TO_SPEED_SECONDS = 0.12
private const val TURNS_SECONDS = 0.18
private const val STARTS_RUNNING_SECONDS = 0.14

/** Enough that the last pose on a route still has steps ahead of it. */
private const val STEPS_PAST_THE_END = 3

/** The ground's slope is taken between points this far either side. */
private const val SLOPE_REACH_METRES = 0.14

/** One place on the way, and which way is up from the ground there. */
data class Footing(val at: Point, val groundUp: Point)

/**
 * An animal part-way through its dash. [running] is 0 while it waits and 1 at a full run. The heading is in radians.
 */
data class DashPose(val footing: Footing, val heading: Double, val running: Double, val metresRun: Double)

/** An animal's whole run, settled before it leaves. [steps] are STEP_METRES = 0.25 apart. */
internal class Dash(private val steps: List<Footing>, private val facing: Double, val metresPerSecond: Double) {
    val waitsAt: Point = steps.first().at

    /** [secondsSinceLeaving] is null while it waits. */
    fun poseAt(secondsSinceLeaving: Double?): DashPose {
        if (secondsSinceLeaving == null) return DashPose(steps.first(), facing, running = 0.0, metresRun = 0.0)
        val metresRun = metresCovered(secondsSinceLeaving, metresPerSecond, GETS_UP_TO_SPEED_SECONDS)
        val along = min(metresRun / STEP_METRES, steps.size - 1.01)
        val before = along.toInt()
        val share = along - before
        val previousStep = steps[before]
        val nextStep = steps[before + 1]
        val footing = Footing(
            at = previousStep.at + (nextStep.at - previousStep.at) * share,
            groundUp = (previousStep.groundUp + (nextStep.groundUp - previousStep.groundUp) * share).normalised(),
        )
        val behind = steps[(before - 1).coerceAtLeast(0)].at
        val ahead = steps[(before + 2).coerceAtMost(steps.size - 1)].at
        val turn = shortestTurn(facing, atan2(ahead.x - behind.x, ahead.z - behind.z))
        return DashPose(
            footing,
            heading = facing + turn * smoothStep(0.0, TURNS_SECONDS, secondsSinceLeaving),
            running = smoothStep(0.0, STARTS_RUNNING_SECONDS, secondsSinceLeaving),
            metresRun = metresRun,
        )
    }

    /** How far through a stride or a bound it is, from 0 up to 1. */
    fun stridePhase(metresRun: Double, stridesPerSecond: Double): Double =
        metresRun / (metresPerSecond / stridesPerSecond) % 1.0
}

/** A place on the map: [x] across and [distance] along the walk. */
private class Waypoint(val x: Double, val distance: Double)

/** One swerve of a zigzag: how hard it is, and how long it lasts, each from 0 to 1. */
internal class Zig(val strength: Double, val length: Double)

/** A run across the path from somewhere random in the strip, as [planDashFrom]. */
internal fun World.planDashAcrossPath(
    strip: Int,
    detail: Detail,
    ownTrees: List<Tree>,
    random: Randomiser,
    metresPerSecond: Double,
    zigzagDegrees: Double,
    turnFromAheadDegrees: Double = TURN_FROM_AHEAD_DEGREES,
): Dash {
    val distance = (strip + random.nextFraction()) * STRIP_METRES
    val side = random.nextSide()
    val out = lerp(NEAREST_WAIT_METRES, FURTHEST_WAIT_METRES, random.nextFraction())
    val facing = random.nextFraction() * TURN_RADIANS
    val turnDegrees = turnFromAheadDegrees + (random.nextFraction() * 2 - 1) * TURN_VARIES_DEGREES
    val zigs = List(ZIGS_DRAWN) { Zig(random.nextFraction(), random.nextFraction()) }

    return planDashFrom(
        strip,
        detail,
        ownTrees,
        waitsAtDistance = distance,
        waitsAtOffset = side * out,
        facing,
        turnDegrees,
        metresPerSecond,
        zigzagDegrees,
        zigs,
    )
}

/**
 * From beside the path, across it and away, steering round trees. If trees block every way, it runs as if there were
 * none. [ownTrees] are the strip's own. [waitsAtOffset] is metres to the side of the path, and [turnDegrees] is how far
 * the run turns across the path from straight ahead. [zigzagDegrees] is 0 for a straight run.
 */
internal fun World.planDashFrom(
    strip: Int,
    detail: Detail,
    ownTrees: List<Tree>,
    waitsAtDistance: Double,
    waitsAtOffset: Double,
    facing: Double,
    turnDegrees: Double,
    metresPerSecond: Double,
    zigzagDegrees: Double,
    zigs: List<Zig>,
    clearOfTreesMetres: Double = CLEAR_OF_TREES_METRES,
    clearanceOf: (Tree) -> Double = ::trunkClearance,
): Dash {
    val distance = waitsAtDistance
    val side = sign(waitsAtOffset)
    val start = Waypoint(pathCentre(distance) + waitsAtOffset, distance)
    val pathDirection = pathDirection(distance)
    val metres = min(metresPerSecond * GONE_AFTER_SECONDS, MOST_RUN_METRES)
    fun wayTurnedBy(moreDegrees: Int): List<Waypoint> {
        // Turning against the side it's on takes it across the path.
        val heading = pathDirection - side * Math.toRadians(turnDegrees + moreDegrees)
        return wayFrom(start, heading, metres, zigs, Math.toRadians(zigzagDegrees))
    }

    val trees = mutableMapOf(strip to ownTrees)
    fun isClearOfTrees(way: List<Waypoint>): Boolean = way.take(ceil(clearOfTreesMetres / STEP_METRES).toInt() + 1)
        .all { waypoint ->
            val own = floor(waypoint.distance / STRIP_METRES).toInt()
            (own - 1..own + 1).all { near ->
                trees.getOrPut(near) { treesIn(near, detail) }.all {
                    hypot(it.position.x - waypoint.x, it.position.z - waypoint.distance) >= clearanceOf(it)
                }
            }
        }

    val way = OTHER_TURNS_DEGREES.asSequence().map(::wayTurnedBy).firstOrNull(::isClearOfTrees) ?: wayTurnedBy(0)
    return Dash(way.map { footingAt(it, strip * STRIP_METRES) }, facing, metresPerSecond)
}

/** How far from the middle of a tree an animal has to keep, in metres. */
internal fun trunkClearance(tree: Tree): Double = TRUNK_REACH_METRES + TRUNK_REACH_PER_SIZE * tree.size

/** Waypoints [STEP_METRES] apart, heading one way in general and swerving to each side in turn. */
private fun wayFrom(start: Waypoint, heading: Double, metres: Double, zigs: List<Zig>, zigzag: Double): List<Waypoint> {
    val way = mutableListOf(start)
    var x = start.x
    var distance = start.distance
    var swerve = 0.0
    var aim = 0.0
    var nextZigAt = FIRST_ZIG_METRES
    var zigNumber = 0
    for (step in 0 until ceil(metres / STEP_METRES).toInt()) {
        if (step * STEP_METRES >= nextZigAt) {
            val zig = zigs[zigNumber % zigs.size]
            val side = if (zigNumber % 2 != 0) 1 else -1
            aim = side * (LEAST_ZIG_SHARE + ZIG_SHARE_RANGE * zig.strength) * zigzag
            nextZigAt += LEAST_ZIG_METRES + ZIG_METRES_RANGE * zig.length
            zigNumber++
        }
        swerve += (aim - swerve) * TURNS_INTO_A_ZIG_SHARE
        x += sin(heading + swerve) * STEP_METRES
        distance += cos(heading + swerve) * STEP_METRES
        way.add(Waypoint(x, distance))
    }
    return way
}

/** Along the [route], given as in the strip's mesh, and straight on from its end. */
internal fun World.planDashAlong(route: List<Point>, strip: Int, facing: Double, metresPerSecond: Double): Dash {
    val stripStart = strip * STRIP_METRES
    val way = evenlySpacedWaypoints(route.map { Waypoint(it.x, stripStart + it.z) })
    return Dash(way.map { footingAt(it, stripStart) }, facing, metresPerSecond)
}

/** Waypoints [STEP_METRES] apart, going on past the end for as long as a [Dash] needs to reach it. */
private fun evenlySpacedWaypoints(route: List<Waypoint>): List<Waypoint> {
    val way = mutableListOf(route.first())
    var untilNext = STEP_METRES
    for ((waypoint, nextWaypoint) in route.zipWithNext()) {
        val metres = hypot(nextWaypoint.x - waypoint.x, nextWaypoint.distance - waypoint.distance)
        var along = untilNext
        while (along <= metres) {
            way.add(
                Waypoint(
                    lerp(waypoint.x, nextWaypoint.x, along / metres),
                    lerp(waypoint.distance, nextWaypoint.distance, along / metres),
                ),
            )
            along += STEP_METRES
        }
        untilNext = along - metres
    }
    val end = route.last()
    val beforeEnd = route[route.size - 2]
    val metres = hypot(end.x - beforeEnd.x, end.distance - beforeEnd.distance)
    repeat(STEPS_PAST_THE_END) {
        val past = (untilNext + it * STEP_METRES) / metres
        way.add(
            Waypoint(
                end.x + (end.x - beforeEnd.x) * past,
                end.distance + (end.distance - beforeEnd.distance) * past,
            ),
        )
    }
    return way
}

/** How long an animal takes to run this far, for runs of more than a second. */
internal fun secondsToRun(metres: Double, metresPerSecond: Double): Double =
    metres / metresPerSecond + GETS_UP_TO_SPEED_SECONDS

private fun World.footingAt(waypoint: Waypoint, stripStart: Double): Footing {
    val height = drawnGroundHeight(waypoint.x, waypoint.distance)
    val across = drawnGroundHeight(waypoint.x + SLOPE_REACH_METRES, waypoint.distance) -
        drawnGroundHeight(waypoint.x - SLOPE_REACH_METRES, waypoint.distance)
    val along = drawnGroundHeight(waypoint.x, waypoint.distance + SLOPE_REACH_METRES) -
        drawnGroundHeight(waypoint.x, waypoint.distance - SLOPE_REACH_METRES)
    val groundUp = Point(-across, 2 * SLOPE_REACH_METRES, -along).normalised()
    return Footing(Point(waypoint.x, height, waypoint.distance - stripStart), groundUp)
}
