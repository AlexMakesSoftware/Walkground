package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val METRE_TOLERANCE = 1e-9
private const val FAR_METRE_TOLERANCE = 1e-6
private const val FRACTION_TOLERANCE = 1e-9
private const val COLOUR_TOLERANCE = 1e-6f

private const val STEP_METRES = 0.01
private const val MOST_HEIGHT_CHANGE_PER_STEP = 0.05
private const val MOST_SHADE_CHANGE_PER_STEP = 0.001

private const val ONE_THOUSAND_KILOMETRES = 1_000_000.0

private const val STEEPEST_PATH = 0.90
private const val SLOPE_STEP_METRES = 0.1
private const val HILL_STRETCH_METRES = 1000.0

/** Lowest to highest, from the long waves alone: twice the sum of their heights. */
private const val MOST_THE_WAVES_RISE_METRES = 4.4
private val HILL_SEEDS = listOf(0, 1, 3, 7, 1234, -5)

/** The first strip starts behind the walker, and several biome changes follow. */
private val NEAR_STRETCH = -100.0..900.0
private val FAR_STRETCH = ONE_THOUSAND_KILOMETRES..ONE_THOUSAND_KILOMETRES + 400

class WorldTest {
    @Test
    fun `has the prototype's season`() {
        for (expected in PROTOTYPE_WORLDS) assertEquals(expected.season, World(expected.seed).season)
    }

    @Test
    fun `runs the path and ground where the prototype does`() {
        for (expected in PROTOTYPE_WORLDS) {
            val world = World(expected.seed)
            for (land in expected.land) {
                val tolerance = if (land.distance < ONE_THOUSAND_KILOMETRES) METRE_TOLERANCE else FAR_METRE_TOLERANCE
                assertEquals(land.pathCentre, world.pathCentre(land.distance), tolerance)
                assertEquals(land.pathHeight, world.pathHeight(land.distance), tolerance)
                assertEquals(land.groundHeight, world.groundHeight(land.offset, land.distance), tolerance)
            }
        }
    }

    @Test
    fun `meets the biomes the prototype does`() {
        for (expected in PROTOTYPE_WORLDS) {
            val world = World(expected.seed)
            val middles = expected.route.indices.map { world.biomesAt(it * 170.0 + 85.0) }
            assertEquals(expected.route.map { BiomeBlend(it, it, 0.0) }, middles)
            for (point in expected.points) {
                val blend = world.biomesAt(point.distance)
                assertEquals(point.from, blend.from)
                assertEquals(point.to, blend.to)
                assertEquals(point.progress, blend.progress, FRACTION_TOLERANCE)
            }
        }
    }

    @Test
    fun `has the prototype's colours, snow and bare earth`() {
        for (expected in PROTOTYPE_WORLDS) {
            val world = World(expected.seed)
            for (point in expected.points) {
                assertLooksMatch(point.look, world.lookAt(point.distance), COLOUR_TOLERANCE)
                assertEquals(point.bareness, world.pathBareness(point.distance), FRACTION_TOLERANCE)
            }
        }
    }

    @Test
    fun `is the same every time for the same seed`() {
        val first = World(1234)
        val second = World(1234)
        for (distance in listOf(-16.0, 0.0, 170.0, 5000.0)) {
            assertEquals(first.groundHeight(9.0, distance), second.groundHeight(9.0, distance), 0.0)
            assertEquals(first.lookAt(distance), second.lookAt(distance))
        }
    }

    @Test
    fun `differs from seed to seed`() {
        assertNotEquals(World(1).pathCentre(50.0), World(2).pathCentre(50.0))
        assertNotEquals(World(1).groundHeight(30.0, 50.0), World(2).groundHeight(30.0, 50.0))
    }

    @Test
    fun `keeps the middle of the path level from side to side`() {
        val world = World(7)
        for (distance in listOf(-16.0, 0.0, 333.3, ONE_THOUSAND_KILOMETRES)) {
            for (offset in listOf(-0.8, -0.3, 0.0, 0.5, 0.8)) {
                assertEquals(world.pathHeight(distance), world.groundHeight(offset, distance), 0.0)
            }
        }
    }

