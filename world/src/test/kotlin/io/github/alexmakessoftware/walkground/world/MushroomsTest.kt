package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_STARTS_AT_METRES = STRIP * STRIP_METRES

private const val LOWEST_ROLL = 0.0
private const val HIGHEST_ROLL = 0.999999

/** More than enough for everything about a cluster and its first mushroom. */
private val ROLLS_TO_VARY = 0 until 15

// The clusters asked for. They're chosen for easy sums, and needn't match the app's.
private const val ALWAYS = 1.0
private const val FEWEST = 2
private const val MOST = 5
private const val RADIUS_METRES = 0.5
private const val NEAREST_TO_PATH_METRES = 2.0
private const val FURTHEST_FROM_PATH_METRES = 4.0
private val CAP_COLOURS = listOf(colourOf(0xFF0000), colourOf(0x00FF00), colourOf(0x0000FF))

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/** The highest roll is just short of 1, so what it gives is just short of the limit. */
private const val ALMOST_EXACTLY = 0.001

/**
 * Mushrooms grow beside the path in small clusters, all with the same colour of cap. A strip, which is a short length
 * of the walk, has one cluster or none.
 *
 * A mushroom's position is measured in metres: x to the left of straight ahead, y upwards, and z along the walk from
 * the start of its strip. Everything about it is decided by rolls, which are random numbers from 0 up to 1. These tests
 * supply them.
 */
class MushroomsTest {
    private fun World.clusterFor(random: Randomiser, chance: Double = ALWAYS): List<Mushroom> = spawnMushrooms(
        STRIP,
        random,
        clusterChance = chance,
        fewestInCluster = FEWEST,
        mostInCluster = MOST,
        clusterRadius = RADIUS_METRES,
        nearestToPath = NEAREST_TO_PATH_METRES,
        furthestFromPath = FURTHEST_FROM_PATH_METRES,
        capColours = CAP_COLOURS,
    )

    private fun evenlySpreadRolls(count: Int): List<Double> = List(count) { (it + 0.5) / count }

    /** Gives the highest roll every time, except where [exceptions] has another. The first roll is number 0. */
    private class HighestRollExcept(private val exceptions: Map<Int, Double>) : Randomiser {
        private var given = 0

        override fun nextFraction(): Double = exceptions[given++] ?: HIGHEST_ROLL
    }

    /**
     * Puts clusters at the limits, with mushrooms at their front, back and both sides. That takes the highest roll for
     * everything but one or two things, such as where the cluster is and which way a mushroom is from its middle. So
     * every two rolls are tried, whatever they decide. The quarters matter because one roll is a direction.
     */
    private fun World.clustersForEveryMixOfExtremeRolls(): List<List<Mushroom>> {
        val otherExtremes = listOf(LOWEST_ROLL, 0.25, 0.5, 0.75)
        val exceptions = ROLLS_TO_VARY.flatMap { number -> otherExtremes.map { roll -> number to roll } }
        return exceptions.flatMap { one ->
            exceptions.map { other -> clusterFor(HighestRollExcept(mapOf(one, other))) }
        }
    }

    @Test
    fun `grow only in the biomes that have them`() {
        val biomesWithClusters = Biome.entries.filter { biome ->
            ScriptedWorld(biome = biome).clusterFor(FixedRandomiser(LOWEST_ROLL)).isNotEmpty()
        }
        assertEquals(Biome.entries.filter { it.mushrooms }, biomesWithClusters)
    }

    @Test
    fun `depend on the biome where the cluster is, not elsewhere in the strip`() {
        val middleOfStrip = STRIP_STARTS_AT_METRES + STRIP_METRES / 2
        val meadowThenDesert = ScriptedWorld(biomes = { distance ->
            val biome = if (distance < middleOfStrip) Biome.MEADOW else Biome.DESERT
            BiomeBlend(biomeBehind = biome, biomeAhead = biome, progress = 0.0)
        })
        val inFirstHalf = FixedRandomiser(0.25)
        val inSecondHalf = FixedRandomiser(0.75)
        assertTrue(meadowThenDesert.clusterFor(inFirstHalf).isNotEmpty())
        assertTrue(meadowThenDesert.clusterFor(inSecondHalf).isEmpty())
    }

