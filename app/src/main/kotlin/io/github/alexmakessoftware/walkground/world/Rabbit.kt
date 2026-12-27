package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin

private const val RABBIT_SEED_ROW = 15

private const val METRES_PER_SECOND = 6.0
private const val BOUNDS_PER_SECOND = 4.5
private const val ZIGZAG_DEGREES = 25.0

/** Waiting animals start their small movements at different times. */
private const val MOST_CLOCK_OFFSET_SECONDS = 50.0

private const val LENGTH_METRES = 0.48

/** The length in the units the shape is given in below. */
private const val SHAPE_LENGTH = 0.45

private const val SHADOW_HALF_LENGTH = 0.2
private const val SHADOW_HALF_WIDTH = 0.085

/** How high the middle of a bound is, and how far the body tips up and down over it. */
private const val BOUND_HEIGHT = 0.13
private const val BOUND_PITCH = 0.3

/** The body tips around a point this high. */
private const val TIPPING_HEIGHT = 0.11

/** How much further the body reaches each way when stretched out. */
private const val STRETCH_REACH = 0.03

private const val NIBBLING_RATE = 0.9
private const val NIBBLES_FROM = -0.2
private const val NIBBLES_FULLY = 0.5

private const val TWITCH_EVERY_SECONDS = 3.1
private const val TWITCH_LASTS_SECONDS = 0.35
private const val TWITCH_APART_SECONDS = 0.7
private const val TWITCH_REACH = 0.05

private const val BODY_SIDES = 7
private const val EAR_SIDES = 4

private val EYE_COLOUR = colourOf(0x15120F)

private enum class Coat(val back: Colour, val belly: Colour, val tail: Colour) {
    BROWN(colourOf(0x8A6D4E), colourOf(0xD9CBB4), colourOf(0xF4F1EA)),
    GREY_BROWN(colourOf(0x7A6E61), colourOf(0xD2C8BA), colourOf(0xF4F1EA)),
}

/** A rabbit that waits on or beside the path, then bounds away. */
internal class Rabbit(
    val dash: Dash,
    coatNumber: Int,
    private val clockOffsetSeconds: Double,
    private val shadowColours: ShadowColours,
) : PathAnimal {
    private val coat = Coat.entries[coatNumber]

    override val waitsAt: Point = dash.poseAt(null).footing.at

    override val leavesWithin: Double get() = STARTLE_PROXIMITY_METERS

    override fun addTo(mesh: Mesh, moment: AnimalMoment) {
        val pose = dash.poseAt(moment.secondsSinceLeaving)
        val frame = BodyFrame(pose.footing, pose.heading, LENGTH_METRES / SHAPE_LENGTH)
        mesh.shadowUnder(
            frame,
            SHADOW_HALF_LENGTH,
            SHADOW_HALF_WIDTH,
            forwardOfFeet = 0.0,
            shadowColours.under(pose.footing.at),
        )
        val bound = pose.metresRun / (METRES_PER_SECOND / BOUNDS_PER_SECOND) % 1.0
        RabbitShape(mesh, frame, coat, pose.running, bound).add(
            clock = moment.seconds + clockOffsetSeconds,
            restlessness = (1 - pose.running) * moment.restlessness(),
        )
    }
}

/** A length that's one thing sitting and another running. */
private class Posed(val sitting: Double, val running: Double)

/**
 * A ring of the trunk. Running, it reaches [STRETCH_REACH] further in the direction of [stretches] (1 forwards, -1
 * back) and [rise] higher as the body stretches out. [nibbleDrop] is how far it dips while a sitting rabbit nibbles.
 */
private class TrunkRing(
    val forward: Posed,
    val up: Posed,
    val wide: Double,
    val tall: Double,
    val stretches: Int = 0,
    val rise: Double = 0.0,
    val nibbleDrop: Double = 0.0,
)

