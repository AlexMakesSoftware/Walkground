package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

class BiomePlantsTest {
    @Test
    fun `grows in each biome what the prototype does`() {
        assertEquals(Biome.entries, PROTOTYPE_BIOME_PLANTS.map { it.biome })
        for (expected in PROTOTYPE_BIOME_PLANTS) {
            val biome = expected.biome
            assertEquals("$biome trees of each kind", expected.treeMix, biome.treeMix)
            assertEquals("$biome trees", expected.trees, biome.trees, 0.0)
            assertEquals("$biome tufts", expected.tufts, biome.tufts, 0.0)
            assertEquals("$biome flowers", expected.flowerAmount, biome.flowerAmount, 0.0)
            assertEquals("$biome shrubs", expected.shrubs, biome.shrubs, 0.0)
            assertEquals("$biome pine", expected.pine, biome.pine)
            assertEquals("$biome rock", expected.rock, biome.rock)
            assertEquals("$biome leaves", expected.leaf, biome.leaf)
            assertEquals("$biome flower colours", expected.flowers, biome.flowers)
        }
    }

    @Test
    fun `colours each season's plants as the prototype does`() {
        assertEquals(Season.entries, PROTOTYPE_SEASON_PLANTS.map { it.season })
        for (expected in PROTOTYPE_SEASON_PLANTS) {
            assertEquals("${expected.season} leaves", expected.leaf, expected.season.leaf)
            assertEquals("${expected.season} flowers", expected.flowers, expected.season.flowers)
        }
    }
}
