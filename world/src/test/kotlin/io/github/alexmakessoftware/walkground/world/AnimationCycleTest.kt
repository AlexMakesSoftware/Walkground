package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val AT_REST = 0.0
private const val RAISED = 1.0
private const val LOWERED = -0.5

private const val RAISING_SECONDS = 2.0
private const val HOLDING_SECONDS = 3.0
private const val LOWERING_SECONDS = 4.0
private const val RESTING_SECONDS = 5.0

// When each part of the cycle ends, counted from the cycle's start.
private const val RAISED_BY_SECONDS = RAISING_SECONDS
private const val HELD_UNTIL_SECONDS = RAISED_BY_SECONDS + HOLDING_SECONDS
private const val LOWERED_BY_SECONDS = HELD_UNTIL_SECONDS + LOWERING_SECONDS
private const val CYCLE_SECONDS = LOWERED_BY_SECONDS + RESTING_SECONDS

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/**
 * An animation cycle is a list of moves and pauses that plays over and over. It gives how far a movement has got, as an
 * amount: 0 is at rest, and 1 and -1 are as far as it goes each way. What's moving is up to whoever uses it.
 */
class AnimationCycleTest {
    private val raiseHoldLowerRest = AnimationCycle(
        listOf(
            Move(RAISED, RAISING_SECONDS),
            Pause(HOLDING_SECONDS),
            Move(AT_REST, LOWERING_SECONDS),
            Pause(RESTING_SECONDS),
        ),
    )

    @Test
    fun `is half-way between two amounts when half the time for a move has gone`() {
        val halfRaised = (AT_REST + RAISED) / 2
        assertEquals(AT_REST, raiseHoldLowerRest.amount(0.0), EXACTLY)
        assertEquals(halfRaised, raiseHoldLowerRest.amount(RAISING_SECONDS / 2), EXACTLY)
        assertEquals(halfRaised, raiseHoldLowerRest.amount(HELD_UNTIL_SECONDS + LOWERING_SECONDS / 2), EXACTLY)
    }

    @Test
    fun `starts and ends each move gently`() {
        val quarterOfTheTime = raiseHoldLowerRest.amount(RAISING_SECONDS / 4)
        val threeQuartersOfTheTime = raiseHoldLowerRest.amount(RAISING_SECONDS * 3 / 4)
        assertTrue("less than a quarter of the way", quarterOfTheTime < RAISED / 4)
        assertTrue("more than three quarters of the way", threeQuartersOfTheTime > RAISED * 3 / 4)
    }

    @Test
    fun `stays where the last move ended during a pause`() {
        assertEquals(RAISED, raiseHoldLowerRest.amount(RAISED_BY_SECONDS), EXACTLY)
        assertEquals(RAISED, raiseHoldLowerRest.amount(RAISED_BY_SECONDS + HOLDING_SECONDS / 2), EXACTLY)
        assertEquals(AT_REST, raiseHoldLowerRest.amount(LOWERED_BY_SECONDS + RESTING_SECONDS / 2), EXACTLY)
    }

    @Test
    fun `plays over and over, and did so before the clock started too`() {
        val partWayUpSeconds = RAISING_SECONDS / 4
        val partWayUp = raiseHoldLowerRest.amount(partWayUpSeconds)
        assertEquals(partWayUp, raiseHoldLowerRest.amount(partWayUpSeconds + 3 * CYCLE_SECONDS), EXACTLY)
        assertEquals(partWayUp, raiseHoldLowerRest.amount(partWayUpSeconds - CYCLE_SECONDS), EXACTLY)
    }

    @Test
    fun `starts again from where its last move ended, so it never jumps`() {
        val upAndDown = AnimationCycle(listOf(Move(RAISED, RAISING_SECONDS), Move(LOWERED, LOWERING_SECONDS)))
        val halfRaised = (LOWERED + RAISED) / 2
        assertEquals(LOWERED, upAndDown.amount(0.0), EXACTLY)
        assertEquals(halfRaised, upAndDown.amount(RAISING_SECONDS / 2), EXACTLY)
    }

    @Test
    fun `repeats some of its steps before going on to the rest`() {
        val twoRaises = listOf(Move(RAISED, RAISING_SECONDS), Move(AT_REST, LOWERING_SECONDS)).repeated(2)
        val cycle = AnimationCycle(twoRaises + Pause(RESTING_SECONDS))
        val oneRaiseSeconds = RAISING_SECONDS + LOWERING_SECONDS
        assertEquals(RAISED, cycle.amount(RAISING_SECONDS), EXACTLY)
        assertEquals(RAISED, cycle.amount(oneRaiseSeconds + RAISING_SECONDS), EXACTLY)
        assertEquals(AT_REST, cycle.amount(2 * oneRaiseSeconds + RAISING_SECONDS), EXACTLY)
    }
}
