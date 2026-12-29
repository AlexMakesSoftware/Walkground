package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// The settings given to WalkingPace. They're chosen for easy sums, and needn't match the app's.
private const val LEVEL_METRES_PER_SECOND = 10.0
private const val MOST_SPEED_CHANGE_FRACTION = 0.5
private const val STRONG_SLOPE_METRES_UP_PER_METRE = 0.4
private const val SLOPE_REACH_METRES = 10.0
private const val EASE_SECONDS = 1.0

private const val MOST_CHANGE_METRES_PER_SECOND = LEVEL_METRES_PER_SECOND * MOST_SPEED_CHANGE_FRACTION

// The share of the most change is a slope's height over its length, on a triangle where a strong slope would be as high
// as it is wide. A slope three quarters as steep makes a triangle 3 high, 4 wide and 5 long, so its share is 3/5.
private const val HILL_METRES_UP_PER_METRE = STRONG_SLOPE_METRES_UP_PER_METRE * 3 / 4
private const val CHANGE_ON_HILL_METRES_PER_SECOND = MOST_CHANGE_METRES_PER_SECOND * 3 / 5

/** So steep that the change in speed is as good as the most. */
private const val CLIFF_METRES_UP_PER_METRE = 1000 * STRONG_SLOPE_METRES_UP_PER_METRE

private const val METRES_BEHIND_AND_AHEAD = 2 * SLOPE_REACH_METRES
private const val STEP_AS_HIGH_AS_HILL_METRES = HILL_METRES_UP_PER_METRE * METRES_BEHIND_AND_AHEAD
private const val JUST_WITHIN_REACH_METRES = SLOPE_REACH_METRES - 1
private const val JUST_OUT_OF_REACH_METRES = SLOPE_REACH_METRES + 1

private const val WALKER_AT_METRES = 100.0
private const val FRAMES_PER_SECOND = 30
private const val SLOW_FRAMES_PER_SECOND = 15
private const val FAST_FRAMES_PER_SECOND = 60

private const val FRAMES_TO_SETTLE = (60 * EASE_SECONDS * FRAMES_PER_SECOND).toInt()

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-9

/** The change gets ever nearer to the most, but never quite reaches it. */
private const val ALMOST_EXACTLY = 0.001

/** The smoothing goes in steps of a frame, so the frame rate makes a slight difference. */
private const val CLOSE_ENOUGH_AT_ANY_FRAME_RATE = 0.1

class WalkingPaceTest {
    private val levelGround = ScriptedWorld()
    private val uphill = steadySlope(HILL_METRES_UP_PER_METRE)
    private val downhill = steadySlope(-HILL_METRES_UP_PER_METRE)

    private fun steadySlope(metresUpPerMetre: Double) =
        ScriptedWorld(pathHeights = { distance -> metresUpPerMetre * distance })

    private fun levelExceptForStepUpAt(stepDistance: Double) =
        ScriptedWorld(pathHeights = { distance -> if (distance > stepDistance) STEP_AS_HIGH_AS_HILL_METRES else 0.0 })

    private fun paceIn(world: World) = WalkingPace(
        world,
        mostSpeedChange = MOST_SPEED_CHANGE_FRACTION,
        strongSlope = STRONG_SLOPE_METRES_UP_PER_METRE,
        slopeReachMetres = SLOPE_REACH_METRES,
        easeSeconds = EASE_SECONDS,
    )

    private fun WalkingPace.nextSpeed(changesOnHills: Boolean, framesPerSecond: Int = FRAMES_PER_SECOND) =
        speedAfter(1.0 / framesPerSecond, WALKER_AT_METRES, LEVEL_METRES_PER_SECOND, changesOnHills)

    /** A new walker is already at the right speed for the slope, with nothing to build up to. */
    private fun firstSpeedIn(world: World, changesOnHills: Boolean = true) = paceIn(world).nextSpeed(changesOnHills)

    @Test
    fun `walks at the chosen speed on level ground`() {
        assertEquals(LEVEL_METRES_PER_SECOND, firstSpeedIn(levelGround), EXACTLY)
    }

    @Test
    fun `is slower uphill and faster downhill`() {
        val slower = LEVEL_METRES_PER_SECOND - CHANGE_ON_HILL_METRES_PER_SECOND
        val faster = LEVEL_METRES_PER_SECOND + CHANGE_ON_HILL_METRES_PER_SECOND
        assertEquals(slower, firstSpeedIn(uphill), EXACTLY)
        assertEquals(faster, firstSpeedIn(downhill), EXACTLY)
    }

