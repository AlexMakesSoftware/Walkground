package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private const val STRIP_METRES = 16.0
private const val TOLERANCE = 1e-9
private const val DRAWN_TOLERANCE = 1e-5

private const val TUFT_TRIES = 170
private const val MOST_TUFTS_AMOUNT = 1.9
private const val SHRUB_TRIES = 8
private const val MOST_SHRUBS_AMOUNT = 1.1
private const val ROCKS = 5
private const val LOG_CHANCE = 0.22
private const val AMOUNT_TOLERANCE_SHARE = 0.06
private const val LOG_CHANCE_TOLERANCE = 0.03

/** A meadow has six times the flowers of a woodland. */
private const val WOODLAND_FLOWERS_SHARE = 0.5 / 3
private const val FLOWERS_SHARE_TOLERANCE = 0.03

private val TUFT_OFFSETS = 1.05..14.05
private val TUFT_HEIGHTS = 0.22..0.62
private val FLOWER_OFFSETS = 1.3..12.3
private val FLOWER_HEIGHTS = 0.22..0.5
private val FLOWER_HEAD_SIZES = 0.06..0.12
private val ROCK_OFFSETS_BESIDES_SIZE = 2.2..16.2
private val ROCK_SIZES = 0.18..1.48
private val SHRUB_OFFSETS_BESIDES_SIZE = 2.6..18.6
private val SHRUB_SIZES = 0.35..0.85
private val LOG_OFFSETS = 2.9..4.9
private val LOG_HALF_LENGTHS = 1.3..2.5
private val TUFT_SHADES = 0.9..1.2
private const val STEM_SHADE = 0.85
private const val SHRUB_SHADE = 0.9
private const val COLOUR_TOLERANCE = 1e-5
private val SNOWY_GRASS = Colour(0.72f, 0.68f, 0.52f)

private const val SHARE_OF_SLOPE_FOLLOWED = 0.8
private const val SLOPE_ACROSS = 0.3
private const val SLOPE_ALONG = -0.5
private const val TOP_ABOVE_FOOT = 0.408
private const val LOG_RADIUS = 0.24

private const val CORNERS_PER_SIDE = 12
private const val NEAR_END_CORNER = 8
private const val FAR_END_CORNER = 11

private val FOOT = Point(4.0, 2.0, 7.0)
private val LOG_SEEDS = 0 until 20

private val SEEDS = 0 until 40
private val STRIPS = 0 until 60

private class CoveredStrip(val world: World, val strip: Int) {
    val cover = world.groundCoverIn(strip, Detail.MEDIUM)
    val biomes = listOf(strip * STRIP_METRES, (strip + 1) * STRIP_METRES)
        .map { world.biomesAt(it) }
        .flatMap { listOf(it.from, it.to) }
        .toSet()

    /** How far to the side of the path. */
    fun metresOut(position: Point): Double =
        abs(position.x - world.pathCentre(strip * STRIP_METRES + position.z))

    fun assertOnTheGround(position: Point) {
        assertTrue(position.z in 0.0..STRIP_METRES)
        val distance = strip * STRIP_METRES + position.z
        val ground = world.groundHeight(position.x - world.pathCentre(distance), distance)
        assertEquals(ground, position.y, TOLERANCE)
    }
}

class GroundCoverTest {
    private fun stripsOf(biome: Biome): List<CoveredStrip> =
        COVERED_STRIPS.filter { it.biomes == setOf(biome) }.also { assertTrue("$biome", it.isNotEmpty()) }

    private fun assertWithin(range: ClosedFloatingPointRange<Double>, value: Double) {
        if (value < range.start - TOLERANCE || value > range.endInclusive + TOLERANCE) fail("$value isn't in $range")
    }

    private fun isShadeOf(plain: Colour, shades: ClosedFloatingPointRange<Double>, colour: Colour): Boolean {
        val shade = (colour.red / plain.red).toDouble()
        return shade in shades.start - COLOUR_TOLERANCE..shades.endInclusive + COLOUR_TOLERANCE &&
            abs(colour.green - plain.green * shade) < COLOUR_TOLERANCE &&
            abs(colour.blue - plain.blue * shade) < COLOUR_TOLERANCE
    }

