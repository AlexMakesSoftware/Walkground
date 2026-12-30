package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin

private const val LENGTH_METRES = 0.6

/** The length in the units the shape is given in below. */
private const val SHAPE_LENGTH = 0.52

private const val SHADOW_HALF_LENGTH = 0.17
private const val SHADOW_HALF_WIDTH = 0.055
private const val SHADOW_FORWARD = -0.02
private const val SHADOW_FORWARD_WHEN_RUNNING = -0.06

/** How high the middle of a bound is, and how far the body tips up and down over it. */
private const val BOUND_HEIGHT = 0.09
private const val BOUND_PITCH = 0.32

/** The body tips around a point this high. */
private const val TIPPING_HEIGHT = 0.07

/** How much further the body reaches each way when stretched out. */
private const val STRETCH_REACH = 0.022

/** How far the head and paws go down in a nibble, and how far the head tilts, nose down. */
private const val NIBBLE_DROP = 0.012
private const val NIBBLE_TILT_DEGREES = 20.0

private const val TAIL_WAVE_HEIGHT = 0.03
private const val TAIL_WAVE_LAG = 1.0

private const val BODY_SIDES = 6
private const val EAR_SIDES = 4

private val BACK_COLOUR = colourOf(0xA8512A)
private val BELLY_COLOUR = colourOf(0xEFE2CD)
private val TAIL_COLOUR = colourOf(0xB85F30)
private val EYE_COLOUR = colourOf(0x15120F)

/** Leaves out whatever is past the edge of the tree it hides behind. */
internal fun Mesh.addSquirrelToMesh(squirrel: Squirrel, pose: SquirrelPose) {
    val footing = pose.dash.footing
    val frame = BodyFrame(footing, pose.dash.heading, LENGTH_METRES / SHAPE_LENGTH)
    addShadowUnder(
        frame,
        SHADOW_HALF_LENGTH,
        SHADOW_HALF_WIDTH,
        forwardOfFeet = SHADOW_FORWARD + SHADOW_FORWARD_WHEN_RUNNING * pose.dash.running,
        squirrel.shadowColours.under(footing.at),
    )
    SquirrelShape(this, frame, pose).add()
    pose.hidingLine?.let { dropTriangles(it::isPast) }
}

/**
 * A ring of the trunk. Running, it reaches [STRETCH_REACH] further in the direction of [stretches] (1 forwards, -1
 * back) and [rise] higher as the body stretches out.
 */
private class SquirrelRing(
    val forward: PosedLength,
    val up: PosedLength,
    val wide: Double,
    val tall: Double,
    val stretches: Int = 0,
    val rise: Double = 0.0,
)

/** From the rump to the neck. */
private val TRUNK = listOf(
    SquirrelRing(PosedLength(-0.07, -0.1), PosedLength(0.03, 0.07), wide = 0.018, tall = 0.018, stretches = -1),
    SquirrelRing(PosedLength(-0.045, -0.055), PosedLength(0.055, 0.075), wide = 0.044, tall = 0.046, stretches = -1),
    SquirrelRing(PosedLength(-0.012, 0.015), PosedLength(0.105, 0.082), wide = 0.042, tall = 0.042, rise = -0.014),
    SquirrelRing(PosedLength(0.018, 0.075), PosedLength(0.15, 0.072), wide = 0.033, tall = 0.034, stretches = 1),
    SquirrelRing(PosedLength(0.034, 0.11), PosedLength(0.178, 0.088), wide = 0.022, tall = 0.022, stretches = 1),
)

/**
 * A ring of the tail, which curls up behind a sitting squirrel and streams out behind a running one. A flick moves it
 * [flick] forwards. Running, it waves by [wave] of [TAIL_WAVE_HEIGHT].
 */
private class TailRing(
    val forward: PosedLength,
    val up: PosedLength,
    val radius: Double,
    val flick: Double,
    val wave: Double,
)

/** From the root to the tip. */
private val TAIL = listOf(
    TailRing(PosedLength(-0.075, -0.1), PosedLength(0.03, 0.075), radius = 0.012, flick = 0.0, wave = 0.0),
    TailRing(PosedLength(-0.125, -0.15), PosedLength(0.06, 0.085), radius = 0.03, flick = 0.0, wave = 0.4),
    TailRing(PosedLength(-0.135, -0.21), PosedLength(0.14, 0.095), radius = 0.042, flick = 0.0, wave = 1.0),
    TailRing(PosedLength(-0.115, -0.27), PosedLength(0.21, 0.1), radius = 0.043, flick = 0.05, wave = 1.3),
    TailRing(PosedLength(-0.15, -0.33), PosedLength(0.265, 0.095), radius = 0.032, flick = 0.09, wave = 1.1),
    TailRing(PosedLength(-0.185, -0.37), PosedLength(0.255, 0.085), radius = 0.0, flick = 0.1, wave = 0.7),
)

