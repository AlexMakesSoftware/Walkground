package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3

private const val LEFT_ROLL = 0.75
private const val RIGHT_ROLL = 0.25
private const val LOWEST_ROLL = 0.0

/** No noise is this low, so trees can grow anywhere. */
private const val NO_CLEARINGS = -1.0

/** No noise is this high. */
private const val ABOVE_ANY_NOISE = 2.0

/**
 * Added to [NO_CLEARINGS] in proportion to the clearing roll. The lowest roll then leaves no clearing, and
 * [HIGH_CLEARING_ROLL] makes one, whatever the noise.
 */
private const val CLEARING_RANGE_THE_ROLL_DECIDES = 2 * (ABOVE_ANY_NOISE - NO_CLEARINGS)
private const val HIGH_CLEARING_ROLL = 0.75

/** The kind of tree then depends only on its roll. */
private const val NO_GROVES = 0.0

private const val LEAST_TRUNK_OFFSET_METRES = 3.7
private const val LEAST_WIDE_TRUNK_OFFSET_METRES = 5.2
private const val LEAST_TREE_SPACING_METRES = 2.6

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/**
 * Trees grow beside the path. A strip, which is a short length of the walk, is given a number of tries at growing one.
 * A tree's position is measured in metres: x to the left of straight ahead, y upwards, and z along the walk from its
 * start. Everything about it is decided by rolls, which are random numbers from 0 up to 1. These tests supply them.
 */
class TreeTest {
    /**
     * Gives the rolls for one try after another, in the order the code asks for them. [out] is how far from the path,
     * [along] how far through the strip, [kind] which kind, [amount] whether the biome grows a tree there at all, and
     * [biome] which of two biomes it belongs to where they meet, and [clearing] how ragged the edge of a clearing is.
     * Size and shape get the lowest roll. A try that's turned down for its [amount] roll doesn't ask about clearings,
     * so [asksAboutClearing] must then be false, to keep the rolls in step.
     */
    private class TreeRolls(
        private val side: Double,
        private val out: Double,
        private val along: (tryNumber: Int) -> Double,
        private val kind: Double,
        private val amount: Double,
        private val asksAboutClearing: Boolean = true,
        private val biome: Double = LOWEST_ROLL,
        private val clearing: Double = LOWEST_ROLL,
    ) : Randomiser {
        private var given = 0

        override fun nextFraction(): Double {
            val beforeClearing =
                listOf(side, out, along(given / rollsPerTry), kind, LOWEST_ROLL, LOWEST_ROLL, biome, amount)
            val rolls = if (asksAboutClearing) beforeClearing + clearing else beforeClearing
            return rolls[given++ % rolls.size]
        }

        private val rollsPerTry = if (asksAboutClearing) 9 else 8
    }

    private fun World.treesFor(random: Randomiser): List<Tree> =
        spawnTrees(
            STRIP,
            Detail.HIGH,
            random,
            leastClearing = NO_CLEARINGS,
            clearingRange = CLEARING_RANGE_THE_ROLL_DECIDES,
            groveStrength = NO_GROVES,
        )

    /** Every try is at the same spot, so there's room for only one tree, or none. */
    private fun World.treesAt(
        side: Double = LEFT_ROLL,
        out: Double = 0.5,
        kind: Double = 0.5,
        amount: Double = LOWEST_ROLL,
        along: Double = 0.5,
        asksAboutClearing: Boolean = true,
        biome: Double = LOWEST_ROLL,
        clearing: Double = LOWEST_ROLL,
    ): List<Tree> = treesFor(TreeRolls(side, out, { along }, kind, amount, asksAboutClearing, biome, clearing))

    private fun evenlySpreadRolls(count: Int): List<Double> = List(count) { (it + 0.5) / count }

    private val outRolls = listOf(LOWEST_ROLL) + evenlySpreadRolls(100)

    @Test
    fun `keep their trunks off the path, on either side`() {
        val narrowTreesOnly = ScriptedWorld(biome = Biome.SNOWY_PINES)
        val left = outRolls.flatMap { narrowTreesOnly.treesAt(LEFT_ROLL, out = it) }.map { it.position.x }
        val right = outRolls.flatMap { narrowTreesOnly.treesAt(RIGHT_ROLL, out = it) }.map { it.position.x }
        assertEquals(LEAST_TRUNK_OFFSET_METRES, left.min(), EXACTLY)
        assertEquals(-LEAST_TRUNK_OFFSET_METRES, right.max(), EXACTLY)
    }

