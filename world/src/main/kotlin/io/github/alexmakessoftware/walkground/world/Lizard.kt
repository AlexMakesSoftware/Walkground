package io.github.alexmakessoftware.walkground.world

import kotlin.math.max
import kotlin.math.sin

private const val LIZARD_SEED_ROW = 16

private const val METRES_PER_SECOND = 2.5
private const val STRIDES_PER_SECOND = 4.5
private const val ZIGZAG_DEGREES = 0.0

/** Waiting animals start their small movements at different times. */
private const val MOST_CLOCK_OFFSET_SECONDS = 50.0

private const val PUSH_UP_SPELL_RATE = 0.8
private const val PUSH_UP_SPELL_ABOVE = 0.1
private const val PUSH_UP_RATE = 7.0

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
    private val clockOffsetSeconds: Double,
    val shadowColours: ShadowColours,
    private val stridesPerSecond: Double = STRIDES_PER_SECOND,
) : PathAnimal {
    override val waitsAt: Point = dash.poseAt(null).footing.at

    override val leavesWithin: Double get() = STARTLE_PROXIMITY_METERS

    fun poseAt(moment: AnimalMoment): LizardPose {
        val dashPose = dash.poseAt(moment.secondsSinceLeaving)
        val stride = dashPose.metresRun / (dash.metresPerSecond / stridesPerSecond) % 1.0
        val restlessness = (1 - dashPose.running) * moment.restlessness()
        return LizardPose(
            dashPose,
            wave = stride * TURN_RADIANS,
            pushUp = restlessness * pushUpAt(moment.seconds + clockOffsetSeconds),
        )
    }

    /** Spells of quick push-ups now and then: 0 when down, up to 1. */
    private fun pushUpAt(clock: Double): Double =
        if (sin(clock * PUSH_UP_SPELL_RATE) > PUSH_UP_SPELL_ABOVE) {
            max(0.0, sin(clock * PUSH_UP_RATE))
        } else {
            0.0
        }
}

/** Usually null. */
internal fun World.spawnLizard(
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    random: Randomiser = SeededRandom((hashNoise(strip, LIZARD_SEED_ROW, seed) * SEED_RANGE).toInt()),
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
    val clockOffset = random.nextFraction() * MOST_CLOCK_OFFSET_SECONDS
    val dash = dashAcrossPath(strip, detail, trees, random, metresPerSecond, ZIGZAG_DEGREES)
    return Lizard(dash, skin, clockOffset, shadowColours(strip, dash.poseAt(null).footing.at))
}
