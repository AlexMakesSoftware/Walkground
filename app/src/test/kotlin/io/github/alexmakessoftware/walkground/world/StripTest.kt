package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val METRE_TOLERANCE = 1e-9
private const val EDGE_TOLERANCE = 1e-5f

private const val STRIP_METRES = 16.0
private const val GROUND_TRIANGLES = 8 * 26 * 2
private const val EDGE_REACH_METRES = 1f

private const val STRIPS_AROUND = 13
private const val LEAST_TRUNK_OFFSET = 3.7
private const val LEAST_WIDE_TRUNK_OFFSET = 5.2
private const val MOST_SWAY = 1f

private const val STRIP_AT_1000_KM = 62_500

/** Long enough for these seeds to pass through every biome between them. */
private val STRIPS_OF_A_LONG_WALK = 0 until 200

/** Enough to have some animals. */
private val FEW_STRIPS = 0 until 12

private val SEEDS = listOf(0, 1, 7, 1234)
private val STRIPS = listOf(-30, -1, 0, 1, 9, 10, 40, STRIP_AT_1000_KM)

private data class Vertex(val x: Float, val y: Float, val z: Float)

class StripTest {
    private fun stripOf(world: World, strip: Int, detail: Detail = Detail.MEDIUM): Mesh =
        Mesh().also { world.buildStrip(strip, detail, it) }

    @Test
    fun `adds mushrooms after everything else`() {
        val world = World(7)
        val strip = (0..1000).first { world.mushroomsIn(it).isNotEmpty() }
        val mushrooms = Mesh().also { world.mushroomsIn(strip).forEach(it::addMushroomToMesh) }
        val whole = stripOf(world, strip)
        assertArrayEquals(
            mushrooms.usedVertices,
            whole.usedVertices.copyOfRange(whole.floatCount - mushrooms.floatCount, whole.floatCount),
            0f,
        )
    }

