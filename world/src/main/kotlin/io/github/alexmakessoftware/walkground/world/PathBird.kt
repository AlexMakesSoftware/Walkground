package io.github.alexmakessoftware.walkground.world

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sin

private const val BIRD_SEED_ROW = 13

/** Of the way from the middle of the log to either end. */
private const val MOST_ALONG_LOG = 0.7

/** From the middle of the path, for a bird on the ground. */
private const val NEAREST_PERCH_METRES = 0.5
private const val FURTHEST_PERCH_METRES = 3.0

private const val LEAVES_WITHIN_METRES = 10.0

private const val FLYING_METRES_PER_SECOND = 6.0
private const val CLIMB_DEGREES = 32.5
private const val CLIMB_VARIES_DEGREES = 2.5
private const val TURN_FROM_AHEAD_DEGREES = 35.0
private const val TURN_VARIES_DEGREES = 15.0

/** The path's direction is taken between this far behind and this far ahead. */
private const val PATH_DIRECTION_METRES = 2.0

/** How long it takes to get up to speed, and the little hop as it takes off. */
private const val GATHERS_SECONDS = 0.35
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

/**
 * Where a bird is and how it holds itself. [wingsOpen] is 0 with them folded and 1 with them out. The angles are in
 * radians, and [wingbeat] grows by a whole turn with each beat.
 */
data class BirdPose(
    val at: Point,
    val heading: Double,
    val pitch: Double,
    val wingsOpen: Double,
    val wingbeat: Double,
)

/**
 * A bird perched on a log or standing on the ground. Its flight is settled before it leaves. Headings and the climb are
 * in radians, a heading of 0 being straight along the walk.
 */
class PathBird(
    override val waitsAt: Point,
    private val facing: Double,
    val plumage: Plumage,
    private val flightHeading: Double,
    private val climb: Double,
    private val metresPerSecond: Double = FLYING_METRES_PER_SECOND,
    private val wingbeatsPerSecond: Int = WINGBEATS_PER_SECOND,
) : PathAnimal {
    override val leavesWithin: Double get() = LEAVES_WITHIN_METRES

    fun poseAt(moment: AnimalMoment): BirdPose = moment.secondsSinceLeaving?.let(::flying) ?: perched()

    private fun perched() = BirdPose(waitsAt, facing, PERCHED_PITCH, wingsOpen = 0.0, wingbeat = 0.0)

    private fun flying(seconds: Double): BirdPose {
        val gone = metresPerSecond *
            (seconds - GATHERS_SECONDS * (1 - exp(-seconds / GATHERS_SECONDS)))
        val up = gone * sin(climb) + HOP_METRES * (1 - exp(-seconds / HOP_SECONDS))
        val flat = gone * cos(climb)
        var turn = (flightHeading - facing) % TURN_RADIANS
        if (turn > TURN_RADIANS / 2) turn -= TURN_RADIANS
        if (turn < -TURN_RADIANS / 2) turn += TURN_RADIANS
        return BirdPose(
            at = waitsAt + Point(sin(flightHeading) * flat, up, cos(flightHeading) * flat),
            heading = facing + turn * smoothStep(0.0, TURNS_SECONDS, seconds),
            pitch = lerp(PERCHED_PITCH, climb * FLYING_PITCH_SHARE, smoothStep(0.0, TIPS_SECONDS, seconds)),
            wingsOpen = smoothStep(0.0, OPENS_WINGS_SECONDS, seconds),
            wingbeat = seconds * TURN_RADIANS * wingbeatsPerSecond,
        )
    }
}

/** Usually null. */
internal fun World.spawnBird(
    strip: Int,
    cover: GroundCover,
    random: Randomiser = SeededRandom((hashNoise(strip, BIRD_SEED_ROW, seed) * SEED_RANGE).toInt()),
): PathBird? {
    if (random.nextFraction() >= chanceOf(PathAnimalKind.PATH_BIRD, strip)) return null
    return createBird(strip, cover, random)
}

internal fun World.createBird(strip: Int, cover: GroundCover, random: Randomiser): PathBird {
    val perch = cover.log?.let { it.topMiddle + it.toFarEnd * eitherWay(random, MOST_ALONG_LOG) }
        ?: groundPerch(strip, random)
    val facing = random.nextFraction() * TURN_RADIANS
    val plumage = Plumage.entries[(random.nextFraction() * Plumage.entries.size).toInt()]
    val turn = Math.toRadians(TURN_FROM_AHEAD_DEGREES + eitherWay(random, TURN_VARIES_DEGREES))
    val climb = Math.toRadians(CLIMB_DEGREES + eitherWay(random, CLIMB_VARIES_DEGREES))

    val distance = strip * STRIP_METRES + perch.z
    val pathDirection = atan2(
        pathCentre(distance + PATH_DIRECTION_METRES) - pathCentre(distance - PATH_DIRECTION_METRES),
        2 * PATH_DIRECTION_METRES,
    )
    // Turning against the side it's on takes it across the path.
    val heading = pathDirection - sign(perch.x - pathCentre(distance)) * turn
    return PathBird(perch, facing, plumage, heading, climb)
}

/** Somewhere on the ground beside the path, as in the strip's mesh. */
private fun World.groundPerch(strip: Int, random: Randomiser): Point {
    val along = random.nextFraction() * STRIP_METRES
    val side = random.nextSide()
    val fromPath = lerp(NEAREST_PERCH_METRES, FURTHEST_PERCH_METRES, random.nextFraction())
    val distance = strip * STRIP_METRES + along
    val x = pathCentre(distance) + side * fromPath
    return Point(x, drawnGroundHeight(x, distance), along)
}

/** A random value from -[most] to [most]. */
private fun eitherWay(random: Randomiser, most: Double): Double = (random.nextFraction() * 2 - 1) * most
