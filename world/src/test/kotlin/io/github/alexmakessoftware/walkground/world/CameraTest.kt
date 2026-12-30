package io.github.alexmakessoftware.walkground.world

import kotlin.math.sin
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DIRECTION_TOLERANCE = 1e-9

private const val SCREEN_TOLERANCE = 1e-5

private const val NEAR_LIMIT = 0.15
private const val FAR_LIMIT = 400.0
private const val MATRIX_SIZE = 16
private const val NUMBERS_PER_COLUMN = 4

private const val METRES_AHEAD = 20.0
private val STRAIGHT_UP = Point(0.0, 1.0, 0.0)
private val PORTRAIT = fieldOfView(1000, 2000)
private val LANDSCAPE = fieldOfView(2000, 1000)

private val LONGER_SIDE = tan(Math.toRadians(34.0))

private const val BEND_METRES = 8.0
private const val CLIMB_METRES = 3.0

/** How far to walk for the path's bends and climbs to move on by one radian. */
private const val METRES_PER_RADIAN = 30.0

/** So that the camera has to turn and tilt. */
private val BENDING_AND_CLIMBING = ScriptedWorld(
    pathCentres = { distance -> BEND_METRES * sin(distance / METRES_PER_RADIAN) },
    pathHeights = { distance -> CLIMB_METRES * sin(distance / METRES_PER_RADIAN) },
)

/** Both run from -1 to 1 across the visible screen: [across] from left to right, [up] from bottom to top. */
private data class ScreenPlace(val across: Double, val up: Double)

class CameraTest {
    private fun assertNear(expected: Point, actual: Point, tolerance: Double) {
        assertEquals(expected.x, actual.x, tolerance)
        assertEquals(expected.y, actual.y, tolerance)
        assertEquals(expected.z, actual.z, tolerance)
    }

    /** Where [point], measured from the camera, lands on the screen. */
    private fun Camera.placeOnScreen(point: Point, view: FieldOfView): ScreenPlace {
        val matrix = FloatArray(MATRIX_SIZE).also { writeViewMatrix(view, NEAR_LIMIT, FAR_LIMIT, it) }
        fun row(number: Int): Double = matrix[number] * point.x +
            matrix[NUMBERS_PER_COLUMN + number] * point.y +
            matrix[2 * NUMBERS_PER_COLUMN + number] * point.z +
            matrix[3 * NUMBERS_PER_COLUMN + number]
        val depth = row(3)
        assertTrue("$point is behind the camera", depth > 0)
        return ScreenPlace(across = row(0) / depth, up = row(1) / depth)
    }

    @Test
    fun `puts a point straight ahead in the middle, one to the right on the right and one above in the upper half`() {
        for (view in listOf(PORTRAIT, LANDSCAPE)) {
            for (distance in listOf(-16.0, 0.0, 100.0, 500.0)) {
                val camera = BENDING_AND_CLIMBING.cameraAt(distance)
                val ahead = camera.forward * METRES_AHEAD
                // Worked out from the way the camera faces, so that a mirrored Camera.right is caught.
                val toTheRight = Point(-camera.forward.z, 0.0, camera.forward.x)

                val middle = camera.placeOnScreen(ahead, view)
                assertEquals(0.0, middle.across, SCREEN_TOLERANCE)
                assertEquals(0.0, middle.up, SCREEN_TOLERANCE)

                val right = camera.placeOnScreen(ahead + toTheRight, view)
                assertTrue("$right", right.across > SCREEN_TOLERANCE)
                assertEquals(0.0, right.up, SCREEN_TOLERANCE)

                val above = camera.placeOnScreen(ahead + STRAIGHT_UP, view)
                assertTrue("$above", above.up > SCREEN_TOLERANCE)
                assertEquals(0.0, above.across, SCREEN_TOLERANCE)
            }
        }
    }

    @Test
    fun `sees 34 degrees each way along the longer side`() {
        assertView(across = LONGER_SIDE / 2, up = LONGER_SIDE, fieldOfView(1000, 2000))
        assertView(across = LONGER_SIDE, up = LONGER_SIDE, fieldOfView(1000, 1000))
        assertView(across = LONGER_SIDE, up = LONGER_SIDE / 2, fieldOfView(2000, 1000))
    }

    @Test
    fun `moves the head across and up without turning it`() {
        val camera = BENDING_AND_CLIMBING.cameraAt(100.0)
        val shifted = camera.shiftedBy(HeadShift(across = 0.3, up = 0.2))
        val position = camera.position
        val right = camera.right
        val expected = Point(position.x + right.x * 0.3, position.y + right.y * 0.3 + 0.2, position.z + right.z * 0.3)
        assertNear(expected, shifted.position, DIRECTION_TOLERANCE)
        assertNear(camera.forward, shifted.forward, 0.0)
        assertNear(camera.right, shifted.right, 0.0)
        assertNear(camera.up, shifted.up, 0.0)
    }

    private fun assertView(across: Double, up: Double, actual: FieldOfView) {
        assertEquals(across, actual.tanAcross, DIRECTION_TOLERANCE)
        assertEquals(up, actual.tanUp, DIRECTION_TOLERANCE)
    }
}
