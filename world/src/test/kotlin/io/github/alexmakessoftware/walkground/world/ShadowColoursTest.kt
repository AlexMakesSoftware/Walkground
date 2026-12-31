package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

private const val STRIP = 3
private const val SIDE_PATH_OFFSET = 10.0
private const val PATH_EDGE_METRES = 0.8
private const val PAST_THE_BLEND_METRES = 1.5
private const val FAR_FROM_ANY_PATH = 30.0

class ShadowColoursTest {
    private val straight =
        SidePath(meetsAtDistance = 0.0, meetsAtOffset = SIDE_PATH_OFFSET, side = 1, joins = false, steepestSlant = 0.0)

    private val world = ScriptedWorld(sidePaths = { straight })

    private fun at(offset: Double) = Point(offset, 0.0, STRIP_METRES / 2)

    private val shadows = world.shadowColours(STRIP, at(0.0))

    @Test
    fun `is the colour of the path on a side path, as on the main one`() {
        val onTheMainPath = shadows.under(at(0.0))
        assertNotEquals(onTheMainPath, shadows.under(at(FAR_FROM_ANY_PATH)))
        for (side in listOf(-1, 1)) {
            assertEquals(onTheMainPath, shadows.under(at(SIDE_PATH_OFFSET + side * PATH_EDGE_METRES / 2)))
        }
    }

    @Test
    fun `is the colour of grass beyond a side path's verge`() {
        val onGrass = shadows.under(at(FAR_FROM_ANY_PATH))
        for (side in listOf(-1, 1)) {
            assertEquals(onGrass, shadows.under(at(SIDE_PATH_OFFSET + side * PAST_THE_BLEND_METRES)))
        }
    }
}
