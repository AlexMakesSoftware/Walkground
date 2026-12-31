package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LONGEST_TICK_SECONDS_HERE = 1000.0
private const val ONE_SECOND = 1.0
private const val ONE_STRIP_A_SECOND = STRIP_METRES
private const val STANDING_STILL = 0.0

/** Far longer than the haze takes to clear. */
private const val LONG_ENOUGH_TO_CLEAR_SECONDS = LONGEST_TICK_SECONDS_HERE

private const val FULL_HAZE = 1.0
private const val TOLERANCE = 1e-9
private const val CLIMB_METRES_PER_METRE_ALONG = 0.2

class SceneTest {
    private val view = fieldOfView(width = 1, height = 1)

    private fun scene(
        longestTickSeconds: Double = LONGEST_TICK_SECONDS_HERE,
        world: World = ScriptedWorld(),
        animalsIgnoreWalker: Boolean = true,
    ) = Scene(world, Detail.HIGH, animalsIgnoreWalker, longestTickSeconds)

    private fun Scene.walk(seconds: Double = ONE_SECOND, metresPerSecond: Double = ONE_STRIP_A_SECOND) =
        tick(seconds, metresPerSecond, speedChangesOnHills = false, realisticMovement = false)

    private fun Scene.addAllMissingStrips() {
        while (true) addFinishedStrip(nearestMissingStrip ?: return, animal = null)
    }

    private fun Scene.stripsWithAnimals(): List<Int> {
        letAnimalsLeave(view)
        return animalsInView().map { it.strip }
    }

    @Test
    fun `stays put behind full haze until the last strip arrives, then walks`() {
        val scene = scene()
        repeat(stripsAround(scene.metresFromStart).count() - 1) {
            scene.addFinishedStrip(scene.nearestMissingStrip!!, animal = null)
        }
        scene.walk()
        assertFalse(scene.isWalking)
        assertEquals(0.0, scene.metresFromStart, TOLERANCE)
        assertEquals(0.0, scene.secondsWalked, TOLERANCE)
        assertEquals(FULL_HAZE, scene.hazeLeft, TOLERANCE)

        scene.addFinishedStrip(scene.nearestMissingStrip!!, animal = null)
        assertTrue(scene.isWalking)
        scene.walk()
        assertEquals(ONE_STRIP_A_SECOND * ONE_SECOND, scene.metresFromStart, TOLERANCE)
        assertEquals(ONE_SECOND, scene.secondsWalked, TOLERANCE)
    }

    @Test
    fun `keeps walking if a later strip is late`() {
        val scene = scene()
        scene.addAllMissingStrips()
        val secondsToPassTwoStrips = 2 * ONE_SECOND
        scene.walk(secondsToPassTwoStrips)

        scene.addFinishedStrip(scene.nearestMissingStrip!!, animal = null)

        assertTrue("another strip is still missing", scene.nearestMissingStrip != null)
        assertTrue(scene.isWalking)
        scene.walk()
        val secondsWalked = secondsToPassTwoStrips + ONE_SECOND
        assertEquals(ONE_STRIP_A_SECOND * secondsWalked, scene.metresFromStart, TOLERANCE)
    }

    @Test
    fun `isn't waiting for a strip it already holds`() {
        val scene = scene()
        val strip = scene.nearestMissingStrip!!
        assertTrue(scene.isWaitingForStrip(strip, Detail.HIGH))
        scene.addFinishedStrip(strip, animal = null)
        assertFalse(scene.isWaitingForStrip(strip, Detail.HIGH))
    }

    @Test
    fun `goes slower uphill only when its speed changes on hills`() {
        val uphill = ScriptedWorld(pathHeights = { it * CLIMB_METRES_PER_METRE_ALONG })
        fun metresWalked(speedChangesOnHills: Boolean): Double {
            val scene = scene(world = uphill)
            scene.addAllMissingStrips()
            scene.tick(ONE_SECOND, ONE_STRIP_A_SECOND, speedChangesOnHills, realisticMovement = false)
            return scene.metresFromStart
        }
        assertTrue(metresWalked(speedChangesOnHills = true) < metresWalked(speedChangesOnHills = false))
    }

    @Test
    fun `moves the walker's head only with realistic movement`() {
        fun eyeHeightMetres(realisticMovement: Boolean): Double {
            val scene = scene()
            scene.addAllMissingStrips()
            scene.tick(ONE_SECOND, ONE_STRIP_A_SECOND, speedChangesOnHills = false, realisticMovement)
            return scene.camera.position.y
        }
        assertNotEquals(
            eyeHeightMetres(realisticMovement = false), eyeHeightMetres(realisticMovement = true), TOLERANCE,
        )
    }

