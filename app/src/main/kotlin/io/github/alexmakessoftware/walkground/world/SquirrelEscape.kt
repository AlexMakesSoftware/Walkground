package io.github.alexmakessoftware.walkground.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** Everything is planned for an upright phone, and for the default walking speed on level ground. */
private val PLANNED_VIEW = fieldOfView(width = 1080, height = 2400)
private const val PLANNED_PACE = 1.2

/** From the slowest setting uphill to the fastest downhill, in metres a second. */
private val PACES_HIDDEN_AT = listOf(0.64, 1.02, 1.4, 1.78, 2.16)

/** It ends up straight behind its hiding place for this pace, so as to be hidden for those either side. */
private const val MIDDLE_PACE = 1.4

private const val LEAVES_WITHIN_METRES = 12.0
private const val MOST_LEAVES_WITHIN_METRES = 16.0

/** Further off than this, being near the side of the screen doesn't make it leave. */
private const val SIDE_CHECK_METRES = 20.0
private const val METRES_BETWEEN_SIDE_CHECKS = 0.5
private const val SIDE_CHECKS_BETWEEN_THOSE = 10

/** Shares of the way from the middle of the screen to its side. */
private const val NEAR_THE_SIDE = 0.9
private const val OFF_THE_SIDE = 0.95

private const val FURTHEST_COVER_FROM_PATH_METRES = 8.0
private const val SPOTS_TRIED_PER_COVER = 60
private const val FURTHEST_FROM_COVER_METRES = 2.0
private const val GAP_BESIDE_COVER_METRES = 0.2
private const val WAITING_ROOM_METRES = 0.1

/** It waits on the path's side of its cover, turned at most this far from straight towards the path. */
private const val MOST_TURN_FROM_PATH_RADIANS = 1.4

/** Its middle and either side of it, whichever way it faces. */
private val WAITING_PARTS_ACROSS_METRES = listOf(0.0, -0.12, 0.12)

/** It must already be in plain view this long before it leaves. */
private const val SEEN_BEFORE_LEAVING_SECONDS = 1.5

private const val LEAST_RUN_PAST_CLEARANCE_METRES = 0.8
private const val FURTHEST_HIDING_PLACE_METRES = 9.0
private const val NEAREST_HIDING_PLACE_METRES = 5.0

/** For a first guess at how long the run takes: the way round to the back of a hiding place. */
private const val WAY_ROUND_METRES = 1.0

/** In widths from the middle of the screen to its side, so this is 35% of the screen. */
private const val LEAST_MOVE_ACROSS = 0.7
private const val LEAST_SECONDS_SEEN = 1.0

/** The way round, as distances to the side of the hiding place and beyond it, added to its clearance. */
private const val BESIDE_METRES = 0.22
private const val BESIDE_BEFORE_METRES = 0.1
private const val CORNER_SIDE_SHARE = 0.55
private const val CORNER_SIDE_METRES = 0.1
private const val CORNER_BEYOND_METRES = 0.2
private const val BEHIND_METRES = 0.5
private const val END_BEYOND_METRES = 1.1
private const val ALREADY_BEYOND_METRES = 0.3

private const val ROUNDINGS = 3
private const val ROUNDING_SHARE = 0.25

/** Its height off the ground when asking whether it can be seen. */
private const val SEEN_HEIGHT_METRES = 0.1
private const val SIGHT_LINE_CHECKS = 20

/** The last frame drawn can be this far short of the end: a thirtieth of a second's run. */
private const val LAST_FRAME_METRES = 0.15

/** Room for the walker's head to sway, and for frames that come a little late. */
private const val HIDING_MARGIN_METRES = 0.01

/** The heading at the end is taken over this much of the route. */
private const val END_HEADING_METRES = 0.5

/**
 * A tree, rock, shrub, log or tuft, as something to hide behind or be hidden by. [halfWidth] is what it surely covers;
 * [clearance] is how near its middle an animal may run.
 */
internal class Obstacle(
    val position: Point,
    val halfWidth: Double,
    val clearance: Double,
    val height: Double,
    val canHideASquirrel: Boolean,
    val branches: Branches? = null,
)

/** A tree's branches and leaves, which can be in the way but are too high to hide behind. Both are in metres. */
internal class Branches(val reach: Double, val lowest: Double)

/** How a squirrel gets away: [route] runs from where it waits to where it's hidden. */
internal class SquirrelEscape(val leavesWithin: Double, val route: List<Point>)

/** Null when nothing suitable is near. */
internal fun World.squirrelEscapeFrom(strip: Int, obstacles: List<Obstacle>, random: SeededRandom): SquirrelEscape? =
    EscapeSearch(this, strip * STRIP_METRES, obstacles, random).find()

