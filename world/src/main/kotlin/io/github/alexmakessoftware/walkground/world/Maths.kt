package io.github.alexmakessoftware.walkground.world

import kotlin.math.exp

/** A whole turn, rounded. */
const val TURN_RADIANS = 6.283

/** A whole turn, rounded further, for turning things to face any way. */
const val ANY_TURN_RADIANS = 6.28

fun lerp(from: Double, to: Double, progress: Double): Double = from + (to - from) * progress

/** Moves gently from one value towards another, covering about two thirds of the way in [easeSeconds]. */
internal fun eased(from: Double, to: Double, frameSeconds: Double, easeSeconds: Double): Double =
    lerp(from, to, 1 - exp(-frameSeconds.coerceAtLeast(0.0) / easeSeconds))

/** 0 at [start] and below, 1 at [end] and above, easing in and out between them. */
fun smoothStep(start: Double, end: Double, value: Double): Double {
    val progress = ((value - start) / (end - start)).coerceIn(0.0, 1.0)
    return progress * progress * (3 - 2 * progress)
}
