package io.github.alexmakessoftware.walkground.world

/** Gives the same [roll] every time, from 0 up to, but not including, 1. */
class FixedRandomiser(private val roll: Double) : Randomiser {
    override fun nextFraction(): Double = roll
}
