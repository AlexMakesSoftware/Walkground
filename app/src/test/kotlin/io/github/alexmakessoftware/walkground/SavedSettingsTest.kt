package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Detail
import org.junit.Assert.assertEquals
import org.junit.Test

private val CHOSEN = WalkSettings(
    WalkingSpeed.FAST,
    Detail.LOW,
    realisticMovement = false,
    speedChangesOnHills = false,
)

private val ON_AND_OFF = listOf(true, false)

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
                for (realisticMovement in ON_AND_OFF) {
                    for (speedChangesOnHills in ON_AND_OFF) {
                        val chosen = WalkSettings(speed, detail, realisticMovement, speedChangesOnHills)
                        SavedSettings(preferences).save(chosen)
                        assertEquals(chosen, SavedSettings(preferences).read())
                    }
                }
            }
        }
    }

    @Test
    fun `turns both kinds of movement on for settings saved by an older version`() {
        val preferences = InMemorySharedPreferences("speed" to "FAST", "detail" to "LOW")
        val settings = SavedSettings(preferences).read()
        assertEquals(
            WalkSettings(WalkingSpeed.FAST, Detail.LOW, realisticMovement = true, speedChangesOnHills = true),
            settings,
        )
    }

    @Test
    fun `gives the default for an unknown value, without overwriting it or affecting the others`() {
        val preferences = InMemorySharedPreferences("speed" to "SPRINT", "detail" to "LOW")
        assertEquals(WalkSettings(WalkingSpeed.MEDIUM, Detail.LOW), SavedSettings(preferences).read())
        assertEquals("SPRINT", preferences.contents()["speed"])
    }

    @Test
    fun `saves the choices by name, leaving other keys alone`() {
        val preferences = InMemorySharedPreferences("other" to "kept")
        SavedSettings(preferences).save(CHOSEN)
        val expected = mapOf(
            "other" to "kept",
            "speed" to "FAST",
            "detail" to "LOW",
            "realistic_movement" to false,
            "speed_changes_on_hills" to false,
        )
        assertEquals(expected, preferences.contents())
    }
}
