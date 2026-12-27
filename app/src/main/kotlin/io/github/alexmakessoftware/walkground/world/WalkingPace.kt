package io.github.alexmakessoftware.walkground.world

import kotlin.math.hypot

/** The slope is averaged from this far behind the walker to this far ahead, so small bumps don't matter. */
private const val SLOPE_REACH_METRES = 15.0

/** In metres up per metre along. At this slope the change in speed is about 70% of the most. */
private const val STRONG_SLOPE = 0.3

/** A plain fraction of the speed on level ground. */
private const val MOST_SPEED_CHANGE = 0.2

private const val SPEED_EASE_SECONDS = 2.0

/** How fast the walker is going. It builds up to each change and settles out of it. */
class WalkingPace(private val world: World) {
    private var headedFor = 0.0
    private var speed = 0.0
    private var started = false

    /** In metres a second. [levelSpeed] is the speed on level ground. */
    fun speedAfter(frameSeconds: Double, distance: Double, levelSpeed: Double, changesOnHills: Boolean): Double {
        val wanted = if (changesOnHills) speedOnSlope(distance, levelSpeed) else levelSpeed
        if (!started) {
            started = true
            headedFor = wanted
            speed = wanted
        }
        // Smoothed twice, so that a change doesn't start all at once.
        headedFor = eased(headedFor, wanted, frameSeconds, SPEED_EASE_SECONDS)
        speed = eased(speed, headedFor, frameSeconds, SPEED_EASE_SECONDS)
        return speed
    }

    private fun speedOnSlope(distance: Double, levelSpeed: Double): Double {
        val climb = world.pathHeight(distance + SLOPE_REACH_METRES) - world.pathHeight(distance - SLOPE_REACH_METRES)
        val steepness = climb / (2 * SLOPE_REACH_METRES) / STRONG_SLOPE
        return levelSpeed * (1 - MOST_SPEED_CHANGE * steepness / hypot(1.0, steepness))
    }
}
