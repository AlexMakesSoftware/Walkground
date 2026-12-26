package io.github.alexmakessoftware.walkground.world

internal fun lerp(from: Double, to: Double, progress: Double): Double = from + (to - from) * progress

/** 0 at [start] and below, 1 at [end] and above, easing in and out between them. */
internal fun smoothStep(start: Double, end: Double, value: Double): Double {
    val progress = ((value - start) / (end - start)).coerceIn(0.0, 1.0)
    return progress * progress * (3 - 2 * progress)
}
