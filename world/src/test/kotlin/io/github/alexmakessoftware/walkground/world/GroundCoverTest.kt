package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_STARTS_AT_METRES = STRIP * STRIP_METRES

private const val LOWEST_ROLL = 0.0
private const val HIGHEST_ROLL = 0.999
private const val LOW_ROLL_FOR_THE_RIGHT = 0.25
private const val HIGH_ROLL_FOR_THE_LEFT = 0.75

private const val ALWAYS = 1.0
private const val UNSHADED = 1.0
private const val HALF_SHADE = 0.5

/** How likely a plant is to grow is its biome's amount as a share of the most. With this, it's certain. */
private const val EVERYTHING_GROWS = 0.0

/** The noise that decides where flowers grow is always between these. */
private const val FLOWERS_IN_ANY_PATCH = 0.0
private const val FLOWERS_IN_NO_PATCH = 1.0

/** The noise changes completely every metre, so a strip has plenty of patches. */
private const val METRE_WIDE_PATCHES = 1.0

/** Half the width of the path as it's drawn. */
private const val PATH_EDGE_METRES = 0.8

private val SNOWY_GRASS = colourOf(0xABCDEF)

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/**
 * Ground cover is what grows or lies on a strip, a short length of the walk, apart from its trees and mushrooms: tufts
 * of grass, flowers, rocks, shrubs and sometimes a fallen log. How much grows depends on the biome, which is a kind of
 * landscape, and on the level of detail.
 *
 * Positions are measured in metres: x to the left of straight ahead, y upwards, and z along the walk from the start of
 * the strip. Everything is decided by rolls, which are random numbers from 0 up to 1. These tests supply the same roll
 * for everything on a strip, so all its tufts are alike, and so are its flowers, rocks and shrubs.
 */
class GroundCoverTest {
    /** Every plant grows, flowers in any patch, and logs always turn up, unless a test says otherwise. */
    private fun World.coverFor(
        roll: Double,
        detail: Detail = Detail.MEDIUM,
        mostAmount: Double = EVERYTHING_GROWS,
        leastFlowerPatch: Double = FLOWERS_IN_ANY_PATCH,
        logChance: Double = ALWAYS,
        logSlopeShare: Double = 1.0,
    ): GroundCover = spawnGroundCover(
        STRIP,
        detail,
        FixedRandomiser(roll),
        mostTuftsAmount = mostAmount,
        leastTuftShade = UNSHADED,
        tuftShadeRange = 0.0,
        snowyGrass = SNOWY_GRASS,
        mostFlowerAmount = mostAmount,
        flowerPatchScale = METRE_WIDE_PATCHES,
        leastFlowerPatch = leastFlowerPatch,
        stemShade = HALF_SHADE,
        mostShrubsAmount = mostAmount,
        shrubShade = HALF_SHADE,
        logChance = logChance,
        logSlopeShare = logSlopeShare,
    )

    private fun evenlySpreadRolls(count: Int): List<Double> = List(count) { (it + 0.5) / count }

    private fun coversIn(biome: Biome): List<GroundCover> =
        evenlySpreadRolls(100).map { ScriptedWorld(biome = biome).coverFor(it) }

    /** Where the first of each kind of thing is, though a log's is the middle of its top. */
    private fun GroundCover.placeOfEachKind(): Map<String, Point> = mapOf(
        "tuft" to tufts.first().position,
        "flower" to flowers.first().position,
        "rock" to rocks.first().position,
        "shrub" to shrubs.first().position,
        "log" to checkNotNull(log).topMiddle,
    )

    private fun assertGrowsInProportion(amountIn: (Biome) -> Double, plantsIn: (GroundCover) -> List<Any>) {
        val mostAmount = 5.0
        val rolls = evenlySpreadRolls(1000)
        for (biome in Biome.entries) {
            val world = ScriptedWorld(biome = biome)
            val rollsThatGrow = rolls.count { plantsIn(world.coverFor(it, mostAmount = mostAmount)).isNotEmpty() }
            val expected = rolls.size * amountIn(biome) / mostAmount
            val withinOneRoll = if (amountIn(biome) == 0.0) 0.0 else 1.0
            assertEquals("$biome", expected, rollsThatGrow.toDouble(), withinOneRoll)
        }
    }