    @Test
    fun `never makes the path too steep`() {
        for (seed in HILL_SEEDS) {
            val world = World(seed)
            for (start in listOf(0.0, ONE_THOUSAND_KILOMETRES)) {
                for (step in 0 until (HILL_STRETCH_METRES / SLOPE_STEP_METRES).toInt()) {
                    val distance = start + step * SLOPE_STEP_METRES
                    val rise = world.pathHeight(distance + SLOPE_STEP_METRES) - world.pathHeight(distance)
                    assertTrue("seed $seed at $distance", abs(rise) <= STEEPEST_PATH * SLOPE_STEP_METRES)
                }
            }
        }
    }

    @Test
    fun `rises and falls more than the long waves can`() {
        for (seed in HILL_SEEDS) {
            val world = World(seed)
            val heights = (0..HILL_STRETCH_METRES.toInt()).map { world.pathHeight(it.toDouble()) }
            val rise = heights.max() - heights.min()
            assertTrue("seed $seed rises $rise m", rise > MOST_THE_WAVES_RISE_METRES)
        }
    }

    @Test
    fun `has no sudden jumps in the ground along the walk`() {
        val world = World(3)
        for (stretch in listOf(NEAR_STRETCH, FAR_STRETCH)) {
            for (offset in listOf(0.0, 5.0, -40.0)) {
                assertGentle(stretch) { world.groundHeight(offset, it) }
            }
            assertGentle(stretch, world::pathCentre)
            assertGentle(stretch, world::pathHeight)
        }
    }

    @Test
    fun `has no sudden jumps in the ground from side to side`() {
        val world = World(3)
        for (distance in listOf(-16.0, 170.0, ONE_THOUSAND_KILOMETRES)) {
            assertGentle(-80.0..80.0) { world.groundHeight(it, distance) }
        }
    }

    @Test
    fun `has no sudden jumps in the colours`() {
        val world = World(3)
        for (stretch in listOf(NEAR_STRETCH, FAR_STRETCH)) {
            var previous = world.lookAt(stretch.start)
            for (distance in stepsAlong(stretch)) {
                val look = world.lookAt(distance)
                assertLooksMatch(previous, look, MOST_SHADE_CHANGE_PER_STEP.toFloat())
                previous = look
            }
        }
    }

    private fun stepsAlong(stretch: ClosedFloatingPointRange<Double>): Sequence<Double> {
        val count = ((stretch.endInclusive - stretch.start) / STEP_METRES).toInt()
        return (1..count).asSequence().map { stretch.start + it * STEP_METRES }
    }

    private fun assertGentle(stretch: ClosedFloatingPointRange<Double>, height: (Double) -> Double) {
        var previous = height(stretch.start)
        for (position in stepsAlong(stretch)) {
            val here = height(position)
            assertTrue("jump at $position", abs(here - previous) < MOST_HEIGHT_CHANGE_PER_STEP)
            previous = here
        }
    }

    private fun assertLooksMatch(expected: Look, actual: Look, tolerance: Float) {
        assertColoursMatch(expected.zenith, actual.zenith, tolerance)
        assertColoursMatch(expected.horizon, actual.horizon, tolerance)
        assertEquals(expected.grass.size, actual.grass.size)
        for ((shade, actualShade) in expected.grass.zip(actual.grass)) assertColoursMatch(shade, actualShade, tolerance)
        assertColoursMatch(expected.earth, actual.earth, tolerance)
        assertColoursMatch(expected.mount, actual.mount, tolerance)
        assertColoursMatch(expected.hill, actual.hill, tolerance)
        assertEquals(expected.snowline, actual.snowline, tolerance.toDouble())
        assertEquals(expected.snow, actual.snow, tolerance.toDouble())
    }

    private fun assertColoursMatch(expected: Colour, actual: Colour, tolerance: Float) {
        assertEquals(expected.red, actual.red, tolerance)
        assertEquals(expected.green, actual.green, tolerance)
        assertEquals(expected.blue, actual.blue, tolerance)
    }
}
