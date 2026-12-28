package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private const val TRIANGLES_PER_MUSHROOM = 24
private const val TOLERANCE = 1e-5
private const val SUNK_METRES = 0.05

private val FOOT = Point(4.0, 2.0, 7.0)
private const val HEIGHT = 0.15
private val MUSHROOM = Mushroom(FOOT, HEIGHT, colourOf(0xC23B2A), seed = 3)

class MushroomShapesTest {
    @Test
    fun `reach from below their foot to their height`() {
        val mesh = Mesh().also { it.addMushroomToMesh(MUSHROOM) }
        val corners = mesh.corners
        assertEquals(TRIANGLES_PER_MUSHROOM, mesh.triangleCount)
        assertEquals(FOOT.y - SUNK_METRES, corners.minOf { it.y }, TOLERANCE)
        assertEquals(FOOT.y + HEIGHT, corners.maxOf { it.y }, TOLERANCE)
    }

    @Test
    fun `do not sway`() {
        val mesh = Mesh().also { it.addMushroomToMesh(MUSHROOM) }
        for (corner in 0 until mesh.cornerCount) {
            assertEquals(0f, mesh.vertices[corner * FLOATS_PER_CORNER + FLOATS_PER_CORNER - 1], 0f)
        }
    }
}
