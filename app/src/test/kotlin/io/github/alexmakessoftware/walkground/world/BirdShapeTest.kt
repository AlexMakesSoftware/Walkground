package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

private const val LENGTH_METRES = 0.4
private const val PERCHED_PITCH = 0.45

class BirdShapeTest {
    private fun cornersOf(bird: PathBird, secondsSinceLeaving: Double?): List<Point> {
        val eye = Point(0.0, 0.0, 0.0)
        val moment = AnimalMoment(secondsSinceLeaving ?: 0.0, metresUntilItLeaves = 0.0, secondsSinceLeaving, eye)
        return Mesh().also { it.addAnimalToMesh(bird, moment) }.corners
    }

    @Test
    fun `is 40 cm from beak to tail for a robin`() {
        val facing = 0.0
        val robin = PathBird(Point(0.0, 0.0, 0.0), facing, Plumage.ROBIN, flightHeading = 1.0, climb = 0.4)
        val alongBody = Point(0.0, sin(PERCHED_PITCH), cos(PERCHED_PITCH))
        val reaches = cornersOf(robin, null).map { it dot alongBody }
        assertEquals(LENGTH_METRES, reaches.max() - reaches.min(), 0.001)
    }

    @Test
    fun `looks different after taking off`() {
        val bird = PathBird(Point(0.0, 0.0, 0.0), facing = 0.0, Plumage.ROBIN, flightHeading = 1.0, climb = 0.4)
        assertFalse(cornersOf(bird, null) == cornersOf(bird, 0.5))
    }
}
