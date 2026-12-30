package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Biome
import io.github.alexmakessoftware.walkground.world.Detail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val CHOSEN = WalkSettings(
    WalkingSpeed.FAST,
    Detail.LOW,
    realisticMovement = false,
    speedChangesOnHills = false,
    BiomeSwitches(forest = false, snow = true, hotPlaces = false),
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
    fun `reads back every combination of landscapes it saves`() {
        val preferences = InMemorySharedPreferences()
        for (forest in ON_AND_OFF) {
            for (snow in ON_AND_OFF) {
                for (hotPlaces in ON_AND_OFF) {
                    val chosen = WalkSettings(biomeSwitches = BiomeSwitches(forest, snow, hotPlaces))
                    SavedSettings(preferences).save(chosen)
                    assertEquals(chosen, SavedSettings(preferences).read())
                }
            }
        }
    }

    @Test
    fun `turns each landscape on when only the others are saved`() {
        val allOff = mapOf("landscape_forest" to false, "landscape_snow" to false, "landscape_hot_places" to false)
        val expectedWhenMissing = mapOf(
            "landscape_forest" to BiomeSwitches(forest = true, snow = false, hotPlaces = false),
            "landscape_snow" to BiomeSwitches(forest = false, snow = true, hotPlaces = false),
            "landscape_hot_places" to BiomeSwitches(forest = false, snow = false, hotPlaces = true),
        )
        for ((missing, expected) in expectedWhenMissing) {
            val preferences = InMemorySharedPreferences(*(allOff - missing).toList().toTypedArray())
            assertEquals("$missing missing", expected, SavedSettings(preferences).read().biomeSwitches)
        }
    }

    @Test
    fun `brings the snow back when forest is turned off and on again`() {
        val savedSettings = SavedSettings(InMemorySharedPreferences())
        for (forest in listOf(false, true)) {
            val saved = savedSettings.read()
            savedSettings.save(saved.copy(biomeSwitches = saved.biomeSwitches.copy(forest = forest)))
        }
        assertTrue(Biome.SNOWY_PINES in savedSettings.read().biomeSwitches.biomes)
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
            "landscape_forest" to false,
            "landscape_snow" to true,
            "landscape_hot_places" to false,
        )
        assertEquals(expected, preferences.contents())
    }
}
