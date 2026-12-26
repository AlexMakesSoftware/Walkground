package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOLERANCE = 1e-12

/** The expected numbers come from running the functions in design/walkthrough-poc.html. */
class NoiseTest {
    @Test
    fun `gives the prototype's random numbers`() {
        assertFractions(0, 0.26642920868471265, 0.0003297457005828619, 0.2232720274478197, 0.1462021479383111)
        assertFractions(42, 0.6011037519201636, 0.44829055899754167, 0.8524657934904099, 0.6697340414393693)
        assertFractions(-7, 0.43306733411736786, 0.32539576734416187, 0.5442695003002882, 0.48018999374471605)
        assertFractions(Int.MAX_VALUE, 0.4290980885270983, 0.12713524978607893, 0.3852774982806295, 0.39639189024455845)
    }

    @Test
    fun `gives the prototype's value at grid points`() {
        assertEquals(0.0, hashNoise(0, 0, 0), TOLERANCE)
        assertEquals(0.25645692902617157, hashNoise(3, -5, 42), TOLERANCE)
        assertEquals(0.7748935020063072, hashNoise(-100000, 77, -7), TOLERANCE)
        assertEquals(0.5284236329607666, hashNoise(160000, 5, Int.MAX_VALUE), TOLERANCE)
    }

    @Test
    fun `gives the prototype's value between grid points`() {
        assertEquals(0.3229864101158455, valueNoise(0.5, 0.5, 0), TOLERANCE)
        assertEquals(0.8759135391328527, valueNoise(-3.25, 7.75, 42), TOLERANCE)
        assertEquals(0.6141076958752056, valueNoise(160000.3, -0.6, -7), 1e-9)
        assertEquals(0.050745142390951514, valueNoise(2.0, 3.0, 9), TOLERANCE)
    }

    @Test
    fun `stays from 0 up to 1`() {
        val random = SeededRandom(5)
        repeat(10_000) { assertTrue(random.nextFraction() in 0.0..<1.0) }
    }

    private fun assertFractions(seed: Int, vararg expected: Double) {
        val random = SeededRandom(seed)
        for (fraction in expected) assertEquals(fraction, random.nextFraction(), TOLERANCE)
    }
}
