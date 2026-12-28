package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val EYE = Point(0.0, 1.75, 0.0)
private val TREE = Point(0.0, 0.0, 10.0)
private val LEFT = Point(-3.0, 0.0, 9.0)
private val RIGHT = Point(3.0, 0.0, 9.0)

class HidingLineTest {
    @Test
    fun `tells the two sides apart, from either direction`() {
        for ((comesFrom, other) in listOf(LEFT to RIGHT, RIGHT to LEFT)) {
            val line = HidingLine(EYE, TREE, comesFrom)
            assertFalse(line.isPast(comesFrom))
            assertTrue(line.isPast(other))
        }
    }

    @Test
    fun `runs from the eye through the middle of the tree, whatever the height`() {
        val line = HidingLine(EYE, Point(5.0, 0.0, 10.0), comesFrom = Point(0.0, 0.0, 10.0))
        assertFalse(line.isPast(Point(5.9, 7.0, 12.0)))
        assertTrue(line.isPast(Point(6.1, 7.0, 12.0)))
    }
}
