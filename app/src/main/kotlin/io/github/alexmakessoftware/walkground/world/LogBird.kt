package io.github.alexmakessoftware.walkground.world

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

private const val BIRD_SEED_ROW = 13

/** All the animals together. */
private const val ANIMAL_CHANCE_PER_STRIP = 1.0 / 50

/** For each log, of which not every strip has one. */
private const val BIRD_CHANCE = ANIMAL_CHANCE_PER_STRIP / LOG_CHANCE

/** Of the way from the middle of the log to either end. */
private const val MOST_ALONG_LOG = 0.7

private const val LEAVES_WITHIN_METRES = 10.0

private const val FLYING_METRES_PER_SECOND = 6.0
private const val CLIMB_DEGREES = 25.0
private const val CLIMB_VARIES_DEGREES = 5.0
private const val CLEAR_OF_GROUND_DEGREES = 8.0
private const val CHECKED_AHEAD_METRES = 80
private const val METRES_BETWEEN_CHECKS = 2
private const val TURN_FROM_AHEAD_DEGREES = 35.0
private const val TURN_VARIES_DEGREES = 15.0

/** The path's direction is taken between this far behind and this far ahead. */
private const val PATH_DIRECTION_METRES = 2.0

/** How long it takes to get up to speed, and the little hop off the log. */
private const val GATHERS_SECONDS = 0.35
private const val HOP_METRES = 0.35
private const val HOP_SECONDS = 0.15
private const val TURNS_SECONDS = 0.25
private const val TIPS_SECONDS = 0.3
private const val OPENS_WINGS_SECONDS = 0.12

private const val WINGBEATS_PER_SECOND = 5
private const val WINGBEAT_REACH = 0.95
private const val WINGBEAT_MIDDLE = 0.15
private const val WINGTIP_LAG = 1.0
private const val WINGTIP_EXTRA_REACH = 0.55
private const val WINGTIP_SHADE = 0.85

private const val LENGTH_METRES = 0.4

/** The robin's length in the units its shape is given in below. */
private const val SHAPE_LENGTH = 0.295

private const val PERCHED_PITCH = 0.45
private const val FLYING_PITCH_SHARE = 0.6
private const val PERCHED_LIFT = 0.045

private const val BODY_SIDES = 6
private const val BACK_SIDES = 3

/** A ring of the body: how far [forward] of its middle, its [radius] and how far [up] its own middle is. */
private class Ring(val forward: Double, val radius: Double, val up: Double)

private val BODY = listOf(
    Ring(-0.075, 0.012, 0.008),
    Ring(-0.02, 0.042, 0.0),
    Ring(0.04, 0.045, 0.002),
    Ring(0.078, 0.026, 0.022),
)

private const val HEAD_FORWARD = 0.092
private const val HEAD_UP = 0.036
private const val HEAD_LENGTH_RADIUS = 0.033
private const val HEAD_RADIUS = 0.031

/**
 * A corner of the bird's shape: how far [forward], [out] to the side and [up] it is from the middle. A wing's corner
 * is mirrored for the other wing.
 */
private class Corner(val forward: Double, val out: Double, val up: Double)

private val BEAK_BASE = listOf(Corner(0.118, -0.01, 0.034), Corner(0.118, 0.01, 0.034), Corner(0.118, 0.0, 0.046))
private val BEAK_TIP = Corner(0.145, 0.0, 0.03)
private val INSIDE_BEAK = Corner(0.125, 0.0, 0.036)

private val TAIL_ROOT_LEFT = Corner(-0.055, -0.01, 0.01)
private val TAIL_ROOT_RIGHT = Corner(-0.055, 0.01, 0.01)

/** The tail ends behind the body, further back the longer it is. */
private const val TAIL_END_FORWARD = -0.06
private const val ROBIN_TAIL_LENGTH = 0.09
private const val TAIL_END_HALF_WIDTH = 0.024
private const val TAIL_END_UP = 0.004

