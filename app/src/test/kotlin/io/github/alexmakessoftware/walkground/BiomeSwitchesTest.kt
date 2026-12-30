package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Biome
import org.junit.Assert.assertEquals
import org.junit.Test

private val ON_AND_OFF = listOf(true, false)

private val EVERY_COMBINATION = ON_AND_OFF.flatMap { forest ->
    ON_AND_OFF.flatMap { snow ->
        ON_AND_OFF.map { hotPlaces -> BiomeSwitches(forest, snow, hotPlaces) }
    }
}

class BiomeSwitchesTest {
    private val everyBiome = Biome.entries.toSet()

    @Test
    fun `allows every biome unless something is turned off`() {
        assertEquals(everyBiome, BiomeSwitches().biomes)
    }

    @Test
    fun `allows only the meadow when everything is off`() {
        assertEquals(setOf(Biome.MEADOW), BiomeSwitches(forest = false, snow = false, hotPlaces = false).biomes)
    }

    @Test
    fun `turning off snow removes only the snowy pines`() {
        assertEquals(everyBiome - Biome.SNOWY_PINES, BiomeSwitches(snow = false).biomes)
    }

    @Test
    fun `turning off hot places removes only the savanna and desert`() {
        assertEquals(everyBiome - setOf(Biome.SAVANNA, Biome.DESERT), BiomeSwitches(hotPlaces = false).biomes)
    }

    @Test
    fun `turning off forest removes the snowy pines too, even with snow left on`() {
        val woods = setOf(Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND)
        assertEquals(everyBiome - woods - Biome.SNOWY_PINES, BiomeSwitches(forest = false, snow = true).biomes)
    }

    @Test
    fun `leaves no allowed biome cut off from the meadow`() {
        for (switches in EVERY_COMBINATION) {
            assertEquals("$switches", switches.biomes, reachableFromMeadow(switches.biomes))
        }
    }

    private fun reachableFromMeadow(allowed: Set<Biome>): Set<Biome> {
        val reached = mutableSetOf(Biome.MEADOW)
        val toVisit = ArrayDeque(reached)
        while (toVisit.isNotEmpty()) {
            for (neighbour in toVisit.removeFirst().neighbours) {
                if (neighbour in allowed && reached.add(neighbour)) toVisit.add(neighbour)
            }
        }
        return reached
    }
}
