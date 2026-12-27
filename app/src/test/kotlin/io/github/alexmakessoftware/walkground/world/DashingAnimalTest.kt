package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP_METRES = 16.0
private const val SHARE_TOLERANCE = 0.0015
private const val LEAST_WAIT_OFFSET = 0.25
private const val MOST_WAIT_OFFSET = 1.2
private const val TOLERANCE = 1e-4

private const val SHADOW_CORNERS = 8 * 3
private const val SHADOW_RAISE_METRES = 0.02

private const val RABBIT_METRES = 0.48
private const val LIZARD_METRES = 0.42
private const val LENGTH_SHARE_TOLERANCE = 0.05
private const val MOST_FOOT_LIFT_METRES = 0.02

private const val FAR_OFF_METRES = 40.0
private const val STILL_WITHIN_METRES = 1.5
private const val SECONDS_WATCHED = 30.0

private val RABBIT_BIOMES = setOf(Biome.BIRCH_WOOD, Biome.WOODLAND, Biome.MEADOW)

private class Found(val world: World, val strip: Int, val animal: PathAnimal)

class DashingAnimalTest {
    private fun found(find: World.(Int) -> PathAnimal?): List<Found> = (0 until 400).flatMap { seed ->
        val world = World(seed)
        (0 until 200).mapNotNull { strip -> world.find(strip)?.let { Found(world, strip, it) } }
    }

    private val rabbits by lazy { found { rabbitIn(it, Detail.LOW) } }
    private val lizards by lazy { found { lizardIn(it, Detail.LOW) } }

    private fun meshOf(animal: PathAnimal, moment: AnimalMoment): List<Point> {
        val mesh = Mesh().also { animal.addTo(it, moment) }
        return List(mesh.cornerCount) {
            val at = it * FLOATS_PER_CORNER
            Point(mesh.vertices[at].toDouble(), mesh.vertices[at + 1].toDouble(), mesh.vertices[at + 2].toDouble())
        }
    }

    private fun bodyOf(animal: PathAnimal, moment: AnimalMoment) = meshOf(animal, moment).drop(SHADOW_CORNERS)

    private fun waiting(seconds: Double = 0.0, metres: Double = FAR_OFF_METRES) = AnimalMoment(seconds, metres, null)

    private fun running(secondsSinceLeaving: Double) =
        AnimalMoment(secondsSinceLeaving, metresUntilItLeaves = 0.0, secondsSinceLeaving)

    /** Forward, sideways and up from the animal's feet, in metres. */
    private fun fromFeet(dash: Dash, secondsSinceLeaving: Double?, corners: List<Point>): List<Point> {
        val pose = dash.poseAt(secondsSinceLeaving)
        val up = pose.footing.groundUp
        val level = Point(kotlin.math.sin(pose.heading), 0.0, kotlin.math.cos(pose.heading))
        val forward = (level - up * (level dot up)).normalised()
        val side = up cross forward
        return corners.map {
            val apart = it - pose.footing.at
            Point(apart dot side, apart dot up, apart dot forward)
        }
    }

    private fun lengthOf(local: List<Point>) = local.maxOf { it.z } - local.minOf { it.z }

    @Test
    fun `is the same every time for the same seed and strip`() {
        for (one in (rabbits.take(20) + lizards.take(20))) {
            val again = World(one.world.seed)
            val animal = if (one.animal is Rabbit) {
                again.rabbitIn(one.strip, Detail.LOW)!!
            } else {
                again.lizardIn(one.strip, Detail.LOW)!!
            }
            assertEquals(one.animal.waitsAt, animal.waitsAt)
            for (moment in listOf(waiting(3.0), running(1.0))) {
                assertEquals(meshOf(one.animal, moment), meshOf(animal, moment))
            }
        }
    }

    @Test
    fun `lives only in its own biomes`() {
        for (one in rabbits) {
            assertTrue(one.world.biomesAt(one.strip * STRIP_METRES).mostly in RABBIT_BIOMES)
        }
        for (one in lizards) {
            assertEquals(Biome.DESERT, one.world.biomesAt(one.strip * STRIP_METRES).mostly)
        }
    }

    @Test
    fun `is found as often as chanceOf says`() {
        var expectedRabbits = 0.0
        var expectedLizards = 0.0
        for (seed in 0 until 400) {
            val world = World(seed)
            for (strip in 0 until 200) {
                expectedRabbits += world.chanceOf(PathAnimalKind.RABBIT, strip)
                expectedLizards += world.chanceOf(PathAnimalKind.LIZARD, strip)
            }
        }
        val strips = 400 * 200.0
        assertEquals(expectedRabbits / strips, rabbits.size / strips, SHARE_TOLERANCE)
        assertEquals(expectedLizards / strips, lizards.size / strips, SHARE_TOLERANCE)
    }

