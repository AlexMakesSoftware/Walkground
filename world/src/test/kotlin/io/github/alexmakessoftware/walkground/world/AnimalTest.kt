package io.github.alexmakessoftware.walkground.world

import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_START = 48.0
private const val LEAVES_WITHIN = 10.0
private const val GONE_AFTER = 14.0
private const val BRIEFLY = 2.5
private const val TOLERANCE = 1e-9

private val NARROW = FieldOfView(tanAcross = 0.3, tanUp = 0.67)
private val WIDE = FieldOfView(tanAcross = 0.67, tanUp = 0.3)

private class StillAnimal(override val waitsAt: Point) : Animal {
    override val leavesWithin = LEAVES_WITHIN
}

private class BriefAnimal(override val waitsAt: Point) : Animal {
    override val leavesWithin = LEAVES_WITHIN
    override val goneAfterSeconds = BRIEFLY
}

private const val FAR_OFF_METRES = 40.0
private const val ABOUT_TO_LEAVE_METRES = 0.0
private const val WAITING = 0.0
private const val HALF_WAY_TO_A_FULL_RUN = 0.5
private const val AT_A_FULL_RUN = 1.0

private const val EYE_HEIGHT = 1.75
private const val LOW_BIRD_LEAVES_WITHIN = 10.0
private const val TREE_BIRD_LEAVES_WITHIN = 18.0
private const val TREE_BIRD_EDGES_CHECKED_WITHIN = 30.0

/** Shares of the way from the middle of the screen to its edge, either side of where it counts as near. */
private const val NOT_QUITE_NEAR_THE_EDGE = 0.89
private const val NEAR_THE_EDGE = 0.91

private fun birdAt(at: Point, perchKind: PerchKind) =
    Bird(at, facing = 0.0, Plumage.ROBIN, flightHeading = 0.0, climb = 0.0, perchKind = perchKind)

class AnimalTest {
    private val animals = Animals()

    private fun momentWithWalker(metresUntilItLeaves: Double) =
        AnimalMoment(seconds = 0.0, metresUntilItLeaves, secondsSinceLeaving = null, eye = Point(0.0, 0.0, 0.0))

    @Test
    fun `is restless while the walker is far off, and still when it's about to leave`() {
        assertEquals(1.0, momentWithWalker(FAR_OFF_METRES).restlessness(WAITING), TOLERANCE)
        assertEquals(0.0, momentWithWalker(ABOUT_TO_LEAVE_METRES).restlessness(WAITING), TOLERANCE)
    }

    @Test
    fun `is less restless the nearer it is to a full run, even with the walker far off`() {
        val farOff = momentWithWalker(FAR_OFF_METRES)
        assertEquals(0.5, farOff.restlessness(HALF_WAY_TO_A_FULL_RUN), TOLERANCE)
        assertEquals(0.0, farOff.restlessness(AT_A_FULL_RUN), TOLERANCE)
    }

    @Test
    fun `starts fidgeting at a random time, so that animals aren't in step`() {
        val mostSeconds = 20.0
        val quarterRoll = 0.25
        assertEquals(0.0, FixedRandomiser(0.0).nextClockOffsetSeconds(mostSeconds), TOLERANCE)
        assertEquals(
            quarterRoll * mostSeconds,
            FixedRandomiser(quarterRoll).nextClockOffsetSeconds(mostSeconds),
            TOLERANCE,
        )
    }

    /** [x] is to the side of a straight path, [alongStrip] as in the strip's mesh. */
    private fun putAnimal(x: Double = 2.0, alongStrip: Double = 4.0, strip: Int = STRIP): Animal =
        StillAnimal(Point(x, 0.0, alongStrip)).also { animals.put(strip, it) }

    /** What's seen when the animal of [STRIP] is [ahead] metres ahead. */
    private fun seenFrom(
        ahead: Double,
        seconds: Double = 0.0,
        view: FieldOfView = WIDE,
        alongStrip: Double = 4.0,
        animals: Animals = this.animals,
    ): List<AnimalInView> {
        val camera = cameraFrom(ahead, alongStrip)
        animals.letAnimalsLeave(seconds, camera, view)
        return animals.animalsInView(seconds, camera)
    }

    private fun cameraFrom(ahead: Double, alongStrip: Double = 4.0) = Camera(
        position = Point(0.0, 1.75, STRIP_START + alongStrip - ahead),
        forward = Point(0.0, 0.0, 1.0),
        right = Point(-1.0, 0.0, 0.0),
        up = Point(0.0, 1.0, 0.0),
    )

    @Test
    fun `won't say what's in view at a moment it hasn't let animals leave for`() {
        putAnimal()
        val camera = cameraFrom(ahead = 30.0)
        assertThrows(IllegalStateException::class.java) { animals.animalsInView(1.0, camera) }
        animals.letAnimalsLeave(1.0, camera, WIDE)
        assertThrows(IllegalStateException::class.java) { animals.animalsInView(2.0, camera) }
    }

