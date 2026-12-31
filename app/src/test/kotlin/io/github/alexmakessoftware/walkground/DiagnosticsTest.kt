package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.AnimalKind
import io.github.alexmakessoftware.walkground.world.Biome
import org.junit.Assert.assertEquals
import org.junit.Test

/** Differs from every animal's own, and leaves out the desert, so that a forced choice can't match it by chance. */
private val USUAL_BIOMES = setOf(Biome.MEADOW, Biome.SAVANNA)

private const val USUAL_METRES_PER_SECOND = 1.0
private const val EXACTLY = 0.0

class DiagnosticsTest {
    @Test
    fun `allows the usual landscapes when everything is as normal`() {
        assertEquals(USUAL_BIOMES, Diagnostics().biomesOr(USUAL_BIOMES))
    }

    @Test
    fun `allows only the chosen landscape, whichever animal is chosen`() {
        for (animal in listOf(null) + AnimalKind.entries) {
            val diagnostics = Diagnostics(animal = animal, landscape = Biome.DESERT)
            assertEquals("$animal", setOf(Biome.DESERT), diagnostics.biomesOr(USUAL_BIOMES))
        }
    }

    @Test
    fun `keeps to where the chosen animal lives when the landscape is as normal`() {
        for (animal in AnimalKind.entries) {
            assertEquals("$animal", animal.livesIn, Diagnostics(animal = animal).biomesOr(USUAL_BIOMES))
        }
    }

    @Test
    fun `walks at the usual speed when everything is as normal`() {
        assertEquals(USUAL_METRES_PER_SECOND, Diagnostics().levelSpeedOr(USUAL_METRES_PER_SECOND), EXACTLY)
    }

    @Test
    fun `walks at the chosen speed instead of the usual one`() {
        val chosenMetresPerSecond = 10 * USUAL_METRES_PER_SECOND
        val diagnostics = Diagnostics(metresPerSecond = chosenMetresPerSecond)
        assertEquals(chosenMetresPerSecond, diagnostics.levelSpeedOr(USUAL_METRES_PER_SECOND), EXACTLY)
    }
}
