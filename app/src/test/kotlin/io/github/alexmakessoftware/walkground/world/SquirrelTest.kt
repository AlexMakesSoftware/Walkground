package io.github.alexmakessoftware.walkground.world

import io.github.alexmakessoftware.walkground.SystemTest
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.experimental.categories.Category

private const val STRIP_METRES = 16.0
private const val STRIP = 3
private const val TREE_CLEARANCE = 0.3
private const val TREE_FROM_PATH = 4.0
private const val SEEDS_TRIED = 200

private const val LEAST_FROM_TREE = 2.5
private const val MOST_FROM_TREE = 6.5
private const val LEAST_SIDEWAYS = 1.5
private const val MOST_NEARER = 3.0
private const val REAR_BEHIND = 0.5
private const val RUN_PAST = 1.0
private const val LEAVES_WITHIN = 12.0
private const val TOLERANCE = 1e-6

private const val LENGTH_METRES = 0.6
private const val LENGTH_SHARE_TOLERANCE = 0.05
private const val METRES_PER_SECOND = 4.5
private const val BOUNDS_PER_SECOND = 5.0
private const val SHADOW_CORNERS = 8 * 3

private const val FRAME_SECONDS = 1.0 / 30
private const val STARTS_BEFORE_LEAVING_METRES = 3.0

/** Slow, medium and fast walking, in metres a second. */
private val PACES = listOf(0.8, 1.2, 1.8)

private val MANY_SEEDS = 0 until 40
private const val FEW_SQUIRRELS = 3

private val HOMES = setOf(Biome.SNOWY_PINES, Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND)
private val UPRIGHT_SCREEN = fieldOfView(1080, 2400)

internal class FoundSquirrel(val world: World, val strip: Int, val detail: Detail, val squirrel: Squirrel) {
    val name = "seed ${world.seed}, strip $strip, $detail"

    fun drawnAt(moment: AnimalMoment): List<Point> = Mesh().also { it.addAnimalToMesh(squirrel, moment) }.corners

    /** What [PathAnimals] says of it, frame by frame, to someone walking past. */
    fun momentsAt(pace: Double): List<AnimalMoment> {
        val animals = PathAnimals().also { it.put(strip, squirrel) }
        val from = strip * STRIP_METRES + squirrel.waitsAt.z - squirrel.leavesWithin - STARTS_BEFORE_LEAVING_METRES
        return generateSequence(0) { it + 1 }.map { frame ->
            val seconds = frame * FRAME_SECONDS
            animals.animalsAt(seconds, world.cameraAt(from + seconds * pace), UPRIGHT_SCREEN).singleOrNull()?.moment
        }.takeWhile { it != null }.filterNotNull().toList()
    }
}

private fun squirrelOf(world: World, strip: Int, detail: Detail): Squirrel? =
    world.spawnSquirrel(strip, world.treesIn(strip, detail), world.groundCoverIn(strip, detail))

/** Looks no further than it's asked to. */
private fun squirrelsIn(seeds: IntRange): Sequence<FoundSquirrel> = seeds.asSequence().flatMap { seed ->
    val world = World(seed)
    val detail = Detail.entries[seed % Detail.entries.size]
    (0 until 100).asSequence().mapNotNull { strip ->
        squirrelOf(world, strip, detail)?.let { FoundSquirrel(world, strip, detail, it) }
    }
}

private fun metresBetween(a: Point, b: Point): Double = hypot(b.x - a.x, b.z - a.z)

private fun metresFromLine(point: Point, from: Point, to: Point): Double {
    val dx = to.x - from.x
    val dz = to.z - from.z
    val share = (((point.x - from.x) * dx + (point.z - from.z) * dz) / (dx * dx + dz * dz)).coerceIn(0.0, 1.0)
    return hypot(from.x + dx * share - point.x, from.z + dz * share - point.z)
}

abstract class SquirrelChecks {
    internal abstract val squirrels: List<FoundSquirrel>

