package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.AnimalKind
import io.github.alexmakessoftware.walkground.world.Biome
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedDiagnosticsTest {
    @Test
    fun `reads back every choice it saves`() {
        val preferences = InMemorySharedPreferences()
        for (animal in listOf(null) + AnimalKind.entries) {
            for (landscape in listOf(null) + Biome.entries) {
                for (ignoreWalker in listOf(true, false)) {
                    for (sidePathsOften in listOf(true, false)) {
                        val chosen = Diagnostics(animal, landscape, ignoreWalker, sidePathsOften)
                        saveDiagnostics(chosen, preferences)
                        assertEquals(chosen, savedDiagnostics(preferences))
                    }
                }
            }
        }
    }

    @Test
    fun `reads back a speed it saves`() {
        val preferences = InMemorySharedPreferences()
        val chosen = Diagnostics(metresPerSecond = 12.5)
        saveDiagnostics(chosen, preferences)
        assertEquals(chosen, savedDiagnostics(preferences))
    }

    @Test
    fun `forgets a speed once everything is as normal again`() {
        val preferences = InMemorySharedPreferences()
        saveDiagnostics(Diagnostics(metresPerSecond = 12.5), preferences)
        saveDiagnostics(Diagnostics(), preferences)
        assertEquals(Diagnostics(), savedDiagnostics(preferences))
    }

    @Test
    fun `is as normal for a saved speed that makes no sense`() {
        for (speed in listOf("0.0", "-1.0", "Infinity", "NaN", "fast")) {
            val preferences = InMemorySharedPreferences("diagnostics_metres_per_second" to speed)
            assertEquals(speed, Diagnostics(), savedDiagnostics(preferences))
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
        saveDiagnostics(Diagnostics(AnimalKind.LIZARD, Biome.DESERT, animalsIgnoreWalker = true), preferences)
        assertEquals(settings, SavedSettings(preferences).read())
    }
}
