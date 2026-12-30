package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

private const val LENGTH_METRES = 0.4
private const val TREE_BIRD_LENGTH_METRES = 0.5
private const val PERCH_SWAY = 0.6
private const val PERCHED_PITCH = 0.45

class BirdShapeTest {
    private fun meshOf(bird: Bird, secondsSinceLeaving: Double?): Mesh {
        val eye = Point(0.0, 0.0, 0.0)
        val moment = AnimalMoment(secondsSinceLeaving ?: 0.0, metresUntilItLeaves = 0.0, secondsSinceLeaving, eye)
        return Mesh().also { it.addAnimalToMesh(bird, moment) }
    }

    private fun cornersOf(bird: Bird, secondsSinceLeaving: Double?) = meshOf(bird, secondsSinceLeaving).corners

    private fun perchedRobin(perchKind: PerchKind, sway: Double = 0.0) = Bird(
        Point(0.0, 0.0, 0.0), facing = 0.0, Plumage.ROBIN, flightHeading = 1.0, climb = 0.4,
        perchKind = perchKind, sway = sway,
    )

    private fun lengthOf(bird: Bird): Double {
        val alongBody = Point(0.0, sin(PERCHED_PITCH), cos(PERCHED_PITCH))
        val reaches = cornersOf(bird, null).map { it dot alongBody }
        return reaches.max() - reaches.min()
    }

    @Test
    fun `is 40 cm from beak to tail for a robin on a log or the ground`() {
        assertEquals(LENGTH_METRES, lengthOf(perchedRobin(PerchKind.LOW)), 0.001)
    }

    @Test
    fun `is 50 cm from beak to tail for a robin in a tree`() {
        assertEquals(TREE_BIRD_LENGTH_METRES, lengthOf(perchedRobin(PerchKind.TREE)), 0.001)
    }

    @Test
    fun `sways every corner as much as its perch`() {
        val mesh = meshOf(perchedRobin(PerchKind.TREE, PERCH_SWAY), null)
        val sways = List(mesh.cornerCount) { mesh.vertices[it * FLOATS_PER_CORNER + FLOATS_PER_CORNER - 1] }
        assertEquals(setOf(PERCH_SWAY.toFloat()), sways.toSet())
    }

    @Test
    fun `looks different after taking off`() {
        val bird = Bird(Point(0.0, 0.0, 0.0), facing = 0.0, Plumage.ROBIN, flightHeading = 1.0, climb = 0.4)
        assertFalse(cornersOf(bird, null) == cornersOf(bird, 0.5))
    }
}