/** From the rump to the chest. */
private val TRUNK = listOf(
    TrunkRing(Posed(-0.15, -0.19), Posed(0.06, 0.12), wide = 0.03, tall = 0.03, stretches = -1),
    TrunkRing(Posed(-0.1, -0.11), Posed(0.095, 0.125), wide = 0.078, tall = 0.085, stretches = -1),
    TrunkRing(Posed(-0.02, 0.0), Posed(0.13, 0.135), wide = 0.076, tall = 0.08, rise = -0.02),
    TrunkRing(Posed(0.055, 0.1), Posed(0.15, 0.12), wide = 0.055, tall = 0.06, stretches = 1),
    TrunkRing(Posed(0.085, 0.15), Posed(0.19, 0.15), wide = 0.036, tall = 0.036, stretches = 1, nibbleDrop = 0.1),
)

/** The radii of a ball. */
private class BallSize(val forward: Double, val side: Double, val up: Double)

/** How far [forward], to the [side] and [up] one point is from another. */
private class Offset(val forward: Double, val side: Double, val up: Double)

private val HEAD_FORWARD = Posed(0.115, 0.2)
private val HEAD_UP = Posed(0.225, 0.175)
private const val NIBBLING_HEAD_REACH = 0.04
private const val NIBBLING_HEAD_DROP = 0.15
private val HEAD_SIZE = BallSize(0.06, 0.04, 0.044)

/** From the middle of the head. */
private val MUZZLE_FROM_HEAD = Offset(forward = 0.045, side = 0.0, up = -0.014)
private val MUZZLE_SIZE = BallSize(0.022, 0.022, 0.02)
private val EYE_FROM_HEAD = Offset(forward = 0.02, side = 0.036, up = 0.012)
private val EYE_SIZE = BallSize(0.009, 0.007, 0.01)

/** Where the ears join the head, from its middle. */
private val EAR_ROOT = Offset(forward = -0.02, side = 0.018, up = 0.03)

/** How far the tip of an ear is behind its root, and above it. */
private val EAR_LEAN = Posed(0.03, 0.1)
private val EAR_HEIGHT = Posed(0.135, 0.075)

/** How far out the middle and tip of an ear are, before any twitch. */
private const val EAR_MIDDLE_OUT = 0.03
private const val EAR_TIP_OUT = 0.032
private const val EAR_MIDDLE_HEIGHT_SHARE = 0.55
private const val EAR_TIP_TWITCH_SHARE = 1.6

/** At the root, middle and tip. */
private val EAR_WIDTHS = listOf(0.012, 0.02, 0.0)
private val EAR_THICKNESSES = listOf(0.008, 0.009, 0.0)

private val HIP_FORWARD = Posed(-0.09, -0.1)
private val HIP_UP = Posed(0.08, 0.1)
private const val HIP_OUT = 0.06

/**
 * Where a running hind paw is: its place under the body, shifted forwards, swinging back as the body stretches out.
 */
private const val HIND_PAW_UNDER = -0.09
private const val HIND_PAW_SHIFT = 0.02
private const val HIND_PAW_SWING = 0.17

/** A running hind paw lifts by the first, give or take the second: most when stretched out, least when gathered up. */
private const val HIND_PAW_LIFT = 0.03
private const val HIND_PAW_LIFT_SWING = 0.03

private const val KNEE_SITTING_FORWARD = -0.02
private const val KNEE_AHEAD_OF_PAW = 0.07
private const val KNEE_OUT = 0.075
private const val KNEE_UP = 0.07

private const val HIND_PAW_OUT = 0.068
private const val HEEL_SITTING_FORWARD = -0.1
private const val HEEL_BEHIND_PAW = 0.02
private const val HEEL_UP = 0.012
private const val TOE_SITTING_FORWARD = 0.02
private const val TOE_UP = 0.01

/** The toes point forwards while the body is gathered up, and trail back while it's stretched out. */
private const val TOE_REACH = 0.08
private const val TOE_TRAILING_SHARE = -0.6

/** At the hip, knee, heel and toe. */
private val HIND_LEG_RADII = listOf(0.05, 0.034, 0.016, 0.01)

