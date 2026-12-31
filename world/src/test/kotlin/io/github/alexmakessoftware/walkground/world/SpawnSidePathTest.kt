package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private const val LOWEST_ROLL = 0.0
private const val HIGHEST_ROLL = 0.999999

private const val STRETCH_STRIPS = 45
private const val SHORT_STRETCH_STRIPS = 14
private const val SIDE_PATH_STRIPS = 13

/** Before the start, and after it. */
private val STRETCHES = listOf(-2, -1, 0, 1, 7)

private const val LEAST_SLANT = 0.45
private const val MOST_SLANT = 0.85
private const val EXACTLY = 0.0

/** Answers each of the draws by name, in the order a side path makes them. */
private class SidePathRolls(side: Double, joins: Double, slant: Double, place: Double) : Randomiser {
    private val rolls = iterator { yieldAll(listOf(side, joins, slant, place)) }

    override fun nextFraction(): Double = rolls.next()
}

class SpawnSidePathTest {
    private val world = ScriptedWorld()

    @Test
    fun `lies wholly inside its stretch, at the earliest and latest places, whether it leaves or joins`() {
        for (stretchStrips in listOf(STRETCH_STRIPS, SHORT_STRETCH_STRIPS)) {
            for (stretch in STRETCHES) {
                val stretchStart = stretch * stretchStrips
                val stretchEnd = stretchStart + stretchStrips
                for (joins in listOf(false, true)) {
                    fun pathAt(place: Double): SidePath {
                        val joinsRoll = if (joins) HIGHEST_ROLL else LOWEST_ROLL
                        val rolls = SidePathRolls(side = LOWEST_ROLL, joinsRoll, slant = LOWEST_ROLL, place)
                        return world.spawnSidePath(stretch, stretchStrips, rolls).also { assertEquals(joins, it.joins) }
                    }
                    assertEquals(stretchStart until stretchStart + SIDE_PATH_STRIPS, pathAt(LOWEST_ROLL).strips)
                    assertEquals(stretchEnd - SIDE_PATH_STRIPS until stretchEnd, pathAt(HIGHEST_ROLL).strips)
                }
            }
        }
    }

    @Test
    fun `meets the main path at the ground's middle corner on the first row of a strip`() {
        for (roll in listOf(LOWEST_ROLL, HIGHEST_ROLL)) {
            val path = world.spawnSidePath(stretch = 1, STRETCH_STRIPS, FixedRandomiser(roll))
            // One that joins meets at the start of the strip after its last.
            val meetingStrip = if (path.joins) path.strips.last + 1 else path.strips.first
            val corner = world.middleCornerAtStartOf(meetingStrip)
            assertEquals(corner.distance, path.meetsAtDistance, EXACTLY)
            assertEquals(corner.offset, path.meetsAtOffset, EXACTLY)
        }
    }

    @Test
    fun `lets the rolls decide left or right, leaving or joining, and how far it slants`() {
        val low = world.spawnSidePath(0, STRETCH_STRIPS, FixedRandomiser(LOWEST_ROLL))
        val high = world.spawnSidePath(0, STRETCH_STRIPS, FixedRandomiser(HIGHEST_ROLL))
        assertEquals(-1, low.side)
        assertEquals(1, high.side)
        assertEquals(false, low.joins)
        assertEquals(true, high.joins)
        assertEquals(LEAST_SLANT, low.steepestSlant, 1e-5)
        assertEquals(MOST_SLANT, high.steepestSlant, 1e-5)
    }
}
