package io.github.alexmakessoftware.walkground.world

import io.github.alexmakessoftware.walkground.SystemTest
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.experimental.categories.Category

private const val STRIP_METRES = 16.0
/** Only the squirrel looks at where the eye is. */
private val SOMEWHERE = Point(0.0, 0.0, 0.0)
private const val TOLERANCE = 1e-4

private const val SHARE_OF_LOGS_WITH_A_BIRD = 2.0 / 11
private const val SHARE_TOLERANCE = 0.005
private const val MOST_ALONG_LOG = 0.7

private const val LENGTH_METRES = 0.4
private const val PERCHED_PITCH = 0.45
private const val ROBIN = 0

private const val GONE_AFTER_SECONDS = 14.0
private const val SECONDS_BETWEEN_CHECKS = 0.1
private const val LEAST_SHARE_CROSSING_THE_PATH = 0.99
/** A whole number of wingbeats apart, and after the flight has settled. */
private const val SETTLED_SECONDS = 3.0
private const val LATER_SECONDS = 13.0

private const val LEAST_CLIMB_DEGREES = 20.0
private const val MOST_USUAL_CLIMB_DEGREES = 30.0
private const val CLEAR_BY_DEGREES = 8.0
private const val DEGREES_TOLERANCE = 0.1

private val FEW_SEEDS = 0 until 40
private val MANY_SEEDS = 0 until 400
private const val LEAST_BIRDS_IN_FEW_WORLDS = 10
private const val LEAST_BIRDS_IN_MANY_WORLDS = 100
private val STRIPS = 0 until 100

/** Enough for every biome to have thousands of strips. */
private val MANY_STRIPS = 0 until 1000
private val LOG = FallenLog(topMiddle = Point(3.0, 1.0, 5.0), toFarEnd = Point(1.2, 0.3, -1.6))

/** A bird on a real log, with the world it's in. */
internal class Perched(val world: World, val strip: Int, val bird: LogBird) {
    val start = strip * STRIP_METRES
    fun offsetOf(point: Point): Double = point.x - world.pathCentre(start + point.z)
    fun groundUnder(point: Point): Double = world.groundHeight(offsetOf(point), start + point.z)
}

private fun logOf(world: World, strip: Int): FallenLog? {
    val random = SeededRandom((hashNoise(strip, 3, world.seed) * SEED_RANGE).toInt())
    return world.addGroundCover(strip * STRIP_METRES, Detail.LOW, random, Mesh()).log
}

/** A bird for every strip with a log that has one. */
private fun birdsIn(seeds: IntRange): List<Perched> = seeds.flatMap { seed ->
    val world = World(seed)
    STRIPS.mapNotNull { strip ->
        val log = logOf(world, strip) ?: return@mapNotNull null
        world.birdOn(log, strip)?.let { Perched(world, strip, it) }
    }
}

abstract class LogBirdChecks internal constructor(private val seeds: IntRange, private val leastBirds: Int) {
    internal abstract val birds: List<Perched>

    protected fun cornersOf(bird: PathAnimal, seconds: Double?): List<Point> {
        val moment = AnimalMoment(seconds ?: 0.0, metresUntilItLeaves = 0.0, seconds, SOMEWHERE)
        val mesh = Mesh().also { bird.addTo(it, moment) }
        return List(mesh.cornerCount) {
            val at = it * FLOATS_PER_CORNER
            Point(mesh.vertices[at].toDouble(), mesh.vertices[at + 1].toDouble(), mesh.vertices[at + 2].toDouble())
        }
    }

    protected fun middleOf(bird: PathAnimal, seconds: Double): Point {
        val corners = cornersOf(bird, seconds)
        return corners.reduce { sum, corner -> sum + corner } * (1.0 / corners.size)
    }

    @Test
    fun `is never in the desert`() {
        var deserts = 0
        for (seed in seeds) {
            val world = World(seed)
            for (strip in STRIPS) {
                val blend = world.biomesAt(strip * STRIP_METRES)
                if (blend.from != Biome.DESERT || blend.to != Biome.DESERT) continue
                deserts++
                assertFalse(world.buildStrip(strip, Detail.LOW, Mesh()) is LogBird)
            }
        }
        assertTrue(deserts > 0)
    }

    @Test
    fun `never goes below the ground`() {
        assertTrue("${birds.size}", birds.size > leastBirds)
        for (perched in birds) {
            var seconds = 0.0
            while (seconds < GONE_AFTER_SECONDS) {
                val middle = middleOf(perched.bird, seconds)
                val ground = perched.groundUnder(middle)
                assertTrue("seed ${perched.world.seed}, strip ${perched.strip}, $seconds s", middle.y > ground)
                seconds += SECONDS_BETWEEN_CHECKS
            }
        }
    }

    @Test
    fun `nearly always crosses the path`() {
        val crossing = birds.count { perched ->
            val before = sign(perched.offsetOf(perched.bird.waitsAt))
            generateSequence(0.0) { it + SECONDS_BETWEEN_CHECKS }
                .takeWhile { it < GONE_AFTER_SECONDS }
                .any { sign(perched.offsetOf(middleOf(perched.bird, it))) == -before }
        }
        val share = crossing.toDouble() / birds.size
        assertTrue("$crossing of ${birds.size}", share >= LEAST_SHARE_CROSSING_THE_PATH)
    }

