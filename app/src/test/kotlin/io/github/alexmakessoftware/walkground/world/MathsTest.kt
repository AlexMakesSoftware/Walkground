package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOLERANCE = 1e-9

class MathsTest {
    @Test
    fun `eases about two thirds of the way in the ease time, however it is divided into frames`() {
        assertEquals(6.3212055882, eased(0.0, 10.0, frameSeconds = 2.0, easeSeconds = 2.0), TOLERANCE)
        var value = 0.0
        repeat(60) { value = eased(value, 10.0, frameSeconds = 2.0 / 60, easeSeconds = 2.0) }
        assertEquals(6.3212055882, value, TOLERANCE)
    }

    @Test
    fun `stays put when no time, or less than none, has passed`() {
        assertEquals(3.0, eased(3.0, 10.0, frameSeconds = 0.0, easeSeconds = 2.0), TOLERANCE)
        assertEquals(3.0, eased(3.0, 10.0, frameSeconds = -1.0, easeSeconds = 2.0), TOLERANCE)
    }
}