    @Test
    fun `stand further out when they're wide`() {
        val wideTreesOnly = ScriptedWorld(biome = Biome.SAVANNA)
        // The savanna's kinds of tree, and a roll that gives each.
        val kindRolls = mapOf(TreeKind.BROADLEAF to 0.0, TreeKind.ACACIA to 0.5)
        for ((kind, kindRoll) in kindRolls) {
            for (side in listOf(LEFT_ROLL, RIGHT_ROLL)) {
                val trees = outRolls.flatMap { wideTreesOnly.treesAt(side, out = it, kind = kindRoll) }
                val metresOut = trees.map { abs(it.position.x) }
                assertEquals(setOf(kind), trees.map { it.kind }.toSet())
                assertTrue("$kind $metresOut", metresOut.min() >= LEAST_WIDE_TRUNK_OFFSET_METRES)
            }
        }
    }

    @Test
    fun `are only of the kinds the biome has`() {
        for (biome in Biome.entries) {
            val world = ScriptedWorld(biome = biome)
            val kinds = evenlySpreadRolls(100).flatMap { world.treesAt(kind = it) }.map { it.kind }.toSet()
            assertEquals("$biome", biome.treeMix.keys, kinds)
        }
    }

    @Test
    fun `record the biome they stand in`() {
        val middleOfStrip = (STRIP + 0.5) * STRIP_METRES
        val pinesThenSavanna = ScriptedWorld(biomes = { distance ->
            val biome = if (distance < middleOfStrip) Biome.PINE_FOREST else Biome.SAVANNA
            BiomeBlend(biomeBehind = biome, biomeAhead = biome, progress = 0.0)
        })
        assertEquals(Biome.PINE_FOREST, pinesThenSavanna.treesAt(along = 0.25).single().biome)
        assertEquals(Biome.SAVANNA, pinesThenSavanna.treesAt(along = 0.75).single().biome)
    }

    @Test
    fun `belong to either biome where two meet`() {
        val shareOfSavanna = 0.5
        val whereTheyMeet = ScriptedWorld(biomes = { BiomeBlend(Biome.PINE_FOREST, Biome.SAVANNA, shareOfSavanna) })
        val savannaTree = whereTheyMeet.treesAt(biome = shareOfSavanna / 2).single()
        val pineForestTree = whereTheyMeet.treesAt(biome = shareOfSavanna * 1.5).single()
        assertEquals(Biome.SAVANNA, savannaTree.biome)
        assertEquals(Biome.PINE_FOREST, pineForestTree.biome)
    }

    @Test
    fun `grow as often as the biome's amount of trees says, and otherwise not at all`() {
        for (biome in Biome.entries) {
            val world = ScriptedWorld(biome = biome)
            val rolls = evenlySpreadRolls(100)
            val grown = rolls.count { world.treesAt(amount = it, asksAboutClearing = it <= biome.trees).isNotEmpty() }
            assertEquals("$biome", (biome.trees * rolls.size).roundToInt(), grown)
        }
    }

    @Test
    fun `leave a clearing or not according to the roll, which gives clearings ragged edges`() {
        val world = ScriptedWorld()
        assertEquals(1, world.treesAt(clearing = LOWEST_ROLL).size)
        assertEquals(0, world.treesAt(clearing = HIGH_CLEARING_ROLL).size)
    }

    @Test
    fun `are never too close together`() {
        val metresBetweenTries = 0.2
        val creepingAlong = TreeRolls(
            LEFT_ROLL,
            out = 0.5,
            along = { tryNumber -> tryNumber * metresBetweenTries / STRIP_METRES },
            kind = 0.5,
            amount = LOWEST_ROLL,
        )
        val distances = ScriptedWorld().treesFor(creepingAlong).map { it.position.z }
        val gaps = distances.zipWithNext { nearer, further -> further - nearer }
        assertTrue(gaps.isNotEmpty())
        for (gap in gaps) {
            // The first try far enough on is taken, give or take one try for rounding.
            assertTrue("$gap", gap >= LEAST_TREE_SPACING_METRES - EXACTLY)
            assertTrue("$gap", gap <= LEAST_TREE_SPACING_METRES + metresBetweenTries + EXACTLY)
        }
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
        for (side in listOf(LEFT_ROLL, RIGHT_ROLL)) {
            val before = straight.treesAt(side).single()
            val after = bendingAndSloping.treesAt(side).single()
            val metresFromPath = before.position.x
            val distance = before.position.z
            assertEquals(metresLeftPerMetreAhead * distance + metresFromPath, after.position.x, EXACTLY)
            assertEquals(slopeToTheLeft * metresFromPath + slopeAhead * distance, after.position.y, EXACTLY)
            assertEquals(distance, after.position.z, EXACTLY)
        }
    }
}