    @Test
    fun `never shows an animal the walker is already past, unless animals ignore the walker`() {
        fun stripsShowingAnimals(animalsIgnoreWalker: Boolean): List<Int> {
            val scene = scene(animalsIgnoreWalker = animalsIgnoreWalker)
            val behind = stripsAround(scene.metresFromStart).first
            scene.addFinishedStrip(behind, scriptedRabbit())
            return scene.stripsWithAnimals()
        }
        assertEquals(emptyList<Int>(), stripsShowingAnimals(animalsIgnoreWalker = false))
        assertEquals(listOf(stripsAround(0.0).first), stripsShowingAnimals(animalsIgnoreWalker = true))
    }

    @Test
    fun `doesn't jump after a long gap between frames`() {
        val longestTickSeconds = 0.5
        val scene = scene(longestTickSeconds)
        scene.addAllMissingStrips()
        scene.walk(seconds = 100 * longestTickSeconds)
        assertEquals(ONE_STRIP_A_SECOND * longestTickSeconds, scene.metresFromStart, TOLERANCE)
        assertEquals(longestTickSeconds, scene.secondsWalked, TOLERANCE)
    }

    @Test
    fun `drops a passed strip's animal along with the strip`() {
        val scene = scene()
        val passed = stripsAround(scene.metresFromStart).first
        val kept = passed + 1
        for (strip in stripsAround(scene.metresFromStart)) {
            scene.addFinishedStrip(strip, scriptedRabbit().takeIf { strip == passed || strip == kept })
        }
        scene.walk()
        assertFalse(passed in scene.strips)
        assertEquals(listOf(kept), scene.stripsWithAnimals())
    }

    @Test
    fun `hides and rebuilds at the same place for a new level of detail`() {
        val scene = scene()
        for (strip in stripsAround(scene.metresFromStart)) scene.addFinishedStrip(strip, scriptedRabbit())
        scene.walk()
        val metresBefore = scene.metresFromStart
        val missing = scene.nearestMissingStrip!!

        scene.changeLevelOfDetail(Detail.LOW)

        assertEquals(Detail.LOW, scene.levelOfDetail)
        assertEquals(emptySet<Int>(), scene.strips)
        assertFalse(scene.isWalking)
        assertEquals(FULL_HAZE, scene.hazeLeft, TOLERANCE)
        assertEquals(metresBefore, scene.metresFromStart, TOLERANCE)
        assertFalse(scene.isWaitingForStrip(missing, Detail.HIGH))
        assertTrue(scene.isWaitingForStrip(missing, Detail.LOW))
        scene.addAllMissingStrips()
        assertEquals(emptyList<Int>(), scene.stripsWithAnimals())
    }

    @Test
    fun `changes nothing if the level of detail is the same`() {
        val scene = scene()
        scene.addAllMissingStrips()

        scene.changeLevelOfDetail(Detail.HIGH)

        assertEquals(stripsAround(scene.metresFromStart).toSet(), scene.strips)
        assertTrue(scene.isWalking)
    }

    @Test
    fun `wants the same strips at the same place after the graphics are lost`() {
        val scene = scene()
        for (strip in stripsAround(scene.metresFromStart)) scene.addFinishedStrip(strip, scriptedRabbit())
        scene.walk()
        val metresBefore = scene.metresFromStart

        scene.hideUntilRebuilt()

        assertFalse(scene.isWalking)
        assertEquals(FULL_HAZE, scene.hazeLeft, TOLERANCE)
        assertEquals(metresBefore, scene.metresFromStart, TOLERANCE)
        val wanted = mutableSetOf<Int>()
        while (true) {
            val strip = scene.nearestMissingStrip ?: break
            wanted += strip
            scene.addFinishedStrip(strip, animal = null)
        }
        assertEquals(stripsAround(metresBefore).toSet(), wanted)
        assertEquals(emptyList<Int>(), scene.stripsWithAnimals())
    }

    @Test
    fun `can hold still only when no strip is missing and the haze has cleared`() {
        val scene = scene()
        assertFalse(scene.canHoldStill)
        scene.addAllMissingStrips()
        assertFalse("still hazy", scene.canHoldStill)
        scene.walk(LONG_ENOUGH_TO_CLEAR_SECONDS, STANDING_STILL)
        assertTrue(scene.canHoldStill)
        // Long enough for the walker to get up to speed and pass a strip.
        scene.walk(LONG_ENOUGH_TO_CLEAR_SECONDS)
        assertFalse("a strip is missing", scene.canHoldStill)
    }
}