    @Test
    fun `never changes by more than the most allowed, however steep it is`() {
        val slowest = LEVEL_METRES_PER_SECOND - MOST_CHANGE_METRES_PER_SECOND
        val fastest = LEVEL_METRES_PER_SECOND + MOST_CHANGE_METRES_PER_SECOND
        assertEquals(slowest, firstSpeedIn(steadySlope(CLIFF_METRES_UP_PER_METRE)), ALMOST_EXACTLY)
        assertEquals(fastest, firstSpeedIn(steadySlope(-CLIFF_METRES_UP_PER_METRE)), ALMOST_EXACTLY)
    }

    @Test
    fun `a step up within reach, behind or ahead, slows the walker like a hill`() {
        val uphillSpeed = LEVEL_METRES_PER_SECOND - CHANGE_ON_HILL_METRES_PER_SECOND
        val stepBehind = levelExceptForStepUpAt(WALKER_AT_METRES - JUST_WITHIN_REACH_METRES)
        val stepAhead = levelExceptForStepUpAt(WALKER_AT_METRES + JUST_WITHIN_REACH_METRES)
        assertEquals(uphillSpeed, firstSpeedIn(stepBehind), EXACTLY)
        assertEquals(uphillSpeed, firstSpeedIn(stepAhead), EXACTLY)
    }

    @Test
    fun `a step up out of reach, behind or ahead, makes no difference`() {
        val stepBehind = levelExceptForStepUpAt(WALKER_AT_METRES - JUST_OUT_OF_REACH_METRES)
        val stepAhead = levelExceptForStepUpAt(WALKER_AT_METRES + JUST_OUT_OF_REACH_METRES)
        assertEquals(LEVEL_METRES_PER_SECOND, firstSpeedIn(stepBehind), EXACTLY)
        assertEquals(LEVEL_METRES_PER_SECOND, firstSpeedIn(stepAhead), EXACTLY)
    }

    @Test
    fun `keeps the chosen speed on a hill when the setting is off`() {
        assertEquals(LEVEL_METRES_PER_SECOND, firstSpeedIn(uphill, changesOnHills = false), EXACTLY)
    }

    @Test
    fun `slows down gently when the setting is turned on, then settles`() {
        val pace = paceIn(uphill)
        val before = pace.nextSpeed(changesOnHills = false)
        val speeds = List(FRAMES_TO_SETTLE) { pace.nextSpeed(changesOnHills = true) }
        val firstDrop = before - speeds[0]
        val secondDrop = speeds[0] - speeds[1]
        assertTrue("$firstDrop, then $secondDrop", firstDrop > 0 && secondDrop > firstDrop)
        assertEquals(LEVEL_METRES_PER_SECOND - CHANGE_ON_HILL_METRES_PER_SECOND, speeds.last(), EXACTLY)
    }

    @Test
    fun `speeds up gently when the setting is turned off, then settles`() {
        val pace = paceIn(uphill)
        val before = pace.nextSpeed(changesOnHills = true)
        val speeds = List(FRAMES_TO_SETTLE) { pace.nextSpeed(changesOnHills = false) }
        val firstRise = speeds[0] - before
        val secondRise = speeds[1] - speeds[0]
        assertTrue("$firstRise, then $secondRise", firstRise > 0 && secondRise > firstRise)
        assertEquals(LEVEL_METRES_PER_SECOND, speeds.last(), EXACTLY)
    }

    @Test
    fun `changes speed as quickly at any frame rate`() {
        fun speedOneSecondAfterTurningOn(framesPerSecond: Int): Double {
            val pace = paceIn(uphill)
            pace.nextSpeed(changesOnHills = false, framesPerSecond)
            return List(framesPerSecond) { pace.nextSpeed(changesOnHills = true, framesPerSecond) }.last()
        }
        assertEquals(
            speedOneSecondAfterTurningOn(FAST_FRAMES_PER_SECOND),
            speedOneSecondAfterTurningOn(SLOW_FRAMES_PER_SECOND),
            CLOSE_ENOUGH_AT_ANY_FRAME_RATE,
        )
    }
}
