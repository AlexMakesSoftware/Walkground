package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val START_METRES = 0.0
private const val ONE_STRIP_ON_METRES = STRIP_METRES

class StripQueueTest {
    private val queue = StripQueue()

    private fun holdAllAround(metresFromStart: Double) = stripsAround(metresFromStart).forEach(queue::add)

    @Test
    fun `asks for the nearest missing strip first`() {
        assertEquals(0, queue.nearestMissing(START_METRES))
        listOf(-1, 0, 1).forEach(queue::add)
        assertEquals(2, queue.nearestMissing(START_METRES))
    }

    @Test
    fun `asks for no strip when all are held`() {
        holdAllAround(START_METRES)
        assertNull(queue.nearestMissing(START_METRES))
    }

    @Test
    fun `is waiting for a missing strip, but not one already held`() {
        assertTrue(queue.isWaitingFor(0, START_METRES))
        queue.add(0)
        assertFalse(queue.isWaitingFor(0, START_METRES))
    }

    @Test
    fun `isn't waiting for a strip already passed`() {
        val behindAtStart = stripsAround(START_METRES).first
        assertFalse(queue.isWaitingFor(behindAtStart, ONE_STRIP_ON_METRES))
    }

    @Test
    fun `drops passed strips and keeps the rest`() {
        holdAllAround(START_METRES)
        queue.dropPassed(ONE_STRIP_ON_METRES)
        assertEquals(stripsAround(START_METRES).drop(1).toSet(), queue.strips)
    }

    @Test
    fun `holds nothing once cleared`() {
        holdAllAround(START_METRES)
        queue.clear()
        assertEquals(emptySet<Int>(), queue.strips)
    }
}