    @Test
    fun `has as many tufts, shrubs and rocks as its biome should`() {
        for (biome in Biome.entries) {
            val covers = stripsOf(biome).map { it.cover }
            val tufts = TUFT_TRIES * min(1.0, biome.tufts / MOST_TUFTS_AMOUNT)
            val shrubs = SHRUB_TRIES * min(1.0, biome.shrubs / MOST_SHRUBS_AMOUNT)
            assertEquals("$biome", tufts, covers.map { it.tufts.size }.average(), TUFT_TRIES * AMOUNT_TOLERANCE_SHARE)
            val shrubTolerance = SHRUB_TRIES * AMOUNT_TOLERANCE_SHARE
            assertEquals("$biome", shrubs, covers.map { it.shrubs.size }.average(), shrubTolerance)
            assertTrue(covers.all { it.rocks.size == ROCKS })
        }
    }

    @Test
    fun `has flowers only where they grow, and most in a meadow`() {
        fun flowersIn(biome: Biome): Double = stripsOf(biome).map { it.cover.flowers.size }.average()
        for (biome in Biome.entries) assertEquals("$biome", biome.flowerAmount > 0, flowersIn(biome) > 0)
        val share = flowersIn(Biome.WOODLAND) / flowersIn(Biome.MEADOW)
        assertEquals(WOODLAND_FLOWERS_SHARE, share, FLOWERS_SHARE_TOLERANCE)
    }

    @Test
    fun `has a log on about 1 strip in 5, but never in the desert`() {
        assertTrue(stripsOf(Biome.DESERT).all { it.cover.log == null })
        val elsewhere = COVERED_STRIPS.filter { Biome.DESERT !in it.biomes }
        val share = elsewhere.count { it.cover.log != null }.toDouble() / elsewhere.size
        assertEquals(LOG_CHANCE, share, LOG_CHANCE_TOLERANCE)
    }

    @Test
    fun `has more tufts, flowers and shrubs with more detail, but as many rocks`() {
        val covers = Detail.entries.map { detail -> SEEDS.map { World(it).groundCoverIn(strip = 3, detail) } }
        fun amounts(count: (GroundCover) -> Int): List<Int> = covers.map { it.sumOf(count) }
        for (amounts in listOf(amounts { it.tufts.size }, amounts { it.flowers.size }, amounts { it.shrubs.size })) {
            assertEquals(amounts.distinct().sorted(), amounts)
        }
        assertEquals(1, amounts { it.rocks.size }.distinct().size)
    }

    @Test
    fun `stands on the ground, as far from the path as it should`() {
        for (one in COVERED_STRIPS) {
            for (tuft in one.cover.tufts) {
                one.assertOnTheGround(tuft.position)
                assertWithin(TUFT_OFFSETS, one.metresOut(tuft.position))
            }
            for (flower in one.cover.flowers) {
                one.assertOnTheGround(flower.position)
                assertWithin(FLOWER_OFFSETS, one.metresOut(flower.position))
            }
            for (rock in one.cover.rocks) {
                one.assertOnTheGround(rock.position)
                assertWithin(ROCK_OFFSETS_BESIDES_SIZE, one.metresOut(rock.position) - rock.size)
            }
            for (shrub in one.cover.shrubs) {
                one.assertOnTheGround(shrub.position)
                assertWithin(SHRUB_OFFSETS_BESIDES_SIZE, one.metresOut(shrub.position) - shrub.size)
            }
            one.cover.log?.let { log ->
                one.assertOnTheGround(log.topMiddle - Point(0.0, TOP_ABOVE_FOOT, 0.0))
                assertWithin(LOG_OFFSETS, one.metresOut(log.topMiddle))
            }
        }
    }

    @Test
    fun `comes in the right sizes`() {
        for (cover in COVERED_STRIPS.map { it.cover }) {
            for (tuft in cover.tufts) assertWithin(TUFT_HEIGHTS, tuft.height)
            for (flower in cover.flowers) {
                assertWithin(FLOWER_HEIGHTS, flower.height)
                assertWithin(FLOWER_HEAD_SIZES, flower.headSize)
            }
            for (rock in cover.rocks) assertWithin(ROCK_SIZES, rock.size)
            for (shrub in cover.shrubs) assertWithin(SHRUB_SIZES, shrub.size)
            cover.log?.let { assertWithin(LOG_HALF_LENGTHS, hypot(it.toFarEnd.x, it.toFarEnd.z)) }
        }
    }

