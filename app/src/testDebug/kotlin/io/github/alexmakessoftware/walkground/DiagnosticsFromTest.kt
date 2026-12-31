package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.AnimalKind
import io.github.alexmakessoftware.walkground.world.Biome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private val AS_NORMAL = Diagnostics()

class DiagnosticsFromTest {
    @Test
    fun `is as normal when nothing is chosen`() {
        assertEquals(AS_NORMAL, diagnosticsFrom(emptyMap()))
    }

    @Test
    fun `any landscape can be chosen by itself`() {
        for (landscape in Biome.entries) {
            assertEquals(AS_NORMAL.copy(landscape = landscape), diagnosticsFrom(mapOf("landscape" to landscape.name)))
        }
    }

    @Test
    fun `any animal can be chosen by itself`() {
        for (animal in AnimalKind.entries) {
            assertEquals(AS_NORMAL.copy(animal = animal), diagnosticsFrom(mapOf("animal" to animal.name)))
        }
    }

    @Test
    fun `either switch can be turned on by itself`() {
        assertEquals(
            AS_NORMAL.copy(animalsIgnoreWalker = true),
            diagnosticsFrom(mapOf("animals_ignore_walker" to "true")),
        )
        assertEquals(AS_NORMAL.copy(sidePathsOften = true), diagnosticsFrom(mapOf("side_paths_often" to "true")))
    }

    @Test
    fun `a switch can be named and left off`() {
        val switchesOff = mapOf("animals_ignore_walker" to "false", "side_paths_often" to "false")
        assertEquals(AS_NORMAL, diagnosticsFrom(switchesOff))
    }

    @Test
    fun `a speed can be chosen by itself`() {
        val metresPerSecond = 12.5
        assertEquals(
            AS_NORMAL.copy(metresPerSecond = metresPerSecond),
            diagnosticsFrom(mapOf("metres_per_second" to "$metresPerSecond")),
        )
    }

    @Test
    fun `everything can be chosen together, in any order`() {
        val metresPerSecond = 3.0
        val choices = mapOf(
            "landscape" to "DESERT",
            "animal" to "LIZARD",
            "animals_ignore_walker" to "true",
            "side_paths_often" to "true",
            "metres_per_second" to "$metresPerSecond",
        )
        val expected = Diagnostics(
            AnimalKind.LIZARD,
            Biome.DESERT,
            animalsIgnoreWalker = true,
            sidePathsOften = true,
            metresPerSecond,
        )
        for (first in choices.keys) {
            // A map keeps the order its entries were added in.
            val firstToLast = mapOf(first to choices.getValue(first)) + (choices - first)
            for (order in listOf(firstToLast.toList(), firstToLast.toList().reversed())) {
                assertEquals("$order", expected, diagnosticsFrom(order.toMap()))
            }
        }
    }

    @Test
    fun `refuses an unknown name, and lists the valid ones`() {
        val validNames =
            listOf("landscape", "animal", "animals_ignore_walker", "side_paths_often", "metres_per_second")
        assertRefused("weather" to "RAIN", listed = validNames)
    }

    @Test
    fun `refuses an unknown landscape, and lists the valid ones`() {
        assertRefused("landscape" to "MOON", listed = Biome.entries.map { it.name })
    }

    @Test
    fun `refuses an unknown animal, and lists the valid ones`() {
        assertRefused("animal" to "DRAGON", listed = AnimalKind.entries.map { it.name })
    }

    @Test
    fun `refuses a switch that is neither true nor false`() {
        for (name in listOf("animals_ignore_walker", "side_paths_often")) {
            assertRefused(name to "yes", listed = listOf("true", "false"))
        }
    }

    @Test
    fun `refuses a speed that nobody could walk at`() {
        for (speed in listOf("0", "-1", "Infinity", "NaN", "fast", "")) {
            assertRefused("metres_per_second" to speed, listed = listOf("above 0"))
        }
    }

    private fun assertRefused(choice: Pair<String, String>, listed: List<String>) {
        val error = assertThrows("$choice", IllegalArgumentException::class.java) { diagnosticsFrom(mapOf(choice)) }
        for (valid in listed) assertTrue("${error.message} should list $valid", valid in error.message.orEmpty())
    }
}
