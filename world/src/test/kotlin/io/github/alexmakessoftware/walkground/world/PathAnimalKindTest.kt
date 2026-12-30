package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ANIMAL_CHANCE = 1.0 / 3
private const val STRIP = 3
private const val LOWEST_ROLL = 0.0

/** Divides into thirds, and then among 1, 2 or 3 kinds, with none left over. */
private const val ROLLS = 18

private val EVENLY_SPREAD_ROLLS = List(ROLLS) { (it + 0.5) / ROLLS }

/** Easy to halve and quarter. */
private const val EVEN_CHANCE = 0.5

private val EXPECTED_KINDS = mapOf(
    Biome.SNOWY_PINES to setOf(PathAnimalKind.PATH_BIRD, PathAnimalKind.SQUIRREL),
    Biome.PINE_FOREST to setOf(PathAnimalKind.PATH_BIRD, PathAnimalKind.SQUIRREL),
    Biome.BIRCH_WOOD to setOf(PathAnimalKind.PATH_BIRD, PathAnimalKind.SQUIRREL, PathAnimalKind.RABBIT),
    Biome.WOODLAND to setOf(PathAnimalKind.PATH_BIRD, PathAnimalKind.SQUIRREL, PathAnimalKind.RABBIT),
    Biome.MEADOW to setOf(PathAnimalKind.PATH_BIRD, PathAnimalKind.RABBIT),
    Biome.SAVANNA to setOf(PathAnimalKind.PATH_BIRD),
    Biome.DESERT to setOf(PathAnimalKind.LIZARD),
)

class PathAnimalKindTest {
    @Test
    fun `gives an animal 1 time in 3, shared equally among the kinds that live in the biome`() {
        for (biome in Biome.entries) {
            val chosen = EVENLY_SPREAD_ROLLS.mapNotNull { chooseAnimalKindFor(biome, it) }
            val kinds = EXPECTED_KINDS.getValue(biome)
            val eachKindsShare = (ROLLS * ANIMAL_CHANCE / kinds.size).toInt()
            assertEquals("$biome", kinds.associateWith { eachKindsShare }, chosen.groupingBy { it }.eachCount())
        }
    }

    @Test
    fun `shares the low rolls among the kinds in the order they're listed, and gives the rest none`() {
        fun kindFor(roll: Double) = chooseAnimalKindFor(Biome.MEADOW, roll, EVEN_CHANCE)
        val eachKindsShare = EVEN_CHANCE / 2
        assertEquals(PathAnimalKind.PATH_BIRD, kindFor(0.0))
        assertEquals(PathAnimalKind.RABBIT, kindFor(eachKindsShare))
        assertNull(kindFor(EVEN_CHANCE))
    }

    @Test
    fun `chooses from the kinds that live where the strip is`() {
        val oneStripOfDesert = ScriptedWorld(biomes = { distance ->
            val here = if (stripAt(distance) == STRIP) Biome.DESERT else Biome.MEADOW
            BiomeBlend(from = here, to = here, progress = 0.0)
        })
        assertEquals(PathAnimalKind.LIZARD, oneStripOfDesert.chooseAnimalKindFor(STRIP, LOWEST_ROLL))
        assertEquals(PathAnimalKind.PATH_BIRD, oneStripOfDesert.chooseAnimalKindFor(STRIP - 1, LOWEST_ROLL))
        assertEquals(PathAnimalKind.PATH_BIRD, oneStripOfDesert.chooseAnimalKindFor(STRIP + 1, LOWEST_ROLL))
    }

    @Test
    fun `is mostly the biome further into the blend`() {
        assertTrue(BiomeBlend(Biome.MEADOW, Biome.DESERT, 0.49).mostly == Biome.MEADOW)
        assertTrue(BiomeBlend(Biome.MEADOW, Biome.DESERT, 0.5).mostly == Biome.DESERT)
    }
}
