package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private const val SECONDS_TO_CLEAR = 4.0
private const val QUARTER_OF_THE_TIME_SECONDS = SECONDS_TO_CLEAR / 4
private const val FULL_HAZE = 1.0
private const val NO_HAZE = 0.0
private const val TOLERANCE = 1e-9

class FadeInTest {
    private val fadeIn = FadeIn(SECONDS_TO_CLEAR)

    @Test
    fun `starts at full haze`() {
        assertEquals(FULL_HAZE, fadeIn.hazeLeft, TOLERANCE)
    }

    @Test
    fun `clears steadily`() {
        fadeIn.advance(QUARTER_OF_THE_TIME_SECONDS)
        assertEquals(FULL_HAZE * 3 / 4, fadeIn.hazeLeft, TOLERANCE)
        fadeIn.advance(QUARTER_OF_THE_TIME_SECONDS)
        assertEquals(FULL_HAZE / 2, fadeIn.hazeLeft, TOLERANCE)
    }

    @Test
    fun `stops once clear`() {
        fadeIn.advance(2 * SECONDS_TO_CLEAR)
        assertEquals(NO_HAZE, fadeIn.hazeLeft, TOLERANCE)
    }

    @Test
    fun `restarts at full haze`() {
        fadeIn.advance(SECONDS_TO_CLEAR)
        fadeIn.restart()
        assertEquals(FULL_HAZE, fadeIn.hazeLeft, TOLERANCE)
    }
}
