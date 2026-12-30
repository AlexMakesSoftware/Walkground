package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LENGTH_METRES = 0.6
private const val LENGTH_SHARE_TOLERANCE = 0.05
private const val METRES_PER_SECOND = 4.5
private const val BOUNDS_PER_SECOND = 5.0
private const val SHADOW_CORNERS = 8 * 3

/** Slow, medium and fast walking, in metres a second. */
private val PACES = listOf(0.8, 1.2, 1.8)

/** The strip that [scriptedSquirrel] waits in. */
private const val STRIP = 0

private const val FRAME_SECONDS = 1.0 / 30
private const val STARTS_BEFORE_LEAVING_METRES = 3.0
private val UPRIGHT_SCREEN = fieldOfView(1080, 2400)

class SquirrelShapeTest {
    private val squirrel = scriptedSquirrel()

    private fun drawn(moment: AnimalMoment): List<Point> = Mesh().also { it.addAnimalToMesh(squirrel, moment) }.corners

    /** What [Animals] says of it, frame by frame, to someone walking past. */
    private fun momentsAt(pace: Double): List<AnimalMoment> {
        val world = ScriptedWorld()
        val animals = Animals().also { it.put(STRIP, squirrel) }
        val from = STRIP * STRIP_METRES + squirrel.waitsAt.z - squirrel.leavesWithin - STARTS_BEFORE_LEAVING_METRES
        return generateSequence(0) { it + 1 }.map { frame ->
            val seconds = frame * FRAME_SECONDS
            val camera = world.cameraAt(from + seconds * pace)
            animals.letAnimalsLeave(seconds, camera, UPRIGHT_SCREEN)
            animals.animalsInView(seconds, camera).singleOrNull()?.moment
        }.takeWhile { it != null }.filterNotNull().toList()
    }

    @Test
    fun `draws nothing past the hiding line, and nothing at all by the end of the run`() {
        for (pace in PACES) {
            val running = momentsAt(pace).filter { it.secondsSinceLeaving != null }
            for (moment in running) {
                val line = squirrel.poseAt(moment).hidingLine!!
                assertTrue(drawn(moment).none(line::isPast))
            }
            assertTrue(drawn(running.first()).isNotEmpty())
            val last = running.last()
            val atTheEnd = AnimalMoment(last.seconds, 0.0, squirrel.goneAfterSeconds, last.eye)
            assertEquals(emptyList<Point>(), drawn(atTheEnd))
        }
    }

    @Test
    fun `is 60 cm long at the start of a bound`() {
        val leaving = momentsAt(PACES[1]).first { it.secondsSinceLeaving != null }
        fun running(seconds: Double) = AnimalMoment(leaving.seconds, 0.0, seconds, leaving.eye)
        val oneBound = secondsToRun(METRES_PER_SECOND / BOUNDS_PER_SECOND) { squirrel.poseAt(running(it)).dash }
        val moment = running(oneBound)
        val pose = squirrel.poseAt(moment).dash
        val frame = BodyFrame(pose.footing, pose.heading, scale = 1.0)
        val along = drawn(moment).drop(SHADOW_CORNERS).map { (it - pose.footing.at) dot frame.forward }
        assertEquals(LENGTH_METRES, along.max() - along.min(), LENGTH_METRES * LENGTH_SHARE_TOLERANCE)
    }
}
