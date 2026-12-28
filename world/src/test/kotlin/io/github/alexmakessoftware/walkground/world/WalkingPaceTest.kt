package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val SEEDS = listOf(1, 2, 3, 1234, 987654)
private const val SEARCHED_METRES = 3000
private const val SLOPE_REACH_METRES = 15.0

private const val LEVEL_SPEED = 1.2
private const val SLOWEST = LEVEL_SPEED * 0.8
private const val FASTEST = LEVEL_SPEED * 1.2

/** Steep enough to be plainly a climb or a descent. */
private const val PLAIN_SLOPE = 0.05

private const val FRAME_SECONDS = 1.0 / 30
private const val MOST_CHANGE_IN_A_FRAME = 0.002
private const val MOST_FIRST_CHANGE = 0.0002
private const val FRAMES_TO_SETTLE = 30 * 60
private const val BISECTIONS = 60
private const val TOLERANCE = 1e-9

class WalkingPaceTest {
    private fun World.broadSlope(distance: Double) =
        (pathHeight(distance + SLOPE_REACH_METRES) - pathHeight(distance - SLOPE_REACH_METRES)) /
            (2 * SLOPE_REACH_METRES)

    private fun World.distances() = (0..SEARCHED_METRES).map { it.toDouble() }

    private fun World.steepestClimb() = distances().maxBy { broadSlope(it) }

    private fun World.firstSpeedAt(distance: Double, changesOnHills: Boolean = true) =
        WalkingPace(this).speedAfter(FRAME_SECONDS, distance, LEVEL_SPEED, changesOnHills)

    /** Somewhere the path is as high 15 m ahead as 15 m behind. */
    private fun World.levelDistance(): Double {
        var (below, above) = distances().zipWithNext().first { (from, to) -> broadSlope(from) * broadSlope(to) < 0 }
        val startsDownhill = broadSlope(below) < 0
        repeat(BISECTIONS) {
            val middle = (below + above) / 2
            if ((broadSlope(middle) < 0) == startsDownhill) below = middle else above = middle
        }
        return below
    }

    @Test
    fun `walks at the chosen speed on level ground`() {
        for (seed in SEEDS) {
            val world = World(seed)
            assertEquals(LEVEL_SPEED, world.firstSpeedAt(world.levelDistance()), TOLERANCE)
        }
    }

    @Test
    fun `is slower uphill and faster downhill, never by more than a fifth`() {
        for (seed in SEEDS) {
            val world = World(seed)
            var climbs = 0
            var descents = 0
            for (distance in world.distances()) {
                val slope = world.broadSlope(distance)
                val speed = world.firstSpeedAt(distance)
                assertTrue("speed $speed", speed in SLOWEST..FASTEST)
                if (slope > PLAIN_SLOPE) {
                    climbs++
                    assertTrue(speed < LEVEL_SPEED)
                }
                if (slope < -PLAIN_SLOPE) {
                    descents++
                    assertTrue(speed > LEVEL_SPEED)
                }
            }
            assertTrue(climbs > 0 && descents > 0)
        }
    }

    @Test
    fun `changes more the steeper the slope`() {
        for (seed in SEEDS) {
            val world = World(seed)
            val speeds = world.distances().sortedBy { world.broadSlope(it) }.map { world.firstSpeedAt(it) }
            assertTrue(speeds.zipWithNext().all { (gentler, steeper) -> steeper <= gentler })
        }
    }

    @Test
    fun `keeps the chosen speed on a hill when the setting is off`() {
        val world = World(SEEDS.first())
        assertEquals(LEVEL_SPEED, world.firstSpeedAt(world.steepestClimb(), changesOnHills = false), TOLERANCE)
    }

    @Test
    fun `settles at the chosen speed when the setting is turned off`() {
        val world = World(SEEDS.first())
        val climb = world.steepestClimb()
        val pace = WalkingPace(world)
        var speed = pace.speedAfter(FRAME_SECONDS, climb, LEVEL_SPEED, changesOnHills = true)
        repeat(FRAMES_TO_SETTLE) { speed = pace.speedAfter(FRAME_SECONDS, climb, LEVEL_SPEED, changesOnHills = false) }
        assertEquals(LEVEL_SPEED, speed, TOLERANCE)
    }

    @Test
    fun `builds up to a change when the setting is turned on or off`() {
        val world = World(SEEDS.first())
        val climb = world.steepestClimb()
        for (turnedOn in listOf(true, false)) {
            val pace = WalkingPace(world)
            val before = pace.speedAfter(FRAME_SECONDS, climb, LEVEL_SPEED, !turnedOn)
            val speeds = listOf(before) +
                List(FRAMES_TO_SETTLE) { pace.speedAfter(FRAME_SECONDS, climb, LEVEL_SPEED, turnedOn) }
            val changes = speeds.zipWithNext { from, to -> abs(to - from) }
            assertTrue(changes.first() < MOST_FIRST_CHANGE)
            assertTrue(changes.all { it < MOST_CHANGE_IN_A_FRAME })
            assertEquals(world.firstSpeedAt(climb, turnedOn), speeds.last(), TOLERANCE)
        }
    }

    @Test
    fun `changes speed smoothly along the walk`() {
        for (seed in SEEDS) {
            val pace = WalkingPace(World(seed))
            var distance = 0.0
            var last = pace.speedAfter(FRAME_SECONDS, distance, LEVEL_SPEED, changesOnHills = true)
            repeat(FRAMES_TO_SETTLE * 10) {
                distance += last * FRAME_SECONDS
                val speed = pace.speedAfter(FRAME_SECONDS, distance, LEVEL_SPEED, changesOnHills = true)
                assertTrue(abs(speed - last) < MOST_CHANGE_IN_A_FRAME)
                assertTrue(speed in SLOWEST..FASTEST)
                last = speed
            }
        }
    }
}
