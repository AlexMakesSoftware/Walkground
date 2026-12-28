package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertTrue
import org.junit.Test

class NoiseTest {
    @Test
    fun `stays from 0 up to 1`() {
        val random = SeededRandom(5)
        repeat(10_000) { assertTrue(random.nextFraction() in 0.0..<1.0) }
    }
}
