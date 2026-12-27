package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val SQUIRREL_SEED_ROW = 14

/** How many strips have somewhere to escape to, as a plain fraction. The chance is raised to make up for the rest. */
private const val SHARE_WITH_AN_ESCAPE = 0.3

internal const val SQUIRREL_METRES_PER_SECOND = 4.5
private const val BOUNDS_PER_SECOND = 5.0

/** Waiting animals start their small movements at different times. */
private const val MOST_CLOCK_OFFSET_SECONDS = 50.0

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

/** Quick little nods while it eats, in bursts. */
private const val NIBBLE_HEIGHT = 0.004
private const val NIBBLING_RATE = 17.0
private const val NIBBLING_BURST_RATE = 1.3
private const val NIBBLES_ABOVE = -0.2

private const val FLICK_EVERY_SECONDS = 2.3
private const val FLICK_LASTS_SECONDS = 0.45

private const val TAIL_WAVE_HEIGHT = 0.03
private const val TAIL_WAVE_LAG = 1.0

private const val BODY_SIDES = 6
private const val EAR_SIDES = 4

private val BACK_COLOUR = colourOf(0xA8512A)
private val BELLY_COLOUR = colourOf(0xEFE2CD)
private val TAIL_COLOUR = colourOf(0xB85F30)
private val EYE_COLOUR = colourOf(0x15120F)

/** A red squirrel that waits near a tree, rock or shrub, then runs and hides behind another. */
internal class Squirrel(
    val dash: Dash,
    override val leavesWithin: Double,
    override val goneAfterSeconds: Double,
    private val clockOffsetSeconds: Double,
    private val shadowColours: ShadowColours,
) : PathAnimal {
    override val waitsAt: Point = dash.poseAt(null).footing.at

    override fun addTo(mesh: Mesh, moment: AnimalMoment) {
        val pose = dash.poseAt(moment.secondsSinceLeaving)
        val frame = BodyFrame(pose.footing, pose.heading, LENGTH_METRES / SHAPE_LENGTH)
        mesh.shadowUnder(
            frame,
            SHADOW_HALF_LENGTH,
            SHADOW_HALF_WIDTH,
            forwardOfFeet = SHADOW_FORWARD + SHADOW_FORWARD_WHEN_RUNNING * pose.running,
            shadowColours.under(pose.footing.at),
        )
        val bound = pose.metresRun / (SQUIRREL_METRES_PER_SECOND / BOUNDS_PER_SECOND) % 1.0
        SquirrelShape(mesh, frame, pose.running, bound).add(
            clock = moment.seconds + clockOffsetSeconds,
            restlessness = (1 - pose.running) * moment.restlessness(),
        )
    }
}

/**
 * A ring of the trunk. Running, it reaches [STRETCH_REACH] further in the direction of [stretches] (1 forwards, -1
 * back) and [rise] higher as the body stretches out.
 */
private class SquirrelRing(
    val forward: Posed,
    val up: Posed,
    val wide: Double,
    val tall: Double,
    val stretches: Int = 0,
    val rise: Double = 0.0,
)

/** From the rump to the neck. */
private val TRUNK = listOf(
    SquirrelRing(Posed(-0.07, -0.1), Posed(0.03, 0.07), wide = 0.018, tall = 0.018, stretches = -1),
    SquirrelRing(Posed(-0.045, -0.055), Posed(0.055, 0.075), wide = 0.044, tall = 0.046, stretches = -1),
    SquirrelRing(Posed(-0.012, 0.015), Posed(0.105, 0.082), wide = 0.042, tall = 0.042, rise = -0.014),
    SquirrelRing(Posed(0.018, 0.075), Posed(0.15, 0.072), wide = 0.033, tall = 0.034, stretches = 1),
    SquirrelRing(Posed(0.034, 0.11), Posed(0.178, 0.088), wide = 0.022, tall = 0.022, stretches = 1),
)

/**
 * A ring of the tail, which curls up behind a sitting squirrel and streams out behind a running one. A flick moves it
 * [flick] forwards. Running, it waves by [wave] of [TAIL_WAVE_HEIGHT].
 */
private class TailRing(val forward: Posed, val up: Posed, val radius: Double, val flick: Double, val wave: Double)

/** From the root to the tip. */
private val TAIL = listOf(
    TailRing(Posed(-0.075, -0.1), Posed(0.03, 0.075), radius = 0.012, flick = 0.0, wave = 0.0),
    TailRing(Posed(-0.125, -0.15), Posed(0.06, 0.085), radius = 0.03, flick = 0.0, wave = 0.4),
    TailRing(Posed(-0.135, -0.21), Posed(0.14, 0.095), radius = 0.042, flick = 0.0, wave = 1.0),
    TailRing(Posed(-0.115, -0.27), Posed(0.21, 0.1), radius = 0.043, flick = 0.05, wave = 1.3),
    TailRing(Posed(-0.15, -0.33), Posed(0.265, 0.095), radius = 0.032, flick = 0.09, wave = 1.1),
    TailRing(Posed(-0.185, -0.37), Posed(0.255, 0.085), radius = 0.0, flick = 0.1, wave = 0.7),
)

