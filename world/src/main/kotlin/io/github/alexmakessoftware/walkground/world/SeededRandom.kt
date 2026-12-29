package io.github.alexmakessoftware.walkground.world

private const val STEP = 0x6D2B79F5

/** Turns a fraction into a seed for another run of random numbers. */
const val SEED_RANGE = 2147483648.0

/** Repeatable random numbers: the same seed always gives the same ones. */
class SeededRandom(seed: Int) : Randomiser {
    private var state = seed

    override fun nextFraction(): Double {
        state += STEP
        var mixed = (state xor (state ushr 15)) * (1 or state)
        mixed = (mixed + (mixed xor (mixed ushr 7)) * (61 or mixed)) xor mixed
        return asFraction(mixed xor (mixed ushr 14))
    }
}

/** The random numbers for one kind of thing in one strip. Each kind has its own [seedRow]. */
internal fun World.randomiserFor(strip: Int, seedRow: Int): Randomiser =
    SeededRandom((hashNoise(strip, seedRow, seed) * SEED_RANGE).toInt())
