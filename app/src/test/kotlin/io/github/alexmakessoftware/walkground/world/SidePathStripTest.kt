package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val SIDE_PATH_OFFSET = 10.0
private const val PATH_EDGE_METRES = 0.8
private const val VERGE_EDGE_METRES = 1.4
private const val CORNERS = 3

/** Where the red of a corner's colour is among its numbers, with green after it. */
private const val RED_AT = 3

/** Only allows for rounding in floats. */
private const val ROUNDING = 1e-4f

class SidePathStripTest {
    private val straight =
        SidePath(meetsAtDistance = 0.0, meetsAtOffset = SIDE_PATH_OFFSET, side = 1, joins = false, steepestSlant = 0.0)

    private val world = ScriptedWorld(sidePaths = { straight })

    /** [offset] is that of a ground triangle's middle. [redness] is its colour's red for each part of green. */
    private data class GroundColour(val offset: Double, val redness: Float) {
        val metresFromSidePath = abs(offset - SIDE_PATH_OFFSET)
    }

    private fun groundColours(): List<GroundColour> {
        val triangles = world.groundTrianglesIn(STRIP).sumOf { it.cutAlong(straight).size }
        val mesh = Mesh().also { world.buildStrip(STRIP, Detail.MEDIUM, it) }
        return (0 until triangles).map { triangle ->
            val first = triangle * CORNERS
            val offset = mesh.corners.subList(first, first + CORNERS).map { it.x }.average()
            val redAt = first * FLOATS_PER_CORNER + RED_AT
            GroundColour(offset, mesh.vertices[redAt] / mesh.vertices[redAt + 1])
        }
    }

    /**
     * Earth is redder than any grass, and a mix of two grasses is between them. The light on level ground is included,
     * as it is in the mesh.
     */
    private val reddestGrass = world.themeAt(0.0).grass.maxOf { grass ->
        val level = Mesh().apply {
            addTriangle(Point(0.0, 0.0, 0.0), Point(0.0, 0.0, 1.0), Point(1.0, 0.0, 0.0), grass)
        }
        level.vertices[RED_AT] / level.vertices[RED_AT + 1]
    }

    @Test
    fun `colours the ground on a side path as path`() {
        val onThePath = groundColours().filter { it.metresFromSidePath < PATH_EDGE_METRES }
        assertTrue(onThePath.isNotEmpty())
        for (ground in onThePath) assertTrue("$ground", ground.redness > reddestGrass + ROUNDING)
    }

    @Test
    fun `colours the ground beyond a side path's verge as grass`() {
        val beyond = groundColours().filter {
            it.metresFromSidePath > VERGE_EDGE_METRES && abs(it.offset) > VERGE_EDGE_METRES
        }
        assertTrue(beyond.isNotEmpty())
        for (ground in beyond) assertTrue("$ground", ground.redness <= reddestGrass + ROUNDING)
    }
}
