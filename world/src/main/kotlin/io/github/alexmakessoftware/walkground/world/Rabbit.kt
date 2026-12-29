package io.github.alexmakessoftware.walkground.world

import kotlin.math.sin

private const val RABBIT_SEED_ROW = 15

private const val METRES_PER_SECOND = 6.0
private const val BOUNDS_PER_SECOND = 4.5
private const val ZIGZAG_DEGREES = 25.0

/** Waiting animals start their small movements at different times. */
private const val MOST_CLOCK_OFFSET_SECONDS = 50.0

private const val NIBBLING_RATE = 0.9
private const val NIBBLES_FROM = -0.2
private const val NIBBLES_FULLY = 0.5

private const val TWITCH_EVERY_SECONDS = 3.1
private const val TWITCH_LASTS_SECONDS = 0.35
private const val TWITCH_APART_SECONDS = 0.7

enum class Coat(val back: Colour, val belly: Colour, val tail: Colour) {
    BROWN(colourOf(0x8A6D4E), colourOf(0xD9CBB4), colourOf(0xF4F1EA)),
    GREY_BROWN(colourOf(0x7A6E61), colourOf(0xD2C8BA), colourOf(0xF4F1EA)),
}

/**
 * Where a rabbit is and how it holds itself. [bound] is how far it is through a bound, from 0 to 1. While it waits,
 * [nibbling] is how far its head is down and the twitches are how far each ear is flicked out, all from 0 to 1.
 */
data class RabbitPose(
    val dash: DashPose,
    val bound: Double,
    val nibbling: Double,
    val leftEarTwitch: Double,
    val rightEarTwitch: Double,
)

/** A rabbit that waits on or beside the path, then bounds away. */
class Rabbit internal constructor(
    internal val dash: Dash,
    val coat: Coat,
    private val clockOffsetSeconds: Double,
    val shadowColours: ShadowColours,
    private val boundsPerSecond: Double = BOUNDS_PER_SECOND,
) : PathAnimal {
    override val waitsAt: Point = dash.poseAt(null).footing.at

    override val leavesWithin: Double get() = STARTLE_PROXIMITY_METERS

    fun poseAt(moment: AnimalMoment): RabbitPose {
        val dashPose = dash.poseAt(moment.secondsSinceLeaving)
        val clock = moment.seconds + clockOffsetSeconds
        val restlessness = (1 - dashPose.running) * moment.restlessness()
        return RabbitPose(
            dashPose,
            bound = dashPose.metresRun / (dash.metresPerSecond / boundsPerSecond) % 1.0,
            nibbling = restlessness * smoothStep(NIBBLES_FROM, NIBBLES_FULLY, sin(clock * NIBBLING_RATE)),
            leftEarTwitch = restlessness * twitching(clock + TWITCH_APART_SECONDS),
            rightEarTwitch = restlessness * twitching(clock - TWITCH_APART_SECONDS),
        )
    }

    /** A short flick of an ear now and then: 0 at rest, up to 1. */
    private fun twitching(clock: Double): Double {
        val into = clock.mod(TWITCH_EVERY_SECONDS)
        return if (into < TWITCH_LASTS_SECONDS) sin(into / TWITCH_LASTS_SECONDS * TURN_RADIANS / 2) else 0.0
    }
}

/** Usually null. */
internal fun World.spawnRabbit(
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    random: Randomiser = SeededRandom((hashNoise(strip, RABBIT_SEED_ROW, seed) * SEED_RANGE).toInt()),
): Rabbit? {
    if (random.nextFraction() >= chanceOf(PathAnimalKind.RABBIT, strip)) return null
    return createRabbit(strip, detail, trees, random)
}

internal fun World.createRabbit(
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    random: Randomiser,
    metresPerSecond: Double = METRES_PER_SECOND,
): Rabbit {
    val coat = Coat.entries[(random.nextFraction() * Coat.entries.size).toInt()]
    val clockOffset = random.nextFraction() * MOST_CLOCK_OFFSET_SECONDS
    val dash = dashAcrossPath(strip, detail, trees, random, metresPerSecond, ZIGZAG_DEGREES)
    return Rabbit(dash, coat, clockOffset, shadowColours(strip, dash.poseAt(null).footing.at))
}
