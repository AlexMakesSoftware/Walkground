package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Biome
import io.github.alexmakessoftware.walkground.world.PathAnimalKind
import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticsTest {
    @Test
    fun `allows every landscape when everything is as normal`() {
        assertEquals(Biome.entries.toSet(), Diagnostics().biomes)
    }

    @Test
    fun `allows only the chosen landscape, whichever animal is chosen`() {
        for (animal in listOf(null) + PathAnimalKind.entries) {
            val diagnostics = Diagnostics(animal = animal, landscape = Biome.DESERT)
            assertEquals("$animal", setOf(Biome.DESERT), diagnostics.biomes)
        }
    }

    @Test
    fun `keeps to where the chosen animal lives when the landscape is as normal`() {
        for (animal in PathAnimalKind.entries) {
            assertEquals("$animal", animal.livesIn, Diagnostics(animal = animal).biomes)
        }
    }
}