    @Test
    fun `takes its colours from its biome, or the season`() {
        for (biome in Biome.entries) {
            for (one in stripsOf(biome)) {
                val season = one.world.season
                val grass = biome.grass ?: season.grass
                val tuftColours = if (biome.snow > 0) listOf(SNOWY_GRASS) else grass
                for (tuft in one.cover.tufts) {
                    if (tuftColours.none { isShadeOf(it, TUFT_SHADES, tuft.colour) }) fail("$biome $tuft")
                }
                for (flower in one.cover.flowers) {
                    assertTrue(flower.colour in (biome.flowers ?: season.flowers))
                    assertEquals(grass[1].scaled(STEM_SHADE), flower.stemColour)
                }
                for (rock in one.cover.rocks) {
                    assertEquals(biome.rock, rock.colour)
                    assertEquals(biome.snow > 0, rock.hasSnowCap)
                }
                val leaf = (biome.leaf ?: season.leaf)[0].scaled(SHRUB_SHADE)
                for (shrub in one.cover.shrubs) assertEquals(leaf, shrub.colour)
            }
        }
    }

    @Test
    fun `is always the same for the same seed, strip and detail`() {
        for (detail in Detail.entries) {
            for (strip in listOf(-3, 0, 9)) {
                assertEquals(World(7).groundCoverIn(strip, detail), World(7).groundCoverIn(strip, detail))
            }
        }
    }

    private fun evenSlope(x: Double, z: Double): Double =
        FOOT.y + SLOPE_ACROSS * (x - FOOT.x) + SLOPE_ALONG * (z - FOOT.z)

    @Test
    fun `lays a log level on level ground`() {
        for (seed in LOG_SEEDS) {
            assertEquals(0.0, logOrientation(FOOT, SeededRandom(seed)) { _, _ -> FOOT.y }.toFarEnd.y, TOLERANCE)
        }
    }

    @Test
    fun `lays a log along 80 percent of an even slope`() {
        for (seed in LOG_SEEDS) {
            val level = logOrientation(FOOT, SeededRandom(seed)) { _, _ -> FOOT.y }
            val sloped = logOrientation(FOOT, SeededRandom(seed), ::evenSlope)
            val (x, y, z) = sloped.toFarEnd
            assertEquals(SHARE_OF_SLOPE_FOLLOWED * (SLOPE_ACROSS * x + SLOPE_ALONG * z), y, TOLERANCE)
            assertEquals(level.toFarEnd, Point(x, 0.0, z))
            assertEquals(level.topMiddle, sloped.topMiddle)
            assertEquals(FOOT.y + TOP_ABOVE_FOOT, sloped.topMiddle.y, TOLERANCE)
        }
    }

    @Test
    fun `draws a log where it lies`() {
        for (seed in LOG_SEEDS) {
            val log = logOrientation(FOOT, SeededRandom(seed), ::evenSlope)
            val corners = Mesh().also { it.addLogToMesh(log) }.corners
            val middle = log.topMiddle - Point(0.0, LOG_RADIUS, 0.0)
            for (side in corners.chunked(CORNERS_PER_SIDE)) {
                assertSamePoint(middle - log.toFarEnd, side[NEAR_END_CORNER])
                assertSamePoint(middle + log.toFarEnd, side[FAR_END_CORNER])
            }
        }
    }

    private fun assertSamePoint(expected: Point, actual: Point) {
        assertEquals(expected.x, actual.x, DRAWN_TOLERANCE)
        assertEquals(expected.y, actual.y, DRAWN_TOLERANCE)
        assertEquals(expected.z, actual.z, DRAWN_TOLERANCE)
    }

    private companion object {
        val COVERED_STRIPS by lazy {
            SEEDS.flatMap { seed -> World(seed).let { world -> STRIPS.map { CoveredStrip(world, it) } } }
        }
    }
}
