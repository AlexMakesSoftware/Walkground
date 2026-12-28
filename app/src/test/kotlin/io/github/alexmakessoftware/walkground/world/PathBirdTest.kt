package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP_METRES = 16.0
private const val TOLERANCE = 1e-4

private const val MOST_ALONG_LOG = 0.7
private const val NEAREST_PERCH_METRES = 0.5
private const val FURTHEST_PERCH_METRES = 3.0

private const val LENGTH_METRES = 0.4
private const val PERCHED_PITCH = 0.45

private const val SEED = 7
private const val GONE_AFTER_SECONDS = 14.0
private const val SECONDS_BETWEEN_CHECKS = 0.1
private const val MOST_SLIP_NEARER_METRES = 0.05
private const val LOG_HEIGHT_METRES = 0.5
private const val LOG_FROM_PATH_METRES = 2.0

private val STRIPS = 0 until 2000
private val LOG = FallenLog(topMiddle = Point(3.0, 1.0, 5.0), toFarEnd = Point(1.2, 0.3, -1.6))
private val WITHOUT_A_LOG =
    GroundCover(tufts = emptyList(), flowers = emptyList(), rocks = emptyList(), shrubs = emptyList(), log = null)
private val WITH_A_LOG = WITHOUT_A_LOG.copy(log = LOG)

private class BirdOnStrip(val strip: Int, val bird: PathBird)

class PathBirdTest {
    private val world = World(SEED)

    private fun birds(cover: GroundCover): List<BirdOnStrip> =
        STRIPS.mapNotNull { strip -> world.spawnBird(strip, cover)?.let { BirdOnStrip(strip, it) } }

    private fun moment(secondsSinceLeaving: Double?) =
        AnimalMoment(secondsSinceLeaving ?: 0.0, metresUntilItLeaves = 0.0, secondsSinceLeaving, Point(0.0, 0.0, 0.0))

    private fun poseOf(bird: PathBird, secondsSinceLeaving: Double?): BirdPose =
        bird.poseAt(moment(secondsSinceLeaving))

    private fun cornersOf(bird: PathBird, secondsSinceLeaving: Double?): List<Point> =
        Mesh().also { it.addAnimalToMesh(bird, moment(secondsSinceLeaving)) }.corners

    @Test
    fun `is the same bird every time for the same seed and strip`() {
        for (cover in listOf(WITH_A_LOG, WITHOUT_A_LOG)) {
            val found = birds(cover)
            assertTrue(found.isNotEmpty())
            for (one in found) {
                val again = World(SEED).spawnBird(one.strip, cover)!!
                assertEquals(one.bird.waitsAt, again.waitsAt)
                assertEquals(one.bird.plumage, again.plumage)
                assertEquals(poseOf(one.bird, null), poseOf(again, null))
                assertEquals(poseOf(one.bird, 2.0), poseOf(again, 2.0))
            }
        }
    }

    @Test
    fun `waits on the top of the log`() {
        val found = birds(WITH_A_LOG)
        assertTrue(found.isNotEmpty())
        for (one in found) {
            val perch = one.bird.waitsAt
            val along = (perch.x - LOG.topMiddle.x) / LOG.toFarEnd.x
            assertTrue("$along", abs(along) <= MOST_ALONG_LOG)
            val expected = LOG.topMiddle + LOG.toFarEnd * along
            assertEquals(expected.y, perch.y, TOLERANCE)
            assertEquals(expected.z, perch.z, TOLERANCE)
        }
    }

    @Test
    fun `waits on the ground beside the path without a log`() {
        val found = birds(WITHOUT_A_LOG)
        assertTrue(found.isNotEmpty())
        val sides = mutableSetOf<Double>()
        for (one in found) {
            val perch = one.bird.waitsAt
            assertTrue("$perch", perch.z in 0.0..STRIP_METRES)
            val distance = one.strip * STRIP_METRES + perch.z
            val offset = perch.x - world.pathCentre(distance)
            assertTrue("$offset", abs(offset) in NEAREST_PERCH_METRES..FURTHEST_PERCH_METRES)
            assertEquals(world.drawnGroundHeight(perch.x, distance), perch.y, TOLERANCE)
            sides.add(sign(offset))
        }
        assertEquals(setOf(-1.0, 1.0), sides)
    }

    @Test
    fun `is never in the desert`() {
        val deserts = (0 until 40).flatMap { seed ->
            val world = World(seed)
            (0 until 100).filter { world.biomesAt(it * STRIP_METRES).mostly == Biome.DESERT }.map { world to it }
        }
        assertTrue(deserts.isNotEmpty())
        for ((world, strip) in deserts) {
            assertNull(world.spawnBird(strip, WITH_A_LOG))
            assertNull(world.spawnBird(strip, WITHOUT_A_LOG))
        }
    }

    @Test
    fun `flies across the path and away from the walker, from either side`() {
        for (side in listOf(-1.0, 1.0)) {
            val found = birdOnALogAt(side * LOG_FROM_PATH_METRES)
            val bird = found.bird
            val start = found.strip * STRIP_METRES
            fun offsetOf(point: Point) = point.x - world.pathCentre(start + point.z)
            val walkerDistance = start + bird.waitsAt.z - bird.leavesWithin
            val walker = Point(
                world.pathCentre(walkerDistance),
                world.pathHeight(walkerDistance),
                walkerDistance - start,
            )
            var crossed = false
            var furthest = 0.0
            var seconds = 0.0
            while (seconds < GONE_AFTER_SECONDS) {
                val at = poseOf(bird, seconds).at
                val apart = at - walker
                val metres = hypot(apart.x, apart.z)
                assertTrue("side $side, $seconds s", metres > furthest - MOST_SLIP_NEARER_METRES)
                furthest = maxOf(furthest, metres)
                crossed = crossed || sign(offsetOf(at)) == -side
                seconds += SECONDS_BETWEEN_CHECKS
            }
            assertTrue("side $side", crossed)
        }
    }

    /** The first bird found on a log this far to one side of the path. */
    private fun birdOnALogAt(offset: Double): BirdOnStrip = STRIPS.firstNotNullOf { strip ->
        val z = STRIP_METRES / 2
        val distance = strip * STRIP_METRES + z
        val height = world.groundHeight(offset, distance) + LOG_HEIGHT_METRES
        val log = FallenLog(Point(world.pathCentre(distance) + offset, height, z), toFarEnd = Point(0.0, 0.0, 0.0))
        world.spawnBird(strip, WITHOUT_A_LOG.copy(log = log))?.let { BirdOnStrip(strip, it) }
    }

    @Test
    fun `waits with folded wings, then opens them and turns the way it flies`() {
        val flightHeading = 1.0
        val bird = PathBird(Point(1.0, 2.0, 3.0), facing = 0.0, Plumage.ROBIN, flightHeading, climb = 0.4)
        val waiting = poseOf(bird, null)
        assertEquals(bird.waitsAt, waiting.at)
        assertEquals(0.0, waiting.heading, 0.0)
        assertEquals(0.0, waiting.wingsOpen, 0.0)
        val flying = poseOf(bird, 1.0)
        assertEquals(flightHeading, flying.heading, TOLERANCE)
        assertEquals(1.0, flying.wingsOpen, 0.0)
        assertTrue(flying.at.y > bird.waitsAt.y)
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