    @Test
    fun `always gets further from the walker`() {
        for (perched in birds) {
            val perch = perched.bird.waitsAt
            val walkerDistance = perched.start + perch.z - perched.bird.leavesWithin
            val walker = Point(
                perched.world.pathCentre(walkerDistance),
                perched.world.pathHeight(walkerDistance),
                walkerDistance - perched.start,
            )
            var furthest = 0.0
            var seconds = 0.0
            while (seconds < GONE_AFTER_SECONDS) {
                val apart = middleOf(perched.bird, seconds) - walker
                val metres = hypot(apart.x, apart.z)
                assertTrue("seed ${perched.world.seed}, strip ${perched.strip}, $seconds s", metres > furthest - 0.05)
                furthest = max(furthest, metres)
                seconds += SECONDS_BETWEEN_CHECKS
            }
        }
    }

    @Test
    fun `climbs more steeply where the ground ahead rises`() {
        var steeper = 0
        for (perched in birds) {
            val perch = perched.bird.waitsAt
            val from = middleOf(perched.bird, SETTLED_SECONDS)
            val flown = middleOf(perched.bird, LATER_SECONDS) - from
            val heading = atan2(flown.x, flown.z)
            val climb = Math.toDegrees(atan2(flown.y, hypot(flown.x, flown.z)))
            val steepestGround = (1..40).maxOf { step ->
                val metres = step * 2.0
                val under = Point(perch.x + sin(heading) * metres, 0.0, perch.z + cos(heading) * metres)
                Math.toDegrees(atan2(perched.groundUnder(under) - perch.y, metres))
            }
            val clears = steepestGround + CLEAR_BY_DEGREES
            assertTrue("$climb over $clears", climb > max(LEAST_CLIMB_DEGREES, clears) - DEGREES_TOLERANCE)
            assertTrue("$climb over $clears", climb < max(MOST_USUAL_CLIMB_DEGREES, clears) + DEGREES_TOLERANCE)
            if (climb > MOST_USUAL_CLIMB_DEGREES + DEGREES_TOLERANCE) steeper++
        }
        assertTrue(steeper > 0)
    }
}

class LogBirdTest : LogBirdChecks(FEW_SEEDS, LEAST_BIRDS_IN_FEW_WORLDS) {
    override val birds get() = BIRDS

    @Test
    fun `is the same bird every time for the same seed and strip`() {
        var found = 0
        for (strip in 0 until 200) {
            val first = World(7).birdOn(LOG, strip)
            val again = World(7).birdOn(LOG, strip)
            assertEquals(first == null, again == null)
            if (first == null || again == null) continue
            found++
            assertEquals(first.waitsAt, again.waitsAt)
            assertEquals(cornersOf(first, null), cornersOf(again, null))
            assertEquals(cornersOf(first, 2.0), cornersOf(again, 2.0))
        }
        assertTrue(found > 0)
    }

    @Test
    fun `perches on the top of the log`() {
        val world = World(7)
        for (bird in (0 until 2000).mapNotNull { world.birdOn(LOG, it) }) {
            val along = (bird.waitsAt.x - LOG.topMiddle.x) / LOG.toFarEnd.x
            assertTrue("$along", abs(along) <= MOST_ALONG_LOG)
            val expected = LOG.topMiddle + LOG.toFarEnd * along
            assertEquals(expected.y, bird.waitsAt.y, TOLERANCE)
            assertEquals(expected.z, bird.waitsAt.z, TOLERANCE)
        }
    }

    @Test
    fun `is 40 cm from beak to tail for a robin`() {
        val facing = 0.0
        val robin = LogBird(Point(0.0, 0.0, 0.0), facing, ROBIN, flightHeading = 1.0, climb = 0.4)
        val alongBody = Point(0.0, sin(PERCHED_PITCH), cos(PERCHED_PITCH))
        val reaches = cornersOf(robin, null).map { it dot alongBody }
        assertEquals(LENGTH_METRES, reaches.max() - reaches.min(), 0.001)
    }

    @Test
    fun `looks different after taking off`() {
        val bird = birds.first().bird
        assertFalse(cornersOf(bird, null) == cornersOf(bird, 0.5))
    }

    private companion object {
        val BIRDS by lazy { birdsIn(FEW_SEEDS) }
    }
}

@Category(SystemTest::class)
class LogBirdSystemTest : LogBirdChecks(MANY_SEEDS, LEAST_BIRDS_IN_MANY_WORLDS) {
    override val birds get() = BIRDS

    @Test
    fun `is on about 2 logs in 11, or fewer where other animals live`() {
        val logs = mutableMapOf<Biome, Int>()
        val withBirds = mutableMapOf<Biome, Int>()
        for (seed in MANY_SEEDS) {
            val world = World(seed)
            for (strip in MANY_STRIPS) {
                val biome = world.biomesAt(strip * STRIP_METRES).mostly
                logs.merge(biome, 1, Int::plus)
                if (world.birdOn(LOG, strip) != null) withBirds.merge(biome, 1, Int::plus)
            }
        }
        for (biome in Biome.entries) {
            val share = (withBirds[biome] ?: 0).toDouble() / logs.getValue(biome)
            val expected = when (biome) {
                Biome.DESERT -> 0.0
                Biome.BIRCH_WOOD, Biome.WOODLAND -> SHARE_OF_LOGS_WITH_A_BIRD / 3
                Biome.SNOWY_PINES, Biome.PINE_FOREST, Biome.MEADOW -> SHARE_OF_LOGS_WITH_A_BIRD / 2
                else -> SHARE_OF_LOGS_WITH_A_BIRD
            }
            assertEquals("$biome", expected, share, SHARE_TOLERANCE)
        }
    }

    private companion object {
        val BIRDS by lazy { birdsIn(MANY_SEEDS) }
    }
}
