package io.github.alexmakessoftware.walkground

import kotlin.math.ceil

/** Screens report rates such as 60.000004 Hz, which must still count as 60. */
private const val REFRESH_RATE_ERROR_HZ = 0.5f

/** Picks which screen refreshes to draw on, so that frames are evenly spaced. */
class FramePacer(private val maxFramesPerSecond: Int) {

    fun refreshesPerFrame(screenRefreshRate: Float): Int =
        ceil((screenRefreshRate - REFRESH_RATE_ERROR_HZ) / maxFramesPerSecond).toInt().coerceAtLeast(1)
}