    @Test
    fun `waits beside or on the path, in its own strip, and leaves at 8 m`() {
        for (one in rabbits + lizards) {
            val waits = one.animal.waitsAt
            val distance = one.strip * STRIP_METRES + waits.z
            val offset = abs(waits.x - one.world.pathCentre(distance))
            assertTrue("$offset", offset in LEAST_WAIT_OFFSET - TOLERANCE..MOST_WAIT_OFFSET + TOLERANCE)
            assertTrue(waits.z in 0.0..STRIP_METRES)
            assertEquals(8.0, one.animal.leavesWithin, 0.0)
        }
    }

    @Test
    fun `has its shadow flat on the ground under it`() {
        for (one in rabbits.take(20) + lizards.take(20)) {
            val dash = (one.animal as? Rabbit)?.dash ?: (one.animal as Lizard).dash
            for (moment in listOf(waiting(), running(1.0))) {
                val shadow = meshOf(one.animal, moment).take(SHADOW_CORNERS)
                for (corner in fromFeet(dash, moment.secondsSinceLeaving, shadow)) {
                    assertEquals(SHADOW_RAISE_METRES, corner.y, TOLERANCE)
                }
            }
        }
    }

    @Test
    fun `is 48 cm long for a rabbit, at the start of a bound`() {
        val dash = rabbits.first().let { (it.animal as Rabbit).dash }
        val rabbit = rabbits.first().animal
        val boundMetres = 6.0 / 4.5
        val start = secondsToRun(dash, boundMetres * 3)
        val length = lengthOf(fromFeet(dash, start, bodyOf(rabbit, running(start))))
        assertEquals(RABBIT_METRES, length, RABBIT_METRES * LENGTH_SHARE_TOLERANCE)
    }

    private fun secondsToRun(dash: Dash, metres: Double): Double {
        var least = 0.0
        var most = 14.0
        repeat(60) {
            val middle = (least + most) / 2
            if (dash.poseAt(middle).metresRun < metres) least = middle else most = middle
        }
        return most
    }

    @Test
    fun `is 42 cm long for a lizard`() {
        for (one in lizards.take(20)) {
            val dash = (one.animal as Lizard).dash
            val length = lengthOf(fromFeet(dash, null, bodyOf(one.animal, waiting())))
            assertEquals(LIZARD_METRES, length, LIZARD_METRES * LENGTH_SHARE_TOLERANCE)
        }
    }

    @Test
    fun `looks different while running`() {
        for (one in listOf(rabbits.first(), lizards.first())) {
            val dash = (one.animal as? Rabbit)?.dash ?: (one.animal as Lizard).dash
            val still = fromFeet(dash, null, bodyOf(one.animal, waiting()))
            val run = fromFeet(dash, 1.0, bodyOf(one.animal, running(1.0)))
            assertFalse(still == run)
        }
    }

    @Test
    fun `swings a lizard's middle from side to side`() {
        val one = lizards.first()
        val dash = (one.animal as Lizard).dash
        val sideways = (0..40).map { step ->
            val seconds = 1.0 + step * 0.01
            val local = fromFeet(dash, seconds, bodyOf(one.animal, running(seconds)))
            val middle = local.filter { abs(it.z) < 0.03 }
            (middle.maxOf { it.x } + middle.minOf { it.x }) / 2
        }
        assertTrue("$sideways", sideways.max() > 0.008 && sideways.min() < -0.008)
    }

    @Test
    fun `keeps a lizard's feet low`() {
        val one = lizards.first()
        val dash = (one.animal as Lizard).dash
        val lowest = (0..40).map { step ->
            val seconds = 1.0 + step * 0.01
            val local = fromFeet(dash, seconds, bodyOf(one.animal, running(seconds)))
            // The toes are the corners furthest out to each side.
            listOf(local.maxBy { it.x }, local.minBy { it.x }).maxOf { it.y }
        }
        assertTrue("$lowest", lowest.max() < MOST_FOOT_LIFT_METRES)
    }

    @Test
    fun `moves a little while the walker is far off, and is still before it leaves`() {
        for (one in rabbits.take(5) + lizards.take(5)) {
            val atFirst = meshOf(one.animal, waiting(metres = FAR_OFF_METRES))
            val moved = generateSequence(0.1) { it + 0.1 }.takeWhile { it < SECONDS_WATCHED }
                .any { meshOf(one.animal, waiting(it)) != atFirst }
            assertTrue(moved)
            val still = meshOf(one.animal, waiting(metres = STILL_WITHIN_METRES))
            var seconds = 0.1
            while (seconds < SECONDS_WATCHED) {
                assertEquals(still, meshOf(one.animal, waiting(seconds, STILL_WITHIN_METRES)))
                seconds += 0.1
            }
        }
    }

    @Test
    fun `is usually not there`() {
        val world = World(7)
        val without = (0 until 100).count { world.rabbitIn(it, Detail.LOW) == null }
        assertTrue(without > 90)
        assertNull(world.rabbitIn((0 until 100).first { world.rabbitIn(it, Detail.LOW) == null }, Detail.HIGH))
    }
}