    @Test
    fun `lives only in its own biomes, and leaves at 12 m`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            assertTrue(one.name, one.world.biomesAt(one.strip * STRIP_METRES).mostly in HOMES)
            assertEquals(one.name, LEAVES_WITHIN, one.squirrel.leavesWithin, 0.0)
        }
    }

    @Test
    fun `draws nothing past the hiding line, and nothing at all by the end of the run`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            for (pace in PACES) {
                val running = one.momentsAt(pace).filter { it.secondsSinceLeaving != null }
                for (moment in running) {
                    val line = one.squirrel.poseAt(moment).hidingLine!!
                    assertTrue(one.name, one.drawnAt(moment).none(line::isPast))
                }
                assertTrue(one.name, one.drawnAt(running.first()).isNotEmpty())
                val last = running.last()
                val atTheEnd = AnimalMoment(last.seconds, 0.0, one.squirrel.goneAfterSeconds, last.eye)
                assertEquals(one.name, emptyList<Point>(), one.drawnAt(atTheEnd))
            }
        }
    }

    @Test
    fun `is the animal in its strip, unless there is a bird`() {
        val animals = squirrels.map { it.world.spawnAnimal(it.strip, it.detail) }
        assertTrue(animals.any { it is Squirrel })
        assertTrue(animals.all { it is Squirrel || it is PathBird })
    }
}

class SquirrelTest : SquirrelChecks() {
    override val squirrels get() = SQUIRRELS

    private val world = World(7)

    private fun obstacle(fromPath: Double, alongStrip: Double, clearance: Double = TREE_CLEARANCE) = Obstacle(
        Point(world.pathCentre(STRIP * STRIP_METRES + alongStrip) + fromPath, 0.0, alongStrip),
        clearance,
    )

    private val tree = obstacle(TREE_FROM_PATH, alongStrip = 8.0)

    private fun escapes(trees: List<Obstacle>, others: List<Obstacle> = emptyList()): List<SquirrelEscape> =
        (0 until SEEDS_TRIED).mapNotNull { world.squirrelEscapeFrom(STRIP, trees, others, SeededRandom(it)) }

    private fun rearOf(escape: SquirrelEscape): Point {
        val run = metresBetween(escape.start, escape.end)
        return escape.end - (escape.end - escape.start) * (RUN_PAST / run)
    }

    @Test
    fun `waits a few metres from a tree, on the path's side and clear to one side of it`() {
        val found = escapes(listOf(tree))
        assertTrue("${found.size}", found.size > SEEDS_TRIED / 2)
        for (escape in found) {
            assertEquals(tree.position, escape.tree)
            val start = escape.start
            assertTrue(metresBetween(start, tree.position) in LEAST_FROM_TREE..MOST_FROM_TREE)
            assertTrue(start.z in 0.0..STRIP_METRES)
            assertTrue(start.x < tree.position.x)
            assertTrue(start.z - tree.position.z <= MOST_NEARER)
            val walkerAt = STRIP * STRIP_METRES + start.z - LEAVES_WITHIN
            val eye = Point(world.pathCentre(walkerAt), 0.0, start.z - LEAVES_WITHIN)
            val sight = tree.position - eye
            val from = start - eye
            val sideways = abs(sight.x * from.z - sight.z * from.x) / hypot(sight.x, sight.z)
            assertTrue("$sideways", sideways >= LEAST_SIDEWAYS - TOLERANCE)
        }
    }

    @Test
    fun `runs straight to the rear of the tree and a little further`() {
        for (escape in escapes(listOf(tree))) {
            val rear = rearOf(escape)
            assertEquals(TREE_CLEARANCE + REAR_BEHIND, metresBetween(rear, tree.position), TOLERANCE)
            val walkerAt = STRIP * STRIP_METRES + escape.start.z - LEAVES_WITHIN
            val eye = Point(world.pathCentre(walkerAt), 0.0, escape.start.z - LEAVES_WITHIN)
            assertEquals(
                metresBetween(eye, tree.position) + metresBetween(tree.position, rear),
                metresBetween(eye, rear),
                TOLERANCE,
            )
            assertTrue(metresFromLine(tree.position, escape.start, rear) >= TREE_CLEARANCE)
        }
    }

    @Test
    fun `skips a blocked spot`() {
        val rock = obstacle(TREE_FROM_PATH - 2.0, alongStrip = 8.0, clearance = 1.0)
        val found = escapes(listOf(tree), others = listOf(rock))
        assertTrue(found.isNotEmpty())
        for (escape in found) {
            assertTrue(metresFromLine(rock.position, escape.start, rearOf(escape)) >= rock.clearance)
        }
    }

