package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TRIANGLES_PER_MUSHROOM = 24
private const val STEM_TRIANGLES = 10
private const val FLOATS_PER_MUSHROOM = TRIANGLES_PER_MUSHROOM * 3 * FLOATS_PER_CORNER

private const val STRIP_METRES = 16.0
private const val TOLERANCE = 1e-5

private const val FEWEST_IN_CLUSTER = 3
private const val MOST_IN_CLUSTER = 6
private const val SHORTEST_METRES = 0.12
private const val TALLEST_METRES = 0.27
private const val NEAREST_TO_PATH_METRES = 1.2
private const val FURTHEST_FROM_PATH_METRES = 2.2
private const val MOST_APART_METRES = 0.7
private const val SUNK_METRES = 0.05

/** Light changes a colour's green to red only a little, so these still tell the three caps apart. */
private const val RED_BELOW_GREEN_TO_RED = 0.45
private const val BROWN_BELOW_GREEN_TO_RED = 0.78

private const val SHARE_WITH_CLUSTER = 1.0 / 8
private const val SHARE_TOLERANCE = 0.005

private val SEEDS = 0 until 200
private val STRIPS = -2 until 198

private val FOOT = Point(4.0, 2.0, 7.0)
private const val HEIGHT = 0.15
private val CAP = Colour(0.7f, 0.2f, 0.1f)

/** Where one mushroom stands: [offset] metres to the side of the path, [along] the strip, [height] tall. */
private data class Standing(val offset: Double, val along: Double, val height: Double)

private enum class CapColour { RED, BROWN, CREAM }

class MushroomsTest {
    private fun mushroomsIn(world: World, strip: Int): Mesh = Mesh().also { world.addMushrooms(strip, it) }

    private fun cornersOf(mesh: Mesh): List<Point> = List(mesh.cornerCount) {
        val start = it * FLOATS_PER_CORNER
        Point(
            mesh.vertices[start].toDouble(),
            mesh.vertices[start + 1].toDouble(),
            mesh.vertices[start + 2].toDouble(),
        )
    }

    /** The highest corner of a mushroom is the point of its cap, straight above its foot. */
    private fun standingIn(world: World, strip: Int): List<Standing> {
        val mesh = mushroomsIn(world, strip)
        assertEquals(0, mesh.floatCount % FLOATS_PER_MUSHROOM)
        return cornersOf(mesh).chunked(TRIANGLES_PER_MUSHROOM * 3).map { corners ->
            val tip = corners.maxBy { it.y }
            val distance = strip * STRIP_METRES + tip.z
            val offset = tip.x - world.pathCentre(distance)
            Standing(offset, tip.z, tip.y - world.groundHeight(offset, distance))
        }
    }

    private fun capColoursOf(mesh: Mesh): List<CapColour> =
        (0 until mesh.cornerCount)
            .filter { it % (TRIANGLES_PER_MUSHROOM * 3) >= STEM_TRIANGLES * 3 }
            .map {
                val red = mesh.vertices[it * FLOATS_PER_CORNER + 3]
                val green = mesh.vertices[it * FLOATS_PER_CORNER + 4]
                when {
                    green / red < RED_BELOW_GREEN_TO_RED -> CapColour.RED
                    green / red < BROWN_BELOW_GREEN_TO_RED -> CapColour.BROWN
                    else -> CapColour.CREAM
                }
            }

    private fun biomesAlong(world: World, strip: Int): List<Biome> =
        listOf(strip * STRIP_METRES, (strip + 1) * STRIP_METRES)
            .map { world.biomesAt(it) }
            .flatMap { listOf(it.from, it.to) }

    @Test
    fun `grow in the pine forest, birch wood, woodland and meadow`() {
        assertEquals(
            listOf(Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND, Biome.MEADOW),
            Biome.entries.filter { it.mushrooms },
        )
    }

    @Test
    fun `turn up in about 1 strip in 8 where they can grow`() {
        var strips = 0
        var clusters = 0
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                if (!biomesAlong(world, strip).all { it.mushrooms }) continue
                strips++
                if (mushroomsIn(world, strip).floatCount > 0) clusters++
            }
        }
        assertEquals(SHARE_WITH_CLUSTER, clusters.toDouble() / strips, SHARE_TOLERANCE)
    }

    @Test
    fun `never turn up in the other biomes`() {
        var strips = 0
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                if (biomesAlong(world, strip).any { it.mushrooms }) continue
                strips++
                assertEquals(0, mushroomsIn(world, strip).floatCount)
            }
        }
        assertTrue(strips > 0)
    }

    @Test
    fun `stand in small clusters beside the path, on the ground`() {
        val sizes = mutableSetOf<Int>()
        val sides = mutableSetOf<Boolean>()
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                val cluster = standingIn(world, strip)
                if (cluster.isEmpty()) continue
                sizes.add(cluster.size)
                sides.add(cluster.first().offset > 0)
                for (mushroom in cluster) {
                    val out = abs(mushroom.offset)
                    assertTrue(
                        "$mushroom",
                        out in NEAREST_TO_PATH_METRES - TOLERANCE..FURTHEST_FROM_PATH_METRES + TOLERANCE,
                    )
                    assertTrue(
                        "$mushroom",
                        mushroom.height in SHORTEST_METRES - TOLERANCE..TALLEST_METRES + TOLERANCE,
                    )
                    assertTrue("$mushroom", mushroom.along in 0.0..STRIP_METRES)
                    for (other in cluster) {
                        val apart = hypot(mushroom.offset - other.offset, mushroom.along - other.along)
                        assertTrue("$apart m apart", apart <= MOST_APART_METRES + TOLERANCE)
                    }
                }
            }
        }
        assertEquals((FEWEST_IN_CLUSTER..MOST_IN_CLUSTER).toSet(), sizes)
        assertEquals(setOf(true, false), sides)
    }

    @Test
    fun `have one cap colour to a cluster`() {
        val seen = mutableSetOf<CapColour>()
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                val colours = capColoursOf(mushroomsIn(world, strip)).toSet()
                assertTrue("seed $seed, strip $strip: $colours", colours.size <= 1)
                seen.addAll(colours)
            }
        }
        assertEquals(CapColour.entries.toSet(), seen)
    }

    @Test
    fun `are always the same for the same seed and strip`() {
        var clusters = 0
        for (strip in STRIPS) {
            val first = mushroomsIn(World(7), strip)
            if (first.floatCount > 0) clusters++
            assertSameMesh(first, mushroomsIn(World(7), strip))
        }
        assertTrue(clusters > 0)
    }

    @Test
    fun `reach from below their foot to their height`() {
        val mesh = Mesh().also { it.mushroom(FOOT, HEIGHT, CAP, SeededRandom(3)) }
        val corners = cornersOf(mesh)
        assertEquals(TRIANGLES_PER_MUSHROOM, mesh.triangleCount)
        assertEquals(FOOT.y - SUNK_METRES, corners.minOf { it.y }, TOLERANCE)
        assertEquals(FOOT.y + HEIGHT, corners.maxOf { it.y }, TOLERANCE)
    }

    @Test
    fun `do not sway`() {
        val mesh = Mesh().also { it.mushroom(FOOT, HEIGHT, CAP, SeededRandom(3)) }
        for (corner in 0 until mesh.cornerCount) {
            assertEquals(0f, mesh.vertices[corner * FLOATS_PER_CORNER + FLOATS_PER_CORNER - 1], 0f)
        }
    }
}
