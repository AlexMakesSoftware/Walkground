package io.github.alexmakessoftware.walkground.world

import io.github.alexmakessoftware.walkground.SystemTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.experimental.categories.Category

private const val LENGTH_METRES = 0.6
private const val LENGTH_SHARE_TOLERANCE = 0.05
private const val METRES_PER_SECOND = 4.5
private const val BOUNDS_PER_SECOND = 5.0
private const val SHADOW_CORNERS = 8 * 3

/** Slow, medium and fast walking, in metres a second. */
private val PACES = listOf(0.8, 1.2, 1.8)

private val MANY_SEEDS = 0 until 40
private const val FEW_SQUIRRELS = 3

abstract class SquirrelShapeChecks {
    protected abstract val squirrels: List<FoundSquirrel>

    protected fun drawn(one: FoundSquirrel, moment: AnimalMoment): List<Point> =
        Mesh().also { it.addAnimalToMesh(one.squirrel, moment) }.corners

    @Test
    fun `draws nothing past the hiding line, and nothing at all by the end of the run`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            for (pace in PACES) {
                val running = one.momentsAt(pace).filter { it.secondsSinceLeaving != null }
                for (moment in running) {
                    val line = one.squirrel.poseAt(moment).hidingLine!!
                    assertTrue(one.name, drawn(one, moment).none(line::isPast))
                }
                assertTrue(one.name, drawn(one, running.first()).isNotEmpty())
                val last = running.last()
                val atTheEnd = AnimalMoment(last.seconds, 0.0, one.squirrel.goneAfterSeconds, last.eye)
                assertEquals(one.name, emptyList<Point>(), drawn(one, atTheEnd))
            }
        }
    }
}

class SquirrelShapeTest : SquirrelShapeChecks() {
    override val squirrels get() = SQUIRRELS

    @Test
    fun `is 60 cm long at the start of a bound`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            val leaving = one.momentsAt(PACES[1]).first { it.secondsSinceLeaving != null }
            fun running(seconds: Double) = AnimalMoment(leaving.seconds, 0.0, seconds, leaving.eye)
            val oneBound = secondsToRun(METRES_PER_SECOND / BOUNDS_PER_SECOND) { one.squirrel.poseAt(running(it)).dash }
            val moment = running(oneBound)
            val pose = one.squirrel.poseAt(moment).dash
            val frame = BodyFrame(pose.footing, pose.heading, scale = 1.0)
            val along = drawn(one, moment).drop(SHADOW_CORNERS).map { (it - pose.footing.at) dot frame.forward }
            assertEquals(one.name, LENGTH_METRES, along.max() - along.min(), LENGTH_METRES * LENGTH_SHARE_TOLERANCE)
        }
    }

    private companion object {
        val SQUIRRELS by lazy { squirrelsIn(MANY_SEEDS).take(FEW_SQUIRRELS).toList() }
    }
}

@Category(SystemTest::class)
class SquirrelShapeSystemTest : SquirrelShapeChecks() {
    override val squirrels get() = SQUIRRELS

    private companion object {
        val SQUIRRELS by lazy { squirrelsIn(MANY_SEEDS).toList() }
    }
}