    @Test
    fun `grow in part of the places where a biome that has them meets one that doesn't`() {
        val halfDesertHalfMeadow = ScriptedWorld(
            biomes = { BiomeBlend(biomeBehind = Biome.DESERT, biomeAhead = Biome.MEADOW, progress = 0.5) },
        )
        val rolls = evenlySpreadRolls(100)
        val clusters = rolls.count { halfDesertHalfMeadow.clusterFor(FixedRandomiser(it)).isNotEmpty() }
        assertEquals(rolls.size / 2, clusters)
    }

    @Test
    fun `turn up at the chance given, and otherwise there are none`() {
        val oneInFour = 0.25
        val rolls = evenlySpreadRolls(100)
        val clusters = rolls.count { ScriptedWorld().clusterFor(FixedRandomiser(it), oneInFour).isNotEmpty() }
        assertEquals(rolls.size / 4, clusters)
    }

    @Test
    fun `have every size of cluster from the fewest to the most, equally often`() {
        val sizes = (FEWEST..MOST).toList()
        val clusters = evenlySpreadRolls(sizes.size).map { ScriptedWorld().clusterFor(FixedRandomiser(it)) }
        assertEquals(sizes, clusters.map { it.size })
    }

    @Test
    fun `grow on either side of the path, right up to the limits but never past them`() {
        val straightPath = ScriptedWorld()
        val mushrooms = straightPath.clustersForEveryMixOfExtremeRolls().flatten()
        val metresOut = mushrooms.map { abs(it.position.x) }
        assertTrue("some on the left", mushrooms.any { it.position.x > 0 })
        assertTrue("some on the right", mushrooms.any { it.position.x < 0 })
        assertEquals(NEAREST_TO_PATH_METRES, metresOut.min(), ALMOST_EXACTLY)
        assertEquals(FURTHEST_FROM_PATH_METRES, metresOut.max(), ALMOST_EXACTLY)
    }

    @Test
    fun `grow from one end of the strip to the other, but never outside it`() {
        val metresIntoStrip = ScriptedWorld().clustersForEveryMixOfExtremeRolls().flatten().map { it.position.z }
        assertEquals(0.0, metresIntoStrip.min(), ALMOST_EXACTLY)
        assertEquals(STRIP_METRES, metresIntoStrip.max(), ALMOST_EXACTLY)
    }

    @Test
    fun `stand close together, within the size of a cluster`() {
        fun metresApart(one: Mushroom, other: Mushroom) =
            hypot(one.position.x - other.position.x, one.position.z - other.position.z)
        val widths = ScriptedWorld().clustersForEveryMixOfExtremeRolls().map { cluster ->
            cluster.maxOf { one -> cluster.maxOf { other -> metresApart(one, other) } }
        }
        assertEquals(2 * RADIUS_METRES, widths.max(), ALMOST_EXACTLY)
    }

    @Test
    fun `follow a path that bends, each standing on the ground where it is`() {
        val metresLeftPerMetreAhead = 0.5
        val slopeToTheLeft = 0.3
        val slopeAhead = -0.2
        val straight = ScriptedWorld()
        val bendingAndSloping = ScriptedWorld(
            pathCentres = { distance -> metresLeftPerMetreAhead * distance },
            groundHeights = { offset, distance -> slopeToTheLeft * offset + slopeAhead * distance },
        )
        val onStraight = straight.clustersForEveryMixOfExtremeRolls().flatten()
        val onBend = bendingAndSloping.clustersForEveryMixOfExtremeRolls().flatten()
        assertEquals(onStraight.size, onBend.size)
        for ((before, after) in onStraight.zip(onBend)) {
            val metresFromPath = before.position.x
            val distance = STRIP_STARTS_AT_METRES + before.position.z
            assertEquals(metresLeftPerMetreAhead * distance + metresFromPath, after.position.x, EXACTLY)
            assertEquals(slopeToTheLeft * metresFromPath + slopeAhead * distance, after.position.y, EXACTLY)
            assertEquals(before.position.z, after.position.z, EXACTLY)
        }
    }

    @Test
    fun `have one cap colour to a cluster, and every colour turns up`() {
        val coloursOfClusters =
            ScriptedWorld().clustersForEveryMixOfExtremeRolls().map { cluster -> cluster.map { it.colour }.toSet() }
        for (colours in coloursOfClusters) assertEquals("one colour in $colours", 1, colours.size)
        assertEquals(CAP_COLOURS.toSet(), coloursOfClusters.flatten().toSet())
    }
}
