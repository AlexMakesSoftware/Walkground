package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sin

/** Of the way from the middle of the log to either end. */
private const val MOST_ALONG_LOG = 0.7

/** From the middle of the path, for a bird on the ground. */
private const val NEAREST_PERCH_METRES = 0.5
private const val FURTHEST_PERCH_METRES = 3.0

/** The chance of a bird going in a tree, when its strip has a suitable one. */
private const val TREE_CHANCE = 0.5

/** From the middle of the path to the trunk. */
private const val FURTHEST_TRUNK_METRES = 7.0

/** How long after leaving a bird has stopped swaying with the leaves it was on. */
private const val STOPS_SWAYING_SECONDS = 0.5

private const val FLYING_METRES_PER_SECOND = 6.0
private const val CLIMB_VARIES_DEGREES = 2.5
private const val TURN_FROM_AHEAD_DEGREES = 35.0
private const val TURN_VARIES_DEGREES = 15.0

/** How long it takes to get up to speed, and the little hop as it takes off. */
private const val GETS_UP_TO_SPEED_SECONDS = 0.35
private const val HOP_METRES = 0.35
private const val HOP_SECONDS = 0.15
private const val TURNS_SECONDS = 0.25
private const val TIPS_SECONDS = 0.3
private const val OPENS_WINGS_SECONDS = 0.12

private const val WINGBEATS_PER_SECOND = 5

private const val PERCHED_PITCH = 0.45
private const val FLYING_PITCH_SHARE = 0.6

