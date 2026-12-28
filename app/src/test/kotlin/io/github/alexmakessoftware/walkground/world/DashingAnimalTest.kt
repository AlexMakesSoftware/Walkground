package io.github.alexmakessoftware.walkground.world

import io.github.alexmakessoftware.walkground.SystemTest
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.experimental.categories.Category

private const val STRIP_METRES = 16.0
/** Only the squirrel looks at where the eye is. */
private val SOMEWHERE = Point(0.0, 0.0, 0.0)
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

private const val FEW_OF_EACH_KIND = 3
private val MANY_SEEDS = 0 until 400
private val STRIPS = 0 until 200

internal class Found(val world: World, val strip: Int, val animal: PathAnimal)

/** Looks no further than it's asked to. */
private fun found(seeds: IntRange, find: World.(Int) -> PathAnimal?): Sequence<Found> =
    seeds.asSequence().flatMap { seed ->
        val world = World(seed)
        STRIPS.asSequence().mapNotNull { strip -> world.find(strip)?.let { Found(world, strip, it) } }
    }

private fun rabbitsIn(seeds: IntRange) = found(seeds) { spawnRabbit(it, Detail.LOW, treesIn(it, Detail.LOW)) }

private fun lizardsIn(seeds: IntRange) = found(seeds) { spawnLizard(it, Detail.LOW, treesIn(it, Detail.LOW)) }

abstract class DashingAnimalChecks {
    internal abstract val rabbits: List<Found>
    internal abstract val lizards: List<Found>

    protected fun meshOf(animal: PathAnimal, moment: AnimalMoment): List<Point> =
        Mesh().also { it.addAnimalToMesh(animal, moment) }.corners

    /** A [RabbitPose] or a [LizardPose]. */
    protected fun poseOf(animal: PathAnimal, moment: AnimalMoment): Any =
        (animal as? Rabbit)?.poseAt(moment) ?: (animal as Lizard).poseAt(moment)

    protected fun bodyOf(animal: PathAnimal, moment: AnimalMoment) = meshOf(animal, moment).drop(SHADOW_CORNERS)

    protected fun waiting(seconds: Double = 0.0, metres: Double = FAR_OFF_METRES) = AnimalMoment(seconds, metres, null, SOMEWHERE)

    protected fun running(secondsSinceLeaving: Double) =
        AnimalMoment(secondsSinceLeaving, metresUntilItLeaves = 0.0, secondsSinceLeaving, SOMEWHERE)

    /** Forward, sideways and up from the animal's feet, in metres. */
    internal fun fromFeet(dash: Dash, secondsSinceLeaving: Double?, corners: List<Point>): List<Point> {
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

    protected fun lengthOf(local: List<Point>) = local.maxOf { it.z } - local.minOf { it.z }

    @Test
    fun `lives only in its own biomes`() {
        assertTrue(rabbits.isNotEmpty() && lizards.isNotEmpty())
        for (one in rabbits) {
            assertTrue(one.world.biomesAt(one.strip * STRIP_METRES).mostly in RABBIT_BIOMES)
        }
        for (one in lizards) {
            assertEquals(Biome.DESERT, one.world.biomesAt(one.strip * STRIP_METRES).mostly)
        }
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
}

class DashingAnimalTest : DashingAnimalChecks() {
    override val rabbits get() = RABBITS
    override val lizards get() = LIZARDS

    @Test
    fun `is the same every time for the same seed and strip`() {
        for (one in rabbits + lizards) {
            val again = World(one.world.seed)
            val animal = if (one.animal is Rabbit) {
                again.spawnRabbit(one.strip, Detail.LOW, again.treesIn(one.strip, Detail.LOW))!!
            } else {
                again.spawnLizard(one.strip, Detail.LOW, again.treesIn(one.strip, Detail.LOW))!!
            }
            assertEquals(one.animal.waitsAt, animal.waitsAt)
            assertEquals((one.animal as? Rabbit)?.coat, (animal as? Rabbit)?.coat)
            assertEquals((one.animal as? Lizard)?.skin, (animal as? Lizard)?.skin)
            for (moment in listOf(waiting(3.0), running(1.0))) {
                assertEquals(poseOf(one.animal, moment), poseOf(animal, moment))
            }
        }
    }

    @Test
    fun `has its shadow flat on the ground under it`() {
        for (one in rabbits + lizards) {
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
        for (one in lizards) {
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
        for (one in listOf(rabbits.first(), lizards.first())) {
            val atFirst = poseOf(one.animal, waiting(metres = FAR_OFF_METRES))
            val moved = generateSequence(0.1) { it + 0.1 }.takeWhile { it < SECONDS_WATCHED }
                .any { poseOf(one.animal, waiting(it)) != atFirst }
            assertTrue(moved)
            val still = poseOf(one.animal, waiting(metres = STILL_WITHIN_METRES))
            var seconds = 0.1
            while (seconds < SECONDS_WATCHED) {
                assertEquals(still, poseOf(one.animal, waiting(seconds, STILL_WITHIN_METRES)))
                seconds += 0.1
            }
        }
    }

    @Test
    fun `is usually not there`() {
        val world = World(7)
        fun spawnRabbit(strip: Int, detail: Detail) = world.spawnRabbit(strip, detail, world.treesIn(strip, detail))
        val without = (0 until 100).filter { spawnRabbit(it, Detail.LOW) == null }
        assertTrue(without.size > 90)
        assertNull(spawnRabbit(without.first(), Detail.HIGH))
    }

    private companion object {
        val RABBITS by lazy { rabbitsIn(MANY_SEEDS).take(FEW_OF_EACH_KIND).toList() }
        val LIZARDS by lazy { lizardsIn(MANY_SEEDS).take(FEW_OF_EACH_KIND).toList() }
    }
}

@Category(SystemTest::class)
class DashingAnimalSystemTest : DashingAnimalChecks() {
    override val rabbits get() = RABBITS
    override val lizards get() = LIZARDS

    @Test
    fun `is found as often as chanceOf says`() {
        var expectedRabbits = 0.0
        var expectedLizards = 0.0
        for (seed in MANY_SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                expectedRabbits += world.chanceOf(PathAnimalKind.RABBIT, strip)
                expectedLizards += world.chanceOf(PathAnimalKind.LIZARD, strip)
            }
        }
        val strips = MANY_SEEDS.count() * STRIPS.count().toDouble()
        assertEquals(expectedRabbits / strips, rabbits.size / strips, SHARE_TOLERANCE)
        assertEquals(expectedLizards / strips, lizards.size / strips, SHARE_TOLERANCE)
    }

    private companion object {
        val RABBITS by lazy { rabbitsIn(MANY_SEEDS).toList() }
        val LIZARDS by lazy { lizardsIn(MANY_SEEDS).toList() }
    }
}
