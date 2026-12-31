package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EDGE_TOLERANCE = 1e-4f

private const val STRIP = 3
private const val STRIP_METRES = 16.0
private const val TREE_METRES_FROM_PATH = 5.0
private const val TREE_METRES_INTO_STRIP = STRIP_METRES / 2
private const val HALF_ROW_METRES = 1.0

private const val MOST_SWAY = 1f

private const val STRIP_AT_1000_KM = 62_500

private val SEEDS = listOf(0, 1, 7, 1234)
private val STRIPS = listOf(-30, -1, 0, 1, 9, 10, 40, STRIP_AT_1000_KM)

private data class Vertex(val x: Float, val y: Float, val z: Float)

class StripShapeTest {
    private fun stripOf(world: World, strip: Int, detail: Detail = Detail.MEDIUM): Mesh =
        Mesh().also { world.buildStrip(strip, detail, it) }

    /** A path and ground that go up, down and sideways, so that a corner in the wrong place would show. */
    private fun unevenWorld(sidePath: SidePath? = null) = ScriptedWorld(
        pathCentres = { distance -> 3 * sin(distance / 10) },
        groundHeights = { offset, distance -> sin(offset / 5) + 2 * sin(distance / 7) },
        sidePaths = { sidePath },
    )

    @Test
    fun `draws the ground's triangles first`() {
        val world = unevenWorld()
        for (strip in STRIPS) {
            val expected = world.groundTrianglesIn(strip).flatMap { listOf(it.first, it.second, it.third) }
                .map { asDrawn(it.point) }
            assertEquals(expected, stripOf(world, strip).corners.take(expected.size).map(::asDrawn))
        }
    }

    private fun asDrawn(point: Point) = Vertex(point.x.toFloat(), point.y.toFloat(), point.z.toFloat())

    @Test
    fun `adds mushrooms after everything else`() {
        val supplied = listOf(
            Mushroom(Point(1.5, 0.0, 4.0), height = 0.2, colour = colourOf(0xFF0000), seed = 1),
            Mushroom(Point(1.8, 0.0, 4.3), height = 0.15, colour = colourOf(0xFF0000), seed = 2),
        )
        val mushrooms = Mesh().also { supplied.forEach(it::addMushroomToMesh) }
        val treePosition = Point(8.0, 0.0, STRIP * STRIP_METRES + 8.0)
        val tree = Tree(TreeKind.PINE, Biome.PINE_FOREST, treePosition, size = 1.0, seed = 0)
        val whole = stripOf(ScriptedWorld(trees = listOf(tree), mushrooms = supplied), STRIP)
        assertArrayEquals(
            mushrooms.usedVertices,
            whole.usedVertices.copyOfRange(whole.floatCount - mushrooms.floatCount, whole.floatCount),
            0f,
        )
    }

    @Test
    fun `joins its ground to the next strip's`() {
        val world = unevenWorld()
        for (strip in STRIPS) assertStripsJoin(world, strip)
    }

    @Test
    fun `joins its ground to the next strip's where a side path crosses both`() {
        // It meets the main path a little way back, so it crosses the shared edge clear of the main one.
        val metresBack = 30.0
        val meetsAt = (STRIP + 1) * STRIP_METRES - metresBack
        for (side in listOf(-1, 1)) {
            val sidePath = SidePath(meetsAt, meetsAtOffset = 0.0, side, joins = false, steepestSlant = 0.6)
            val cutPoints = assertStripsJoin(unevenWorld(sidePath), STRIP)
            assertTrue("$cutPoints", cutPoints > 0)
        }
    }

    /**
     * Checks that both strips draw the same points along the edge between them, and returns how many of those are
     * extra ones, from cutting.
     */
    private fun assertStripsJoin(world: World, strip: Int): Int {
        val corners = world.groundTrianglesIn(strip).flatMap { listOf(it.first, it.second, it.third) }
        val end = (strip + 1) * STRIP_METRES
        val edge = corners.filter { it.distance > end - HALF_ROW_METRES }.map { it.point }.distinct().sortedBy { it.x }
        val near = pointsOn(edge, stripOf(world, strip), zShift = 0.0)
        val far = pointsOn(edge, stripOf(world, strip + 1), zShift = STRIP_METRES)
        assertEquals(near.size, far.size)
        for ((here, there) in near.zip(far)) {
            assertEquals(here.x, there.x, EDGE_TOLERANCE)
            assertEquals(here.y, there.y, EDGE_TOLERANCE)
            assertEquals(here.z, there.z, EDGE_TOLERANCE)
        }
        return near.size - edge.size
    }

    /** The mesh's points on the line through [edge], after moving them [zShift] further along, in order across. */
    private fun pointsOn(edge: List<Point>, mesh: Mesh, zShift: Double): List<Vertex> =
        mesh.corners.map { Point(it.x, it.y, it.z + zShift) }
            .filter { point ->
                edge.zipWithNext().any { (a, b) ->
                    val along = (point.x - a.x) / (b.x - a.x)
                    along >= -EDGE_TOLERANCE && along <= 1 + EDGE_TOLERANCE &&
                        abs(a.z + along * (b.z - a.z) - point.z) < EDGE_TOLERANCE &&
                        abs(a.y + along * (b.y - a.y) - point.y) < EDGE_TOLERANCE
                }
            }
            .map(::asDrawn)
            .sortedBy { it.x }
            .fold(emptyList()) { kept, next ->
                if (kept.isNotEmpty() && next.x - kept.last().x < EDGE_TOLERANCE) kept else kept + next
            }

    @Test
    fun `says where a bird can sit on each of its trees`() {
        fun treeAt(x: Double) =
            Tree(TreeKind.PINE, Biome.PINE_FOREST, Point(x, 0.0, STRIP * STRIP_METRES + TREE_METRES_INTO_STRIP), size = 1.0, seed = 0)
        val trees = listOf(treeAt(TREE_METRES_FROM_PATH), treeAt(-TREE_METRES_FROM_PATH))
        val world = ScriptedWorld(trees = trees)
        val perches = world.buildStrip(STRIP, Detail.MEDIUM, Mesh())
        assertEquals(trees.toSet(), perches.keys)
        for (tree in trees) {
            val alone = world.addTree(tree, STRIP * STRIP_METRES, Mesh())
            assertTrue(alone.isNotEmpty())
            assertEquals(alone.map { it.at }, perches.getValue(tree).map { it.at })
        }
    }

    @Test
    fun `builds more with more detail`() {
        for (seed in SEEDS) {
            val world = GeneratedWorld(seed)
            for (strip in STRIPS) {
                val low = stripOf(world, strip, Detail.LOW).triangleCount
                val medium = stripOf(world, strip, Detail.MEDIUM).triangleCount
                val high = stripOf(world, strip, Detail.HIGH).triangleCount
                assertTrue("$low, $medium, $high", low < medium && medium < high)
            }
        }
    }

    @Test
    fun `makes only real numbers, and sway from 0 to 1`() {
        for (seed in SEEDS) {
            val world = GeneratedWorld(seed)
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
        val world = GeneratedWorld(7)
        val used = stripOf(world, 3, Detail.HIGH)
        used.clear()
        world.buildStrip(9, Detail.MEDIUM, used)
        assertSameMesh(stripOf(world, 9), used)
    }

    @Test
    fun `does not mind what order strips are built in`() {
        val forwards = GeneratedWorld(5)
        val inOrder = (0..4).associateWith { stripOf(forwards, it) }
        val backwards = GeneratedWorld(5)
        for (strip in (0..4).reversed()) assertSameMesh(inOrder.getValue(strip), stripOf(backwards, strip))
    }
}
