package io.github.alexmakessoftware.walkground.world

private const val STEP = 0x6D2B79F5

/** Repeatable random numbers: the same seed always gives the same ones, and the same ones as the prototype. */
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
