package io.github.alexmakessoftware.walkground.world

import kotlin.math.exp

/** A whole turn, rounded. */
const val TURN_RADIANS = 6.283

/** A whole turn, rounded further, for turning things to face any way. */
const val ANY_TURN_RADIANS = 6.28

fun lerp(start: Double, end: Double, progress: Double): Double = start + (end - start) * progress

/** Moves gently from one value towards another, covering about two thirds of the way in [easeSeconds]. */
internal fun eased(current: Double, target: Double, frameSeconds: Double, easeSeconds: Double): Double =
    lerp(current, target, 1 - exp(-frameSeconds.coerceAtLeast(0.0) / easeSeconds))

/** 0 at [start] and below, 1 at [end] and above, easing in and out between them. */
fun smoothStep(start: Double, end: Double, value: Double): Double {
    val progress = ((value - start) / (end - start)).coerceIn(0.0, 1.0)
    return progress * progress * (3 - 2 * progress)
}

/** The angle to turn by, in radians, going the shorter way round. It's negative for a turn to the right. */
internal fun shortestTurn(currentHeading: Double, targetHeading: Double): Double {
    val turn = (targetHeading - currentHeading) % TURN_RADIANS
    return when {
        turn > TURN_RADIANS / 2 -> turn - TURN_RADIANS
        turn < -TURN_RADIANS / 2 -> turn + TURN_RADIANS
        else -> turn
    }
}

/**
 * How far something has gone [seconds] after setting off from a standstill. After [secondsToGetUpToSpeed] it's at about
 * two thirds of [metresPerSecond], and it soon gets close to all of it.
 */
internal fun metresCovered(seconds: Double, metresPerSecond: Double, secondsToGetUpToSpeed: Double): Double =
    metresPerSecond * (seconds - secondsToGetUpToSpeed * (1 - exp(-seconds / secondsToGetUpToSpeed)))
