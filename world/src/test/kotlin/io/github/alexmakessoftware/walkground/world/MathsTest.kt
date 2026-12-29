package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOLERANCE = 1e-9

private const val SLIGHT_TURN_RADIANS = TURN_RADIANS * 0.1
private const val NEARLY_FULL_TURN_RADIANS = TURN_RADIANS * 0.9

private const val METRES_PER_SECOND = 4.0
private const val SECONDS_TO_GET_UP_TO_SPEED = 0.5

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

    @Test
    fun `turns straight to a heading that's less than half a turn away`() {
        assertEquals(SLIGHT_TURN_RADIANS, shortestTurn(0.0, SLIGHT_TURN_RADIANS), TOLERANCE)
        assertEquals(-SLIGHT_TURN_RADIANS, shortestTurn(SLIGHT_TURN_RADIANS, 0.0), TOLERANCE)
    }

    @Test
    fun `turns the other way to a heading that's more than half a turn away`() {
        val shorterWay = SLIGHT_TURN_RADIANS + (TURN_RADIANS - NEARLY_FULL_TURN_RADIANS)
        assertEquals(shorterWay, shortestTurn(NEARLY_FULL_TURN_RADIANS, SLIGHT_TURN_RADIANS), TOLERANCE)
        assertEquals(-shorterWay, shortestTurn(SLIGHT_TURN_RADIANS, NEARLY_FULL_TURN_RADIANS), TOLERANCE)
    }

    @Test
    fun `ignores whole turns between two headings`() {
        val twoTurnsFurtherRound = SLIGHT_TURN_RADIANS + 2 * TURN_RADIANS
        assertEquals(SLIGHT_TURN_RADIANS, shortestTurn(0.0, twoTurnsFurtherRound), TOLERANCE)
    }

    @Test
    fun `sets off from a standstill`() {
        val aMomentSeconds = SECONDS_TO_GET_UP_TO_SPEED / 1000
        val metresAtFullSpeed = METRES_PER_SECOND * aMomentSeconds
        val metres = metresCovered(aMomentSeconds, METRES_PER_SECOND, SECONDS_TO_GET_UP_TO_SPEED)
        assertEquals(0.0, metresCovered(0.0, METRES_PER_SECOND, SECONDS_TO_GET_UP_TO_SPEED), TOLERANCE)
        assertTrue("$metres m", metres < metresAtFullSpeed / 100)
    }

    @Test
    fun `at full speed, is behind by as far as it would have gone in the time it takes to get up to speed`() {
        val wellUnderWaySeconds = SECONDS_TO_GET_UP_TO_SPEED * 100
        val metresAtFullSpeed = METRES_PER_SECOND * wellUnderWaySeconds
        val metresBehind = METRES_PER_SECOND * SECONDS_TO_GET_UP_TO_SPEED
        val metres = metresCovered(wellUnderWaySeconds, METRES_PER_SECOND, SECONDS_TO_GET_UP_TO_SPEED)
        assertEquals(metresAtFullSpeed - metresBehind, metres, TOLERANCE)
    }
}