private val FOLDED_SHOULDER = Corner(0.05, 0.043, 0.022)
private val FOLDED_LOWER_EDGE = Corner(-0.02, 0.05, -0.012)
private val FOLDED_UPPER_EDGE = Corner(-0.02, 0.034, 0.034)
private val FOLDED_TIP = Corner(-0.115, 0.014, 0.012)

/** Where an open wing joins the body. */
private val WING_ROOT_FRONT = Corner(0.055, 0.03, 0.015)
private val WING_ROOT_BACK = Corner(-0.035, 0.03, 0.015)

/** An open wing bends at a joint, this far from its root, and reaches this much further to its tip. */
private const val INNER_WING_LENGTH = 0.1
private const val OUTER_WING_LENGTH = 0.12
private const val JOINT_FRONT_FORWARD = 0.065
private const val JOINT_BACK_FORWARD = -0.04
private const val WINGTIP_FORWARD = -0.015

/** A bird's colours, and its tail's length compared with a robin's. */
private enum class Plumage(
    val back: Colour,
    val breast: Colour,
    val wing: Colour,
    val head: Colour,
    val beak: Colour,
    val tail: Double,
) {
    ROBIN(colourOf(0x6B5A45), colourOf(0xD2602F), colourOf(0x5A4B3A), colourOf(0x6B5A45), colourOf(0x3A332B), 1.0),
    MAGPIE(colourOf(0x1D222B), colourOf(0xF1EFE8), colourOf(0x26405C), colourOf(0x1D222B), colourOf(0x15171B), 1.7),
    BLUEBIRD(colourOf(0x3F74B0), colourOf(0xD98A52), colourOf(0x315D93), colourOf(0x3F74B0), colourOf(0x2A2D33), 1.0),
    BLACKBIRD(colourOf(0x23211F), colourOf(0x2D2A27), colourOf(0x1B1A18), colourOf(0x23211F), colourOf(0xE8A02C), 1.25),
}

/** Where a bird is and how it holds itself. [wingsOpen] is 0 with them folded and 1 with them out. */
private class Pose(val at: Point, val heading: Double, val pitch: Double, val wingsOpen: Double)

/**
 * A bird perched on a log. Its flight is settled before it leaves. Headings and the climb are in radians, a heading of
 * 0 being straight along the walk.
 */
internal class LogBird(
    override val waitsAt: Point,
    private val facing: Double,
    plumageNumber: Int,
    private val flightHeading: Double,
    private val climb: Double,
) : PathAnimal {
    private val plumage = Plumage.entries[plumageNumber]

    override val leavesWithin: Double get() = LEAVES_WITHIN_METRES

    override fun addTo(mesh: Mesh, secondsSinceLeaving: Double?) {
        val seconds = secondsSinceLeaving ?: 0.0
        val pose = if (secondsSinceLeaving == null) perched() else flying(seconds)
        Body(mesh, pose, plumage).add(wingbeat = seconds * TURN_RADIANS * WINGBEATS_PER_SECOND)
    }

    private fun perched() = Pose(waitsAt, facing, PERCHED_PITCH, wingsOpen = 0.0)

    private fun flying(seconds: Double): Pose {
        val gone = FLYING_METRES_PER_SECOND *
            (seconds - GATHERS_SECONDS * (1 - exp(-seconds / GATHERS_SECONDS)))
        val up = gone * sin(climb) + HOP_METRES * (1 - exp(-seconds / HOP_SECONDS))
        val flat = gone * cos(climb)
        var turn = (flightHeading - facing) % TURN_RADIANS
        if (turn > TURN_RADIANS / 2) turn -= TURN_RADIANS
        if (turn < -TURN_RADIANS / 2) turn += TURN_RADIANS
        return Pose(
            at = waitsAt + Point(sin(flightHeading) * flat, up, cos(flightHeading) * flat),
            heading = facing + turn * smoothStep(0.0, TURNS_SECONDS, seconds),
            pitch = lerp(PERCHED_PITCH, climb * FLYING_PITCH_SHARE, smoothStep(0.0, TIPS_SECONDS, seconds)),
            wingsOpen = smoothStep(0.0, OPENS_WINGS_SECONDS, seconds),
        )
    }
}

