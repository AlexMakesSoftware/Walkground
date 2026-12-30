package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.floor

const val STRIP_METRES = 16.0

private const val STRIPS_BEHIND = 1
private const val STRIPS_AHEAD = 11

/** The strips that should exist when the walker is [distance] metres along: one behind, their own and 11 ahead. */
fun stripsAround(distance: Double): IntRange {
    val own = stripAt(distance)
    return own - STRIPS_BEHIND..own + STRIPS_AHEAD
}

/** The nearest strip that should exist but isn't among those [held], or null when none is missing. */
fun nearestMissingStrip(distance: Double, held: Set<Int>): Int? {
    val own = stripAt(distance)
    return stripsAround(distance).filter { it !in held }.minByOrNull { abs(it - own) }
}

internal fun stripAt(distance: Double): Int = floor(distance / STRIP_METRES).toInt()
