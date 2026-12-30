package io.github.alexmakessoftware.walkground.world

internal const val LIZARD_SEED_ROW = 16

private const val METRES_PER_SECOND = 2.5
private const val STRIDES_PER_SECOND = 4.5
private const val ZIGZAG_DEGREES = 0.0

// Amounts of a push-up, from 0 at rest to 1 at its highest.
private const val FRONT_DOWN = 0.0
private const val FRONT_RAISED = 1.0

private const val PUSH_UPS_IN_A_ROW = 4
private const val PUSHES_UP_SECONDS = 0.225
private const val GOES_DOWN_SECONDS = 0.225
private const val BETWEEN_PUSH_UPS_SECONDS = 0.45
private const val RESTS_SECONDS = 4.25

private val PUSH_UPS = AnimationCycle(
    listOf(
        Move(FRONT_RAISED, PUSHES_UP_SECONDS),
        Move(FRONT_DOWN, GOES_DOWN_SECONDS),
        Pause(BETWEEN_PUSH_UPS_SECONDS),
    ).repeated(PUSH_UPS_IN_A_ROW) + Pause(RESTS_SECONDS),
)

enum class Skin(val back: Colour, val belly: Colour, val tail: Colour) {
    GREEN(colourOf(0x5F7A3C), colourOf(0xC9C48A), colourOf(0x6F7F45)),
    DARK_BROWN(colourOf(0x6A4A33), colourOf(0xC7A77C), colourOf(0x7D5A3E)),
    TEAL(colourOf(0x2F7F7C), colourOf(0xD6CF9F), colourOf(0x8A7A4A)),
}

/**
 * Where a lizard is and how it holds itself. [wave] is how far the wave along its body has got, in radians. While it
 * waits, [pushUp] is how far its front is raised, from 0 to 1.
 */
data class LizardPose(val dash: DashPose, val wave: Double, val pushUp: Double)

/** A lizard that waits on or beside the path, then scuttles away. */
class Lizard internal constructor(
    internal val dash: Dash,
    val skin: Skin,
    private val pushUps: AnimationCycle,
    private val clockOffsetSeconds: Double,
    val shadowColours: ShadowColours,
    private val stridesPerSecond: Double = STRIDES_PER_SECOND,
) : PathAnimal {
    override val waitsAt: Point = dash.waitsAt

    override val leavesWithin: Double get() = STARTLE_PROXIMITY_METERS

    fun poseAt(moment: AnimalMoment): LizardPose {
        val dashPose = dash.poseAt(moment.secondsSinceLeaving)
        val restlessness = moment.restlessness(dashPose.running)
        return LizardPose(
            dashPose,
            wave = dash.stridePhase(dashPose.metresRun, stridesPerSecond) * TURN_RADIANS,
            pushUp = restlessness * pushUps.amount(moment.seconds + clockOffsetSeconds),
        )
    }
}

/** Usually null. */
internal fun World.spawnLizard(
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    random: Randomiser = randomiserFor(strip, LIZARD_SEED_ROW),
): Lizard? {
    if (random.nextFraction() >= chanceOf(PathAnimalKind.LIZARD, strip)) return null
    return createLizard(strip, detail, trees, random)
}

internal fun World.createLizard(
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    random: Randomiser,
    metresPerSecond: Double = METRES_PER_SECOND,
): Lizard {
    val skin = Skin.entries[(random.nextFraction() * Skin.entries.size).toInt()]
    val clockOffset = random.nextClockOffsetSeconds()
    val dash = dashAcrossPath(strip, detail, trees, random, metresPerSecond, ZIGZAG_DEGREES)
    return Lizard(dash, skin, PUSH_UPS, clockOffset, shadowColours(strip, dash.waitsAt))
}
