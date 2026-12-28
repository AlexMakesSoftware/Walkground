package io.github.alexmakessoftware.walkground.world

import io.github.alexmakessoftware.walkground.SystemTest
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.experimental.categories.Category

private const val FEW_WORLDS = 15
private const val MANY_WORLDS = 1500
private const val FEW_WORLDS_LOOKED_FOR_BY_CHANCE = 5
private const val MANY_WORLDS_LOOKED_FOR_BY_CHANCE = 20

/** Grass covers just over half of it as it leaves, which the maintainer accepted. */
private const val ACCEPTED_AS_HIDDEN = "seed 368, strip 65, HIGH"

/** Seeds and strips of squirrels that once showed at the end, or couldn't be seen as they left. */
private val ONCE_WRONG = listOf(
    5616 to 83, 7925 to 49, 218 to 19,
)

private const val STRIP_METRES = 16.0
private const val SQUIRREL_SEED_ROW = 14
private const val SHARE_WITH_AN_ESCAPE = 0.3
private const val SHARE_TOLERANCE = 0.2

private const val FURTHEST_FROM_COVER_METRES = 2.0
private const val LEAST_LEAVES_WITHIN = 12.0
private const val MOST_LEAVES_WITHIN = 16.0
private const val MOST_ROUTE_METRES = 12.5
private const val LEAST_SHARE_OF_SCREEN = 0.35
private const val PLAINLY_SEEN_SHARE = 0.5
private const val LEAST_SECONDS_SEEN = 1.0
private const val LOG_RADIUS = 0.24
private const val TOLERANCE = 1e-6

private const val LENGTH_METRES = 0.6
private const val LENGTH_SHARE_TOLERANCE = 0.05
private const val METRES_PER_SECOND = 4.5
private const val BOUNDS_PER_SECOND = 5.0

private const val FRAME_SECONDS = 1.0 / 30

/** Every third frame is enough to tell how long it's in view, give or take one of them. */
private const val FRAMES_BETWEEN_LOOKS = 3
private const val LOOK_SECONDS = FRAMES_BETWEEN_LOOKS * FRAME_SECONDS
private const val STARTS_BEFORE_LEAVING_METRES = 3.0
private const val DEFAULT_PACE = 1.2

/** Slow, medium and fast, each at the bottom, middle and top of its range over hills. In metres a second. */
private val PACES = listOf(0.8, 1.2, 1.8).flatMap { speed -> listOf(0.8, 1.0, 1.2).map { speed * it } }

private val HOMES = setOf(Biome.SNOWY_PINES, Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND)
private val UPRIGHT_SCREEN = fieldOfView(1080, 2400)

/** Something that could hide a squirrel, or be run into. */
internal class Thing(val at: Point, val radius: Double, val hides: Boolean)

/** One frame of a walk past a squirrel. */
internal class Frame(val camera: Camera, val moment: AnimalMoment)

internal class FoundSquirrel(val world: World, val strip: Int, val detail: Detail, val squirrel: Squirrel) {
    val name = "seed ${world.seed}, strip $strip, $detail"
    val stripStart = strip * STRIP_METRES

    /** Large, so not kept. */
    fun drawnScenery() = DrawnScenery(world, strip, detail)

    fun covers(): Map<Int, GroundCover> =
        (strip - 1..strip + 1).associateWith { world.addScenery(it, detail, Mesh()) }

    /** Trees, rocks and shrubs, with positions as in this strip's mesh. */
    fun things(): List<Thing> {
        val trunks = mapOf(TreeKind.PINE to 0.24, TreeKind.BROADLEAF to 0.33, TreeKind.BIRCH to 0.15)
        val trees = (strip - 1..strip + 1).flatMap { world.treesIn(it, detail) }.map {
            Thing(it.position - Point(0.0, 0.0, stripStart), trunks.getValue(it.kind) * it.size, hides = true)
        }
        val low = covers().flatMap { (near, cover) ->
            cover.low.filter { it.kind != LowCover.Kind.TUFT }.map {
                Thing(it.position + Point(0.0, 0.0, (near - strip) * STRIP_METRES), it.size, hides = it.size >= 0.5)
            }
        }
        return trees + low
    }

    /** The camera in this strip's mesh when the walker is at [z] in it. */
    fun cameraAt(z: Double): Camera = world.cameraAt(stripStart + z)
        .let { Camera(it.position - Point(0.0, 0.0, stripStart), it.forward, it.right, it.up) }

    fun eyeAt(secondsSinceLeaving: Double, pace: Double): Camera =
        cameraAt(squirrel.waitsAt.z - squirrel.leavesWithin + secondsSinceLeaving * pace)

    fun drawnAt(moment: AnimalMoment): List<Point> = Mesh().also { squirrel.addTo(it, moment) }.corners

