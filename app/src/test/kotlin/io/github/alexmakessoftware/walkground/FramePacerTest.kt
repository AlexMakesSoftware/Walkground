package io.github.alexmakessoftware.walkground

import org.junit.Assert.assertEquals
import org.junit.Test

class FramePacerTest {
    private val thirtyASecond = FramePacer(maxFramesPerSecond = 30)

    @Test
    fun `draws on every 2nd refresh at 60 Hz`() {
        assertEquals(2, thirtyASecond.refreshesPerFrame(60f))
    }

    @Test
    fun `draws on every 3rd refresh at 90 Hz`() {
        assertEquals(3, thirtyASecond.refreshesPerFrame(90f))
    }

    @Test
    fun `draws on every 4th refresh at 120 Hz`() {
        assertEquals(4, thirtyASecond.refreshesPerFrame(120f))
    }

    @Test
    fun `draws less often rather than go above the cap`() {
        assertEquals(3, thirtyASecond.refreshesPerFrame(75f))
        assertEquals(3, thirtyASecond.refreshesPerFrame(61f))
    }

    @Test
    fun `ignores the small error in the rates screens report`() {
        assertEquals(2, thirtyASecond.refreshesPerFrame(59.94f))
        assertEquals(2, thirtyASecond.refreshesPerFrame(60.000004f))
        assertEquals(3, thirtyASecond.refreshesPerFrame(90.00001f))
    }

    @Test
    fun `never returns less than 1`() {
        assertEquals(1, thirtyASecond.refreshesPerFrame(24f))
        assertEquals(1, thirtyASecond.refreshesPerFrame(0f))
    }
}