    @Test
    fun `grows tufts in proportion to the biome's amount`() = assertGrowsInProportion({ it.tufts }, { it.tufts })

    @Test
    fun `grows flowers in proportion to the biome's amount, and none where it's 0`() =
        assertGrowsInProportion({ it.flowerAmount }, { it.flowers })

    @Test
    fun `grows shrubs in proportion to the biome's amount`() = assertGrowsInProportion({ it.shrubs }, { it.shrubs })

    @Test
    fun `has more tufts, flowers and shrubs with more detail, but as many rocks`() {
        val covers = listOf(Detail.LOW, Detail.MEDIUM, Detail.HIGH).map { ScriptedWorld().coverFor(LOWEST_ROLL, it) }
        val (low, medium, high) = covers
        for (plants in listOf(GroundCover::tufts, GroundCover::flowers, GroundCover::shrubs)) {
            assertTrue("${plants.name}: low < medium", plants(low).size < plants(medium).size)
            assertTrue("${plants.name}: medium < high", plants(medium).size < plants(high).size)
        }
        assertTrue("has rocks", low.rocks.isNotEmpty())
        assertEquals(low.rocks.size, medium.rocks.size)
        assertEquals(low.rocks.size, high.rocks.size)
    }

    @Test
    fun `grows flowers only where the patch noise is high enough`() {
        val rolls = evenlySpreadRolls(100)
        fun placesWithFlowers(leastFlowerPatch: Double) =
            rolls.count { ScriptedWorld().coverFor(it, leastFlowerPatch = leastFlowerPatch).flowers.isNotEmpty() }
        val inSomePatches = placesWithFlowers(leastFlowerPatch = 0.5)
        assertEquals(rolls.size, placesWithFlowers(FLOWERS_IN_ANY_PATCH))
        assertEquals(0, placesWithFlowers(FLOWERS_IN_NO_PATCH))
        assertTrue("$inSomePatches of ${rolls.size}", inSomePatches in 1 until rolls.size)
    }

    @Test
    fun `has a log at the chance given`() {
        val oneInFour = 0.25
        val rolls = evenlySpreadRolls(100)
        val logs = rolls.count { ScriptedWorld().coverFor(it, logChance = oneInFour).log != null }
        assertEquals(rolls.size / 4, logs)
    }

    @Test
    fun `has logs in every biome but the desert, and none where most of the strip's start is desert`() {
        fun turningToDesert(progress: Double) = ScriptedWorld(
            biomes = { BiomeBlend(biomeBehind = Biome.SAVANNA, biomeAhead = Biome.DESERT, progress = progress) },
        )
        val biomesWithLogs = Biome.entries.filter { ScriptedWorld(biome = it).coverFor(LOWEST_ROLL).log != null }
        assertEquals(Biome.entries - Biome.DESERT, biomesWithLogs)
        assertNull(turningToDesert(progress = 0.75).coverFor(LOWEST_ROLL).log)
        assertNotNull(turningToDesert(progress = 0.25).coverFor(LOWEST_ROLL).log)
    }

    @Test
    fun `is anywhere along the strip, and off the path on either side`() {
        for (roll in listOf(LOWEST_ROLL, LOW_ROLL_FOR_THE_RIGHT, HIGH_ROLL_FOR_THE_LEFT, HIGHEST_ROLL)) {
            val side = if (roll < 0.5) -1 else 1
            for ((kind, place) in ScriptedWorld().coverFor(roll).placeOfEachKind()) {
                assertEquals("$kind along the strip", roll * STRIP_METRES, place.z, EXACTLY)
                assertTrue("$kind at ${place.x} m is off the path", side * place.x > PATH_EDGE_METRES)
            }
        }
    }

