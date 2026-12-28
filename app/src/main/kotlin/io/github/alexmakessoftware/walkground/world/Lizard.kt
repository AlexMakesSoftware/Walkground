package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val LIZARD_SEED_ROW = 16

private const val METRES_PER_SECOND = 2.5
private const val STRIDES_PER_SECOND = 4.5
private const val ZIGZAG_DEGREES = 0.0

/** Waiting animals start their small movements at different times. */
private const val MOST_CLOCK_OFFSET_SECONDS = 50.0

private const val LENGTH_METRES = 0.42

/** The length in the units the shape is given in below. */
private const val SHAPE_LENGTH = 0.35

private const val SHADOW_HALF_LENGTH = 0.15
private const val SHADOW_HALF_WIDTH = 0.05
private const val SHADOW_FORWARD = -0.03

/** One wave is about as long as the body and half the tail. In radians for each unit of length. */
private const val WAVE_RATE = 21.0

/** How far the tail curls to one side while it rests, behind [CURLS_BEHIND]. */
private const val CURL = 1.1
private const val CURLS_BEHIND = -0.05

private const val PUSH_UP_SPELL_RATE = 0.8
private const val PUSH_UP_SPELL_ABOVE = 0.1
private const val PUSH_UP_RATE = 7.0
private const val PUSH_UP_HEIGHT = 0.022

/**
 * Push-ups lift the front of the body fully and the back not at all, blending over this far each side of its middle.
 */
private const val PUSH_UP_BLEND = 0.08

private const val STEP_REACH = 0.13
private const val FOOT_LIFT = 0.007

/** Where the wave's size changes: ahead of the neck it dies away towards the nose, and behind the hips it grows. */
private const val NECK_FORWARD = 0.03
private const val HIPS_FORWARD = -0.055

/** How far to each side the wave swings the body and the head. It gets down to the head's this far past the neck. */
private const val BODY_SWING = 0.015
private const val HEAD_SWING = 0.006
private const val HEAD_SWING_REACHED_OVER = 0.1

/** How much the swing grows for each unit further down the tail. */
private const val TAIL_SWING_GROWTH = 0.2

private const val EYE_FORWARD = 0.108
private const val EYE_OUT = 0.017
private const val EYE_UP = 0.043
private const val EYE_LENGTH_RADIUS = 0.006
private const val EYE_SIDE_RADIUS = 0.005
private const val EYE_UP_RADIUS = 0.006

private const val BODY_SIDES = 6

private val EYE_COLOUR = colourOf(0x15120F)

private enum class Skin(val back: Colour, val belly: Colour, val tail: Colour) {
    GREEN(colourOf(0x5F7A3C), colourOf(0xC9C48A), colourOf(0x6F7F45)),
    DARK_BROWN(colourOf(0x6A4A33), colourOf(0xC7A77C), colourOf(0x7D5A3E)),
    TEAL(colourOf(0x2F7F7C), colourOf(0xD6CF9F), colourOf(0x8A7A4A)),
}

/** A ring of the body: how far [forward] and [up] its middle is, and its radius each way. */
private class Slice(val forward: Double, val up: Double, val wide: Double, val tall: Double) {
    fun halfwayTo(other: Slice) = Slice(
        (forward + other.forward) / 2,
        (up + other.up) / 2,
        (wide + other.wide) / 2,
        (tall + other.tall) / 2,
    )
}

/** From the nose to the tip of the tail. */
private val SHAPE = listOf(
    Slice(0.13, 0.03, 0.006, 0.005),
    Slice(0.108, 0.034, 0.02, 0.013),
    Slice(0.075, 0.031, 0.017, 0.013),
    Slice(0.045, 0.029, 0.024, 0.016),
    Slice(0.0, 0.028, 0.03, 0.018),
    Slice(-0.055, 0.026, 0.022, 0.015),
    Slice(-0.09, 0.022, 0.014, 0.011),
    Slice(-0.15, 0.014, 0.008, 0.007),
    Slice(-0.22, 0.009, 0.0, 0.0),
)