private val HEAD_FORWARD = Posed(0.052, 0.138)
private val HEAD_UP = Posed(0.2, 0.102)
private val HEAD_SIZE = BallSize(0.036, 0.026, 0.028)

/** From the middle of the head. */
private val MUZZLE_FROM_HEAD = Offset(forward = 0.03, side = 0.0, up = -0.009)
private val MUZZLE_SIZE = BallSize(0.013, 0.012, 0.011)
private val EYE_FROM_HEAD = Offset(forward = 0.012, side = 0.023, up = 0.007)
private val EYE_SIZE = BallSize(0.006, 0.005, 0.007)
private val EAR_ROOT = Offset(forward = -0.012, side = 0.014, up = 0.018)
private val EAR_TIP = Offset(forward = -0.018, side = 0.02, up = 0.052)

/** At the root and tip. */
private val EAR_WIDTHS = listOf(0.01, 0.0)
private val EAR_THICKNESSES = listOf(0.007, 0.0)

private val HIP_FORWARD = Posed(-0.045, -0.055)
private val HIP_UP = Posed(0.05, 0.06)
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

private val SHOULDER_FORWARD = Posed(0.02, 0.08)
private val SHOULDER_UP = Posed(0.14, 0.055)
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

/**
 * One squirrel's triangles. [running] is 0 sitting and 1 at a full run, and [bound] is how far it is through a bound,
 * from 0 to 1.
 */