/** Part of a running squirrel, seen from behind: no part of it is wider or taller whatever point of a bound it's at. */
private class BodyPart(val forward: Double, val halfWidth: Double, val height: Double)

private val RUNNING_BODY = listOf(
    BodyPart(forward = 0.25, halfWidth = 0.04, height = 0.31),
    BodyPart(forward = -0.02, halfWidth = 0.078, height = 0.29),
    BodyPart(forward = -0.13 - LAST_FRAME_METRES, halfWidth = 0.078, height = 0.29),
    BodyPart(forward = -0.46 - LAST_FRAME_METRES, halfWidth = 0.052, height = 0.35),
)

/** Somewhere to wait, and how near the walker is when it leaves. */
private class WaitingPlace(val at: Point, val beside: Obstacle, val leavesWithin: Double) {
    val walkerLeavesAt: Double get() = at.z - leavesWithin
}

private fun metresBetween(a: Point, b: Point): Double = hypot(b.x - a.x, b.z - a.z)

private fun lerp(from: Point, to: Point, progress: Double): Point = from + (to - from) * progress

/** How near a straight line comes to something, seen from above, and what share of the way along that is. */
private class NearestPoint(val metres: Double, val share: Double)

private fun Obstacle.nearestOn(from: Point, to: Point): NearestPoint {
    val dx = to.x - from.x
    val dz = to.z - from.z
    val lengthSquared = dx * dx + dz * dz
    val share = if (lengthSquared == 0.0) {
        0.0
    } else {
        (((position.x - from.x) * dx + (position.z - from.z) * dz) / lengthSquared).coerceIn(0.0, 1.0)
    }
    return NearestPoint(hypot(from.x + dx * share - position.x, from.z + dz * share - position.z), share)
}

/** Whether it might be in the way of seeing [target]. */
private fun Obstacle.mightHide(target: Point, eye: Point): Boolean {
    val nearest = nearestOn(eye, target)
    fun sightHeight(share: Double) = lerp(eye.y, target.y, share.coerceIn(0.0, 1.0)) - position.y
    if (branches != null && nearest.metres < branches.reach) {
        val halfWayThrough = sqrt(branches.reach * branches.reach - nearest.metres * nearest.metres)
        val share = halfWayThrough / metresBetween(eye, target)
        // The line of sight is highest where it goes in or where it comes out.
        val highest = max(sightHeight(nearest.share - share), sightHeight(nearest.share + share))
        if (highest > branches.lowest) return true
    }
    return nearest.share > 0 && nearest.share < 1 &&
        nearest.metres < max(halfWidth, clearance) && sightHeight(nearest.share) < height
}

/** Whether it surely hides everything within [halfWidth] of [target]. Rocks and shrubs narrow towards the top. */
private fun Obstacle.surelyHides(target: Point, targetHalfWidth: Double, eye: Point): Boolean {
    val nearest = nearestOn(eye, target)
    if (nearest.share >= 1) return false
    val sightHeight = (lerp(eye.y, target.y, nearest.share) - position.y).coerceAtLeast(0.0)
    val across = (nearest.metres + targetHalfWidth + HIDING_MARGIN_METRES) / halfWidth
    val up = sightHeight / height
    return across * across + up * up < 1
}

