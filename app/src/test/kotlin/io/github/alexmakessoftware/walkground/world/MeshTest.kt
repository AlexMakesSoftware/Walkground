package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private val TEST_COLOUR = Colour(0.5f, 0.25f, 0.75f)
private const val SHAPE_SEED = 42
private const val MANY_ROCKS = 500

class MeshTest {
    private fun shape(build: Mesh.(SeededRandom) -> Unit): Mesh = Mesh().also { it.build(SeededRandom(SHAPE_SEED)) }

    @Test
    fun `makes the prototype's cones`() {
        assertMatches(prototypeTrunk(), shape { cone(Point(1.0, 2.0, 3.0), 0.4, 0.2, 3.0, 6, TEST_COLOUR, it) })
        assertMatches(
            prototypeTier(),
            shape { cone(Point(1.0, 2.0, 3.0), 2.0, 0.0, 3.0, 8, TEST_COLOUR, it, extra = { 0.4 }) },
        )
        assertMatches(
            prototypeOpenTier(),
            shape {
                cone(Point(-4.0, 0.0, 2.0), 1.5, 0.0, 2.0, 6, TEST_COLOUR, it, { corner -> corner.y * 0.1 }, false)
            },
        )
    }

    @Test
    fun `makes the prototype's blobs`() {
        assertMatches(
            prototypeRock(),
            shape { blob(Point(1.0, 2.0, 3.0), 1.2, 0.8, 1.0, TEST_COLOUR, it, roughness = 0.4) },
        )
        assertMatches(
            prototypeCrown(),
            shape { blob(Point(-1.0, 5.0, 2.0), 2.2, 1.9, 2.2, TEST_COLOUR, it, extra = { 0.5 }) },
        )
        assertMatches(
            prototypeFineCrown(),
            shape { blob(Point(0.0, 1.0, 0.0), 2.0, 1.0, 3.0, TEST_COLOUR, it, extra = { 0.3 }, fine = true) },
        )
    }

    @Test
    fun `keeps everything as it grows`() {
        val one = shape { blob(Point(1.0, 2.0, 3.0), 1.0, 1.0, 1.0, TEST_COLOUR, it) }
        val many = shape { random ->
            blob(Point(1.0, 2.0, 3.0), 1.0, 1.0, 1.0, TEST_COLOUR, random)
            repeat(MANY_ROCKS) { blob(Point(0.0, 0.0, 0.0), 1.0, 1.0, 1.0, TEST_COLOUR, random) }
        }
        assertEquals(one.floatCount * (MANY_ROCKS + 1), many.floatCount)
        assertEquals(one.usedVertices.toList(), many.usedVertices.take(one.floatCount))
    }

    @Test
    fun `drops every triangle with a hidden corner and keeps the rest in order`() {
        fun triangleAt(x: Double): Mesh.() -> Unit =
            { triangle(Point(x, 0.0, 0.0), Point(x + 1, 0.0, 0.0), Point(x, 0.0, 1.0), TEST_COLOUR) }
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
        val fresh = shape { cone(Point(1.0, 2.0, 3.0), 0.4, 0.2, 3.0, 6, TEST_COLOUR, it) }
        val used = shape { blob(Point(1.0, 2.0, 3.0), 1.0, 1.0, 1.0, TEST_COLOUR, it) }
        used.clear()
        assertEquals(0, used.floatCount)
        used.cone(Point(1.0, 2.0, 3.0), 0.4, 0.2, 3.0, 6, TEST_COLOUR, SeededRandom(SHAPE_SEED))
        assertSameMesh(fresh, used)
    }
}