private class SquirrelShape(
    private val mesh: Mesh,
    private val frame: BodyFrame,
    private val running: Double,
    private val bound: Double,
) {
    /** -1 gathered up, 1 stretched out. */
    private val stretch = -cos(bound * TURN_RADIANS)
    private val lift = running * BOUND_HEIGHT * sin(bound * TURN_RADIANS / 2)
    private val pitch = running * BOUND_PITCH * sin(bound * TURN_RADIANS)
    private val reach = STRETCH_REACH * stretch

    private fun at(posed: Posed): Double = lerp(posed.sitting, posed.running, running)

    /** As [at], for a part that reaches further while running when the body stretches out. */
    private fun at(posed: Posed, stretches: Int): Double =
        lerp(posed.sitting, posed.running + stretches * reach, running)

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
        val nibble = restlessness * nibbleAt(clock)
        addTrunk()
        addHead(nibble)
        addTail(flick = restlessness * flickAt(clock))
        for (side in listOf(-1, 1)) {
            addHindLeg(side)
            addFrontLeg(side, nibble)
        }
    }

    /** How far up the head and paws are. */
    private fun nibbleAt(clock: Double): Double =
        if (sin(clock * NIBBLING_BURST_RATE) > NIBBLES_ABOVE) NIBBLE_HEIGHT * sin(clock * NIBBLING_RATE) else 0.0

    /** A short flick of the tail now and then: 0 at rest, up to 1. */
    private fun flickAt(clock: Double): Double {
        val into = clock.mod(FLICK_EVERY_SECONDS)
        return if (into < FLICK_LASTS_SECONDS) sin(into / FLICK_LASTS_SECONDS * TURN_RADIANS / 2) else 0.0
    }

    private fun addBall(centre: Point, size: BallSize, colour: Colour) =
        mesh.ball(frame, centre, size.forward, size.side, size.up, colour)

    private fun addTrunk() {
        val line = TRUNK.map { ring ->
            val up = Posed(ring.up.sitting, ring.up.running + ring.rise * stretch)
            body(at(ring.forward, ring.stretches), 0.0, at(up))
        }
        mesh.tube(frame, line, TRUNK.map { it.wide }, TRUNK.map { it.tall }, BODY_SIDES, BACK_COLOUR, BELLY_COLOUR)
    }

    private fun addHead(nibble: Double) {
        val forward = at(HEAD_FORWARD, stretches = 1)
        val up = at(Posed(HEAD_UP.sitting + nibble, HEAD_UP.running))
        fun fromHead(offset: Offset, side: Int = 1) =
            body(forward + offset.forward, side * offset.side, up + offset.up)
        addBall(body(forward, 0.0, up), HEAD_SIZE, BACK_COLOUR)
        addBall(fromHead(MUZZLE_FROM_HEAD), MUZZLE_SIZE, BELLY_COLOUR)
        for (side in listOf(-1, 1)) {
            addBall(fromHead(EYE_FROM_HEAD, side), EYE_SIZE, EYE_COLOUR)
            val ear = listOf(fromHead(EAR_ROOT, side), fromHead(EAR_TIP, side))
            mesh.tube(frame, ear, EAR_WIDTHS, EAR_THICKNESSES, EAR_SIDES, BACK_COLOUR)
        }
    }

    private fun addTail(flick: Double) {
        val wave = running * TAIL_WAVE_HEIGHT * sin(bound * TURN_RADIANS - TAIL_WAVE_LAG)
        val line = TAIL.map { ring ->
            val forward = Posed(ring.forward.sitting + ring.flick * flick, ring.forward.running)
            val up = Posed(ring.up.sitting, ring.up.running + ring.wave * wave)
            body(at(forward, stretches = -1), 0.0, at(up))
        }
        val radii = TAIL.map { it.radius }
        mesh.tube(frame, line, radii, radii, BODY_SIDES, TAIL_COLOUR)
    }

    private fun addHindLeg(side: Int) {
        val paw = HIND_PAW_UNDER - HIND_PAW_SWING * stretch
        val pawLift = running * HIND_PAW_LIFT * (1 + stretch)
        val toeReach = TOE_REACH * if (stretch < 0) 1.0 else TOE_TRAILING_SHARE
        val line = listOf(
            body(at(HIP_FORWARD, stretches = -1), side * HIP_OUT, at(HIP_UP)),
            leg(at(Posed(KNEE_SITTING_FORWARD, paw + KNEE_AHEAD_OF_PAW)), side * KNEE_OUT, KNEE_UP),
            leg(at(Posed(HEEL_SITTING_FORWARD, paw)), side * HIND_PAW_OUT, HEEL_UP + pawLift),
            leg(at(Posed(TOE_SITTING_FORWARD, paw + toeReach)), side * HIND_PAW_OUT, TOE_UP + pawLift),
        )
        mesh.limb(frame, line, HIND_LEG_RADII, BACK_COLOUR)
    }

    private fun addFrontLeg(side: Int, nibble: Double) {
        val swing = FRONT_PAW_SWING * stretch
        val liftSwing = FRONT_PAW_LIFT_SWING * stretch
        val sittingElbow = body(SITTING_ELBOW.forward, side * SITTING_ELBOW.side, SITTING_ELBOW.up)
        val sittingPaw = body(SITTING_PAW.forward, side * SITTING_PAW.side, SITTING_PAW.up + nibble)
        val runningElbow = leg(RUNNING_ELBOW_FORWARD + swing, side * FRONT_LEG_OUT, RUNNING_ELBOW_UP + liftSwing)
        val runningPaw = leg(RUNNING_PAW_FORWARD + swing, side * FRONT_LEG_OUT, RUNNING_PAW_UP + liftSwing)
        val line = listOf(
            body(at(SHOULDER_FORWARD, stretches = 1), side * FRONT_LEG_OUT, at(SHOULDER_UP)),
            sittingElbow + (runningElbow - sittingElbow) * running,
            sittingPaw + (runningPaw - sittingPaw) * running,
        )
        mesh.limb(frame, line, FRONT_LEG_RADII, BACK_COLOUR)
    }
}

/** Usually null. */
internal fun World.squirrelIn(strip: Int, detail: Detail, cover: GroundCover): Squirrel? {
    val random = SeededRandom((hashNoise(strip, SQUIRREL_SEED_ROW, seed) * SEED_RANGE).toInt())
    if (random.nextFraction() >= chanceOf(PathAnimalKind.SQUIRREL, strip) / SHARE_WITH_AN_ESCAPE) return null
    val facing = random.nextFraction() * TURN_RADIANS
    val clockOffset = random.nextFraction() * MOST_CLOCK_OFFSET_SECONDS
    val escape = squirrelEscapeFrom(strip, obstaclesAround(strip, detail, cover), random) ?: return null
    val dash = dashAlong(escape.route, strip, facing, SQUIRREL_METRES_PER_SECOND)
    val metres = escape.route.zipWithNext().sumOf { (from, to) -> hypot(to.x - from.x, to.z - from.z) }
    return Squirrel(
        dash,
        escape.leavesWithin,
        goneAfterSeconds = secondsToRun(metres, SQUIRREL_METRES_PER_SECOND),
        clockOffset,
        shadowColours(strip, dash.poseAt(null).footing.at),
    )
}

/** Shares of a trunk's radius: how much its few uneven sides surely cover, and how near its middle to run. */
private const val TRUNK_COVERS_SHARE = 0.63
private const val TRUNK_CLEARANCE_SHARE = 1.2

