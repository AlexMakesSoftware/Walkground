package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val STRIP_METRES = 16.0

private const val STRIPS_AROUND = 13

class StripTest {
    @Test
    fun `keeps 13 strips around the walker`() {
        assertEquals(-1..11, stripsAround(0.0))
        assertEquals(-1..11, stripsAround(15.999))
        assertEquals(0..12, stripsAround(16.0))
        assertEquals(-2..10, stripsAround(-0.001))
        for (metre in -200..200) {
            val strips = stripsAround(metre.toDouble())
            assertEquals(STRIPS_AROUND, strips.count())
            assertEquals(strips.first + 1, stripsAround(metre + STRIP_METRES).first)
        }
    }

    @Test
    fun `asks for the nearest missing strip first`() {
        val held = mutableSetOf<Int>()
        val asked = generateSequence { nearestMissingStrip(40.0, held)?.also { held.add(it) } }.toList()
        assertEquals(2, asked.first())
        assertEquals(setOf(1, 3), asked.subList(1, 3).toSet())
        assertEquals((4..13).toList(), asked.drop(3))
        assertEquals(stripsAround(40.0).toSet(), held)
        assertNull(nearestMissingStrip(40.0, held))
    }

    @Test
    fun `asks for one new strip every 16 m`() {
        val held = stripsAround(0.0).toMutableSet()
        val asked = (0..160).mapNotNull { metre -> nearestMissingStrip(metre.toDouble(), held)?.also { held.add(it) } }
        assertEquals((12..21).toList(), asked)
    }
}
