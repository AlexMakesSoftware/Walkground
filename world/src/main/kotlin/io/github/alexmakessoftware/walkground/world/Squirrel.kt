package io.github.alexmakessoftware.walkground.world

import kotlin.math.hypot
import kotlin.math.sin

private const val SQUIRREL_SEED_ROW = 14

/** How many strips have somewhere to escape to, as a plain fraction. The chance is raised to make up for the rest. */
private const val SHARE_WITH_AN_ESCAPE = 0.8

internal const val SQUIRREL_METRES_PER_SECOND = 4.5
private const val BOUNDS_PER_SECOND = 5.0

/** Waiting animals start their small movements at different times. */
private const val MOST_CLOCK_OFFSET_SECONDS = 50.0

/** Quick little nods while it eats, in bursts. */
private const val NIBBLING_RATE = 17.0
private const val NIBBLING_BURST_RATE = 1.3
private const val NIBBLES_ABOVE = -0.2

private const val FLICK_EVERY_SECONDS = 2.3
private const val FLICK_LASTS_SECONDS = 0.45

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
    private val clockOffsetSeconds: Double,
    val shadowColours: ShadowColours,
    private val boundsPerSecond: Double = BOUNDS_PER_SECOND,
) : PathAnimal {
    override val waitsAt: Point = dash.poseAt(null).footing.at
    override val leavesWithin = SQUIRREL_LEAVES_WITHIN_METRES

    fun poseAt(moment: AnimalMoment): SquirrelPose {
        val dashPose = dash.poseAt(moment.secondsSinceLeaving)
        val clock = moment.seconds + clockOffsetSeconds
        val restlessness = (1 - dashPose.running) * moment.restlessness()
        return SquirrelPose(
            dashPose,
            bound = dashPose.metresRun / (dash.metresPerSecond / boundsPerSecond) % 1.0,
            nibble = restlessness * nibbleAt(clock),
            flick = restlessness * flickAt(clock),
            hidingLine = if (moment.secondsSinceLeaving == null) null else HidingLine(moment.eye, tree, waitsAt),
        )
    }

    /** How far up the head and paws are, from -1 to 1. */
    private fun nibbleAt(clock: Double): Double =
        if (sin(clock * NIBBLING_BURST_RATE) > NIBBLES_ABOVE) sin(clock * NIBBLING_RATE) else 0.0

    /** A short flick of the tail now and then: 0 at rest, up to 1. */
    private fun flickAt(clock: Double): Double {
        val into = clock.mod(FLICK_EVERY_SECONDS)
        return if (into < FLICK_LASTS_SECONDS) sin(into / FLICK_LASTS_SECONDS * TURN_RADIANS / 2) else 0.0
    }
}

/** Usually null. */
internal fun World.spawnSquirrel(
    strip: Int,
    trees: List<Tree>,
    cover: GroundCover,
    random: Randomiser = SeededRandom((hashNoise(strip, SQUIRREL_SEED_ROW, seed) * SEED_RANGE).toInt()),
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
    val clockOffset = random.nextFraction() * MOST_CLOCK_OFFSET_SECONDS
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
        clockOffset,
        shadowColours(strip, dash.poseAt(null).footing.at),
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
