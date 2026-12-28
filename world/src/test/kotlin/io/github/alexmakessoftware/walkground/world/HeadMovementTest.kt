package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FRAME_SECONDS = 1.0 / 30
private const val LONG_ENOUGH_TO_FADE_SECONDS = 60.0
private const val MOST_METRES = 0.01
private const val STEP_METRES = 0.68
private const val TOLERANCE = 1e-9

class HeadMovementTest {
    private fun HeadMovement.standing(seconds: Double, on: Boolean) = shiftAfter(seconds, metresWalked = 0.0, on = on)

    private fun fadedIn() = HeadMovement().apply { standing(LONG_ENOUGH_TO_FADE_SECONDS, on = true) }

    private fun HeadMovement.walking(steps: Int, framesPerStep: Int = 40): List<HeadShift> =
        List(steps * framesPerStep) { shiftAfter(FRAME_SECONDS, STEP_METRES / framesPerStep, on = true) }

    private fun timesRising(values: List<Double>) = values.zipWithNext().count { (before, after) -> before < 0 && after >= 0 }

    @Test
    fun `never sways or bobs more than a centimetre, and does reach it`() {
        val shifts = fadedIn().walking(steps = 20)
        assertTrue(shifts.all { abs(it.across) <= MOST_METRES && abs(it.up) <= MOST_METRES })
        assertEquals(MOST_METRES, shifts.maxOf { it.across }, TOLERANCE)
        assertEquals(-MOST_METRES, shifts.minOf { it.across }, TOLERANCE)
        assertEquals(MOST_METRES, shifts.maxOf { it.up }, TOLERANCE)
        assertEquals(-MOST_METRES, shifts.minOf { it.up }, TOLERANCE)
    }

    @Test
    fun `bobs once a step and sways once every two steps`() {
        val head = fadedIn()
        // Starting mid-step keeps both ends of the walk away from a crossing.
        head.shiftAfter(FRAME_SECONDS, STEP_METRES / 2, on = true)
        val shifts = head.walking(steps = 20)
        assertEquals(20, timesRising(shifts.map { it.up }))
        assertEquals(10, timesRising(shifts.map { it.across }))
    }

    @Test
    fun `is highest, and furthest to one side then the other, over each standing foot`() {
        val head = fadedIn()
        val first = head.shiftAfter(FRAME_SECONDS, STEP_METRES / 2, on = true)
        val second = head.shiftAfter(FRAME_SECONDS, STEP_METRES, on = true)
        assertEquals(MOST_METRES, first.up, TOLERANCE)
        assertEquals(MOST_METRES, second.up, TOLERANCE)
        assertEquals(MOST_METRES, first.across, TOLERANCE)
        assertEquals(-MOST_METRES, second.across, TOLERANCE)
    }

    @Test
    fun `stays where it is when no distance is covered`() {
        val head = fadedIn()
        val walked = head.shiftAfter(FRAME_SECONDS, 0.2, on = true)
        repeat(100) {
            val still = head.standing(FRAME_SECONDS, on = true)
            assertEquals(walked.across, still.across, TOLERANCE)
            assertEquals(walked.up, still.up, TOLERANCE)
        }
    }

    @Test
    fun `starts from nothing and fades in`() {
        val start = HeadMovement().shiftAfter(0.0, STEP_METRES / 2, on = true)
        assertEquals(0.0, start.across, TOLERANCE)
        assertEquals(0.0, start.up, TOLERANCE)

        val head = HeadMovement()
        val early = head.shiftAfter(FRAME_SECONDS, STEP_METRES / 2, on = true)
        assertTrue(early.up > 0 && early.up < MOST_METRES / 20)
        val later = head.standing(1.5, on = true)
        assertTrue(later.up > MOST_METRES / 2 && later.up < MOST_METRES)
    }

    @Test
    fun `fades out over a second or two when turned off`() {
        val head = fadedIn()
        head.shiftAfter(FRAME_SECONDS, STEP_METRES / 2, on = true)
        val justOff = head.standing(FRAME_SECONDS, on = false)
        assertTrue(justOff.up > MOST_METRES * 0.9)
        val afterEaseTime = head.standing(1.5, on = false)
        assertTrue(afterEaseTime.up < MOST_METRES / 2 && afterEaseTime.across < MOST_METRES / 2)
        val long = head.standing(LONG_ENOUGH_TO_FADE_SECONDS, on = false)
        assertEquals(0.0, long.across, TOLERANCE)
        assertEquals(0.0, long.up, TOLERANCE)
    }
}
