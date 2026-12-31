package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private const val STRIP = 3
private const val PATH_OFFSET = 20.0
private const val LEAST_METRES = 4.0
private const val LEAST_WIDE_METRES = 6.0
private const val SIZE = 0.5
private const val JUST = 0.01
private const val SLANT = 0.75

/** Metres sideways per metre along. */
private const val MAIN_PATH_SLANT = 0.1

private val SIDES = listOf(-1, 1)

class SidePathClearingTest {
    /** It runs straight, so distances from it are plain to see. */
    private val straight =
        SidePath(meetsAtDistance = 0.0, meetsAtOffset = PATH_OFFSET, side = 1, joins = false, steepestSlant = 0.0)

    private val world = ScriptedWorld(sidePaths = { straight })

    private val colour = colourOf(0x808080)

    /** On either side of the side path, [metres] from it. [z] is as the thing to be placed measures it. */
    private fun beside(metres: Double, z: Double = STRIP_METRES / 2) =
        SIDES.map { Point(PATH_OFFSET + it * metres, 0.0, z) }

    private fun tree(kind: TreeKind, position: Point) = Tree(kind, Biome.MEADOW, position, SIZE, seed = 0)

    @Test
    fun `clears trees that are too near, wide ones from further off`() {
        val along = STRIP * STRIP_METRES + STRIP_METRES / 2
        fun trees(kind: TreeKind, metres: Double) = beside(metres, along).map { tree(kind, it) }
        for (narrow in listOf(TreeKind.PINE, TreeKind.BIRCH, TreeKind.CACTUS)) {
            val kept = trees(narrow, LEAST_METRES + JUST)
            val all = trees(narrow, LEAST_METRES - JUST) + kept
            assertEquals(kept, world.clearOfSidePath(STRIP, all, LEAST_METRES, LEAST_WIDE_METRES))
        }
        for (wide in listOf(TreeKind.BROADLEAF, TreeKind.ACACIA)) {
            val kept = trees(wide, LEAST_WIDE_METRES + JUST)
            val all = trees(wide, LEAST_WIDE_METRES - JUST) + kept
            assertEquals(kept, world.clearOfSidePath(STRIP, all, LEAST_METRES, LEAST_WIDE_METRES))
        }
    }

    @Test
    fun `clears each kind of ground cover that's too near`() {
        fun cover(metres: Double): GroundCover {
            val feet = beside(metres)
            return GroundCover(
                tufts = feet.map { Tuft(it, SIZE, colour, seed = 0) },
                flowers = feet.map { Flower(it, SIZE, SIZE, colour, colour) },
                rocks = feet.map { Rock(it, SIZE, colour, hasSnowCap = false, seed = 0) },
                shrubs = feet.map { Shrub(it, SIZE, colour, seed = 0) },
                log = FallenLog(feet.first(), toFarEnd = Point(SIZE, 0.0, 0.0)),
            )
        }
        fun cleared(cover: GroundCover) = world.clearOfSidePath(
            STRIP,
            cover,
            leastTuftMetres = LEAST_METRES,
            leastFlowerMetres = LEAST_METRES,
            leastRockMetres = LEAST_METRES,
            leastShrubMetres = LEAST_METRES,
            leastLogMetres = LEAST_METRES,
        )
        assertEquals(NO_GROUND_COVER, cleared(cover(LEAST_METRES - JUST)))
        val justFarEnough = cover(LEAST_METRES + JUST)
        // Rocks and shrubs keep their own size further off besides.
        val farEnoughForRocks = cover(LEAST_METRES + SIZE + JUST)
        assertEquals(
            justFarEnough.copy(rocks = emptyList(), shrubs = emptyList()),
            cleared(justFarEnough),
        )
        assertEquals(farEnoughForRocks, cleared(farEnoughForRocks))
    }

    @Test
    fun `clears mushrooms that are too near`() {
        fun mushrooms(metres: Double) = beside(metres).map { Mushroom(it, SIZE, colour, seed = 0) }
        val kept = mushrooms(LEAST_METRES + JUST)
        val all = mushrooms(LEAST_METRES - JUST) + kept
        assertEquals(kept, world.clearOfSidePath(STRIP, all, LEAST_METRES))
    }

    @Test
    fun `measures from a slanting side path, beside a main path that has moved, far into the walk`() {
        val slanting = straight.copy(steepestSlant = SLANT)
        val moved = ScriptedWorld(pathCentres = { it * MAIN_PATH_SLANT }, sidePaths = { slanting })
        val intoStrip = STRIP_METRES / 2
        val distance = STRIP * STRIP_METRES + intoStrip
        fun feet(metresAcross: Double, z: Double) = SIDES.map {
            val offset = slanting.centreOffset(distance) + it * metresAcross * slanting.sidewaysScale(distance)
            Point(moved.pathCentre(distance) + offset, 0.0, z)
        }

        fun mushrooms(metres: Double) = feet(metres, intoStrip).map { Mushroom(it, SIZE, colour, seed = 0) }
        val keptMushrooms = mushrooms(LEAST_METRES + JUST)
        val allMushrooms = mushrooms(LEAST_METRES - JUST) + keptMushrooms
        assertEquals(keptMushrooms, moved.clearOfSidePath(STRIP, allMushrooms, LEAST_METRES))

        fun tufts(metres: Double) = feet(metres, intoStrip).map { Tuft(it, SIZE, colour, seed = 0) }
        val keptTufts = tufts(LEAST_METRES + JUST)
        val allTufts = NO_GROUND_COVER.copy(tufts = tufts(LEAST_METRES - JUST) + keptTufts)
        assertEquals(keptTufts, moved.clearOfSidePath(STRIP, allTufts, leastTuftMetres = LEAST_METRES).tufts)

        // Unlike the others, trees are placed from the start of the walk.
        fun trees(metres: Double) = feet(metres, distance).map { tree(TreeKind.PINE, it) }
        val keptTrees = trees(LEAST_METRES + JUST)
        val allTrees = trees(LEAST_METRES - JUST) + keptTrees
        assertEquals(keptTrees, moved.clearOfSidePath(STRIP, allTrees, LEAST_METRES, LEAST_WIDE_METRES))
    }

    @Test
    fun `keeps everything in a strip without a side path`() {
        val bare = ScriptedWorld()
        val foot = Point(0.0, 0.0, STRIP * STRIP_METRES)
        val trees = listOf(tree(TreeKind.PINE, foot))
        val cover = NO_GROUND_COVER.copy(tufts = listOf(Tuft(foot, SIZE, colour, seed = 0)))
        val mushrooms = listOf(Mushroom(foot, SIZE, colour, seed = 0))
        assertEquals(trees, bare.clearOfSidePath(STRIP, trees))
        assertEquals(cover, bare.clearOfSidePath(STRIP, cover))
        assertEquals(mushrooms, bare.clearOfSidePath(STRIP, mushrooms))
    }
}