/** One bird's triangles, in the pose given. */
private class Body(private val mesh: Mesh, private val pose: Pose, private val plumage: Plumage) {
    private val scale = LENGTH_METRES / SHAPE_LENGTH
    private val headingSine = sin(pose.heading)
    private val headingCosine = cos(pose.heading)
    private val pitchSine = sin(pose.pitch)
    private val pitchCosine = cos(pose.pitch)

    /** Its feet keep it this far above the log. */
    private val lift = if (pose.wingsOpen == 0.0) PERCHED_LIFT * scale else 0.0

    /** A point of the bird, given how far [forward], to the [side] and [up] it is from its middle. */
    private fun point(forward: Double, side: Double, up: Double): Point = Point(
        pose.at.x + scale *
            (forward * headingSine * pitchCosine + side * headingCosine - up * headingSine * pitchSine),
        pose.at.y + lift + scale * (forward * pitchSine + up * pitchCosine),
        pose.at.z + scale *
            (forward * headingCosine * pitchCosine - side * headingSine - up * headingCosine * pitchSine),
    )

    fun add(wingbeat: Double) {
        addTrunk()
        addHead()
        addBeak()
        addTail()
        for (side in listOf(-1, 1)) {
            if (pose.wingsOpen == 0.0) addFoldedWing(side) else addBeatingWing(side, wingbeat)
        }
    }

    private fun addTrunk() {
        val rings = BODY.map { ring ->
            List(BODY_SIDES) {
                val angle = (it + 0.5) / BODY_SIDES * TURN_RADIANS
                point(ring.forward, cos(angle) * ring.radius, ring.up + sin(angle) * ring.radius)
            }
        }
        for (ring in 0 until BODY.size - 1) {
            val inside = point((BODY[ring].forward + BODY[ring + 1].forward) / 2, 0.0, 0.0)
            for (side in 0 until BODY_SIDES) {
                val next = (side + 1) % BODY_SIDES
                val colour = if (side < BACK_SIDES) plumage.back else plumage.breast
                triangle(rings[ring][side], rings[ring][next], rings[ring + 1][next], colour, inside)
                triangle(rings[ring][side], rings[ring + 1][next], rings[ring + 1][side], colour, inside)
            }
        }
    }

    private fun addHead() {
        val middle = point(HEAD_FORWARD, 0.0, HEAD_UP)
        val corners = COARSE_BALL.corners.map {
            point(
                HEAD_FORWARD + it.z * HEAD_LENGTH_RADIUS,
                it.x * HEAD_RADIUS,
                HEAD_UP + it.y * HEAD_RADIUS,
            )
        }
        for (face in COARSE_BALL.faces) {
            triangle(corners[face.a], corners[face.b], corners[face.c], plumage.head, middle)
        }
    }

    private fun addBeak() {
        val tip = point(BEAK_TIP)
        val base = BEAK_BASE.map { point(it) }
        val inside = point(INSIDE_BEAK)
        for (edge in base.indices) triangle(base[edge], base[(edge + 1) % base.size], tip, plumage.beak, inside)
    }

    private fun addTail() {
        val end = TAIL_END_FORWARD - ROBIN_TAIL_LENGTH * plumage.tail
        val leftRoot = point(TAIL_ROOT_LEFT)
        val rightEnd = point(end, TAIL_END_HALF_WIDTH, TAIL_END_UP)
        triangle(leftRoot, point(TAIL_ROOT_RIGHT), rightEnd, plumage.wing)
        triangle(leftRoot, rightEnd, point(end, -TAIL_END_HALF_WIDTH, TAIL_END_UP), plumage.wing)
    }

    private fun addFoldedWing(side: Int) {
        val inside = point(0.0, 0.0, 0.0)
        val shoulder = point(FOLDED_SHOULDER, side)
        val tip = point(FOLDED_TIP, side)
        triangle(shoulder, point(FOLDED_LOWER_EDGE, side), tip, plumage.wing, inside)
        triangle(shoulder, point(FOLDED_UPPER_EDGE, side), tip, plumage.wing, inside)
    }