    /** What [PathAnimals] shows of it, frame by frame, to someone walking past. */
    fun framesAt(pace: Double): List<Frame> {
        val animals = PathAnimals().also { it.put(strip, squirrel) }
        val from = stripStart + squirrel.waitsAt.z - squirrel.leavesWithin - STARTS_BEFORE_LEAVING_METRES
        return generateSequence(0) { it + 1 }.map { frame ->
            val seconds = frame * FRAME_SECONDS
            val camera = world.cameraAt(from + seconds * pace)
            animals.animalsAt(seconds, camera, UPRIGHT_SCREEN).singleOrNull()?.let { Frame(camera, it.moment) }
        }.takeWhile { it != null }.filterNotNull().toList()
    }
}

/** -1 at the left side of an upright screen and 1 at the right. */
private fun Camera.across(point: Point): Double {
    val from = point - position
    return (from dot right) / (from dot forward) / UPRIGHT_SCREEN.tanAcross
}

private fun running(seconds: Double) = AnimalMoment(seconds, metresUntilItLeaves = 0.0, seconds)

private fun waiting(seconds: Double, metres: Double) = AnimalMoment(seconds, metres, null)

private fun detailFor(seed: Int): Detail = Detail.entries[seed % Detail.entries.size]

private fun mightHaveOne(world: World, strip: Int): Boolean {
    val random = SeededRandom((hashNoise(strip, SQUIRREL_SEED_ROW, world.seed) * SEED_RANGE).toInt())
    return random.nextFraction() < world.chanceOf(PathAnimalKind.SQUIRREL, strip) / SHARE_WITH_AN_ESCAPE
}

private fun squirrelOf(world: World, strip: Int, detail: Detail): Squirrel? =
    world.squirrelIn(strip, detail, world.addScenery(strip, detail, Mesh()))

private const val SHADOW_CORNERS = 8 * 3
private val STRIPS = 0 until 100

private fun findIn(seed: Int, strips: Iterable<Int>): List<FoundSquirrel> {
    val world = World(seed)
    val detail = detailFor(seed)
    return strips.filter { mightHaveOne(world, it) }.mapNotNull { strip ->
        squirrelOf(world, strip, detail)?.let { FoundSquirrel(world, strip, detail, it) }
    }
}

/** Every one in the first [STRIPS] of each of the first [worlds]. */
private fun foundIn(worlds: Int): List<FoundSquirrel> =
    (0 until worlds).toList().parallelStream().map { findIn(it, STRIPS) }.toList().flatten()

private fun onceWrong(): List<FoundSquirrel> = ONCE_WRONG.flatMap { (seed, strip) -> findIn(seed, listOf(strip)) }