    @Test
    fun `runs through no other tree`() {
        val second = obstacle(TREE_FROM_PATH - 2.0, alongStrip = 8.0, clearance = 1.0)
        for (escape in escapes(listOf(tree, second))) {
            val other = if (escape.tree == tree.position) second else tree
            assertTrue(metresFromLine(other.position, escape.start, rearOf(escape)) >= other.clearance)
        }
    }

    @Test
    fun `has nowhere to go without a suitable tree`() {
        assertTrue(escapes(emptyList()).isEmpty())
        assertTrue(escapes(listOf(obstacle(6.5, alongStrip = 8.0))).isEmpty())
        val boxedIn = obstacle(TREE_FROM_PATH, alongStrip = 8.0, clearance = 20.0)
        assertNull(world.squirrelEscapeFrom(STRIP, listOf(tree), listOf(boxedIn), SeededRandom(1)))
        assertNotNull(world.squirrelEscapeFrom(STRIP, listOf(tree), emptyList(), SeededRandom(1)))
    }

    @Test
    fun `is the same every time for the same seed, strip and detail`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            val again = squirrelOf(World(one.world.seed), one.strip, one.detail)!!
            assertEquals(one.squirrel.waitsAt, again.waitsAt)
            assertEquals(one.squirrel.tree, again.tree)
            assertEquals(one.squirrel.goneAfterSeconds, again.goneAfterSeconds, 0.0)
            for (moment in one.momentsAt(PACES.first()).filterIndexed { index, _ -> index % 30 == 0 }) {
                assertEquals(one.squirrel.poseAt(moment), again.poseAt(moment))
            }
        }
    }

    @Test
    fun `hides behind its own tree, but only once it runs`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            val (waiting, running) = one.momentsAt(PACES[1]).partition { it.secondsSinceLeaving == null }
            assertTrue(waiting.isNotEmpty() && running.isNotEmpty())
            for (moment in waiting) assertNull(one.squirrel.poseAt(moment).hidingLine)
            for (moment in running) {
                val expected = HidingLine(moment.eye, one.squirrel.tree, comesFrom = one.squirrel.waitsAt)
                assertEquals(expected, one.squirrel.poseAt(moment).hidingLine)
            }
        }
    }

    @Test
    fun `is 60 cm long at the start of a bound`() {
        assertTrue(squirrels.isNotEmpty())
        val oneBound = secondsToRun(METRES_PER_SECOND / BOUNDS_PER_SECOND, METRES_PER_SECOND)
        for (one in squirrels) {
            val moment = one.momentsAt(PACES[1])
                .first { it.secondsSinceLeaving != null }
                .let { AnimalMoment(it.seconds, 0.0, oneBound, it.eye) }
            val pose = one.squirrel.dash.poseAt(oneBound)
            val frame = BodyFrame(pose.footing, pose.heading, scale = 1.0)
            val along = one.drawnAt(moment).drop(SHADOW_CORNERS).map { (it - pose.footing.at) dot frame.forward }
            assertEquals(one.name, LENGTH_METRES, along.max() - along.min(), LENGTH_METRES * LENGTH_SHARE_TOLERANCE)
        }
    }

    @Test
    fun `moves a little while the walker is far off, and is still before it leaves`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels.take(1)) {
            fun waiting(metres: Double) =
                (0..300).map { one.squirrel.poseAt(AnimalMoment(it * 0.1, metres, null, Point(0.0, 0.0, 0.0))) }
            val farOff = waiting(metres = 20.0)
            assertTrue(farOff.any { it.nibble != 0.0 })
            assertTrue(farOff.any { it.flick != 0.0 })
            for (pose in waiting(metres = 1.5)) {
                assertEquals(0.0, pose.nibble, 0.0)
                assertEquals(0.0, pose.flick, 0.0)
            }
        }
    }

    private companion object {
        val SQUIRRELS by lazy { squirrelsIn(MANY_SEEDS).take(FEW_SQUIRRELS).toList() }
    }
}

@Category(SystemTest::class)
class SquirrelSystemTest : SquirrelChecks() {
    override val squirrels get() = SQUIRRELS

    private companion object {
        val SQUIRRELS by lazy { squirrelsIn(MANY_SEEDS).toList() }
    }
}
