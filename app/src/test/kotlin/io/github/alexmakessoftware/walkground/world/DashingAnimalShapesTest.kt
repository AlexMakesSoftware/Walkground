package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOLERANCE = 1e-4

private const val SHADOW_CORNERS = 8 * 3
private const val SHADOW_RAISE_METRES = 0.02

private const val RABBIT_METRES = 0.48
private const val LIZARD_METRES = 0.42
private const val LENGTH_SHARE_TOLERANCE = 0.05
private const val MOST_FOOT_LIFT_METRES = 0.02

private const val FAR_OFF_METRES = 40.0

/** Only the squirrel looks at where the eye is. */
private val SOMEWHERE = Point(0.0, 0.0, 0.0)

/** Found by trying times, so that it needn't know how an animal gets up to speed. */
internal fun secondsToRun(metres: Double, poseAt: (Double) -> DashPose): Double {
    var least = 0.0
    var most = 14.0
    repeat(60) {
        val middle = (least + most) / 2
        if (poseAt(middle).metresRun < metres) least = middle else most = middle
    }
    return most
}

class DashingAnimalShapesTest {
    private val rabbit = scriptedRabbit()
    private val lizard = scriptedLizard()

    private fun meshOf(animal: PathAnimal, moment: AnimalMoment): List<Point> =
        Mesh().also { it.addAnimalToMesh(animal, moment) }.corners

    private fun dashPoseOf(animal: PathAnimal, moment: AnimalMoment): DashPose =
        (animal as? Rabbit)?.poseAt(moment)?.dash ?: (animal as Lizard).poseAt(moment).dash

    private fun waiting() = AnimalMoment(seconds = 0.0, FAR_OFF_METRES, secondsSinceLeaving = null, SOMEWHERE)

    private fun running(secondsSinceLeaving: Double) =
        AnimalMoment(secondsSinceLeaving, metresUntilItLeaves = 0.0, secondsSinceLeaving, SOMEWHERE)

    /** The corners of all but its shadow. */
    private fun bodyFromFeet(animal: PathAnimal, moment: AnimalMoment): List<Point> =
        fromFeet(dashPoseOf(animal, moment), meshOf(animal, moment).drop(SHADOW_CORNERS))

    /** Forward, sideways and up from the animal's feet, in metres. */
    private fun fromFeet(pose: DashPose, corners: List<Point>): List<Point> {
        val up = pose.footing.groundUp
        val level = Point(sin(pose.heading), 0.0, cos(pose.heading))
        val forward = (level - up * (level dot up)).normalised()
        val side = up cross forward
        return corners.map {
            val apart = it - pose.footing.at
            Point(apart dot side, apart dot up, apart dot forward)
        }
    }

    private fun lengthOf(local: List<Point>) = local.maxOf { it.z } - local.minOf { it.z }

    @Test
    fun `has its shadow flat on the ground under it`() {
        val slopeToTheLeft = 0.3
        val slopeAhead = -0.2
        val sloping = ScriptedWorld(
            pathHeights = { distance -> slopeAhead * distance },
            groundHeights = { offset, distance -> slopeToTheLeft * offset + slopeAhead * distance },
        )
        for (animal in listOf(scriptedRabbit(sloping), scriptedLizard(sloping))) {
            for (moment in listOf(waiting(), running(1.0))) {
                val shadow = meshOf(animal, moment).take(SHADOW_CORNERS)
                for (corner in fromFeet(dashPoseOf(animal, moment), shadow)) {
                    assertEquals(SHADOW_RAISE_METRES, corner.y, TOLERANCE)
                }
            }
        }
    }

    @Test
    fun `is 48 cm long for a rabbit, at the start of a bound`() {
        val boundMetres = 6.0 / 4.5
        val start = secondsToRun(boundMetres * 3) { dashPoseOf(rabbit, running(it)) }
        val length = lengthOf(bodyFromFeet(rabbit, running(start)))
        assertEquals(RABBIT_METRES, length, RABBIT_METRES * LENGTH_SHARE_TOLERANCE)
    }

    @Test
    fun `is 42 cm long for a lizard`() {
        val length = lengthOf(bodyFromFeet(lizard, waiting()))
        assertEquals(LIZARD_METRES, length, LIZARD_METRES * LENGTH_SHARE_TOLERANCE)
    }

    @Test
    fun `looks different while running`() {
        for (animal in listOf(rabbit, lizard)) {
            val still = bodyFromFeet(animal, waiting())
            val run = bodyFromFeet(animal, running(1.0))
            val moved = still.zip(run).map { (before, after) -> after - before }
            assertTrue("$animal", moved.any { sqrt(it dot it) > TOLERANCE })
        }
    }

    @Test
    fun `swings a lizard's middle from side to side`() {
        val sideways = (0..40).map { step ->
            val seconds = 1.0 + step * 0.01
            val local = bodyFromFeet(lizard, running(seconds))
            val middle = local.filter { abs(it.z) < 0.03 }
            (middle.maxOf { it.x } + middle.minOf { it.x }) / 2
        }
        assertTrue("$sideways", sideways.max() > 0.008 && sideways.min() < -0.008)
    }

    @Test
    fun `keeps a lizard's feet low`() {
        val lowest = (0..40).map { step ->
            val seconds = 1.0 + step * 0.01
            val local = bodyFromFeet(lizard, running(seconds))
            // The toes are the corners furthest out to each side.
            listOf(local.maxBy { it.x }, local.minBy { it.x }).maxOf { it.y }
        }
        assertTrue("$lowest", lowest.max() < MOST_FOOT_LIFT_METRES)
    }
}