/** Positions are as in the mesh of the strip that starts at [stripStart]. */
private class EscapeSearch(
    private val world: World,
    private val stripStart: Double,
    private val obstacles: List<Obstacle>,
    private val random: SeededRandom,
) {
    private val hidingPlaces = obstacles.filter { it.canHideASquirrel }

    /** All but the grass, which it can run through. */
    private val solid = obstacles.filter { it.clearance > 0 }

    fun find(): SquirrelEscape? {
        val choices = waitingPlaces().flatMap { place -> hidingPlaces.map { place to it } }.toMutableList()
        while (choices.isNotEmpty()) {
            val (place, hidingPlace) = choices.takeAnyOne()
            val route = routeBetween(place, hidingPlace) ?: continue
            return SquirrelEscape(place.leavesWithin, route)
        }
        return null
    }

    private fun <T> MutableList<T>.takeAnyOne(): T {
        val index = (random.nextFraction() * size).toInt()
        return set(index, last()).also { removeAt(lastIndex) }
    }

    private fun waitingPlaces(): List<WaitingPlace> = hidingPlaces.flatMap { cover ->
        val fromPath = cover.position.x - world.pathCentre(stripStart + cover.position.z)
        if (abs(fromPath) > FURTHEST_COVER_FROM_PATH_METRES) return@flatMap emptyList()
        List(SPOTS_TRIED_PER_COVER) { waitingPlaceBeside(cover, towardsPath = if (fromPath > 0) PI else 0.0) }
            .filterNotNull()
    }

    private fun waitingPlaceBeside(cover: Obstacle, towardsPath: Double): WaitingPlace? {
        val direction = towardsPath + (random.nextFraction() * 2 - 1) * MOST_TURN_FROM_PATH_RADIANS
        val nearest = cover.clearance + GAP_BESIDE_COVER_METRES
        val out = lerp(nearest, cover.halfWidth + FURTHEST_FROM_COVER_METRES, random.nextFraction())
        val at = onGround(cover.position.x + cos(direction) * out, cover.position.z + sin(direction) * out)
        if (floor(at.z / STRIP_METRES) != 0.0) return null
        if (solid.any { metresBetween(it.position, at) < it.clearance + WAITING_ROOM_METRES }) return null
        val leavesWithin = leavesWithin(at) ?: return null
        val place = WaitingPlace(at, cover, leavesWithin)
        val earlier = place.walkerLeavesAt - SEEN_BEFORE_LEAVING_SECONDS * PLANNED_PACE
        val inPlainView = isPlainlySeen(at, walkerAt = earlier) && WAITING_PARTS_ACROSS_METRES.all {
            isPlainlySeen(onGround(at.x + it, at.z), walkerAt = place.walkerLeavesAt)
        }
        return if (inPlainView) place else null
    }

    /** Null when it would be off the side of the screen too soon. */
    private fun leavesWithin(at: Point): Double? {
        fun isNearTheSide(metres: Double) = abs(cameraAt(at.z - metres).across(at)) > NEAR_THE_SIDE
        var clearAt = SIDE_CHECK_METRES
        if (isNearTheSide(clearAt)) return null
        while (clearAt > LEAVES_WITHIN_METRES) {
            val nearer = clearAt - METRES_BETWEEN_SIDE_CHECKS
            if (isNearTheSide(nearer)) {
                val leavesWithin = (1..SIDE_CHECKS_BETWEEN_THOSE)
                    .map { lerp(clearAt, nearer, it.toDouble() / SIDE_CHECKS_BETWEEN_THOSE) }
                    .first(::isNearTheSide)
                return if (leavesWithin <= MOST_LEAVES_WITHIN_METRES) leavesWithin else null
            }
            clearAt = nearer
        }
        return LEAVES_WITHIN_METRES
    }

    /** Null if it can't get there, or can't be seen getting there, or wouldn't be hidden. */
    private fun routeBetween(place: WaitingPlace, hidingPlace: Obstacle): List<Point>? {
        if (hidingPlace === place.beside) return null
        val metresApart = metresBetween(place.at, hidingPlace.position)
        val leastApart = hidingPlace.clearance + LEAST_RUN_PAST_CLEARANCE_METRES
        if (metresApart !in leastApart..FURTHEST_HIDING_PLACE_METRES) return null

        val roughSeconds =
            secondsToRun(metresApart + hidingPlace.clearance + WAY_ROUND_METRES, SQUIRREL_METRES_PER_SECOND)
        val roughEnd = cameraAt(place.walkerLeavesAt + roughSeconds * PLANNED_PACE)
        if (hidingPlace.position.z - roughEnd.position.z < NEAREST_HIDING_PLACE_METRES) return null
        if (abs(roughEnd.across(hidingPlace.position)) > NEAR_THE_SIDE) return null
        val start = cameraAt(place.walkerLeavesAt)
        if (abs(start.across(hidingPlace.position)) > OFF_THE_SIDE) return null

        val middleEnd = cameraAt(place.walkerLeavesAt + roughSeconds * MIDDLE_PACE)
        val route = routeBehind(hidingPlace, place.at, middleEnd.position)
        if (route.zipWithNext().any { (from, to) -> isBlocked(from, to, hidingPlace) }) return null
        val seconds = secondsToRun(metresAlong(route), SQUIRREL_METRES_PER_SECOND)
        val end = cameraAt(place.walkerLeavesAt + seconds * PLANNED_PACE)
        if (abs(end.across(route.last()) - start.across(place.at)) < LEAST_MOVE_ACROSS) return null
        if (!isHiddenAtTheEnd(route, hidingPlace, place.walkerLeavesAt, seconds)) return null
        if (secondsSeenOn(route, place.walkerLeavesAt) < LEAST_SECONDS_SEEN) return null
        return route
    }

    /** From [start], round the side of [hidingPlace] that's nearer, then straight away from the walker's [eye]. */
    private fun routeBehind(hidingPlace: Obstacle, start: Point, eye: Point): List<Point> {
        val middle = hidingPlace.position
        val eyeToMiddle = metresBetween(eye, middle)
        val awayX = (middle.x - eye.x) / eyeToMiddle
        val awayZ = (middle.z - eye.z) / eyeToMiddle
        val offSide = (start.x - middle.x) * awayZ - (start.z - middle.z) * awayX
        val side = if (offSide == 0.0) 1.0 else sign(offSide)
        fun past(aside: Double, beyond: Double) = onGround(
            middle.x + awayZ * side * aside + awayX * beyond,
            middle.z - awayX * side * aside + awayZ * beyond,
        )
        val clearance = hidingPlace.clearance
        val startBeyondEye = (start.x - eye.x) * awayX + (start.z - eye.z) * awayZ
        val isAlreadyBeyond = startBeyondEye > eyeToMiddle + clearance + ALREADY_BEYOND_METRES
        val corners = listOfNotNull(
            start,
            if (isAlreadyBeyond) null else past(clearance + BESIDE_METRES, -BESIDE_BEFORE_METRES),
            past(clearance * CORNER_SIDE_SHARE + CORNER_SIDE_METRES, clearance + CORNER_BEYOND_METRES),
            past(0.0, clearance + BEHIND_METRES),
            past(0.0, clearance + END_BEYOND_METRES),
        )
        return (1..ROUNDINGS).fold(corners) { route, _ -> withCornersCut(route) }.map { onGround(it.x, it.z) }
    }

    /** Replaces each corner with two gentler ones, either side of it. */
    private fun withCornersCut(route: List<Point>): List<Point> {
        val rounded = mutableListOf(route.first())
        for (index in 0 until route.size - 1) {
            val from = route[index]
            val to = route[index + 1]
            if (index > 0) rounded.add(lerp(from, to, ROUNDING_SHARE))
            if (index < route.size - 2) rounded.add(lerp(from, to, 1 - ROUNDING_SHARE))
        }
        rounded.add(route.last())
        return rounded
    }

    private fun isBlocked(from: Point, to: Point, hidingPlace: Obstacle): Boolean = solid.any {
        it.nearestOn(from, to).metres < if (it === hidingPlace) it.halfWidth else it.clearance
    }

    private fun metresAlong(route: List<Point>): Double = route.zipWithNext().sumOf { (from, to) -> metresBetween(from, to) }

    private fun isHiddenAtTheEnd(
        route: List<Point>,
        hidingPlace: Obstacle,
        walkerLeavesAt: Double,
        seconds: Double,
    ): Boolean {
        val end = route.last()
        val before = route.last { metresBetween(it, end) >= END_HEADING_METRES }
        val metres = metresBetween(before, end)
        val forwardX = (end.x - before.x) / metres
        val forwardZ = (end.z - before.z) / metres
        val parts = RUNNING_BODY.map { part ->
            part to onGround(end.x + forwardX * part.forward, end.z + forwardZ * part.forward, part.height)
        }
        return PACES_HIDDEN_AT.all { pace ->
            val eye = cameraAt(walkerLeavesAt + seconds * pace).position
            parts.all { (part, at) -> hidingPlace.surelyHides(at, part.halfWidth, eye) }
        }
    }

    private fun secondsSeenOn(route: List<Point>, walkerLeavesAt: Double): Double {
        var metresRun = 0.0
        var metresSeen = 0.0
        for ((from, to) in route.zipWithNext()) {
            val metres = metresBetween(from, to)
            metresRun += metres
            val seconds = secondsToRun(metresRun, SQUIRREL_METRES_PER_SECOND)
            if (isPlainlySeen(to, walkerAt = walkerLeavesAt + seconds * PLANNED_PACE)) metresSeen += metres
        }
        return metresSeen / SQUIRREL_METRES_PER_SECOND
    }

    private fun isPlainlySeen(at: Point, walkerAt: Double): Boolean {
        val camera = cameraAt(walkerAt)
        if (abs(camera.across(at)) > OFF_THE_SIDE) return false
        val target = Point(at.x, at.y + SEEN_HEIGHT_METRES, at.z)
        val eye = camera.position
        return obstacles.none { it.mightHide(target, eye) } && (1 until SIGHT_LINE_CHECKS).none {
            val sight = lerp(eye, target, it.toDouble() / SIGHT_LINE_CHECKS)
            onGround(sight.x, sight.z).y > sight.y
        }
    }

    private fun onGround(x: Double, z: Double, above: Double = 0.0): Point {
        val distance = stripStart + z
        return Point(x, world.groundHeight(x - world.pathCentre(distance), distance) + above, z)
    }

    private fun cameraAt(z: Double): Camera = world.cameraAt(stripStart + z)
        .let { Camera(it.position - Point(0.0, 0.0, stripStart), it.forward, it.right, it.up) }

    /** -1 at the left side of the screen and 1 at the right. Infinite for anything behind the walker. */
    private fun Camera.across(point: Point): Double {
        val fromEye = point - position
        val ahead = fromEye dot forward
        if (ahead <= 0) return Double.POSITIVE_INFINITY
        return (fromEye dot right) / ahead / PLANNED_VIEW.tanAcross
    }
}