private val HEAD_FORWARD = PosedLength(0.052, 0.138)
private val HEAD_UP = PosedLength(0.2, 0.102)
private val HEAD_SIZE = BallSize(0.036, 0.026, 0.028)

/** From the middle of the head, before any tilt. */
private val MUZZLE_FROM_HEAD = Offset(forward = 0.03, side = 0.0, up = -0.009)
private val MUZZLE_SIZE = BallSize(0.013, 0.012, 0.011)
private val EYE_FROM_HEAD = Offset(forward = 0.012, side = 0.023, up = 0.007)
private val EYE_SIZE = BallSize(0.006, 0.005, 0.007)
private val EAR_ROOT = Offset(forward = -0.012, side = 0.014, up = 0.018)
private val EAR_TIP = Offset(forward = -0.018, side = 0.02, up = 0.052)

/** At the root and tip. */
private val EAR_WIDTHS = listOf(0.01, 0.0)
private val EAR_THICKNESSES = listOf(0.007, 0.0)

private val HIP_FORWARD = PosedLength(-0.045, -0.055)
private val HIP_UP = PosedLength(0.05, 0.06)
private const val HIP_OUT = 0.034

/** Where a running hind paw is under the body, and how far it swings back as the body stretches out. */
private const val HIND_PAW_UNDER = -0.05
private const val HIND_PAW_SWING = 0.11

/** A running hind paw lifts by this much, give or take as much again: most when stretched out. */
private const val HIND_PAW_LIFT = 0.02

private const val KNEE_SITTING_FORWARD = 0.005
private const val KNEE_AHEAD_OF_PAW = 0.04
private const val KNEE_OUT = 0.045
private const val KNEE_UP = 0.045

private const val HIND_PAW_OUT = 0.04
private const val HEEL_SITTING_FORWARD = -0.03
private const val HEEL_UP = 0.008
private const val TOE_SITTING_FORWARD = 0.03
private const val TOE_UP = 0.007

/** The toes point forwards while the body is gathered up, and trail back while it's stretched out. */
private const val TOE_REACH = 0.04
private const val TOE_TRAILING_SHARE = -0.7

/** At the hip, knee, heel and toe. */
private val HIND_LEG_RADII = listOf(0.03, 0.018, 0.01, 0.006)

private val SHOULDER_FORWARD = PosedLength(0.02, 0.08)
private val SHOULDER_UP = PosedLength(0.14, 0.055)
private const val FRONT_LEG_OUT = 0.024

/** Sitting, the front paws are held together at the mouth. */
private val SITTING_ELBOW = Offset(forward = 0.06, side = 0.022, up = 0.118)
private val SITTING_PAW = Offset(forward = 0.078, side = 0.007, up = 0.142)

/** Running, they reach forwards as the body stretches out. */
private const val RUNNING_ELBOW_FORWARD = 0.085
private const val RUNNING_ELBOW_UP = 0.02
private const val RUNNING_PAW_FORWARD = 0.105
private const val RUNNING_PAW_UP = 0.018
private const val FRONT_PAW_SWING = 0.1
private const val FRONT_PAW_LIFT_SWING = 0.02

/** At the shoulder, elbow and paw. */
private val FRONT_LEG_RADII = listOf(0.013, 0.009, 0.006)

