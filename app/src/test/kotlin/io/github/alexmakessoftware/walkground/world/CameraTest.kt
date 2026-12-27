package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Test

private const val DIRECTION_TOLERANCE = 1e-9

/** Sines of angles in the millions lose this much in a Double. */
private const val FAR_TOLERANCE = 1e-6
private const val FAR_METRES = 100_000.0

private const val RELATIVE_FLOAT_TOLERANCE = 3e-7
private const val FLOAT_TOLERANCE = 1e-6

private const val NEAR_LIMIT = 0.15
private const val NEAR_FAR_LIMIT = 400.0
private const val FAR_NEAR_LIMIT = 200.0
private const val FAR_LIMIT = 2400.0
private const val MATRIX_SIZE = 16

private val LONGER_SIDE = tan(Math.toRadians(34.0))

class CameraTest {
    private fun assertNear(expected: Point, actual: Point, tolerance: Double) {
        assertEquals(expected.x, actual.x, tolerance)
        assertEquals(expected.y, actual.y, tolerance)
        assertEquals(expected.z, actual.z, tolerance)
    }

    private fun assertMatrix(expected: List<Double>, actual: FloatArray) {
        for ((index, number) in expected.withIndex()) {
            val tolerance = max(FLOAT_TOLERANCE, abs(number) * RELATIVE_FLOAT_TOLERANCE)
            assertEquals("number $index", number, actual[index].toDouble(), tolerance)
        }
    }

    @Test
    fun `stands and looks where the prototype does`() {
        for (expected in prototypeViews()) {
            val camera = World(expected.seed).cameraAt(expected.distance)
            val tolerance = if (abs(expected.distance) < FAR_METRES) DIRECTION_TOLERANCE else FAR_TOLERANCE
            assertNear(expected.position, camera.position, tolerance)
            assertNear(expected.forward, camera.forward, tolerance)
            assertNear(expected.right, camera.right, tolerance)
            assertNear(expected.up, camera.up, tolerance)
        }
    }

    @Test
    fun `has the prototype's view matrices`() {
        val matrix = FloatArray(MATRIX_SIZE)
        for (expected in prototypeViews()) {
            val camera = World(expected.seed).cameraAt(expected.distance)
            val view = fieldOfView(expected.width, expected.height)
            camera.viewMatrix(view, NEAR_LIMIT, NEAR_FAR_LIMIT, matrix)
            assertMatrix(expected.nearMatrix, matrix)
            camera.viewMatrix(view, FAR_NEAR_LIMIT, FAR_LIMIT, matrix)
            assertMatrix(expected.farMatrix, matrix)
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
        val camera = World(1).cameraAt(100.0)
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
