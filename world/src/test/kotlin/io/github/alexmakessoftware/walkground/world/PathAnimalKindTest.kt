package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ANIMAL_CHANCE = 1.0 / 3
private const val TOLERANCE = 1e-12
private const val STRIP_METRES = 16.0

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
    fun `shares 1 chance in 3 among the kinds that live in the strip's biome`() {
        val biomesSeen = mutableSetOf<Biome>()
        for (seed in 0 until 100) {
            val world = GeneratedWorld(seed)
            for (strip in 0 until 100) {
                val biome = world.biomesAt(strip * STRIP_METRES).mostly
                biomesSeen.add(biome)
                val kinds = EXPECTED_KINDS.getValue(biome)
                for (kind in PathAnimalKind.entries) {
                    val expected = if (kind in kinds) ANIMAL_CHANCE / kinds.size else 0.0
                    assertEquals("$kind in $biome", expected, world.chanceOf(kind, strip), TOLERANCE)
                }
            }
        }
        assertEquals(Biome.entries.toSet(), biomesSeen)
    }

    @Test
    fun `is mostly the biome further into the blend`() {
        assertTrue(BiomeBlend(Biome.MEADOW, Biome.DESERT, 0.49).mostly == Biome.MEADOW)
        assertTrue(BiomeBlend(Biome.MEADOW, Biome.DESERT, 0.5).mostly == Biome.DESERT)
    }
}
