package io.github.alexmakessoftware.walkground.world

/** Gives a slightly higher roll each time, starting from [first], and starts again from 0 after reaching 1. */
class RisingRandomiser(first: Double = 0.0, private val step: Double = 0.1) : Randomiser {
    private var next = first

    override fun nextFraction(): Double = next.also { next = (next + step) % 1.0 }
}