    @Test
    fun `joins its ground to the next strip's`() {
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                val near = edge(stripOf(world, strip), atFarEnd = true)
                val far = edge(stripOf(world, strip + 1), atFarEnd = false)
                assertTrue(near.isNotEmpty())
                assertEquals(far.size, near.size)
                for ((here, there) in near.zip(far)) {
                    assertEquals(here.x, there.x, 0f)
                    assertEquals(here.y, there.y, 0f)
                    assertEquals(here.z - STRIP_METRES.toFloat(), there.z, EDGE_TOLERANCE)
                }
            }
        }
    }

    /** The ground corners along one end of a strip, in order across it. */
    private fun edge(mesh: Mesh, atFarEnd: Boolean): List<Vertex> =
        (0 until GROUND_TRIANGLES * 3)
            .map { corner ->
                val start = corner * FLOATS_PER_CORNER
                Vertex(mesh.vertices[start], mesh.vertices[start + 1], mesh.vertices[start + 2])
            }
            .filter {
                if (atFarEnd) it.z > STRIP_METRES - EDGE_REACH_METRES else it.z < EDGE_REACH_METRES
            }
            .distinct()
            .sortedBy { it.x }

    @Test
    fun `keeps tree trunks off the path`() {
        for (seed in 0 until 60) {
            val world = World(seed)
            for (strip in -2..20) {
                for (tree in world.treesIn(strip, Detail.HIGH)) {
                    val offset = abs(tree.position.x - world.pathCentre(tree.position.z))
                    val wide = tree.kind == TreeKind.BROADLEAF || tree.kind == TreeKind.ACACIA
                    val least = if (wide) LEAST_WIDE_TRUNK_OFFSET else LEAST_TRUNK_OFFSET
                    assertTrue("$tree is $offset m out", offset > least - METRE_TOLERANCE)
                }
            }
        }
    }

    @Test
    fun `grows trees only in biomes that have them, and only of kinds the biome has`() {
        val biomesPassed = mutableSetOf<Biome>()
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS_OF_A_LONG_WALK) {
                for (tree in world.treesIn(strip, Detail.MEDIUM)) {
                    val here = world.biomesAt(tree.position.z)
                    assertTrue("$tree in $here", tree.biome == here.from || tree.biome == here.to)
                    assertTrue("$tree", tree.biome.trees > 0)
                    assertTrue("$tree", tree.biome.treeMix.getOrDefault(tree.kind, 0.0) > 0)
                }
                biomesPassed.add(world.biomesAt(strip * STRIP_METRES).mostly)
            }
        }
        assertEquals(Biome.entries.toSet(), biomesPassed)
    }

    @Test
    fun `builds more with more detail`() {
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                val low = stripOf(world, strip, Detail.LOW).triangleCount
                val medium = stripOf(world, strip, Detail.MEDIUM).triangleCount
                val high = stripOf(world, strip, Detail.HIGH).triangleCount
                assertTrue("$low, $medium, $high", low < medium && medium < high)
            }
        }
    }

    @Test
    fun `keeps 13 strips around the walker`() {
        assertEquals(-1..11, stripsAround(0.0))
        assertEquals(-1..11, stripsAround(15.999))
        assertEquals(0..12, stripsAround(16.0))
        assertEquals(-2..10, stripsAround(-0.001))
        for (metre in -200..200) {
            val strips = stripsAround(metre.toDouble())
            assertEquals(STRIPS_AROUND, strips.count())
            assertEquals(strips.first + 1, stripsAround(metre + STRIP_METRES).first)
        }
    }

    @Test
    fun `asks for the nearest missing strip first`() {
        val held = mutableSetOf<Int>()
        val asked = generateSequence { nextStripToBuild(40.0, held)?.also { held.add(it) } }.toList()
        assertEquals(2, asked.first())
        assertEquals(setOf(1, 3), asked.subList(1, 3).toSet())
        assertEquals((4..13).toList(), asked.drop(3))
        assertEquals(stripsAround(40.0).toSet(), held)
        assertNull(nextStripToBuild(40.0, held))
    }

    @Test
    fun `asks for one new strip every 16 m`() {
        val held = stripsAround(0.0).toMutableSet()
        val asked = (0..160).mapNotNull { metre -> nextStripToBuild(metre.toDouble(), held)?.also { held.add(it) } }
        assertEquals((12..21).toList(), asked)
    }

    @Test
    fun `makes only real numbers, and sway from 0 to 1`() {
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                val mesh = stripOf(world, strip, Detail.HIGH)
                for (index in 0 until mesh.floatCount) assertTrue(mesh.vertices[index].isFinite())
                for (corner in 0 until mesh.cornerCount) {
                    val sway = mesh.vertices[corner * FLOATS_PER_CORNER + FLOATS_PER_CORNER - 1]
                    assertTrue("sway $sway", sway in 0f..MOST_SWAY)
                }
            }
        }
    }

    @Test
    fun `builds the same into a used mesh`() {
        val world = World(7)
        val used = stripOf(world, 3, Detail.HIGH)
        used.clear()
        world.buildStrip(9, Detail.MEDIUM, used)
        assertSameMesh(stripOf(world, 9), used)
    }

    @Test
    fun `does not mind what order strips are built in`() {
        val forwards = World(5)
        val inOrder = (0..4).associateWith { stripOf(forwards, it) }
        val backwards = World(5)
        for (strip in (0..4).reversed()) assertSameMesh(inOrder.getValue(strip), stripOf(backwards, strip))
    }

    @Test
    fun `has the same animal every time for the same seed, strip and detail`() {
        for (detail in Detail.entries) {
            val animals = FEW_STRIPS.map { strip -> World(7).spawnAnimal(strip, detail)?.let(::drawn) }
            assertTrue(animals.any { it != null })
            assertEquals(animals, FEW_STRIPS.map { strip -> World(7).spawnAnimal(strip, detail)?.let(::drawn) })
        }
    }

    @Test
    fun `has a bird before a squirrel, and a squirrel before a rabbit`() {
        val candidates = (0 until 100).asSequence().flatMap { seed ->
            val world = World(seed)
            (0 until 100).asSequence().map { strip -> Candidates(world, strip) }
        }
        assertTrue(candidates.first { it.squirrel != null && it.bird != null }.chosen is PathBird)
        assertTrue(candidates.first { it.squirrel != null && it.rabbit != null && it.bird == null }.chosen is Squirrel)
    }

    /** Every animal that could wait on a strip, and the one that does. */
    private class Candidates(world: World, strip: Int) {
        private val trees by lazy { world.treesIn(strip, Detail.LOW) }
        private val cover by lazy { world.groundCoverIn(strip, Detail.LOW) }
        val bird by lazy { world.spawnBird(strip, cover) }
        val squirrel by lazy { world.spawnSquirrel(strip, trees, cover) }
        val rabbit by lazy { world.spawnRabbit(strip, Detail.LOW, trees) }
        val chosen by lazy { world.spawnAnimal(strip, Detail.LOW, trees, cover) }
    }

    private fun drawn(animal: PathAnimal): List<Point> {
        val moment = AnimalMoment(0.0, metresUntilItLeaves = 20.0, secondsSinceLeaving = null, Point(0.0, 0.0, 0.0))
        return Mesh().also { animal.addTo(it, moment) }.corners
    }
}
