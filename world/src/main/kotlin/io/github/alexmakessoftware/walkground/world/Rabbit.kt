package io.github.alexmakessoftware.walkground.world

internal const val RABBIT_SEED_ROW = 15

private const val METRES_PER_SECOND = 6.0
private const val BOUNDS_PER_SECOND = 4.5
private const val ZIGZAG_DEGREES = 25.0

// Amounts of each movement, from 0 at rest to 1 at its furthest.
private const val HEAD_UP = 0.0
private const val HEAD_DOWN = 1.0
private const val EAR_AT_REST = 0.0
private const val EAR_FLICKED = 1.0

private const val LOWERS_HEAD_SECONDS = 0.8
private const val KEEPS_HEAD_DOWN_SECONDS = 2.3
private const val RAISES_HEAD_SECONDS = 0.8
private const val KEEPS_HEAD_UP_SECONDS = 3.1

private val NIBBLING = AnimationCycle(
    listOf(
        Move(HEAD_DOWN, LOWERS_HEAD_SECONDS),
        Pause(KEEPS_HEAD_DOWN_SECONDS),
        Move(HEAD_UP, RAISES_HEAD_SECONDS),
        Pause(KEEPS_HEAD_UP_SECONDS),
    ),
)

private const val FLICKS_EAR_OUT_SECONDS = 0.175
private const val FLICKS_EAR_BACK_SECONDS = 0.175
private const val RESTS_EAR_SECONDS = 2.75

private val EAR_TWITCH = AnimationCycle(
    listOf(
        Move(EAR_FLICKED, FLICKS_EAR_OUT_SECONDS),
        Move(EAR_AT_REST, FLICKS_EAR_BACK_SECONDS),
        Pause(RESTS_EAR_SECONDS),
    ),
)

/** One ear twitches this long before the time it's given, and the other this long after. */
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
    private val nibbling: AnimationCycle,
    private val earTwitch: AnimationCycle,
    private val clockOffsetSeconds: Double,
    val shadowColours: ShadowColours,
) : PathAnimal {
    override val waitsAt: Point = dash.waitsAt

    override val leavesWithin: Double get() = STARTLE_PROXIMITY_METERS

    fun poseAt(moment: AnimalMoment): RabbitPose {
        val dashPose = dash.poseAt(moment.secondsSinceLeaving)
        val clockSeconds = moment.seconds + clockOffsetSeconds
        val restlessness = moment.restlessness(dashPose.running)
        return RabbitPose(
            dashPose,
            bound = dash.stridePhase(dashPose.metresRun, BOUNDS_PER_SECOND),
            nibbling = restlessness * nibbling.amount(clockSeconds),
            leftEarTwitch = restlessness * earTwitch.amount(clockSeconds + TWITCH_APART_SECONDS),
            rightEarTwitch = restlessness * earTwitch.amount(clockSeconds - TWITCH_APART_SECONDS),
        )
    }
}

/** Usually null. */
internal fun World.spawnRabbit(
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    random: Randomiser = randomiserFor(strip, RABBIT_SEED_ROW),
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
    val clockOffset = random.nextClockOffsetSeconds()
    val dash = dashAcrossPath(strip, detail, trees, random, metresPerSecond, ZIGZAG_DEGREES)
    return Rabbit(dash, coat, NIBBLING, EAR_TWITCH, clockOffset, shadowColours(strip, dash.waitsAt))
}
