package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Detail
import org.junit.Assert.assertEquals
import org.junit.Test

private val CHOSEN = WalkSettings(WalkingSpeed.FAST, Detail.LOW)

class SavedSettingsTest {
    @Test
    fun `gives the defaults when nothing is saved`() {
        val settings = SavedSettings(InMemorySharedPreferences()).read()
        assertEquals(WalkSettings(WalkingSpeed.MEDIUM, Detail.MEDIUM), settings)
    }

    @Test
    fun `walks at the agreed speeds`() {
        assertEquals(listOf(0.8, 1.2, 1.8), WalkingSpeed.entries.map { it.metresPerSecond })
    }

    @Test
    fun `reads back every combination it saves`() {
        val preferences = InMemorySharedPreferences()
        for (speed in WalkingSpeed.entries) {
            for (detail in Detail.entries) {
                SavedSettings(preferences).save(WalkSettings(speed, detail))
                assertEquals(WalkSettings(speed, detail), SavedSettings(preferences).read())
            }
        }
    }

    @Test
    fun `gives the default for an unknown value, without overwriting it or affecting the other`() {
        val preferences = InMemorySharedPreferences("speed" to "SPRINT", "detail" to "LOW")
        assertEquals(WalkSettings(WalkingSpeed.MEDIUM, Detail.LOW), SavedSettings(preferences).read())
        assertEquals("SPRINT", preferences.contents()["speed"])
    }

    @Test
    fun `saves the choices by name, leaving other keys alone`() {
        val preferences = InMemorySharedPreferences("other" to "kept")
        SavedSettings(preferences).save(CHOSEN)
        assertEquals(mapOf("other" to "kept", "speed" to "FAST", "detail" to "LOW"), preferences.contents())
    }
}
