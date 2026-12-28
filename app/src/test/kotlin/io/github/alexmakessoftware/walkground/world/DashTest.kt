package io.github.alexmakessoftware.walkground.world

import io.github.alexmakessoftware.walkground.SystemTest
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.experimental.categories.Category

private const val STRIP_METRES = 16.0
private const val TOLERANCE = 1e-6

private const val LEAVES_WITHIN = 8.0
private const val GONE_AFTER_SECONDS = 14.0
private const val SECONDS_BETWEEN_CHECKS = 0.02
private const val MOST_NEARER_METRES = 0.5
private const val TREES_MISSED_FOR_METRES = 18.0

/** The steps are what's checked, and between two of them the way can cut the corner by this much. */
private const val CORNER_CUT_METRES = 0.02

private const val FEW_OF_EACH_KIND = 3
private val MANY_SEEDS = 0 until 1000
private const val LEAST_DASHERS_IN_MANY_WORLDS = 300

/** One animal that dashes, with the world it's in. */
internal class Dasher(val world: World, val strip: Int, val animal: PathAnimal, val dash: Dash) {
    val name = "seed ${world.seed}, strip $strip"
    fun distanceOf(point: Point): Double = strip * STRIP_METRES + point.z
    fun offsetOf(point: Point): Double = point.x - world.pathCentre(distanceOf(point))

    val way: List<Point> by lazy {
        generateSequence(0.0) { it + SECONDS_BETWEEN_CHECKS }
            .takeWhile { it < GONE_AFTER_SECONDS }
            .map { dash.poseAt(it).footing.at }
            .toList()
    }
}

/** Looks no further than it's asked to. */
private fun dashersIn(seeds: IntRange, find: World.(Int) -> Dasher?): Sequence<Dasher> =
    seeds.asSequence().flatMap { seed ->
        val world = World(seed)
        (0 until 100).asSequence().mapNotNull { strip -> world.find(strip) }
    }

private fun rabbitsIn(seeds: IntRange) =
    dashersIn(seeds) { strip ->
        spawnRabbit(strip, Detail.HIGH, treesIn(strip, Detail.HIGH))?.let { Dasher(this, strip, it, it.dash) }
    }

private fun lizardsIn(seeds: IntRange) =
    dashersIn(seeds) { strip ->
        spawnLizard(strip, Detail.HIGH, treesIn(strip, Detail.HIGH))?.let { Dasher(this, strip, it, it.dash) }
    }

abstract class DashChecks {
    internal abstract val dashers: List<Dasher>

    @Test
    fun `waits where it starts, standing on the ground as drawn`() {
        assertTrue(dashers.isNotEmpty())
        for (dasher in dashers) {
            val pose = dasher.dash.poseAt(null)
            assertEquals(0.0, pose.running, 0.0)
            assertEquals(0.0, pose.metresRun, 0.0)
            assertEquals(dasher.animal.waitsAt, pose.footing.at)
            val drawn = dasher.world.drawnGroundHeight(pose.footing.at.x, dasher.distanceOf(pose.footing.at))
            assertEquals(dasher.name, drawn, pose.footing.at.y, TOLERANCE)
            assertEquals(1.0, pose.footing.groundUp dot pose.footing.groundUp, TOLERANCE)
            assertTrue(pose.footing.groundUp.y > 0)
        }
    }

    @Test
    fun `gets up to a full run, and goes on`() {
        for (dasher in dashers) {
            var before = 0.0
            var seconds = 0.5
            while (seconds < GONE_AFTER_SECONDS) {
                val pose = dasher.dash.poseAt(seconds)
                assertEquals(1.0, pose.running, TOLERANCE)
                assertTrue("${dasher.name}, $seconds s", pose.metresRun > before)
                before = pose.metresRun
                seconds += 0.5
            }
        }
    }

    @Test
    fun `always crosses the path`() {
        for (dasher in dashers) {
            val before = sign(dasher.offsetOf(dasher.animal.waitsAt))
            assertTrue(dasher.name, dasher.way.any { sign(dasher.offsetOf(it)) == -before })
        }
    }

    @Test
    fun `never comes much nearer the walker than when it left`() {
        for (dasher in dashers) {
            val waits = dasher.animal.waitsAt
            val walkerDistance = dasher.distanceOf(waits) - LEAVES_WITHIN
            val walkerX = dasher.world.pathCentre(walkerDistance)
            fun metresFromWalker(point: Point) = hypot(point.x - walkerX, dasher.distanceOf(point) - walkerDistance)
            val least = metresFromWalker(waits) - MOST_NEARER_METRES
            for (point in dasher.way) assertTrue(dasher.name, metresFromWalker(point) >= least)
        }
    }

    @Test
    fun `misses every tree at first`() {
        for (dasher in dashers) {
            val own = dasher.strip
            val trees = (own - 1..own + 3).flatMap { dasher.world.treesIn(it, Detail.HIGH) }
            var seconds = 0.0
            while (dasher.dash.poseAt(seconds).metresRun < TREES_MISSED_FOR_METRES) {
                val at = dasher.dash.poseAt(seconds).footing.at
                for (tree in trees) {
                    val apart = hypot(tree.position.x - at.x, tree.position.z - dasher.distanceOf(at))
                    assertTrue("${dasher.name}, $tree", apart >= 0.3 + 0.35 * tree.size - CORNER_CUT_METRES)
                }
                seconds += SECONDS_BETWEEN_CHECKS
            }
        }
    }
}

class DashTest : DashChecks() {
    override val dashers get() = DASHERS

    @Test
    fun `zigzags only when asked to`() {
        fun turnsOf(zigzagDegrees: Double): Int {
            val world = World(7)
            val trees = world.treesIn(3, Detail.LOW)
            val dash = world.dashAcrossPath(3, Detail.LOW, trees, SeededRandom(11), 6.0, zigzagDegrees)
            val headings = (10..100).map { dash.poseAt(it * 0.05).heading }
            return headings.zipWithNext().count { (one, next) -> abs(next - one) > 0.01 }
        }
        assertEquals(0, turnsOf(0.0))
        assertTrue(turnsOf(25.0) > 5)
    }

    private companion object {
        val DASHERS by lazy {
            (rabbitsIn(MANY_SEEDS).take(FEW_OF_EACH_KIND) + lizardsIn(MANY_SEEDS).take(FEW_OF_EACH_KIND)).toList()
        }
    }
}

@Category(SystemTest::class)
class DashSystemTest : DashChecks() {
    override val dashers get() = DASHERS

    @Test
    fun `turns up often enough to check many`() {
        assertTrue("${dashers.size}", dashers.size > LEAST_DASHERS_IN_MANY_WORLDS)
    }

    private companion object {
        val DASHERS by lazy { (rabbitsIn(MANY_SEEDS) + lizardsIn(MANY_SEEDS)).toList() }
    }
}
