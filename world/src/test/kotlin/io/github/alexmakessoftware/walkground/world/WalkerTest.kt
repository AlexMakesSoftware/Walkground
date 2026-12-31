package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LEVEL_METRES_PER_SECOND = 2.0
private const val STEP_SECONDS = 3.0
private const val METRES_PER_STEP = LEVEL_METRES_PER_SECOND * STEP_SECONDS
private const val PATH_METRES_ACROSS_PER_METRE_ALONG = 0.1
private const val TOLERANCE_METRES = 1e-9
private const val CLIMB_METRES_PER_METRE_ALONG = 0.2

/** Far enough along that the level ground at the start says nothing about the slope there. */
private const val HILL_STARTS_METRES = 1000.0
private const val SECONDS_TO_GET_WELL_UP_THE_HILL = 2 * HILL_STARTS_METRES / LEVEL_METRES_PER_SECOND

class WalkerTest {
    private val bendingPath = ScriptedWorld(pathCentres = { it * PATH_METRES_ACROSS_PER_METRE_ALONG })

    private val uphill = ScriptedWorld(pathHeights = { it * CLIMB_METRES_PER_METRE_ALONG })

    private fun Walker.step(
        realisticMovement: Boolean = false,
        speedChangesOnHills: Boolean = false,
        seconds: Double = STEP_SECONDS,
    ) = stepForward(seconds, LEVEL_METRES_PER_SECOND, speedChangesOnHills, realisticMovement)

    @Test
    fun `goes as far as its speed and the time say`() {
        val walker = Walker(ScriptedWorld())
        walker.step()
        walker.step()
        assertEquals(2 * METRES_PER_STEP, walker.metresFromStart, TOLERANCE_METRES)
    }

    @Test
    fun `goes slower uphill only when its speed changes on hills`() {
        val changing = Walker(uphill)
        val steady = Walker(uphill)
        changing.step(speedChangesOnHills = true)
        steady.step(speedChangesOnHills = false)
        assertTrue(changing.metresFromStart < steady.metresFromStart)
    }

    @Test
    fun `slows for the hill where it has got to`() {
        val hillFurtherOn = ScriptedWorld(
            pathHeights = { (it - HILL_STARTS_METRES).coerceAtLeast(0.0) * CLIMB_METRES_PER_METRE_ALONG },
        )
        fun metresWalkedIn(world: World): Double {
            val walker = Walker(world)
            walker.step(speedChangesOnHills = true, seconds = SECONDS_TO_GET_WELL_UP_THE_HILL)
            walker.step(speedChangesOnHills = true, seconds = SECONDS_TO_GET_WELL_UP_THE_HILL)
            return walker.metresFromStart
        }
        assertTrue(metresWalkedIn(hillFurtherOn) < metresWalkedIn(ScriptedWorld()))
    }

    @Test
    fun `sees from where the path has got to, with a still head when realistic movement is off`() {
        val walker = Walker(bendingPath)
        walker.step()
        val onPath = bendingPath.cameraAt(METRES_PER_STEP)
        assertEquals(onPath.position.x, walker.camera.position.x, TOLERANCE_METRES)
        assertEquals(onPath.position.y, walker.camera.position.y, TOLERANCE_METRES)
        assertEquals(onPath.position.z, walker.camera.position.z, TOLERANCE_METRES)
        assertEquals(onPath.forward.x, walker.camera.forward.x, TOLERANCE_METRES)
    }

    @Test
    fun `moves its head when realistic movement is on`() {
        val walker = Walker(ScriptedWorld())
        walker.step(realisticMovement = true)
        val stillHead = ScriptedWorld().cameraAt(METRES_PER_STEP)
        assertNotEquals(stillHead.position.y, walker.camera.position.y, TOLERANCE_METRES)
    }
}