/** [SHAPE] with a slice added halfway between each pair, so that it bends smoothly. */
private val SLICES = SHAPE.zipWithNext().flatMap { (one, next) -> listOf(one, one.halfwayTo(next)) } + SHAPE.last()

/** Where the tail starts in [SLICES]. */
private const val TAIL_SLICE = 11

/**
 * A pair of legs: how far [forward] they join the body, how far ahead of that the feet [reach] and the elbows sit
 * ([elbowForward]), and how much of a push-up lifts them.
 */
private class LegPair(val forward: Double, val reach: Double, val elbowForward: Double, val pushUpShare: Double)

private val LEG_PAIRS = listOf(
    LegPair(forward = 0.045, reach = 0.012, elbowForward = -0.004, pushUpShare = 1.0),
    LegPair(forward = -0.055, reach = -0.012, elbowForward = 0.004, pushUpShare = 0.2),
)

/**
 * A joint of a leg: how far [out] and [up] it is, its [radius], and how much of the body's [sway] carries it sideways.
 */
private class LegJoint(val out: Double, val up: Double, val radius: Double, val sway: Double)

private val SHOULDER = LegJoint(out = 0.016, up = 0.024, radius = 0.01, sway = 1.0)
private val ELBOW = LegJoint(out = 0.044, up = 0.026, radius = 0.0085, sway = 0.6)
private val FOOT = LegJoint(out = 0.058, up = 0.005, radius = 0.006, sway = 0.2)
private val TOE = LegJoint(out = 0.066, up = 0.004, radius = 0.004, sway = 0.2)
private val LEG_RADII = listOf(SHOULDER, ELBOW, FOOT, TOE).map { it.radius }

/** How much of a step, and of a push-up, moves the elbow. */
private const val ELBOW_STEP_SHARE = 0.45
private const val ELBOW_PUSH_UP_SHARE = 0.4

private const val TOE_LENGTH = 0.016

/** A lizard that waits on or beside the path, then scuttles away. */
internal class Lizard(
    val dash: Dash,
    skinNumber: Int,
    private val clockOffsetSeconds: Double,
    private val shadowColours: ShadowColours,
) : PathAnimal {
    private val skin = Skin.entries[skinNumber]

    override val waitsAt: Point = dash.poseAt(null).footing.at

    override val leavesWithin: Double get() = STARTLE_PROXIMITY_METERS

    override fun addTo(mesh: Mesh, moment: AnimalMoment) {
        val pose = dash.poseAt(moment.secondsSinceLeaving)
        val frame = BodyFrame(pose.footing, pose.heading, LENGTH_METRES / SHAPE_LENGTH)
        mesh.shadowUnder(
            frame,
            SHADOW_HALF_LENGTH,
            SHADOW_HALF_WIDTH,
            SHADOW_FORWARD,
            shadowColours.under(pose.footing.at),
        )
        val stride = pose.metresRun / (METRES_PER_SECOND / STRIDES_PER_SECOND) % 1.0
        val clock = moment.seconds + clockOffsetSeconds
        val pushUp = (1 - pose.running) * moment.restlessness() * pushUpAt(clock)
        LizardShape(mesh, frame, skin, pose.running, stride * TURN_RADIANS, pushUp).add()
    }

    /** Spells of quick push-ups now and then, in the units of the shape. */
    private fun pushUpAt(clock: Double): Double =
        if (sin(clock * PUSH_UP_SPELL_RATE) > PUSH_UP_SPELL_ABOVE) {
            max(0.0, sin(clock * PUSH_UP_RATE)) * PUSH_UP_HEIGHT
        } else {
            0.0
        }
}

/**
 * One lizard's triangles. Its body and tail swing from side to side in a wave, which carries the feet forward.
 * [wave] is how far the wave has got, in radians, and [pushUp] how high its front is raised.
 */
