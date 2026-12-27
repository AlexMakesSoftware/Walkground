package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private const val STRIP_METRES = 16.0
private const val GROUND_TRIANGLES = 8 * 26 * 2
private const val METRE_TOLERANCE = 1e-4

/** Shares of a triangle's three corners, giving points inside it and near its edges. */
private val SHARES = listOf(
    Triple(1.0 / 3, 1.0 / 3, 1.0 / 3),
    Triple(0.9, 0.05, 0.05),
    Triple(0.05, 0.9, 0.05),
    Triple(0.05, 0.05, 0.9),
    Triple(0.495, 0.495, 0.01),
)

private val SEEDS = listOf(0, 1, 7, 1234)

/** Neighbouring strips, so that the joins between them are included. */
private val STRIPS = listOf(-2, -1, 0, 1, 9, 10, 11, 40)

class DrawnGroundHeightTest {
    private fun Mesh.corner(index: Int): Point {
        val at = index * FLOATS_PER_CORNER
        return Point(vertices[at].toDouble(), vertices[at + 1].toDouble(), vertices[at + 2].toDouble())
    }

    @Test
    fun `matches the triangles that are drawn`() {
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                val mesh = Mesh().also { world.buildStrip(strip, Detail.LOW, it) }
                for (triangle in 0 until GROUND_TRIANGLES) {
                    val (a, b, c) = List(3) { mesh.corner(triangle * 3 + it) }
                    for ((first, second, third) in SHARES) {
                        val point = a * first + b * second + c * third
                        val height = world.drawnGroundHeight(point.x, strip * STRIP_METRES + point.z)
                        assertEquals("seed $seed, strip $strip, $point", point.y, height, METRE_TOLERANCE)
                    }
                }
            }
        }
    }
}
