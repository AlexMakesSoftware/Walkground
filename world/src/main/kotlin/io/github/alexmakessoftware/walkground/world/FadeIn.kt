package io.github.alexmakessoftware.walkground.world

private const val SECONDS_TO_CLEAR_HAZE = 1.0

/** How much of the opening haze is left. */
internal class FadeIn(private val secondsToClear: Double = SECONDS_TO_CLEAR_HAZE) {
    /** 1 hides everything, 0 is clear. */
    var hazeLeft = 1.0
        private set

    fun advance(seconds: Double) {
        hazeLeft = (hazeLeft - seconds / secondsToClear).coerceAtLeast(0.0)
    }

    fun restart() {
        hazeLeft = 1.0
    }
}