    @Test
    fun `keeps bigger rocks and shrubs further out, so that their near edge is no nearer the path`() {
        val smallMetres = 0.5
        val bigMetres = 5.0
        fun coverOfSize(metres: Double) = ScriptedWorld().spawnGroundCover(
            STRIP,
            Detail.MEDIUM,
            FixedRandomiser(LOWEST_ROLL),
            leastRockSize = metres,
            leastShrubSize = metres,
        )
        val small = coverOfSize(smallMetres)
        val big = coverOfSize(bigMetres)
        fun nearEdge(rock: Rock) = abs(rock.position.x) - rock.size
        fun nearEdge(shrub: Shrub) = abs(shrub.position.x) - shrub.size
        assertEquals(bigMetres, big.rocks.first().size, EXACTLY)
        assertEquals(bigMetres, big.shrubs.first().size, EXACTLY)
        assertEquals(nearEdge(small.rocks.first()), nearEdge(big.rocks.first()), EXACTLY)
        assertEquals(nearEdge(small.shrubs.first()), nearEdge(big.shrubs.first()), EXACTLY)
        assertTrue(nearEdge(big.rocks.first()) > PATH_EDGE_METRES)
        assertTrue(nearEdge(big.shrubs.first()) > PATH_EDGE_METRES)
    }

    @Test
    fun `follows a path that bends, each thing standing on the ground where it is`() {
        val metresLeftPerMetreAhead = 0.5
        val slopeToTheLeft = 0.3
        val slopeAhead = -0.2
        val bendingAndSloping = ScriptedWorld(
            pathCentres = { distance -> metresLeftPerMetreAhead * distance },
            groundHeights = { offset, distance -> slopeToTheLeft * offset + slopeAhead * distance },
        )
        for (roll in listOf(LOW_ROLL_FOR_THE_RIGHT, HIGH_ROLL_FOR_THE_LEFT)) {
            val onBend = bendingAndSloping.coverFor(roll).placeOfEachKind()
            for ((kind, onStraight) in ScriptedWorld().coverFor(roll).placeOfEachKind()) {
                val metresFromPath = onStraight.x
                val distance = STRIP_STARTS_AT_METRES + onStraight.z
                val metresAboveGround = onStraight.y
                val groundMetres = slopeToTheLeft * metresFromPath + slopeAhead * distance
                val after = onBend.getValue(kind)
                assertEquals(kind, metresLeftPerMetreAhead * distance + metresFromPath, after.x, EXACTLY)
                assertEquals(kind, groundMetres + metresAboveGround, after.y, EXACTLY)
                if (kind != "log") assertEquals(kind, 0.0, metresAboveGround, EXACTLY)
            }
        }
    }

    @Test
    fun `lays a log level on level ground, touching it and no more than half buried`() {
        val groundMetres = 7.0
        val levelGround = ScriptedWorld(pathHeights = { groundMetres })
        for (roll in listOf(LOWEST_ROLL, LOW_ROLL_FOR_THE_RIGHT, HIGH_ROLL_FOR_THE_LEFT, HIGHEST_ROLL)) {
            val log = checkNotNull(levelGround.coverFor(roll).log)
            val topAboveGround = log.topMiddle.y - groundMetres
            assertEquals(0.0, log.toFarEnd.y, EXACTLY)
            assertTrue("top is $topAboveGround m up", topAboveGround in LOG_RADIUS..2 * LOG_RADIUS)
        }
    }

    @Test
    fun `tilts a log by the share it's given of the slope between its ends, whichever way it points`() {
        val halfTheSlope = 0.5
        val slopeToTheLeft = 0.3
        val metresLeftPerMetreAhead = 0.5
        fun pathCentre(distance: Double) = metresLeftPerMetreAhead * distance

        // It rises to the left, and gets steeper along the strip.
        fun groundHeight(x: Double, z: Double) = slopeToTheLeft * x + z * z
        val hillside = ScriptedWorld(
            pathCentres = ::pathCentre,
            groundHeights = { offset, distance ->
                groundHeight(x = pathCentre(distance) + offset, z = distance - STRIP_STARTS_AT_METRES)
            },
        )
        for (roll in listOf(LOWEST_ROLL, LOW_ROLL_FOR_THE_RIGHT, HIGH_ROLL_FOR_THE_LEFT)) {
            val log = checkNotNull(hillside.coverFor(roll, logSlopeShare = halfTheSlope).log)
            val farEnd = log.topMiddle + log.toFarEnd
            val nearEnd = log.topMiddle - log.toFarEnd
            val groundRise = groundHeight(farEnd.x, farEnd.z) - groundHeight(nearEnd.x, nearEnd.z)
            assertEquals(halfTheSlope * groundRise, farEnd.y - nearEnd.y, EXACTLY)
        }
    }