/** Taller than any line of sight to the ground. */
private const val TREE_HEIGHT_METRES = 9.0

/** For each unit of a tree's size. */
private const val PINE_BRANCH_REACH = 2.2
private const val BIRCH_BRANCH_REACH = 1.9
private const val BROADLEAF_BRANCH_REACH = 2.8

/** The lowest that any tree of the kind has them. */
private const val LOWEST_PINE_BRANCH_METRES = 0.8
private const val LOWEST_BIRCH_BRANCH_METRES = 2.4
private const val LOWEST_BROADLEAF_BRANCH_METRES = 2.9

/** Shares of a rock's or shrub's size. */
private const val ROCK_COVERS_SHARE = 0.78
private const val ROCK_HEIGHT_SHARE = 0.78
private const val SHRUB_COVERS_SHARE = 0.82
private const val SHRUB_HEIGHT_SHARE = 1.15
private const val LOW_COVER_CLEARANCE_SHARE = 1.35
private const val LEAST_HIDING_SIZE = 0.5

private const val TUFT_HALF_WIDTH = 0.13

/** A log is a row of these, close enough together to leave no gap. */
private const val LOG_PIECES_EACH_WAY = 6
private const val LOG_PIECE_HALF_WIDTH = 0.24
private const val LOG_CLEARANCE = 0.4
private const val LOG_HEIGHT = 0.42

/** Everything on this strip, whose [cover] is given, and those either side. Positions are as in this strip's mesh. */
private fun World.obstaclesAround(strip: Int, detail: Detail, cover: GroundCover): List<Obstacle> =
    (strip - 1..strip + 1).flatMap { near ->
        // Only building a strip again tells what lies on it. This happens for few strips.
        val nearCover = if (near == strip) cover else addScenery(near, detail, into = Mesh())
        val fromStripStart = Point(0.0, 0.0, (near - strip) * STRIP_METRES)
        val fromWalkStart = Point(0.0, 0.0, strip * STRIP_METRES)
        treesIn(near, detail).map { asObstacle(it, it.position - fromWalkStart) } +
            nearCover.low.map { asObstacle(it, it.position + fromStripStart) } +
            nearCover.log?.let { asObstacles(it, fromStripStart) }.orEmpty()
    }

private fun asObstacle(tree: Tree, position: Point): Obstacle {
    val radius = tree.trunkRadius
    return Obstacle(
        position,
        halfWidth = radius * TRUNK_COVERS_SHARE,
        clearance = radius * TRUNK_CLEARANCE_SHARE,
        height = TREE_HEIGHT_METRES,
        canHideASquirrel = true,
        branches = when (tree.kind) {
            TreeKind.PINE -> Branches(PINE_BRANCH_REACH * tree.size, LOWEST_PINE_BRANCH_METRES)
            TreeKind.BIRCH -> Branches(BIRCH_BRANCH_REACH * tree.size, LOWEST_BIRCH_BRANCH_METRES)
            TreeKind.BROADLEAF -> Branches(BROADLEAF_BRANCH_REACH * tree.size, LOWEST_BROADLEAF_BRANCH_METRES)
            // No squirrel lives where these grow, except where two biomes meet.
            TreeKind.ACACIA, TreeKind.CACTUS -> null
        },
    )
}

private fun asObstacle(cover: LowCover, position: Point): Obstacle {
    val size = cover.size
    fun solid(coversShare: Double, heightShare: Double) = Obstacle(
        position,
        halfWidth = size * coversShare,
        clearance = size * LOW_COVER_CLEARANCE_SHARE,
        height = size * heightShare,
        canHideASquirrel = size >= LEAST_HIDING_SIZE,
    )
    return when (cover.kind) {
        LowCover.Kind.ROCK -> solid(ROCK_COVERS_SHARE, ROCK_HEIGHT_SHARE)
        LowCover.Kind.SHRUB -> solid(SHRUB_COVERS_SHARE, SHRUB_HEIGHT_SHARE)
        LowCover.Kind.TUFT ->
            Obstacle(position, TUFT_HALF_WIDTH, clearance = 0.0, height = size, canHideASquirrel = false)
    }
}

private fun asObstacles(log: FallenLog, fromStripStart: Point): List<Obstacle> =
    (-LOG_PIECES_EACH_WAY..LOG_PIECES_EACH_WAY).map { piece ->
        val top = log.topMiddle + log.toFarEnd * (piece.toDouble() / LOG_PIECES_EACH_WAY) + fromStripStart
        Obstacle(
            Point(top.x, top.y - LOG_HEIGHT, top.z),
            LOG_PIECE_HALF_WIDTH,
            LOG_CLEARANCE,
            LOG_HEIGHT,
            canHideASquirrel = false,
        )
    }