    @Test
    fun `doesn't show an animal put in since animals were let leave, until they are again`() {
        val first = putAnimal()
        val camera = cameraFrom(ahead = 30.0)
        animals.letAnimalsLeave(1.0, camera, WIDE)
        val since = putAnimal(strip = STRIP + 1)
        assertEquals(listOf(first), animals.animalsInView(1.0, camera).map { it.animal })
        animals.letAnimalsLeave(2.0, camera, WIDE)
        assertEquals(listOf(first, since), animals.animalsInView(2.0, camera).map { it.animal })
    }

    @Test
    fun `waits while the walker is further off`() {
        val animal = putAnimal()
        for (ahead in listOf(150.0, 30.0, 10.1)) {
            val seen = seenFrom(ahead).single()
            assertEquals(STRIP, seen.strip)
            assertSame(animal, seen.animal)
            assertNull(seen.moment.secondsSinceLeaving)
        }
    }

    @Test
    fun `leaves once the walker is within its distance, and counts from then`() {
        putAnimal()
        seenFrom(30.0)
        assertEquals(0.0, seenFrom(LEAVES_WITHIN, seconds = 5.0).single().moment.secondsSinceLeaving!!, TOLERANCE)
        assertEquals(2.0, seenFrom(9.0, seconds = 7.0).single().moment.secondsSinceLeaving!!, TOLERANCE)
    }

    @Test
    fun `says what time it is, and how much nearer the walker may come`() {
        putAnimal()
        val waiting = seenFrom(30.0, seconds = 4.0).single().moment
        assertEquals(4.0, waiting.seconds, TOLERANCE)
        assertEquals(30.0 - LEAVES_WITHIN, waiting.metresUntilItLeaves, TOLERANCE)
        val leaving = seenFrom(9.0, seconds = 6.0).single().moment
        assertEquals(6.0, leaving.seconds, TOLERANCE)
        assertEquals(9.0 - LEAVES_WITHIN, leaving.metresUntilItLeaves, TOLERANCE)
    }

    @Test
    fun `says where the eye is, as in the strip's mesh`() {
        putAnimal()
        assertEquals(Point(0.0, 1.75, 4.0 - 30.0), seenFrom(30.0).single().moment.eye)
    }

    @Test
    fun `leaves sooner near the side of a narrow view, but not of a wide one`() {
        putAnimal(x = 5.0)
        seenFrom(40.0, view = WIDE)
        assertNull(seenFrom(18.0, view = WIDE).single().moment.secondsSinceLeaving)
        assertEquals(0.0, seenFrom(18.0, view = NARROW).single().moment.secondsSinceLeaving!!, TOLERANCE)
    }

    @Test
    fun `does not mind being at the side while far off`() {
        putAnimal(x = 9.0)
        assertNull(seenFrom(21.0, view = NARROW).single().moment.secondsSinceLeaving)
    }

    @Test
    fun `waits just inside the edge of the view`() {
        putAnimal(x = 0.89 * 18.0 * tan(0.5))
        val view = FieldOfView(tanAcross = tan(0.5), tanUp = 1.0)
        assertNull(seenFrom(18.0, view = view).single().moment.secondsSinceLeaving)
    }

    /** Whether a bird at [x] and [y] has left when it's first seen from far off and then from [ahead] metres. */
    private fun hasLeft(
        ahead: Double,
        x: Double = 0.0,
        y: Double = EYE_HEIGHT,
        view: FieldOfView = WIDE,
        perchKind: PerchKind = PerchKind.TREE,
    ): Boolean {
        val animals = Animals()
        animals.put(STRIP, birdAt(Point(x, y, 4.0), perchKind))
        seenFrom(100.0, view = view, animals = animals)
        return seenFrom(ahead, view = view, animals = animals).single().moment.secondsSinceLeaving != null
    }

    @Test
    fun `leaves a tree from further off than it leaves the ground`() {
        assertTrue(hasLeft(TREE_BIRD_LEAVES_WITHIN))
        assertFalse(hasLeft(TREE_BIRD_LEAVES_WITHIN + 0.1))
        assertTrue(hasLeft(LOW_BIRD_LEAVES_WITHIN, perchKind = PerchKind.LOW))
        assertFalse(hasLeft(LOW_BIRD_LEAVES_WITHIN + 0.1, perchKind = PerchKind.LOW))
    }

    @Test
    fun `leaves a tree sooner near the side of the screen, from further off than a low bird checks`() {
        val ahead = TREE_BIRD_EDGES_CHECKED_WITHIN - 1
        val x = NEAR_THE_EDGE * ahead * NARROW.tanAcross
        assertTrue(hasLeft(ahead, x = x, view = NARROW))
        assertFalse(hasLeft(ahead, x = x, view = NARROW, perchKind = PerchKind.LOW))
    }

