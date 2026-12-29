package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP_METRES = 16.0
/** Only the squirrel looks at where the eye is. */
private val SOMEWHERE = Point(0.0, 0.0, 0.0)
private const val LEAST_WAIT_OFFSET = 0.25
private const val MOST_WAIT_OFFSET = 1.2
private const val TOLERANCE = 1e-4

private const val FAR_OFF_METRES = 40.0
private const val STILL_WITHIN_METRES = 1.5
private const val SECONDS_WATCHED = 30.0

private val RABBIT_BIOMES = setOf(Biome.BIRCH_WOOD, Biome.WOODLAND, Biome.MEADOW)

private const val FEW_OF_EACH_KIND = 3
private val MANY_SEEDS = 0 until 400

class DashingAnimalTest {
    private val rabbits get() = RABBITS
    private val lizards get() = LIZARDS

    /** A [RabbitPose] or a [LizardPose]. */
    private fun poseOf(animal: PathAnimal, moment: AnimalMoment): Any =
        (animal as? Rabbit)?.poseAt(moment) ?: (animal as Lizard).poseAt(moment)

    private fun waiting(seconds: Double = 0.0, metres: Double = FAR_OFF_METRES) = AnimalMoment(seconds, metres, null, SOMEWHERE)

    private fun running(secondsSinceLeaving: Double) =
        AnimalMoment(secondsSinceLeaving, metresUntilItLeaves = 0.0, secondsSinceLeaving, SOMEWHERE)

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

    @Test
    fun `is the same every time for the same seed and strip`() {
        for (one in rabbits + lizards) {
            val again = GeneratedWorld(one.world.seed)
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
        val world = GeneratedWorld(7)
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