/** One squirrel's triangles, in the pose given. */
private class SquirrelShape(
    private val mesh: Mesh,
    private val frame: BodyFrame,
    private val pose: SquirrelPose,
) {
    private val running = pose.dash.running
    private val nibbleDrop = NIBBLE_DROP * pose.nibble
    private val headTilt = Math.toRadians(NIBBLE_TILT_DEGREES) * pose.nibble * (1 - running)

    /** -1 gathered up, 1 stretched out. */
    private val stretch = -cos(pose.bound * TURN_RADIANS)
    private val lift = running * BOUND_HEIGHT * sin(pose.bound * TURN_RADIANS / 2)
    private val pitch = running * BOUND_PITCH * sin(pose.bound * TURN_RADIANS)
    private val reach = STRETCH_REACH * stretch

    private fun at(posedLength: PosedLength): Double = lerp(posedLength.sitting, posedLength.running, running)

    /** As [at], for a part that reaches further while running when the body stretches out. */
    private fun at(posedLength: PosedLength, stretches: Int): Double =
        lerp(posedLength.sitting, posedLength.running + stretches * reach, running)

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

    fun add() {
        addTrunk()
        addHead()
        addTail()
        for (side in listOf(-1, 1)) {
            addHindLeg(side)
            addFrontLeg(side)
        }
    }

    private fun addBall(centre: Point, size: BallSize, colour: Colour) =
        mesh.addBall(frame, centre, size.forward, size.side, size.up, colour)

    private fun addTrunk() {
        val line = TRUNK.map { ring ->
            val up = PosedLength(ring.up.sitting, ring.up.running + ring.rise * stretch)
            body(at(ring.forward, ring.stretches), 0.0, at(up))
        }
        // It ends in a point inside the head, so that no gap opens as the head moves.
        val wide = TRUNK.map { it.wide } + 0.0
        val tall = TRUNK.map { it.tall } + 0.0
        mesh.addTube(frame, line + headCentre(), wide, tall, BODY_SIDES, BACK_COLOUR, BELLY_COLOUR)
    }

    private fun headCentre(): Point = fromHead(Offset(forward = 0.0, side = 0.0, up = 0.0))

    private fun fromHead(offset: Offset, side: Int = 1): Point {
        val forward = at(HEAD_FORWARD, stretches = 1)
        val up = at(PosedLength(HEAD_UP.sitting - nibbleDrop, HEAD_UP.running))
        return body(
            forward + offset.forward * cos(headTilt) + offset.up * sin(headTilt),
            side * offset.side,
            up - offset.forward * sin(headTilt) + offset.up * cos(headTilt),
        )
    }

    private fun addHead() {
        addBall(headCentre(), HEAD_SIZE, BACK_COLOUR)
        addBall(fromHead(MUZZLE_FROM_HEAD), MUZZLE_SIZE, BELLY_COLOUR)
        for (side in listOf(-1, 1)) {
            addBall(fromHead(EYE_FROM_HEAD, side), EYE_SIZE, EYE_COLOUR)
            val ear = listOf(fromHead(EAR_ROOT, side), fromHead(EAR_TIP, side))
            mesh.addTube(frame, ear, EAR_WIDTHS, EAR_THICKNESSES, EAR_SIDES, BACK_COLOUR)
        }
    }

    private fun addTail() {
        val wave = running * TAIL_WAVE_HEIGHT * sin(pose.bound * TURN_RADIANS - TAIL_WAVE_LAG)
        val line = TAIL.map { ring ->
            val forward = PosedLength(ring.forward.sitting + ring.flick * pose.flick, ring.forward.running)
            val up = PosedLength(ring.up.sitting, ring.up.running + ring.wave * wave)
            body(at(forward, stretches = -1), 0.0, at(up))
        }
        val radii = TAIL.map { it.radius }
        mesh.addTube(frame, line, radii, radii, BODY_SIDES, TAIL_COLOUR)
    }

    private fun addHindLeg(side: Int) {
        val paw = HIND_PAW_UNDER - HIND_PAW_SWING * stretch
        val pawLift = running * HIND_PAW_LIFT * (1 + stretch)
        val toeReach = TOE_REACH * if (stretch < 0) 1.0 else TOE_TRAILING_SHARE
        val line = listOf(
            body(at(HIP_FORWARD, stretches = -1), side * HIP_OUT, at(HIP_UP)),
            leg(at(PosedLength(KNEE_SITTING_FORWARD, paw + KNEE_AHEAD_OF_PAW)), side * KNEE_OUT, KNEE_UP),
            leg(at(PosedLength(HEEL_SITTING_FORWARD, paw)), side * HIND_PAW_OUT, HEEL_UP + pawLift),
            leg(at(PosedLength(TOE_SITTING_FORWARD, paw + toeReach)), side * HIND_PAW_OUT, TOE_UP + pawLift),
        )
        mesh.addLimb(frame, line, HIND_LEG_RADII, BACK_COLOUR)
    }

    private fun addFrontLeg(side: Int) {
        val swing = FRONT_PAW_SWING * stretch
        val liftSwing = FRONT_PAW_LIFT_SWING * stretch
        val sittingElbow = body(SITTING_ELBOW.forward, side * SITTING_ELBOW.side, SITTING_ELBOW.up)
        val sittingPaw = body(SITTING_PAW.forward, side * SITTING_PAW.side, SITTING_PAW.up - nibbleDrop)
        val runningElbow = leg(RUNNING_ELBOW_FORWARD + swing, side * FRONT_LEG_OUT, RUNNING_ELBOW_UP + liftSwing)
        val runningPaw = leg(RUNNING_PAW_FORWARD + swing, side * FRONT_LEG_OUT, RUNNING_PAW_UP + liftSwing)
        val line = listOf(
            body(at(SHOULDER_FORWARD, stretches = 1), side * FRONT_LEG_OUT, at(SHOULDER_UP)),
            sittingElbow + (runningElbow - sittingElbow) * running,
            sittingPaw + (runningPaw - sittingPaw) * running,
        )
        mesh.addLimb(frame, line, FRONT_LEG_RADII, BACK_COLOUR)
    }
}
