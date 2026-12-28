package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TRIANGLES_PER_MUSHROOM = 24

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

private const val SHARE_WITH_CLUSTER = 1.0 / 3
private const val SHARE_TOLERANCE = 0.005

private val SEEDS = 0 until 200
private val STRIPS = -2 until 198

private val RED = colourOf(0xC23B2A)
private val BROWN = colourOf(0x8A5A36)
private val CREAM = colourOf(0xE6D3A8)

private val FOOT = Point(4.0, 2.0, 7.0)
private const val HEIGHT = 0.15
private val MUSHROOM = Mushroom(FOOT, HEIGHT, RED, seed = 3)

class MushroomsTest {
    /** Metres to the side of the path. */
    private fun offsetOf(mushroom: Mushroom, world: World, strip: Int): Double =
        mushroom.position.x - world.pathCentre(strip * STRIP_METRES + mushroom.position.z)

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
    fun `turn up in about 1 strip in 3 where they can grow`() {
        var strips = 0
        var clusters = 0
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                if (!biomesAlong(world, strip).all { it.mushrooms }) continue
                strips++
                if (world.mushroomsIn(strip).isNotEmpty()) clusters++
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
                assertEquals(emptyList<Mushroom>(), world.mushroomsIn(strip))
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
                val cluster = world.mushroomsIn(strip)
                if (cluster.isEmpty()) continue
                sizes.add(cluster.size)
                sides.add(offsetOf(cluster.first(), world, strip) > 0)
                for (mushroom in cluster) {
                    val offset = offsetOf(mushroom, world, strip)
                    val along = mushroom.position.z
                    val out = abs(offset)
                    assertTrue(
                        "$mushroom",
                        out in NEAREST_TO_PATH_METRES - TOLERANCE..FURTHEST_FROM_PATH_METRES + TOLERANCE,
                    )
                    assertTrue("$mushroom", mushroom.height in SHORTEST_METRES..TALLEST_METRES)
                    assertTrue("$mushroom", along in 0.0..STRIP_METRES)
                    val ground = world.groundHeight(offset, strip * STRIP_METRES + along)
                    assertEquals(ground, mushroom.position.y, TOLERANCE)
                    for (other in cluster) {
                        val apart = hypot(offset - offsetOf(other, world, strip), along - other.position.z)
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
        val seen = mutableSetOf<Colour>()
        for (seed in SEEDS) {
            val world = World(seed)
            for (strip in STRIPS) {
                val colours = world.mushroomsIn(strip).map { it.colour }.toSet()
                assertTrue("seed $seed, strip $strip: $colours", colours.size <= 1)
                seen.addAll(colours)
            }
        }
        assertEquals(setOf(RED, BROWN, CREAM), seen)
    }

    @Test
    fun `are always the same for the same seed and strip`() {
        val clusters = STRIPS.map { World(7).mushroomsIn(it) }
        assertTrue(clusters.any { it.isNotEmpty() })
        assertEquals(clusters, STRIPS.map { World(7).mushroomsIn(it) })
    }

    @Test
    fun `reach from below their foot to their height`() {
        val mesh = Mesh().also { it.addMushroomToMesh(MUSHROOM) }
        val corners = mesh.corners
        assertEquals(TRIANGLES_PER_MUSHROOM, mesh.triangleCount)
        assertEquals(FOOT.y - SUNK_METRES, corners.minOf { it.y }, TOLERANCE)
        assertEquals(FOOT.y + HEIGHT, corners.maxOf { it.y }, TOLERANCE)
    }

    @Test
    fun `do not sway`() {
        val mesh = Mesh().also { it.addMushroomToMesh(MUSHROOM) }
        for (corner in 0 until mesh.cornerCount) {
            assertEquals(0f, mesh.vertices[corner * FLOATS_PER_CORNER + FLOATS_PER_CORNER - 1], 0f)
        }
    }
}