abstract class SquirrelChecks internal constructor(
    private val worlds: Int,
    private val worldsLookedForByChance: Int,
) {
    internal abstract val squirrels: List<FoundSquirrel>

    private fun assertNone(what: String, failures: List<String>, of: Int) =
        assertTrue("$what: ${failures.size} of $of, such as ${failures.take(5)}", failures.isEmpty())

    private fun failuresAmong(among: List<FoundSquirrel>, isWrong: (FoundSquirrel) -> Boolean): List<String> =
        among.parallelStream().filter { isWrong(it) }.map { it.name }.toList()

    @Test
    fun `lives only in its own biomes`() {
        assertTrue(squirrels.isNotEmpty())
        val homes = squirrels.map { it.world.biomesAt(it.stripStart).mostly }.toSet()
        assertTrue("$homes", HOMES.containsAll(homes))
    }

    /** Only for whoever runs the tests to read: it depends on the computer. */
    @Test
    fun `says how long the slowest search takes`() {
        val slowest = (0 until worlds).maxOf { seed ->
            val world = World(seed)
            STRIPS.filter { mightHaveOne(world, it) }.maxOfOrNull { millisToSearch(world, it, detailFor(seed)) } ?: 0.0
        }
        println("Slowest search, with building the strips either side: %.0f ms".format(slowest))
    }

    private fun millisToSearch(world: World, strip: Int, detail: Detail): Double {
        val cover = world.addScenery(strip, detail, Mesh())
        val start = System.nanoTime()
        world.squirrelIn(strip, detail, cover)
        return (System.nanoTime() - start) / 1e6
    }

    @Test
    fun `is looked for only by chance`() {
        for (seed in 0 until worldsLookedForByChance) {
            val world = World(seed)
            for (strip in STRIPS) {
                if (!mightHaveOne(world, strip)) assertNull(squirrelOf(world, strip, Detail.MEDIUM))
            }
        }
    }

    @Test
    fun `waits near something that could hide it, in its own strip, and leaves at 12 to 16 m`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            val waits = one.squirrel.waitsAt
            assertTrue(one.name, waits.z in 0.0..STRIP_METRES)
            assertTrue(one.name, one.squirrel.leavesWithin in LEAST_LEAVES_WITHIN..MOST_LEAVES_WITHIN)
            val nearest = one.things().filter { it.hides }
                .minOf { hypot(it.at.x - waits.x, it.at.z - waits.z) - it.radius }
            assertTrue("${one.name}: $nearest m", nearest <= FURTHEST_FROM_COVER_METRES)
        }
    }

    @Test
    fun `leaves when it should as the walker comes near`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels.take(100)) {
            val leaving = one.framesAt(DEFAULT_PACE).first { it.moment.secondsSinceLeaving != null }
            val metres = one.stripStart + one.squirrel.waitsAt.z - leaving.camera.position.z
            // It may be up to a frame late, and the search looks every few centimetres.
            assertEquals(one.name, one.squirrel.leavesWithin, metres, 0.11)
        }
    }

    @Test
    fun `is in plain view as it leaves`() {
        assertTrue(squirrels.isNotEmpty())
        val hidden = failuresAmong(squirrels.filter { it.name != ACCEPTED_AS_HIDDEN }) { one ->
            val camera = one.world.cameraAt(one.stripStart + one.squirrel.waitsAt.z - one.squirrel.leavesWithin)
            one.shareShowing(Frame(camera, waiting(0.0, metres = 0.0)), one.drawnScenery()) < PLAINLY_SEEN_SHARE
        }
        assertNone("hidden as they leave", hidden, squirrels.size)
    }

    private fun FoundSquirrel.shareShowing(frame: Frame, scenery: DrawnScenery): Double {
        val body = drawnAt(frame.moment).drop(SHADOW_CORNERS)
        val inStrip = cameraAt(frame.camera.position.z - stripStart)
        val onScreen = body.filter { abs(inStrip.across(it)) < 1 }
        if (onScreen.isEmpty()) return 0.0
        return scenery.seenFrom(inStrip.position, onScreen, onlySolid = false).size.toDouble() / body.size
    }

    @Test
    fun `is plainly seen running for at least a second`() {
        assertTrue(squirrels.isNotEmpty())
        val tooBrief = failuresAmong(squirrels) { one ->
            val scenery = one.drawnScenery()
            val seen = one.framesAt(DEFAULT_PACE).filter { it.moment.secondsSinceLeaving != null }
                .filterIndexed { index, _ -> index % FRAMES_BETWEEN_LOOKS == 0 }
                .count { one.shareShowing(it, scenery) >= PLAINLY_SEEN_SHARE }
            seen * LOOK_SECONDS < LEAST_SECONDS_SEEN - LOOK_SECONDS
        }
        assertNone("seen too briefly", tooBrief, squirrels.size)
    }

    @Test
    fun `runs through nothing solid`() {
        assertTrue(squirrels.isNotEmpty())
        val through = failuresAmong(squirrels) { one ->
            val way = one.wayRun()
            val things = one.things()
            val logs = one.logMiddles()
            way.any { at -> things.any { hypot(it.at.x - at.x, it.at.z - at.z) < it.radius } } ||
                way.any { at -> logs.any { hypot(it.x - at.x, it.z - at.z) < LOG_RADIUS } }
        }
        assertNone("run through something", through, squirrels.size)
    }

    private fun FoundSquirrel.wayRun(): List<Point> = generateSequence(0.0) { it + 0.02 }
        .takeWhile { it < squirrel.goneAfterSeconds }
        .map { squirrel.dash.poseAt(it).footing.at }
        .toList()

    /** Points close together along the middle of each log. */
    private fun FoundSquirrel.logMiddles(): List<Point> = covers().flatMap { (near, cover) ->
        val log = cover.log ?: return@flatMap emptyList()
        val shift = Point(0.0, 0.0, (near - strip) * STRIP_METRES)
        (-20..20).map { log.topMiddle + log.toFarEnd * (it / 20.0) + shift }
    }

    @Test
    fun `runs across at least 35 percent of the screen, and no further than about 12 m`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels) {
            val end = one.squirrel.dash.poseAt(one.squirrel.goneAfterSeconds)
            assertTrue("${one.name}: ${end.metresRun} m", end.metresRun < MOST_ROUTE_METRES)
            val before = one.eyeAt(0.0, DEFAULT_PACE).across(one.squirrel.waitsAt)
            val after = one.eyeAt(one.squirrel.goneAfterSeconds, DEFAULT_PACE).across(end.footing.at)
            assertTrue("${one.name}: $before to $after", abs(after - before) / 2 >= LEAST_SHARE_OF_SCREEN - TOLERANCE)
        }
    }

    @Test
    fun `is wholly hidden in the last frame it is drawn, and when it goes, at every walking speed`() {
        assertTrue(squirrels.isNotEmpty())
        val showing = failuresAmong(squirrels) { one ->
            val scenery = one.drawnScenery()
            val gone = one.squirrel.goneAfterSeconds
            val atEnd = one.drawnAt(running(gone))
            PACES.any { pace ->
                val last = one.framesAt(pace).last()
                val lastEye = one.cameraAt(last.camera.position.z - one.stripStart).position
                scenery.seenFrom(one.eyeAt(gone, pace).position, atEnd, onlySolid = true).isNotEmpty() ||
                    scenery.seenFrom(lastEye, one.drawnAt(last.moment), onlySolid = true).isNotEmpty()
            }
        }
        println("Hiding: ${showing.size} of ${squirrels.size} squirrels showed at the end, at ${PACES.size} speeds each")
        assertNone("not hidden", showing, squirrels.size)
    }

    @Test
    fun `is the same every time for the same seed, strip and detail`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels.take(20)) {
            val again = squirrelOf(World(one.world.seed), one.strip, one.detail)!!
            assertEquals(one.squirrel.waitsAt, again.waitsAt)
            assertEquals(one.squirrel.leavesWithin, again.leavesWithin, 0.0)
            assertEquals(one.squirrel.goneAfterSeconds, again.goneAfterSeconds, 0.0)
            for (moment in listOf(waiting(3.0, 40.0), running(1.0))) {
                assertEquals(one.drawnAt(moment), Mesh().also { again.addTo(it, moment) }.corners)
            }
        }
    }

    @Test
    fun `is 60 cm long at the start of a bound`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels.take(20)) {
            val start = secondsToRun(METRES_PER_SECOND / BOUNDS_PER_SECOND * 5, METRES_PER_SECOND)
            val pose = one.squirrel.dash.poseAt(start)
            val frame = BodyFrame(pose.footing, pose.heading, scale = 1.0)
            val along = one.drawnAt(running(start)).drop(SHADOW_CORNERS)
                .map { (it - pose.footing.at) dot frame.forward }
            assertEquals(LENGTH_METRES, along.max() - along.min(), LENGTH_METRES * LENGTH_SHARE_TOLERANCE)
        }
    }

    @Test
    fun `moves a little while the walker is far off, and is still before it leaves`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels.take(5)) {
            val times = (0..300).map { it * 0.1 }
            assertNotEquals(1, times.map { one.drawnAt(waiting(it, metres = 20.0)) }.distinct().size)
            assertEquals(1, times.map { one.drawnAt(waiting(it, metres = 1.5)) }.distinct().size)
        }
    }

    @Test
    fun `leaves the strip's mesh as it is without one`() {
        assertTrue(squirrels.isNotEmpty())
        for (one in squirrels.take(20)) {
            val scenery = Mesh().also { one.world.addScenery(one.strip, one.detail, it) }
            assertSameMesh(scenery, Mesh().also { one.world.buildStrip(one.strip, one.detail, it) })
        }
    }

    @Test
    fun `is handed over with its strip, unless there is a bird`() {
        assertTrue(squirrels.isNotEmpty())
        val handedOver = squirrels.take(50).map { it.world.buildStrip(it.strip, it.detail, Mesh()) }
        assertTrue(handedOver.all { it is Squirrel || it is LogBird })
        assertTrue(handedOver.count { it is Squirrel } > handedOver.size * 0.8)
    }
}

class SquirrelTest : SquirrelChecks(FEW_WORLDS, FEW_WORLDS_LOOKED_FOR_BY_CHANCE) {
    override val squirrels get() = SQUIRRELS

    private companion object {
        val SQUIRRELS by lazy { foundIn(FEW_WORLDS) + onceWrong() }
    }
}

@Category(SystemTest::class)
class SquirrelSystemTest : SquirrelChecks(MANY_WORLDS, MANY_WORLDS_LOOKED_FOR_BY_CHANCE) {
    override val squirrels get() = SQUIRRELS

    @Test
    fun `lives in every one of its biomes`() {
        assertEquals(HOMES, squirrels.map { it.world.biomesAt(it.stripStart).mostly }.toSet())
    }

    @Test
    fun `is found about as often as chanceOf says`() {
        val expected = (0 until MANY_WORLDS).sumOf { seed ->
            val world = World(seed)
            STRIPS.sumOf { world.chanceOf(PathAnimalKind.SQUIRREL, it) }
        }
        assertEquals(1.0, FOUND.size / expected, SHARE_TOLERANCE)
    }

    private companion object {
        val FOUND by lazy { foundIn(MANY_WORLDS) }
        val SQUIRRELS by lazy { FOUND + onceWrong() }
    }
}
