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
    @Test
    fun `matches the ground's triangles`() {
        for (seed in SEEDS) {
            val world = GeneratedWorld(seed)
            for (strip in STRIPS) {
                val triangles = world.groundTrianglesIn(strip)
                assertEquals(GROUND_TRIANGLES, triangles.size)
                for ((a, b, c) in triangles) {
                    for ((first, second, third) in SHARES) {
                        val point = a.point * first + b.point * second + c.point * third
                        val height = world.drawnGroundHeight(point.x, strip * STRIP_METRES + point.z)
                        assertEquals("seed $seed, strip $strip, $point", point.y, height, METRE_TOLERANCE)
                    }
                }
            }
        }
    }
}
