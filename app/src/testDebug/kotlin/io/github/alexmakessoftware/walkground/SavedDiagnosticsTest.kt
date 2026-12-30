package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Biome
import io.github.alexmakessoftware.walkground.world.PathAnimalKind
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedDiagnosticsTest {
    @Test
    fun `reads back every choice it saves`() {
        val preferences = InMemorySharedPreferences()
        for (animal in listOf(null) + PathAnimalKind.entries) {
            for (landscape in listOf(null) + Biome.entries) {
                for (ignoreWalker in listOf(true, false)) {
                    val chosen = Diagnostics(animal, landscape, ignoreWalker)
                    saveDiagnostics(chosen, preferences)
                    assertEquals(chosen, savedDiagnostics(preferences))
                }
            }
        }
    }

    @Test
    fun `is as normal when nothing is saved`() {
        assertEquals(Diagnostics(), savedDiagnostics(InMemorySharedPreferences()))
    }

    @Test
    fun `is as normal for an unknown choice`() {
        val preferences = InMemorySharedPreferences(
            "diagnostics_animal" to "DRAGON",
            "diagnostics_landscape" to "MOON",
        )
        assertEquals(Diagnostics(), savedDiagnostics(preferences))
    }

    @Test
    fun `leaves the user's own settings alone`() {
        val preferences = InMemorySharedPreferences()
        val settings = WalkSettings(speed = WalkingSpeed.FAST, realisticMovement = false)
        SavedSettings(preferences).save(settings)
        saveDiagnostics(Diagnostics(PathAnimalKind.LIZARD, Biome.DESERT, animalsIgnoreWalker = true), preferences)
        assertEquals(settings, SavedSettings(preferences).read())
    }
}
