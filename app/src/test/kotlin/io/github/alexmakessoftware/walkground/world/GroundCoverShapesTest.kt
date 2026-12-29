package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DRAWN_TOLERANCE = 1e-5
private const val LOG_RADIUS = 0.24

private const val CORNERS_PER_SIDE = 12
private const val NEAR_END_CORNER = 8
private const val FAR_END_CORNER = 11

private const val SEED = 7
private val STRIPS = 0 until 100

class GroundCoverShapesTest {
    @Test
    fun `draws a log where it lies`() {
        val logs = STRIPS.mapNotNull { GeneratedWorld(SEED).groundCoverIn(it, Detail.LOW).log }
        assertTrue(logs.isNotEmpty())
        for (log in logs) {
            val corners = Mesh().also { it.addLogToMesh(log) }.corners
            val middle = log.topMiddle - Point(0.0, LOG_RADIUS, 0.0)
            for (side in corners.chunked(CORNERS_PER_SIDE)) {
                assertSamePoint(middle - log.toFarEnd, side[NEAR_END_CORNER])
                assertSamePoint(middle + log.toFarEnd, side[FAR_END_CORNER])
            }
        }
    }

    private fun assertSamePoint(expected: Point, actual: Point) {
        assertEquals(expected.x, actual.x, DRAWN_TOLERANCE)
        assertEquals(expected.y, actual.y, DRAWN_TOLERANCE)
        assertEquals(expected.z, actual.z, DRAWN_TOLERANCE)
    }
}