private val SHOULDER_FORWARD = Posed(0.06, 0.11)
private val SHOULDER_UP = Posed(0.12, 0.09)
private const val FRONT_LEG_OUT = 0.032
private const val FRONT_PAW_SITTING_FORWARD = 0.085
private const val FRONT_PAW_RUNNING_FORWARD = 0.11
private const val FRONT_PAW_SWING = 0.14
private const val FRONT_PAW_UP = 0.01
private const val FRONT_PAW_LIFT = 0.02
private const val FRONT_PAW_LIFT_SWING = 0.03

/** At the shoulder and paw. */
private val FRONT_LEG_RADII = listOf(0.022, 0.012)

private val TAIL_FORWARD = Posed(-0.17, -0.205)
private val TAIL_UP = Posed(0.08, 0.145)
private val TAIL_SIZE = BallSize(0.028, 0.027, 0.028)

/**
 * One rabbit's triangles. [running] is 0 sitting and 1 at a full run, and [bound] is how far it is through a bound,
 * from 0 to 1.
 */
private class RabbitShape(
    private val mesh: Mesh,
    private val frame: BodyFrame,
    private val coat: Coat,
    private val running: Double,
    bound: Double,
) {
    /** -1 gathered up, 1 stretched out. */
    private val stretch = -cos(bound * TURN_RADIANS)
    private val lift = running * BOUND_HEIGHT * sin(bound * TURN_RADIANS / 2)
    private val pitch = running * BOUND_PITCH * sin(bound * TURN_RADIANS)
    private val reach = STRETCH_REACH * stretch

    private fun at(posed: Posed): Double = lerp(posed.sitting, posed.running, running)

    /** A point of the body, which rises and tips as it bounds. */
    private fun body(forward: Double, side: Double, up: Double): Point {
        val above = up - TIPPING_HEIGHT
        return frame.point(
            forward * cos(pitch) - above * sin(pitch),
            side,
            TIPPING_HEIGHT + lift + forward * sin(pitch) + above * cos(pitch),
        )
    }

    /** A point of a leg, which rises as it bounds but doesn't tip. */
    private fun leg(forward: Double, side: Double, up: Double): Point = frame.point(forward, side, up + lift)

    fun add(clock: Double, restlessness: Double) {
        val nibbling = restlessness * smoothStep(NIBBLES_FROM, NIBBLES_FULLY, sin(clock * NIBBLING_RATE))
        addTrunk(nibbling)
        addHead(nibbling, clock, restlessness)
        for (side in listOf(-1, 1)) addLegs(side)
        val tail = body(at(Posed(TAIL_FORWARD.sitting, TAIL_FORWARD.running - reach)), 0.0, at(TAIL_UP))
        addBall(tail, TAIL_SIZE, coat.tail)
    }

    private fun addBall(centre: Point, size: BallSize, colour: Colour) =
        mesh.ball(frame, centre, size.forward, size.side, size.up, colour)

    private fun addTrunk(nibbling: Double) {
        val line = TRUNK.map { ring ->
            val forward = Posed(ring.forward.sitting, ring.forward.running + ring.stretches * reach)
            val up = Posed(ring.up.sitting - ring.nibbleDrop * nibbling, ring.up.running + ring.rise * stretch)
            body(at(forward), 0.0, at(up))
        }
        mesh.tube(frame, line, TRUNK.map { it.wide }, TRUNK.map { it.tall }, BODY_SIDES, coat.back, coat.belly)
    }

    private fun addHead(nibbling: Double, clock: Double, restlessness: Double) {
        val forward = at(Posed(HEAD_FORWARD.sitting + NIBBLING_HEAD_REACH * nibbling, HEAD_FORWARD.running + reach))
        val up = at(Posed(HEAD_UP.sitting - NIBBLING_HEAD_DROP * nibbling, HEAD_UP.running))
        fun fromHead(offset: Offset, side: Int = 1) =
            body(forward + offset.forward, side * offset.side, up + offset.up)
        addBall(body(forward, 0.0, up), HEAD_SIZE, coat.back)
        addBall(fromHead(MUZZLE_FROM_HEAD), MUZZLE_SIZE, coat.belly)
        for (side in listOf(-1, 1)) {
            addBall(fromHead(EYE_FROM_HEAD, side), EYE_SIZE, EYE_COLOUR)
            val twitch = restlessness * TWITCH_REACH * twitching(clock + side * TWITCH_APART_SECONDS)
            val lean = at(EAR_LEAN)
            val height = at(EAR_HEIGHT)
            val rootForward = forward + EAR_ROOT.forward
            val rootUp = up + EAR_ROOT.up
            val ear = listOf(
                fromHead(EAR_ROOT, side),
                body(
                    rootForward - lean * 0.5,
                    side * (EAR_MIDDLE_OUT + twitch),
                    rootUp + height * EAR_MIDDLE_HEIGHT_SHARE,
                ),
                body(rootForward - lean, side * (EAR_TIP_OUT + twitch * EAR_TIP_TWITCH_SHARE), rootUp + height),
            )
            mesh.tube(frame, ear, EAR_WIDTHS, EAR_THICKNESSES, EAR_SIDES, coat.back)
        }
    }

    /** A short flick of an ear now and then: 0 at rest, up to 1. */
    private fun twitching(clock: Double): Double {
        val into = clock.mod(TWITCH_EVERY_SECONDS)
        return if (into < TWITCH_LASTS_SECONDS) sin(into / TWITCH_LASTS_SECONDS * TURN_RADIANS / 2) else 0.0
    }

    private fun addLegs(side: Int) {
        addHindLeg(side)
        addFrontLeg(side)
    }

    private fun addHindLeg(side: Int) {
        val hip = body(at(Posed(HIP_FORWARD.sitting, HIP_FORWARD.running - reach)), side * HIP_OUT, at(HIP_UP))
        val paw = HIND_PAW_UNDER - HIND_PAW_SWING * stretch * running + HIND_PAW_SHIFT
        val pawLift = running * (HIND_PAW_LIFT + HIND_PAW_LIFT_SWING * stretch)
        val toeReach = TOE_REACH * if (stretch < 0) 1.0 else TOE_TRAILING_SHARE
        val line = listOf(
            hip,
            leg(at(Posed(KNEE_SITTING_FORWARD, paw + KNEE_AHEAD_OF_PAW)), side * KNEE_OUT, KNEE_UP),
            leg(at(Posed(HEEL_SITTING_FORWARD, paw - HEEL_BEHIND_PAW)), side * HIND_PAW_OUT, HEEL_UP + pawLift),
            leg(at(Posed(TOE_SITTING_FORWARD, paw + toeReach)), side * HIND_PAW_OUT, TOE_UP + pawLift),
        )
        mesh.limb(frame, line, HIND_LEG_RADII, coat.back)
    }

    private fun addFrontLeg(side: Int) {
        val shoulderForward = Posed(SHOULDER_FORWARD.sitting, SHOULDER_FORWARD.running + reach)
        val pawForward = Posed(FRONT_PAW_SITTING_FORWARD, FRONT_PAW_RUNNING_FORWARD + FRONT_PAW_SWING * stretch)
        val pawUp = FRONT_PAW_UP + running * (FRONT_PAW_LIFT + FRONT_PAW_LIFT_SWING * stretch)
        val line = listOf(
            body(at(shoulderForward), side * FRONT_LEG_OUT, at(SHOULDER_UP)),
            leg(at(pawForward), side * FRONT_LEG_OUT, pawUp),
        )
        mesh.limb(frame, line, FRONT_LEG_RADII, coat.back)
    }
}

/** Usually null. */
internal fun World.rabbitIn(strip: Int, detail: Detail): Rabbit? {
    val random = SeededRandom((hashNoise(strip, RABBIT_SEED_ROW, seed) * SEED_RANGE).toInt())
    if (random.nextFraction() >= chanceOf(PathAnimalKind.RABBIT, strip)) return null
    val coat = (random.nextFraction() * Coat.entries.size).toInt()
    val clockOffset = random.nextFraction() * MOST_CLOCK_OFFSET_SECONDS
    val dash = dashAcrossPath(strip, detail, random, METRES_PER_SECOND, ZIGZAG_DEGREES)
    return Rabbit(dash, coat, clockOffset, shadowColours(strip, dash.poseAt(null).footing.at))
}
