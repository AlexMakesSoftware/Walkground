package io.github.alexmakessoftware.walkground.world

/** Where random numbers come from. */
interface Randomiser {
    /** From 0 up to, but not including, 1. */
    fun nextFraction(): Double
}

/** Left or right of the path: -1 or 1. */
internal fun Randomiser.nextSide(): Int = if (nextFraction() < 0.5) -1 else 1

/** For something that makes its own random numbers for its shape, so that they can't affect what goes where. */
internal fun Randomiser.nextShapeSeed(): Int = (nextFraction() * SEED_RANGE).toInt()
