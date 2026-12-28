package io.github.alexmakessoftware.walkground.world

private const val STEP = 0x6D2B79F5

/** Turns a fraction into a seed for another run of random numbers. */
internal const val SEED_RANGE = 2147483648.0

/** Repeatable random numbers: the same seed always gives the same ones. */
class SeededRandom(seed: Int) {
    private var state = seed

    /** From 0 up to, but not including, 1. */
    fun nextFraction(): Double {
        state += STEP
        var mixed = (state xor (state ushr 15)) * (1 or state)
        mixed = (mixed + (mixed xor (mixed ushr 7)) * (61 or mixed)) xor mixed
        return asFraction(mixed xor (mixed ushr 14))
    }
}

/** Left or right of the path: -1 or 1. */
internal fun SeededRandom.nextSide(): Int = if (nextFraction() < 0.5) -1 else 1

/** For something that makes its own random numbers for its shape, so that they can't affect what goes where. */
internal fun SeededRandom.nextShapeSeed(): Int = (nextFraction() * SEED_RANGE).toInt()