private class LizardShape(
    private val mesh: Mesh,
    private val frame: BodyFrame,
    private val skin: Skin,
    private val running: Double,
    private val wave: Double,
    private val pushUp: Double,
) {
    private fun waveSize(forward: Double): Double = when {
        forward > NECK_FORWARD -> lerp(
            BODY_SWING,
            HEAD_SWING,
            ((forward - NECK_FORWARD) / HEAD_SWING_REACHED_OVER).coerceIn(0.0, 1.0),
        )
        forward > HIPS_FORWARD -> BODY_SWING
        else -> BODY_SWING + TAIL_SWING_GROWTH * (HIPS_FORWARD - forward)
    }

    /** How far to the side the body is, this far forward. */
    private fun sway(forward: Double): Double {
        val behind = forward - CURLS_BEHIND
        val curl = if (behind < 0) behind * behind * CURL else 0.0
        return running * waveSize(forward) * sin(wave + WAVE_RATE * forward) + (1 - running) * curl
    }

    /** How far the shoulders or hips are turned. */
    private fun turnAt(forward: Double): Double = running * BODY_SWING * WAVE_RATE * cos(wave + WAVE_RATE * forward)

    private fun middle(slice: Slice): Point = frame.point(
        slice.forward,
        sway(slice.forward),
        slice.up + pushUp * smoothStep(-PUSH_UP_BLEND, PUSH_UP_BLEND, slice.forward),
    )

    fun add() {
        addLength(SLICES.subList(0, TAIL_SLICE + 1), skin.back)
        addLength(SLICES.subList(TAIL_SLICE, SLICES.size), skin.tail)
        for (side in listOf(-1, 1)) {
            val eye = frame.point(EYE_FORWARD, side * EYE_OUT + sway(EYE_FORWARD), EYE_UP + pushUp)
            mesh.ball(frame, eye, EYE_LENGTH_RADIUS, EYE_SIDE_RADIUS, EYE_UP_RADIUS, EYE_COLOUR)
            for (pair in LEG_PAIRS) addLeg(side, pair)
        }
    }

    private fun addLength(slices: List<Slice>, colour: Colour) = mesh.tube(
        frame,
        slices.map(::middle),
        slices.map { it.wide },
        slices.map { it.tall },
        BODY_SIDES,
        colour,
        skin.belly,
    )

    private fun addLeg(side: Int, pair: LegPair) {
        val step = -side * turnAt(pair.forward) * STEP_REACH
        val stepping = sin(wave + WAVE_RATE * pair.forward)
        val footUp = if (side * stepping > 0) running * FOOT_LIFT * abs(stepping) else 0.0
        val middle = sway(pair.forward)
        val footForward = pair.forward + pair.reach + step
        fun joint(joint: LegJoint, forward: Double, up: Double) =
            frame.point(forward, middle * joint.sway + side * joint.out, up)
        val line = listOf(
            joint(SHOULDER, pair.forward, SHOULDER.up + pushUp * pair.pushUpShare),
            joint(
                ELBOW,
                pair.forward + step * ELBOW_STEP_SHARE + pair.elbowForward,
                ELBOW.up + footUp + pushUp * ELBOW_PUSH_UP_SHARE,
            ),
            joint(FOOT, footForward, FOOT.up + footUp),
            joint(TOE, footForward + TOE_LENGTH, TOE.up + footUp),
        )
        mesh.limb(frame, line, LEG_RADII, skin.back)
    }
}

/** Usually null. */
internal fun World.spawnLizard(strip: Int, detail: Detail, trees: List<Tree>): Lizard? {
    val random = SeededRandom((hashNoise(strip, LIZARD_SEED_ROW, seed) * SEED_RANGE).toInt())
    if (random.nextFraction() >= chanceOf(PathAnimalKind.LIZARD, strip)) return null
    val skin = (random.nextFraction() * Skin.entries.size).toInt()
    val clockOffset = random.nextFraction() * MOST_CLOCK_OFFSET_SECONDS
    val dash = dashAcrossPath(strip, detail, trees, random, METRES_PER_SECOND, ZIGZAG_DEGREES)
    return Lizard(dash, skin, clockOffset, shadowColours(strip, dash.poseAt(null).footing.at))
}