    private fun addBeatingWing(side: Int, wingbeat: Double) {
        val open = pose.wingsOpen
        val angle = sin(wingbeat) * WINGBEAT_REACH + WINGBEAT_MIDDLE
        val tipAngle = angle + sin(wingbeat - WINGTIP_LAG) * WINGTIP_EXTRA_REACH
        val jointOut = WING_ROOT_FRONT.out + INNER_WING_LENGTH * cos(angle) * open
        val jointUp = WING_ROOT_FRONT.up + INNER_WING_LENGTH * sin(angle) * open
        val tipOut = jointOut + OUTER_WING_LENGTH * cos(tipAngle) * open
        val tipUp = jointUp + OUTER_WING_LENGTH * sin(tipAngle) * open
        val rootFront = point(WING_ROOT_FRONT, side)
        val rootBack = point(WING_ROOT_BACK, side)
        val jointFront = point(JOINT_FRONT_FORWARD, side * jointOut, jointUp)
        val jointBack = point(JOINT_BACK_FORWARD, side * jointOut, jointUp)
        val tip = point(WINGTIP_FORWARD, side * tipOut, tipUp)
        triangle(rootFront, jointFront, jointBack, plumage.wing)
        triangle(rootFront, jointBack, rootBack, plumage.wing)
        triangle(jointFront, tip, jointBack, plumage.wing.scaled(WINGTIP_SHADE))
    }

    private fun point(corner: Corner, side: Int = 1): Point = point(corner.forward, side * corner.out, corner.up)

    private fun triangle(a: Point, b: Point, c: Point, colour: Colour, outwardFrom: Point? = null) =
        mesh.triangle(a, b, c, colour, outwardFrom = outwardFrom)
}

/** Usually null: few logs have a bird. */
internal fun World.birdOn(log: FallenLog, strip: Int): LogBird? {
    val random = SeededRandom((hashNoise(strip, BIRD_SEED_ROW, seed) * SEED_RANGE).toInt())
    if (random.nextFraction() >= BIRD_CHANCE) return null
    val perch = log.topMiddle + log.toFarEnd * eitherWay(random, MOST_ALONG_LOG)
    val facing = random.nextFraction() * TURN_RADIANS
    val plumage = (random.nextFraction() * Plumage.entries.size).toInt()
    val turn = Math.toRadians(TURN_FROM_AHEAD_DEGREES + eitherWay(random, TURN_VARIES_DEGREES))
    val usualClimb = Math.toRadians(CLIMB_DEGREES + eitherWay(random, CLIMB_VARIES_DEGREES))

    val distance = strip * STRIP_METRES + perch.z
    val pathDirection = atan2(
        pathCentre(distance + PATH_DIRECTION_METRES) - pathCentre(distance - PATH_DIRECTION_METRES),
        2 * PATH_DIRECTION_METRES,
    )
    // Turning against the side it's on takes it across the path.
    val heading = pathDirection - sign(perch.x - pathCentre(distance)) * turn
    val clearingClimb = steepestAhead(perch, distance, heading) + Math.toRadians(CLEAR_OF_GROUND_DEGREES)
    return LogBird(perch, facing, plumage, heading, climb = max(usualClimb, clearingClimb))
}

/** A random value from -[most] to [most]. */
private fun eitherWay(random: SeededRandom, most: Double): Double = (random.nextFraction() * 2 - 1) * most

/** The steepest angle up from [from], which is [distance] along the walk, to any ground the flight passes over. */
private fun World.steepestAhead(from: Point, distance: Double, heading: Double): Double =
    (METRES_BETWEEN_CHECKS..CHECKED_AHEAD_METRES step METRES_BETWEEN_CHECKS).maxOf { metres ->
        val x = from.x + sin(heading) * metres
        val along = distance + cos(heading) * metres
        atan2(groundHeight(x - pathCentre(along), along) - from.y, metres.toDouble())
    }
