package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MEETS_AT_DISTANCE = 1000.0
private const val MEETS_AT_OFFSET = 0.05
private const val LEFT = 1
private const val RIGHT = -1

/** Makes a 3-4-5 triangle, so that the sideways width of a metre across is 1.25 m. */
private const val SLANT = 0.75
private val METRES_SIDEWAYS_PER_METRE_ACROSS = sqrt(1 + SLANT * SLANT)

/** Far enough along that the path has as good as finished curving. */
private const val LONG_AFTER_THE_CURVE_METRES = 2000.0
private const val NEARLY_STRAIGHT = 0.001

private const val STEP_METRES = 1.0
private const val TAPER_METRES = 4.0

private const val LEAST_SLANT = 0.45
private const val SIDE_PATH_METRES = 13 * STRIP_METRES
private const val GROUND_EDGE_METRES = 80.0

/** The outermost corners of the ground are jittered by up to this much. */
private const val GROUND_EDGE_JITTER_METRES = 1.1
private const val VERGE_METRES = 1.4

private const val EXACTLY = 1e-9

class SidePathTest {
    private fun leaving(side: Int = LEFT, slant: Double = SLANT) =
        SidePath(MEETS_AT_DISTANCE, MEETS_AT_OFFSET, side, joins = false, steepestSlant = slant)

    private fun SidePath.slantAt(distance: Double): Double =
        (centreOffset(distance + STEP_METRES / 2) - centreOffset(distance - STEP_METRES / 2)) / STEP_METRES

    @Test
    fun `starts in line with the main path`() {
        val path = leaving()
        assertEquals(MEETS_AT_OFFSET, path.centreOffset(MEETS_AT_DISTANCE), EXACTLY)
        assertEquals(0.0, path.slantAt(MEETS_AT_DISTANCE), EXACTLY)
    }

    @Test
    fun `then moves steadily further to its own side, until it has the slant given`() {
        for (side in listOf(LEFT, RIGHT)) {
            val path = leaving(side)
            var slantBefore = 0.0
            for (metres in 1..200) {
                val slant = side * path.slantAt(MEETS_AT_DISTANCE + metres)
                assertTrue("$metres m: $slant", slant > slantBefore && slant < SLANT)
                slantBefore = slant
            }
            assertEquals(side * SLANT, path.slantAt(MEETS_AT_DISTANCE + LONG_AFTER_THE_CURVE_METRES), NEARLY_STRAIGHT)
        }
    }

    @Test
    fun `is the mirror image when it joins`() {
        val leaving = leaving()
        val joining = leaving.copy(joins = true)
        for (metres in listOf(-1.0, 0.0, 2.0, 30.0, 150.0)) {
            val after = MEETS_AT_DISTANCE + metres
            val before = MEETS_AT_DISTANCE - metres
            assertEquals(leaving.centreOffset(after), joining.centreOffset(before), EXACTLY)
            assertEquals(leaving.sidewaysScale(after), joining.sidewaysScale(before), EXACTLY)
            assertEquals(leaving.metresFrom(3.0, after), joining.metresFrom(3.0, before), EXACTLY)
        }
    }

    @Test
    fun `is nowhere before the place it leaves from, or after the place it joins`() {
        val justBefore = MEETS_AT_DISTANCE - STEP_METRES
        val justAfter = MEETS_AT_DISTANCE + STEP_METRES
        assertTrue(leaving().metresFrom(MEETS_AT_OFFSET, justBefore).isInfinite())
        assertEquals(0.0, leaving().sidewaysScale(justBefore), EXACTLY)
        val joining = leaving().copy(joins = true)
        assertTrue(joining.metresFrom(MEETS_AT_OFFSET, justAfter).isInfinite())
        assertEquals(0.0, joining.sidewaysScale(justAfter), EXACTLY)
    }

    @Test
    fun `starts at a point and widens over the first few metres`() {
        val path = leaving()
        assertEquals(0.0, path.sidewaysScale(MEETS_AT_DISTANCE), EXACTLY)
        val halfWay = path.sidewaysScale(MEETS_AT_DISTANCE + TAPER_METRES / 2)
        assertTrue("$halfWay", halfWay > 0.4 && halfWay < 0.6)
    }

    @Test
    fun `measures width and distance squarely across itself`() {
        val path = leaving()
        val distance = MEETS_AT_DISTANCE + LONG_AFTER_THE_CURVE_METRES
        assertEquals(METRES_SIDEWAYS_PER_METRE_ACROSS, path.sidewaysScale(distance), NEARLY_STRAIGHT)
        val metresAcross = 2.0
        for (side in listOf(LEFT, RIGHT)) {
            val offset = path.centreOffset(distance) + side * metresAcross * METRES_SIDEWAYS_PER_METRE_ACROSS
            assertEquals(metresAcross, path.metresFrom(offset, distance), NEARLY_STRAIGHT * metresAcross)
        }
    }

    @Test
    fun `is past the edge of the ground by its last strip, even at the least slant`() {
        for (side in listOf(LEFT, RIGHT)) {
            val path = leaving(side, LEAST_SLANT)
            val end = MEETS_AT_DISTANCE + SIDE_PATH_METRES - STEP_METRES
            val nearerVerge = abs(path.centreOffset(end)) - VERGE_METRES * path.sidewaysScale(end)
            assertTrue("$nearerVerge", nearerVerge > GROUND_EDGE_METRES + GROUND_EDGE_JITTER_METRES)
        }
    }
}
