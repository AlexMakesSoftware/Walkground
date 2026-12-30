package io.github.alexmakessoftware.walkground.world

import kotlin.math.hypot

internal const val SQUIRREL_SEED_ROW = 14

/** How many strips have somewhere to escape to, as a plain fraction. The chance is raised to make up for the rest. */
private const val SHARE_WITH_AN_ESCAPE = 0.8

internal const val SQUIRREL_METRES_PER_SECOND = 4.5
private const val BOUNDS_PER_SECOND = 5.0

// Amounts of each movement, from 0 at rest to 1, or -1 the other way, at its furthest.
private const val HEAD_LEVEL = 0.0
private const val HEAD_LIFTED = 1.0
private const val HEAD_DIPPED = -1.0
private const val TAIL_AT_REST = 0.0
private const val TAIL_FLICKED = 1.0

private const val NODS = 7
private const val LIFTS_HEAD_SECONDS = 0.185
private const val DIPS_HEAD_SECONDS = 0.185
private const val LEVELS_HEAD_SECONDS = 0.1
private const val STOPS_NIBBLING_SECONDS = 2.1

private val NIBBLING = AnimationCycle(
    listOf(Move(HEAD_LIFTED, LIFTS_HEAD_SECONDS), Move(HEAD_DIPPED, DIPS_HEAD_SECONDS)).repeated(NODS) +
        Move(HEAD_LEVEL, LEVELS_HEAD_SECONDS) +
        Pause(STOPS_NIBBLING_SECONDS),
)

private const val FLICKS_TAIL_SECONDS = 0.225
private const val RETURNS_TAIL_SECONDS = 0.225
private const val RESTS_TAIL_SECONDS = 1.85

private val TAIL_FLICK = AnimationCycle(
    listOf(
        Move(TAIL_FLICKED, FLICKS_TAIL_SECONDS),
        Move(TAIL_AT_REST, RETURNS_TAIL_SECONDS),
        Pause(RESTS_TAIL_SECONDS),
    ),
)

/**
 * Where a squirrel is and how it holds itself. [bound] is how far it is through a bound, from 0 to 1. While it waits,
 * [nibble] is how far up its head and paws are, from -1 to 1, and [flick] how far its tail is flicked, from 0 to 1.
 */
data class SquirrelPose(
    val dash: DashPose,
    val bound: Double,
    val nibble: Double,
    val flick: Double,
    /** Null while it waits. */
    val hidingLine: HidingLine?,
)

/** A red squirrel that waits near a tree, then runs and hides behind it. */
class Squirrel internal constructor(
    internal val dash: Dash,
    /** The middle of the tree it hides behind. */
    val tree: Point,
    override val goneAfterSeconds: Double,
    private val nibbling: AnimationCycle,
    private val tailFlick: AnimationCycle,
    private val clockOffsetSeconds: Double,
    val shadowColours: ShadowColours,
) : PathAnimal {
    override val waitsAt: Point = dash.waitsAt
    override val leavesWithin = SQUIRREL_LEAVES_WITHIN_METRES

    fun poseAt(moment: AnimalMoment): SquirrelPose {
        val dashPose = dash.poseAt(moment.secondsSinceLeaving)
        val clockSeconds = moment.seconds + clockOffsetSeconds
        val restlessness = moment.restlessness(dashPose.running)
        return SquirrelPose(
            dashPose,
            bound = dash.stridePhase(dashPose.metresRun, BOUNDS_PER_SECOND),
            nibble = restlessness * nibbling.amount(clockSeconds),
            flick = restlessness * tailFlick.amount(clockSeconds),
            hidingLine = if (moment.secondsSinceLeaving == null) null else HidingLine(moment.eye, tree, waitsAt),
        )
    }
}

/** Usually null. */
internal fun World.spawnSquirrel(
    strip: Int,
    trees: List<Tree>,
    cover: GroundCover,
    random: Randomiser = randomiserFor(strip, SQUIRREL_SEED_ROW),
): Squirrel? {
    if (random.nextFraction() >= chanceOf(PathAnimalKind.SQUIRREL, strip) / SHARE_WITH_AN_ESCAPE) return null
    return createSquirrel(strip, trees, cover, random)
}

/** Null when there's nowhere for it to escape to. */
internal fun World.createSquirrel(
    strip: Int,
    trees: List<Tree>,
    cover: GroundCover,
    random: Randomiser,
): Squirrel? {
    val facing = random.nextFraction() * TURN_RADIANS
    val clockOffset = random.nextClockOffsetSeconds()
    val stripStart = strip * STRIP_METRES
    val treeObstacles = trees.map { asObstacle(it, it.position - Point(0.0, 0.0, stripStart)) }
    // It can run through grass and flowers.
    val others = cover.rocks.map { asObstacle(it) } + cover.shrubs.map { asObstacle(it) } +
        cover.log?.let { asObstacles(it) }.orEmpty()
    val escape = squirrelEscapeFrom(strip, treeObstacles, others, random) ?: return null
    val dash = dashAlong(listOf(escape.start, escape.end), strip, facing, SQUIRREL_METRES_PER_SECOND)
    val metres = hypot(escape.end.x - escape.start.x, escape.end.z - escape.start.z)
    return Squirrel(
        dash,
        escape.tree,
        goneAfterSeconds = secondsToRun(metres, SQUIRREL_METRES_PER_SECOND),
        NIBBLING,
        TAIL_FLICK,
        clockOffset,
        shadowColours(strip, dash.waitsAt),
    )
}

/** Shares of a trunk's radius, or of a rock's or shrub's size: how near its middle to run. */
private const val TRUNK_CLEARANCE_SHARE = 1.2
private const val LOW_COVER_CLEARANCE_SHARE = 1.35

/** A log is a row of these, close enough together to leave no gap. */
private const val LOG_PIECES_EACH_WAY = 6
private const val LOG_CLEARANCE = 0.4

private fun asObstacle(tree: Tree, position: Point) = Obstacle(position, tree.trunkRadius * TRUNK_CLEARANCE_SHARE)

private fun asObstacle(rock: Rock) = Obstacle(rock.position, rock.size * LOW_COVER_CLEARANCE_SHARE)

private fun asObstacle(shrub: Shrub) = Obstacle(shrub.position, shrub.size * LOW_COVER_CLEARANCE_SHARE)

private fun asObstacles(log: FallenLog): List<Obstacle> =
    (-LOG_PIECES_EACH_WAY..LOG_PIECES_EACH_WAY).map { piece ->
        Obstacle(log.topMiddle + log.toFarEnd * (piece.toDouble() / LOG_PIECES_EACH_WAY), LOG_CLEARANCE)
    }
