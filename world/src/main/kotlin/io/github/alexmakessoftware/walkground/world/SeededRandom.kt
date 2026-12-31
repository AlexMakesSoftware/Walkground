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

/**
 * One for each kind of thing that has random numbers of its own in every strip, or for side paths every stretch. The
 * [number] only tells them apart, so no two may share one. Changing one changes the world a seed gives.
 */
enum class RandomStream(val number: Int) { GROUND(3), TREES(7), MUSHROOMS(11), GROUND_COVER(17), ANIMAL(18), SIDE_PATH(19) }

/** Where the random numbers for one kind of thing in one strip start. */
internal fun stripSeed(worldSeed: Int, strip: Int, randomStream: RandomStream): Int =
    (hashNoise(strip, randomStream.number, worldSeed) * SEED_RANGE).toInt()

/** The random numbers for one kind of thing in one strip. */
fun World.randomiserFor(strip: Int, randomStream: RandomStream): Randomiser =
    SeededRandom(stripSeed(seed, strip, randomStream))
