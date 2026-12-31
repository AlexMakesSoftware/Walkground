package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STEP_METRES = 0.01
private const val MOST_HEIGHT_CHANGE_PER_STEP = 0.05
private const val MOST_SHADE_CHANGE_PER_STEP = 0.001

private const val ONE_THOUSAND_KILOMETRES = 1_000_000.0

private const val STEEPEST_PATH = 0.90
private const val SLOPE_STEP_METRES = 0.1
private const val HILL_STRETCH_METRES = 1000.0

private val HILL_SEEDS = listOf(0, 1, 3, 7, 1234, -5)

/** The first strip starts behind the walker, and several biome changes follow. */
private val NEAR_STRETCH = -100.0..900.0
private val FAR_STRETCH = ONE_THOUSAND_KILOMETRES..ONE_THOUSAND_KILOMETRES + 400

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

private const val SIDE_PATH_STRIPS = 13

/** How far along the ground's corners stray from their rows. */
private const val MOST_CORNER_JITTER_METRES = 0.6

class WorldTest {
    @Test
    fun `says which way the path is heading, with left being positive`() {
        val slantRadians = Math.toRadians(20.0)
        val metresLeftPerMetreAhead = tan(slantRadians)
        val headingLeft = ScriptedWorld(pathCentres = { distance -> metresLeftPerMetreAhead * distance })
        val headingRight = ScriptedWorld(pathCentres = { distance -> -metresLeftPerMetreAhead * distance })
        val anywhere = 50.0
        assertEquals(0.0, ScriptedWorld().pathDirection(anywhere), EXACTLY)
        assertEquals(slantRadians, headingLeft.pathDirection(anywhere), EXACTLY)
        assertEquals(-slantRadians, headingRight.pathDirection(anywhere), EXACTLY)
    }

    @Test
    fun `gives each kind of thing in each strip of each world its own random numbers, the same every time`() {
        fun firstRoll(seed: Int = 1, strip: Int = 2, randomStream: RandomStream = RandomStream.GROUND) =
            GeneratedWorld(seed).randomiserFor(strip, randomStream).nextFraction()
        assertEquals(firstRoll(), firstRoll(), 0.0)
        assertNotEquals("another world", firstRoll(), firstRoll(seed = 4))
        assertNotEquals("another strip", firstRoll(), firstRoll(strip = 4))
        assertNotEquals("another kind", firstRoll(), firstRoll(randomStream = RandomStream.TREES))
    }

    @Test
    fun `gives every strip along one side path the same one, and the other strips none`() {
        val anySeed = 1234
        val stretchStrips = 20
        val world = GeneratedWorld(anySeed, sidePathStretchStrips = stretchStrips)
        for (stretch in listOf(-3, -1, 0, 2)) {
            val strips = (0 until stretchStrips).map { stretch * stretchStrips + it }
            val along = strips.filter { world.sidePathIn(it) != null }
            assertEquals("$along", SIDE_PATH_STRIPS, along.size)
            assertEquals("$along", SIDE_PATH_STRIPS - 1, along.last() - along.first())
            val path = requireNotNull(world.sidePathIn(along.first()))
            for (strip in along) assertEquals(path, world.sidePathIn(strip))
            val meetingDistance = (if (path.joins) along.last() + 1 else along.first()) * STRIP_METRES
            assertEquals(meetingDistance, path.meetsAtDistance, MOST_CORNER_JITTER_METRES)
        }
    }

    @Test
    fun `starts in, and stays in, the biomes it's given`() {
        val anySeed = 1234
        for (only in Biome.entries) {
            val world = GeneratedWorld(anySeed, biomes = setOf(only))
            for (distance in listOf(0.0, 170.0, 5000.0)) {
                assertEquals(BiomeBlend(only, only, 0.0), world.biomesAt(distance).copy(progress = 0.0))
            }
        }
    }

    @Test
    fun `is the same every time for the same seed`() {
        val first = GeneratedWorld(1234)
        val second = GeneratedWorld(1234)
        for (distance in listOf(-16.0, 0.0, 170.0, 5000.0)) {
            assertEquals(first.groundHeight(9.0, distance), second.groundHeight(9.0, distance), 0.0)
            assertEquals(first.themeAt(distance), second.themeAt(distance))
        }
    }

    @Test
    fun `differs from seed to seed`() {
        assertNotEquals(GeneratedWorld(1).pathCentre(50.0), GeneratedWorld(2).pathCentre(50.0))
        assertNotEquals(GeneratedWorld(1).groundHeight(30.0, 50.0), GeneratedWorld(2).groundHeight(30.0, 50.0))
    }

    @Test
    fun `keeps the middle of the path level from side to side`() {
        val world = GeneratedWorld(7)
        for (distance in listOf(-16.0, 0.0, 333.3, ONE_THOUSAND_KILOMETRES)) {
            for (offset in listOf(-0.8, -0.3, 0.0, 0.5, 0.8)) {
                assertEquals(world.pathHeight(distance), world.groundHeight(offset, distance), 0.0)
            }
        }
    }

    @Test
    fun `never makes the path too steep`() {
        for (seed in HILL_SEEDS) {
            val world = GeneratedWorld(seed)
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
    fun `has no sudden jumps in the ground along the walk`() {
        val world = GeneratedWorld(3)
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
        val world = GeneratedWorld(3)
        for (distance in listOf(-16.0, 170.0, ONE_THOUSAND_KILOMETRES)) {
            assertGentle(-80.0..80.0) { world.groundHeight(it, distance) }
        }
    }

    @Test
    fun `has no sudden jumps in the colours`() {
        val world = GeneratedWorld(3)
        for (stretch in listOf(NEAR_STRETCH, FAR_STRETCH)) {
            var previous = world.themeAt(stretch.start)
            for (distance in stepsAlong(stretch)) {
                val theme = world.themeAt(distance)
                assertThemesMatch(previous, theme, MOST_SHADE_CHANGE_PER_STEP.toFloat())
                previous = theme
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

    private fun assertThemesMatch(expected: Theme, actual: Theme, tolerance: Float) {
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
