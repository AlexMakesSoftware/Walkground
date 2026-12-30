package io.github.alexmakessoftware.walkground.world

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_STARTS_AT_METRES = STRIP * STRIP_METRES
private const val TREE_METRES_FROM_PATH = 5.5
private const val TREE_METRES_INTO_STRIP = 8.0

/** A trunk's sides are uneven, and can stand this much further out than its radius. */
private const val MOST_TRUNK_BULGE = 1.12

/** No leaves this close to a trunk's axis are lower than this, so a perch that is, is on the trunk. */
private const val LOWEST_LEAVES_METRES = 3.0

/** Corners are stored as floats, which round. */
private const val ROUNDING_METRES = 1e-5

class TreeShapesTest {
    /** A tree [metresLeft] of a straight path, its perches and its triangles. */
    private class BuiltTree(val tree: Tree, val perches: List<TreePerch>, val mesh: Mesh)

    private fun built(kind: TreeKind, metresLeft: Double): BuiltTree {
        val foot = Point(metresLeft, 0.0, STRIP_STARTS_AT_METRES + TREE_METRES_INTO_STRIP)
        val tree = Tree(kind, Biome.WOODLAND, foot, size = 1.0, seed = 0)
        val mesh = Mesh()
        val perches = ScriptedWorld().addTree(tree, STRIP_STARTS_AT_METRES, mesh)
        return BuiltTree(tree, perches, mesh)
    }

    private fun forEachTree(check: (side: Int, BuiltTree) -> Unit) {
        for (kind in TreeKind.entries - TreeKind.CACTUS) {
            for (side in listOf(-1, 1)) check(side, built(kind, side * TREE_METRES_FROM_PATH))
        }
    }

    @Test
    fun `has perches on the side of the trunk facing the path, on either side of it`() {
        forEachTree { side, built ->
            val trunkX = built.tree.position.x
            val pathSide = built.perches.filter { (it.at.x - trunkX) * side < 0 }
            assertTrue("${built.tree.kind} at $trunkX m", pathSide.isNotEmpty())
        }
    }

    @Test
    fun `has its perches on faces that look up and towards the path`() {
        forEachTree { side, built ->
            val faces = built.mesh.facesFrom(0)
            for (perch in built.perches) {
                val face = faces.first { it.middle == perch.at }
                assertTrue("${built.tree.kind} faces up", face.normal.y > 0)
                assertTrue("${built.tree.kind} faces the path", face.normal.x * side < 0)
            }
        }
    }

    @Test
    fun `gives a tree only its own perches, in a mesh that holds other triangles`() {
        val alone = built(TreeKind.PINE, TREE_METRES_FROM_PATH)
        val mesh = built(TreeKind.BROADLEAF, TREE_METRES_FROM_PATH).mesh
        val added = ScriptedWorld().addTree(alone.tree, STRIP_STARTS_AT_METRES, mesh)
        assertEquals(alone.perches.map { it.at }, added.map { it.at })
    }

    @Test
    fun `judges which side faces the path from where the path is beside the tree`() {
        val metresLeftPerMetreWalked = 0.5
        val world = ScriptedWorld(pathCentres = { distance -> metresLeftPerMetreWalked * distance })
        // To the right of the path beside it, but to the left of where the path started.
        val beside = STRIP_STARTS_AT_METRES + TREE_METRES_INTO_STRIP
        val foot = Point(metresLeftPerMetreWalked * beside - TREE_METRES_FROM_PATH, 0.0, beside)
        val mesh = Mesh()
        val tree = Tree(TreeKind.PINE, Biome.WOODLAND, foot, size = 1.0, seed = 0)
        val perches = world.addTree(tree, STRIP_STARTS_AT_METRES, mesh)
        val faces = mesh.facesFrom(0)
        assertTrue(perches.isNotEmpty())
        for (perch in perches) assertTrue("faces left", faces.first { it.middle == perch.at }.normal.x > 0)
    }

    @Test
    fun `has no perches on the trunk`() {
        forEachTree { _, built ->
            val axisZ = built.tree.position.z - STRIP_STARTS_AT_METRES
            for (perch in built.perches) {
                val fromAxis = hypot(perch.at.x - built.tree.position.x, perch.at.z - axisZ)
                val onTrunk = fromAxis <= built.tree.trunkRadius * MOST_TRUNK_BULGE &&
                    perch.at.y < LOWEST_LEAVES_METRES
                assertTrue("${built.tree.kind} at ${perch.at}", !onTrunk)
            }
        }
    }

    @Test
    fun `sways each perch as much as the leaves it's on`() {
        forEachTree { _, built ->
            val corners = built.mesh.corners
            val sways = corners.indices.map { built.mesh.vertices[it * FLOATS_PER_CORNER + FLOATS_PER_CORNER - 1] }
            for (perch in built.perches) {
                val first = (corners.indices step 3).first { start ->
                    val middle = (corners[start] + corners[start + 1] + corners[start + 2]) * (1.0 / 3)
                    val off = middle - perch.at
                    (off dot off) < ROUNDING_METRES * ROUNDING_METRES
                }
                val average = (sways[first] + sways[first + 1] + sways[first + 2]) / 3.0
                assertEquals(average, perch.sway, ROUNDING_METRES)
            }
        }
    }
}
