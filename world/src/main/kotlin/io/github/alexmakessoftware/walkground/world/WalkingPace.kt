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
internal class WalkingPace(
    private val world: World,
    private val mostSpeedChange: Double = MOST_SPEED_CHANGE,
    private val strongSlope: Double = STRONG_SLOPE,
    private val slopeReachMetres: Double = SLOPE_REACH_METRES,
    private val easeSeconds: Double = SPEED_EASE_SECONDS,
) {
    private var headedFor = 0.0
    private var speed = 0.0
    private var started = false

    /** In metres a second. [levelSpeed] is the speed on level ground. */
    fun nextSpeed(frameSeconds: Double, distance: Double, levelSpeed: Double, changesOnHills: Boolean): Double {
        val wanted = if (changesOnHills) speedOnSlope(distance, levelSpeed) else levelSpeed
        if (!started) {
            started = true
            headedFor = wanted
            speed = wanted
        }
        // Smoothed twice, so that a change doesn't start all at once.
        headedFor = eased(headedFor, wanted, frameSeconds, easeSeconds)
        speed = eased(speed, headedFor, frameSeconds, easeSeconds)
        return speed
    }

    private fun speedOnSlope(distance: Double, levelSpeed: Double): Double {
        val climb = world.pathHeight(distance + slopeReachMetres) - world.pathHeight(distance - slopeReachMetres)
        val steepness = climb / (2 * slopeReachMetres) / strongSlope
        return levelSpeed * (1 - mostSpeedChange * steepness / hypot(1.0, steepness))
    }
}