/** A bird's colours, and its tail's length compared with a robin's. */
enum class Plumage(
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

/** Somewhere on a tree that a bird can sit, positioned as in the strip's mesh. [sway] is the shader's multiplier. */
class TreePerch(val at: Point, val sway: Double)

/** The kinds of place a bird waits, and what depends on it. */
enum class PerchKind(
    val lengthMetres: Double,
    val leavesWithinMetres: Double,
    val screenEdgesCheckedWithinMetres: Double,
    val leavesNearTopOfScreen: Boolean,
    val climbDegrees: Double,
) {
    /** A log or the ground. */
    LOW(0.4, 10.0, 20.0, false, 32.5),
    TREE(0.5, 18.0, 30.0, true, 15.0),
}

/**
 * Where a bird is and how it holds itself. [wingsOpen] is 0 with them folded and 1 with them out. The angles are in
 * radians, and [wingbeat] grows by a whole turn with each beat. [sway] is how much it moves with the wind.
 */
data class BirdPose(
    val at: Point,
    val heading: Double,
    val pitch: Double,
    val wingsOpen: Double,
    val wingbeat: Double,
    val sway: Double,
)

/**
 * A bird perched in a tree or on a log, or standing on the ground. Its flight is settled before it leaves. Headings and
 * the climb are in radians, a heading of 0 being straight along the walk.
 */
class Bird(
    override val waitsAt: Point,
    private val facing: Double,
    val plumage: Plumage,
    private val flightHeading: Double,
    private val climb: Double,
    private val metresPerSecond: Double = FLYING_METRES_PER_SECOND,
    private val wingbeatsPerSecond: Int = WINGBEATS_PER_SECOND,
    val perchKind: PerchKind = PerchKind.LOW,
    private val sway: Double = 0.0,
) : Animal {
    override val leavesWithin: Double get() = perchKind.leavesWithinMetres

    override val screenEdgesCheckedWithin: Double get() = perchKind.screenEdgesCheckedWithinMetres

    override val leavesNearTopOfScreen: Boolean get() = perchKind.leavesNearTopOfScreen

    fun poseAt(moment: AnimalMoment): BirdPose = moment.secondsSinceLeaving?.let(::flyingPose) ?: perchedPose()

    private fun perchedPose() =
        BirdPose(waitsAt, facing, PERCHED_PITCH, wingsOpen = 0.0, wingbeat = 0.0, sway = sway)

    private fun flyingPose(seconds: Double): BirdPose {
        val gone = metresCovered(seconds, metresPerSecond, GETS_UP_TO_SPEED_SECONDS)
        val up = gone * sin(climb) + HOP_METRES * (1 - exp(-seconds / HOP_SECONDS))
        val flat = gone * cos(climb)
        val turn = shortestTurn(facing, flightHeading)
        return BirdPose(
            at = waitsAt + Point(sin(flightHeading) * flat, up, cos(flightHeading) * flat),
            heading = facing + turn * smoothStep(0.0, TURNS_SECONDS, seconds),
            pitch = lerp(PERCHED_PITCH, climb * FLYING_PITCH_SHARE, smoothStep(0.0, TIPS_SECONDS, seconds)),
            wingsOpen = smoothStep(0.0, OPENS_WINGS_SECONDS, seconds),
            wingbeat = seconds * TURN_RADIANS * wingbeatsPerSecond,
            sway = sway * (1 - smoothStep(0.0, STOPS_SWAYING_SECONDS, seconds)),
        )
    }
}

internal fun World.createBird(
    strip: Int,
    trees: List<Tree>,
    treePerches: Map<Tree, List<TreePerch>>,
    cover: GroundCover,
    random: Randomiser,
    treeChance: Double = TREE_CHANCE,
): Bird {
    val treePerch = pickTreePerch(trees, treePerches, random, treeChance)
    val perchKind = if (treePerch != null) PerchKind.TREE else PerchKind.LOW
    val perch = treePerch?.at
        ?: cover.log?.let { it.topMiddle + it.toFarEnd * nextEitherWay(random, MOST_ALONG_LOG) }
        ?: pickGroundPerch(strip, random)
    val facing = random.nextFraction() * TURN_RADIANS
    val plumage = Plumage.entries[(random.nextFraction() * Plumage.entries.size).toInt()]
    val turn = Math.toRadians(TURN_FROM_AHEAD_DEGREES + nextEitherWay(random, TURN_VARIES_DEGREES))
    val climb = Math.toRadians(perchKind.climbDegrees + nextEitherWay(random, CLIMB_VARIES_DEGREES))

    val distance = strip * STRIP_METRES + perch.z
    // Turning against the side it's on takes it across the path.
    val heading = pathDirection(distance) - sign(perch.x - pathCentre(distance)) * turn
    return Bird(perch, facing, plumage, heading, climb, perchKind = perchKind, sway = treePerch?.sway ?: 0.0)
}

/** A perch in one of the suitable trees, or null for a bird that waits low. */
private fun World.pickTreePerch(
    trees: List<Tree>,
    treePerches: Map<Tree, List<TreePerch>>,
    random: Randomiser,
    treeChance: Double,
): TreePerch? {
    val suitable = trees.filter {
        it.kind != TreeKind.CACTUS &&
            abs(it.position.x - pathCentre(it.position.z)) <= FURTHEST_TRUNK_METRES &&
            !treePerches[it].isNullOrEmpty()
    }
    // Only rolls when there's a choice to make, so strips without suitable trees keep the birds they had.
    if (suitable.isEmpty() || random.nextFraction() >= treeChance) return null
    val perches = treePerches.getValue(suitable[(random.nextFraction() * suitable.size).toInt()])
    return perches[(random.nextFraction() * perches.size).toInt()]
}

/** Somewhere on the ground beside the path, as in the strip's mesh. */
private fun World.pickGroundPerch(strip: Int, random: Randomiser): Point {
    val along = random.nextFraction() * STRIP_METRES
    val side = random.nextSide()
    val fromPath = lerp(NEAREST_PERCH_METRES, FURTHEST_PERCH_METRES, random.nextFraction())
    val distance = strip * STRIP_METRES + along
    val x = pathCentre(distance) + side * fromPath
    return Point(x, drawnGroundHeight(x, distance), along)
}

/** A random value from -[most] to [most]. */
private fun nextEitherWay(random: Randomiser, most: Double): Double = (random.nextFraction() * 2 - 1) * most
