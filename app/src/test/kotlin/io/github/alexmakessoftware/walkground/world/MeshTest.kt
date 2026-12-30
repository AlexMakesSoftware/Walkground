package io.github.alexmakessoftware.walkground.world

import kotlin.math.hypot
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val TEST_COLOUR = Colour(0.5f, 0.25f, 0.75f)
private const val SHAPE_SEED = 42
private const val MANY_ROCKS = 500

/** Corners are stored as floats, which round. */
private const val ROUNDING_METRES = 1e-5

/** How far a cone's edge strays, as shares of its bottom radius. Only a pointed cone's edge droops. */
private const val MOST_CONE_BULGE = 0.12
private const val MOST_CONE_DROOP = 0.12

private val SHAPE_SEEDS = 0 until 50
private val PLACE = Point(1.0, 2.0, 3.0)

class MeshTest {
    private fun shape(build: Mesh.(SeededRandom) -> Unit): Mesh = Mesh().also { it.build(SeededRandom(SHAPE_SEED)) }

    @Test
    fun `keeps a cone within its height and radii, but for its uneven edge`() {
        val bottomRadius = 2.0
        val height = 3.0
        for (seed in SHAPE_SEEDS) {
            for (topRadius in listOf(0.0, 1.0)) {
                val mesh = Mesh().apply {
                    addCone(PLACE, bottomRadius, topRadius, height, sides = 8, TEST_COLOUR, SeededRandom(seed))
                }
                val mostDroop = if (topRadius == 0.0) bottomRadius * MOST_CONE_DROOP else 0.0
                assertTrue(mesh.cornerCount > 0)
                for (corner in mesh.corners) {
                    val up = corner.y - PLACE.y
                    val out = hypot(corner.x - PLACE.x, corner.z - PLACE.z)
                    val isAtTop = up > height - ROUNDING_METRES
                    val mostOut = if (isAtTop) topRadius else bottomRadius * (1 + MOST_CONE_BULGE)
                    assertTrue("$up m up", up in -mostDroop - ROUNDING_METRES..height + ROUNDING_METRES)
                    assertTrue("$out m out, $up m up", out <= mostOut + ROUNDING_METRES)
                }
            }
        }
    }

    @Test
    fun `keeps a blob within its radii, but for its roughness`() {
        val radii = Point(2.0, 1.0, 3.0)
        for (seed in SHAPE_SEEDS) {
            for (roughness in listOf(0.0, 0.4)) {
                for (fine in listOf(false, true)) {
                    val mesh = Mesh().apply {
                        val random = SeededRandom(seed)
                        addBlob(
                            PLACE, radii.x, radii.y, radii.z, TEST_COLOUR, random, fine = fine, roughness = roughness,
                        )
                    }
                    assertTrue(mesh.cornerCount > 0)
                    for (corner in mesh.corners) {
                        val out = corner - PLACE
                        val shareOfRadii = Point(out.x / radii.x, out.y / radii.y, out.z / radii.z)
                        val distance = sqrt(shareOfRadii dot shareOfRadii)
                        assertTrue("$distance of the way out", distance <= 1 + roughness / 2 + ROUNDING_METRES)
                    }
                }
            }
        }
    }

    @Test
    fun `keeps everything as it grows`() {
        val one = shape { addBlob(Point(1.0, 2.0, 3.0), 1.0, 1.0, 1.0, TEST_COLOUR, it) }
        val many = shape { random ->
            addBlob(Point(1.0, 2.0, 3.0), 1.0, 1.0, 1.0, TEST_COLOUR, random)
            repeat(MANY_ROCKS) { addBlob(Point(0.0, 0.0, 0.0), 1.0, 1.0, 1.0, TEST_COLOUR, random) }
        }
        assertEquals(one.floatCount * (MANY_ROCKS + 1), many.floatCount)
        assertEquals(one.usedVertices.toList(), many.usedVertices.take(one.floatCount))
    }

    @Test
    fun `drops every triangle with a hidden corner and keeps the rest in order`() {
        fun triangleAt(x: Double): Mesh.() -> Unit =
            { addTriangle(Point(x, 0.0, 0.0), Point(x + 1, 0.0, 0.0), Point(x, 0.0, 1.0), TEST_COLOUR) }
        val mesh = Mesh().apply {
            triangleAt(0.0)()
            triangleAt(10.0)()
            triangleAt(3.0)()
        }
        mesh.dropTriangles { it.x > 10.5 }
        assertSameMesh(Mesh().apply { triangleAt(0.0)(); triangleAt(3.0)() }, mesh)
    }

    @Test
    fun `is like new once cleared`() {
        val fresh = shape { addCone(Point(1.0, 2.0, 3.0), 0.4, 0.2, 3.0, 6, TEST_COLOUR, it) }
        val used = shape { addBlob(Point(1.0, 2.0, 3.0), 1.0, 1.0, 1.0, TEST_COLOUR, it) }
        used.clear()
        assertEquals(0, used.floatCount)
        used.addCone(Point(1.0, 2.0, 3.0), 0.4, 0.2, 3.0, 6, TEST_COLOUR, SeededRandom(SHAPE_SEED))
        assertSameMesh(fresh, used)
    }
}
