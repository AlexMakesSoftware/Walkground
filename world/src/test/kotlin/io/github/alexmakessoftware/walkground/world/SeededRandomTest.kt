package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

private const val WORLD_SEED = 1234
private val RANDOM_STREAM = RandomStream.TREES

private const val STRIPS = 10_000
private const val BANDS = 10

/** Allows for chance: a band's count usually varies by about 30 from its share of 1000. */
private const val MOST_FROM_AN_EVEN_SHARE = 100

private const val EXACTLY = 1e-12

class SeededRandomTest {
    private fun firstRoll(strip: Int) = SeededRandom(stripSeed(WORLD_SEED, strip, RANDOM_STREAM)).nextFraction()

    @Test
    fun `always starts the same world, strip and random stream with the same roll`() {
        assertEquals(firstRoll(strip = 7), firstRoll(strip = 7), EXACTLY)
    }

    @Test
    fun `gives every random stream a different number, so that no two sorts of thing share their random numbers`() {
        val numbers = RandomStream.entries.map { it.number }
        assertEquals(numbers.distinct(), numbers)
    }

    @Test
    fun `spreads the first rolls of many strips evenly from 0 to 1`() {
        val counts = (0 until STRIPS).groupingBy { (firstRoll(it) * BANDS).toInt() }.eachCount()
        val evenShare = STRIPS / BANDS
        assertEquals((0 until BANDS).toSet(), counts.keys)
        for ((band, count) in counts) {
            assertEquals("band $band", evenShare.toDouble(), count.toDouble(), MOST_FROM_AN_EVEN_SHARE.toDouble())
        }
    }

    @Test
    fun `starts neighbouring strips differently`() {
        for (strip in 0 until STRIPS) assertNotEquals("strip $strip", firstRoll(strip), firstRoll(strip + 1), EXACTLY)
    }
}