    private fun assertColoursIn(biome: Biome, grass: List<Colour>, flowers: List<Colour>, leaf: List<Colour>) {
        val covers = coversIn(biome)
        val stem = grass.last().scaled(HALF_SHADE)
        val shrub = leaf.first().scaled(HALF_SHADE)
        assertEquals(grass.toSet(), covers.flatMap { it.tufts }.map { it.colour }.toSet())
        assertEquals(flowers.toSet(), covers.flatMap { it.flowers }.map { it.colour }.toSet())
        assertEquals(setOf(stem), covers.flatMap { it.flowers }.map { it.stemColour }.toSet())
        assertEquals(setOf(shrub), covers.flatMap { it.shrubs }.map { it.colour }.toSet())
    }

    @Test
    fun `takes the season's colours in a biome with none of its own`() {
        val season = ScriptedWorld().season
        assertColoursIn(Biome.MEADOW, season.grass, season.flowers, season.leaf)
    }

    @Test
    fun `takes the biome's own colours where it has them`() {
        val desert = Biome.DESERT
        assertColoursIn(
            desert,
            grass = checkNotNull(desert.grass),
            flowers = checkNotNull(desert.flowers),
            leaf = checkNotNull(desert.leaf),
        )
    }

    @Test
    fun `has pale tufts and snow-capped rocks only in snowy biomes`() {
        for (biome in Biome.entries) {
            val cover = ScriptedWorld(biome = biome).coverFor(LOWEST_ROLL)
            val isSnowy = biome == Biome.SNOWY_PINES
            assertEquals("$biome", isSnowy, cover.tufts.first().colour == SNOWY_GRASS)
            assertEquals("$biome", isSnowy, cover.rocks.first().hasSnowCap)
        }
    }

    @Test
    fun `takes its biome from where it is, and some from each where two meet`() {
        val middleOfStrip = STRIP_STARTS_AT_METRES + STRIP_METRES / 2
        val world = ScriptedWorld(biomes = { distance ->
            if (distance < middleOfStrip) {
                BiomeBlend(biomeBehind = Biome.MEADOW, biomeAhead = Biome.PINE_FOREST, progress = 0.5)
            } else {
                BiomeBlend(biomeBehind = Biome.SAVANNA, biomeAhead = Biome.DESERT, progress = 0.5)
            }
        })
        // The same roll says how far along the strip a thing is, and which of the two biomes there it belongs to.
        assertAllHasColoursOf(Biome.PINE_FOREST, world.coverFor(LOW_ROLL_FOR_THE_RIGHT))
        assertAllHasColoursOf(Biome.SAVANNA, world.coverFor(HIGH_ROLL_FOR_THE_LEFT))
    }

    /** For a [biome] with its own grass and leaves. A flower takes its stem's colour from the grass. */
    private fun assertAllHasColoursOf(biome: Biome, cover: GroundCover) {
        val grass = checkNotNull(biome.grass)
        val leaf = checkNotNull(biome.leaf)
        assertTrue("tufts of $biome", cover.tufts.first().colour in grass)
        assertEquals("flowers of $biome", grass.last().scaled(HALF_SHADE), cover.flowers.first().stemColour)
        assertEquals("rocks of $biome", biome.rock, cover.rocks.first().colour)
        assertEquals("shrubs of $biome", leaf.first().scaled(HALF_SHADE), cover.shrubs.first().colour)
    }
}