    @Test
    fun `leaves a tree sooner near the top of the screen`() {
        val ahead = TREE_BIRD_EDGES_CHECKED_WITHIN - 1
        fun heightAt(share: Double) = EYE_HEIGHT + share * ahead * WIDE.tanUp
        assertTrue(hasLeft(ahead, y = heightAt(NEAR_THE_EDGE)))
        assertFalse(hasLeft(ahead, y = heightAt(NOT_QUITE_NEAR_THE_EDGE)))
    }

    @Test
    fun `does not mind the top of the screen on a log or the ground, but does in a tree`() {
        val ahead = TREE_BIRD_LEAVES_WITHIN + 1
        val y = EYE_HEIGHT + NEAR_THE_EDGE * ahead * WIDE.tanUp
        assertTrue(hasLeft(ahead, y = y, perchKind = PerchKind.TREE))
        assertFalse(hasLeft(ahead, y = y, perchKind = PerchKind.LOW))
    }

    @Test
    fun `does not mind the edges of the screen from beyond where a tree bird checks them`() {
        val ahead = TREE_BIRD_EDGES_CHECKED_WITHIN + 1
        assertFalse(hasLeft(ahead, x = ahead, view = NARROW))
        assertFalse(hasLeft(ahead, y = ahead))
    }

    @Test
    fun `stays near the top of the screen, if it doesn't mind that`() {
        animals.put(STRIP, StillAnimal(Point(0.0, 15.0, 4.0)))
        seenFrom(40.0)
        assertNull(seenFrom(15.0).single().moment.secondsSinceLeaving)
    }

    @Test
    fun `is dropped a while after leaving, and stays gone`() {
        putAnimal()
        seenFrom(30.0)
        seenFrom(10.0, seconds = 1.0)
        assertTrue(seenFrom(9.0, seconds = 1.0 + GONE_AFTER - 0.1).isNotEmpty())
        assertTrue(seenFrom(8.0, seconds = 1.0 + GONE_AFTER).isEmpty())
        assertTrue(seenFrom(30.0, seconds = 1.0 + GONE_AFTER).isEmpty())
    }

    @Test
    fun `is dropped after its own time if it has one`() {
        animals.put(STRIP, BriefAnimal(Point(2.0, 0.0, 4.0)))
        seenFrom(30.0)
        seenFrom(10.0, seconds = 1.0)
        assertTrue(seenFrom(9.0, seconds = 1.0 + BRIEFLY - 0.1).isNotEmpty())
        assertTrue(seenFrom(8.0, seconds = 1.0 + BRIEFLY).isEmpty())
    }

    @Test
    fun `is never shown if the walker starts too close`() {
        putAnimal()
        assertTrue(seenFrom(9.0).isEmpty())
        assertTrue(seenFrom(30.0).isEmpty())
    }

    @Test
    fun `is never shown if it starts at the side and close`() {
        putAnimal(x = 8.0)
        assertTrue(seenFrom(15.0, view = NARROW).isEmpty())
    }

    @Test
    fun `stays, if ignoring the walker, when the walker is within its distance or starts that close`() {
        val ignoring = Animals(ignoreWalker = true)
        ignoring.put(STRIP, StillAnimal(Point(2.0, 0.0, 4.0)))
        for (ahead in listOf(LEAVES_WITHIN - 1, 1.0, -1.0)) {
            assertNull(seenFrom(ahead, animals = ignoring).single().moment.secondsSinceLeaving)
        }
    }

    @Test
    fun `stays, if ignoring the walker, when about to go off the side of the screen`() {
        val ignoring = Animals(ignoreWalker = true)
        ignoring.put(STRIP, StillAnimal(Point(8.0, 0.0, 4.0)))
        assertNull(seenFrom(15.0, view = NARROW, animals = ignoring).single().moment.secondsSinceLeaving)
    }

    @Test
    fun `fidgets fully, if ignoring the walker, with the walker close by`() {
        val ignoring = Animals(ignoreWalker = true)
        ignoring.put(STRIP, StillAnimal(Point(2.0, 0.0, 4.0)))
        assertEquals(1.0, seenFrom(1.0, animals = ignoring).single().moment.restlessness(WAITING), TOLERANCE)
    }

    @Test
    fun `is still dropped with its passed strip, if ignoring the walker`() {
        val ignoring = Animals(ignoreWalker = true)
        ignoring.put(STRIP, StillAnimal(Point(2.0, 0.0, 4.0)))
        ignoring.keepOnly(STRIP + 1..STRIP + 5)
        assertTrue(seenFrom(30.0, animals = ignoring).isEmpty())
    }

    @Test
    fun `is forgotten when its strip is no longer kept`() {
        putAnimal()
        val kept = putAnimal(strip = STRIP + 1)
        animals.keepOnly(STRIP + 1..STRIP + 5)
        assertSame(kept, seenFrom(30.0).single().animal)
    }

    @Test
    fun `is forgotten when everything is cleared`() {
        putAnimal()
        animals.clear()
        assertTrue(seenFrom(30.0).isEmpty())
    }
}
