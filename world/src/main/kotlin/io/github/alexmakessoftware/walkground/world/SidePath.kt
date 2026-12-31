package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** How gently it curves away: at this many metres along, it has about 70% of its full slant. */
private const val BEND = 20.0

/** How far along it takes to widen from a point to its full width, so that it starts inside the main path. */
private const val TAPER_METRES = 4.0

/** Enough for the least slant to pass the edge of the ground. */
internal const val SIDE_PATH_STRIPS = 13

private const val LEAST_SLANT = 0.45
private const val SLANT_RANGE = 0.4

/** A path that leaves the main one, or joins it. Offsets are metres to the side of the main path. */
data class SidePath(
    val meetsAtDistance: Double,
    val meetsAtOffset: Double,
    /** -1 for right or 1 for left, as `nextSide`. */
    val side: Int,
    /** False when it leaves. */
    val joins: Boolean,
    /** Metres sideways per metre along, once it has finished curving. */
    val steepestSlant: Double,
) {
    fun centreOffset(distance: Double): Double =
        meetsAtOffset + side * steepestSlant * (hypot(metresFromMeeting(distance), BEND) - BEND)

    /** Turns a width measured squarely across it into one measured sideways from the main path. */
    fun sidewaysScale(distance: Double): Double {
        val metres = metresFromMeeting(distance)
        return (metres / TAPER_METRES).coerceIn(0.0, 1.0) * sidewaysPerMetreAcross(metres)
    }

    /** Measured squarely across. Infinite where there's no side path. */
    fun metresFrom(offset: Double, distance: Double): Double {
        val metres = metresFromMeeting(distance)
        if (metres < 0) return Double.POSITIVE_INFINITY
        return abs(offset - centreOffset(distance)) / sidewaysPerMetreAcross(metres)
    }

    /** Measured in the direction the side path runs. */
    private fun metresFromMeeting(distance: Double): Double =
        if (joins) meetsAtDistance - distance else distance - meetsAtDistance

    private fun sidewaysPerMetreAcross(metresFromMeeting: Double): Double =
        hypot(1.0, steepestSlant * metresFromMeeting / hypot(metresFromMeeting, BEND))
}

/**
 * Whether something with its foot at [foot], as in the mesh of the strip starting at [stripStart], is at least
 * [leastMetres] from the side path.
 */
internal fun World.isClearOf(sidePath: SidePath, foot: Point, stripStart: Double, leastMetres: Double): Boolean {
    val distance = stripStart + foot.z
    return sidePath.metresFrom(foot.x - pathCentre(distance), distance) >= leastMetres
}

/** The strips it passes through. One that joins ends where its meeting strip starts. */
internal val SidePath.strips: IntRange
    get() {
        val meetingStrip = (meetsAtDistance / STRIP_METRES).roundToInt()
        val firstStrip = if (joins) meetingStrip - SIDE_PATH_STRIPS else meetingStrip
        return firstStrip until firstStrip + SIDE_PATH_STRIPS
    }

/**
 * The one side path of a stretch, which is a run of [stretchStrips] strips, numbered from the start. It lies wholly
 * inside its stretch, so that no two can meet.
 */
internal fun World.spawnSidePath(stretch: Int, stretchStrips: Int, random: Randomiser): SidePath {
    // The order of these draws decides what each side path is like.
    val side = random.nextSide()
    val joins = random.nextFraction() >= 0.5
    val steepestSlant = LEAST_SLANT + random.nextFraction() * SLANT_RANGE
    val placesToStart = stretchStrips - SIDE_PATH_STRIPS + 1
    val firstStrip = stretch * stretchStrips + (random.nextFraction() * placesToStart).toInt()
    val meeting = middleCornerAtStartOf(if (joins) firstStrip + SIDE_PATH_STRIPS else firstStrip)
    return SidePath(meeting.distance, meeting.offset, side, joins, steepestSlant)
}
