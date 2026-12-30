package io.github.alexmakessoftware.walkground.world

import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_STARTS_AT_METRES = STRIP * STRIP_METRES
private const val HALF_WAY_INTO_STRIP_METRES = STRIP_METRES / 2

/** So near one end of the strip that a spot turned towards that end is outside it. */
private const val NEAR_THE_START_METRES = 1.0
private const val NEAR_THE_END_METRES = STRIP_METRES - 1

private const val LOWEST_ROLL = 0.0
private const val LOW_ROLL = 0.4
private const val MIDDLE_ROLL = 0.5
private const val HIGH_ROLL = 0.6

// The escape given to planEscapeBehind. It's chosen for easy sums, and needn't match the app's.
//
// The squirrel waits level with its tree. The tree is just far enough from the path to make a triangle 3 parts wide, 4
// deep and 5 long: 3 from the path to the tree, 4 along the path to the walker, and 5 from the walker to the tree.
private const val WALKER_TO_SQUIRREL_METRES = SQUIRREL_LEAVES_WITHIN_METRES
private const val TREE_METRES_FROM_PATH = WALKER_TO_SQUIRREL_METRES * 3 / 4
private const val WALKER_TO_TREE_METRES = WALKER_TO_SQUIRREL_METRES * 5 / 4
private const val SQUIRREL_METRES_FROM_TREE = 4.0
private const val TREE_CLEARANCE_METRES = 0.5
private const val METRES_BEHIND_CLEARANCE = 3 * TREE_CLEARANCE_METRES
private const val METRES_RUN_PAST_REAR = 2.0

private const val STRAIGHT_TOWARDS_PATH_RADIANS = 0.0

/** Far more than any distance here, so it's no limit at all. */
private const val ANY_AMOUNT_METRES = 100.0

/** How far each side of a limit a test looks. */
private const val JUST_METRES = 0.1

/** Near enough to the path for a squirrel, and with room to wait beside it, by the app's own settings. */
private const val SUITABLE_METRES_FROM_PATH = 4.0

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/**
 * A squirrel waits in the open near a tree. When the walker comes near, it escapes: it runs straight for the tree's
 * rear, which is the side the walker can't see, and a little further. The escape is planned when the squirrel's strip,
 * a short length of the walk, is built.
 *
 * Trees are tried in a random order. For each, a few spots are tried at random, and the first that suits is taken. An
 * obstacle is anything solid, trees included, and its clearance is how near its middle the squirrel may run.
 *
 * Positions are measured in metres: x to the left of straight ahead, and z along the walk from the start of the
 * strip.
 */
class SquirrelEscapeTest {
    private val straightPath = ScriptedWorld()
    private val slantingPath = ScriptedWorld(pathCentres = { distance -> distance / 4 })

    /** A tree or a rock, level with the path at [metresIntoStrip]. */
    private fun obstacleBeside(
        world: World,
        metresLeftOfPath: Double,
        metresIntoStrip: Double = HALF_WAY_INTO_STRIP_METRES,
    ): Obstacle {
        val pathCentre = world.pathCentre(STRIP_STARTS_AT_METRES + metresIntoStrip)
        return Obstacle(Point(pathCentre + metresLeftOfPath, 0.0, metresIntoStrip), TREE_CLEARANCE_METRES)
    }

    private val tree = obstacleBeside(straightPath, TREE_METRES_FROM_PATH)

    private fun World.plannedEscape(
        tree: Obstacle,
        others: List<Obstacle> = emptyList(),
        turnTowardsWalkerRadians: Double = STRAIGHT_TOWARDS_PATH_RADIANS,
        leastMetresFromLineOfSight: Double = 0.0,
        mostMetresBackTowardsWalker: Double = ANY_AMOUNT_METRES,
        metresBehindClearance: Double = METRES_BEHIND_CLEARANCE,
        metresRunPastRear: Double = METRES_RUN_PAST_REAR,
    ): SquirrelEscape? = planEscapeBehind(
        tree,
        STRIP,
        solid = listOf(tree) + others,
        turnTowardsWalkerRadians,
        SQUIRREL_METRES_FROM_TREE,
        leastMetresFromLineOfSight,
        mostMetresBackTowardsWalker,
        metresBehindClearance,
        metresRunPastRear,
    )

    private fun metresBetween(one: Point, other: Point) = hypot(other.x - one.x, other.z - one.z)

    private fun walkerWhenItLeaves(world: World, escape: SquirrelEscape): Point {
        val walkerZ = escape.start.z - WALKER_TO_SQUIRREL_METRES
        return Point(world.pathCentre(STRIP_STARTS_AT_METRES + walkerZ), 0.0, walkerZ)
    }

    @Test
    fun `waits on the path's side of the tree, as far from it as it's told to`() {
        for (world in listOf(straightPath, slantingPath)) {
            val onTheLeft = obstacleBeside(world, TREE_METRES_FROM_PATH)
            val onTheRight = obstacleBeside(world, -TREE_METRES_FROM_PATH)
            val fromTheLeft = world.plannedEscape(onTheLeft)!!.start
            val fromTheRight = world.plannedEscape(onTheRight)!!.start
            assertEquals(onTheLeft.position.x - SQUIRREL_METRES_FROM_TREE, fromTheLeft.x, EXACTLY)
            assertEquals(onTheRight.position.x + SQUIRREL_METRES_FROM_TREE, fromTheRight.x, EXACTLY)
            assertEquals(onTheLeft.position.z, fromTheLeft.z, EXACTLY)
            assertEquals(onTheRight.position.z, fromTheRight.z, EXACTLY)
        }
    }

    @Test
    fun `runs to the tree's rear, which is straight behind it as the walker sees it`() {
        for (world in listOf(straightPath, slantingPath)) {
            val tree = obstacleBeside(world, TREE_METRES_FROM_PATH)
            val escape = world.plannedEscape(tree, metresRunPastRear = 0.0)!!
            val walker = walkerWhenItLeaves(world, escape)
            val rear = escape.end
            val treeToRear = metresBetween(tree.position, rear)
            assertEquals(TREE_CLEARANCE_METRES + METRES_BEHIND_CLEARANCE, treeToRear, EXACTLY)
            // Going by way of the tree is no further only if the tree is exactly in between.
            val byWayOfTheTree = metresBetween(walker, tree.position) + treeToRear
            assertEquals(byWayOfTheTree, metresBetween(walker, rear), EXACTLY)
        }
    }

    @Test
    fun `runs a little further, past the rear`() {
        val rear = straightPath.plannedEscape(tree, metresRunPastRear = 0.0)!!.end
        val end = straightPath.plannedEscape(tree, metresRunPastRear = METRES_RUN_PAST_REAR)!!.end
        assertEquals(METRES_RUN_PAST_REAR, metresBetween(rear, end), EXACTLY)
    }

    @Test
    fun `waits nearer the walker when turned towards them, whichever side of the path the tree is on`() {
        val turnDegrees = 30.0
        val towardsWalker = Math.toRadians(turnDegrees)
        val metresNearerWalker = SQUIRREL_METRES_FROM_TREE * sin(towardsWalker)
        for (metresLeftOfPath in listOf(TREE_METRES_FROM_PATH, -TREE_METRES_FROM_PATH)) {
            val tree = obstacleBeside(straightPath, metresLeftOfPath)
            val start = straightPath.plannedEscape(tree, turnTowardsWalkerRadians = towardsWalker)!!.start
            assertEquals(tree.position.z - metresNearerWalker, start.z, EXACTLY)
        }
    }

    @Test
    fun `doesn't wait outside its strip`() {
        val towardsWalker = Math.toRadians(30.0)
        val awayFromWalker = -towardsWalker
        val atStartOfStrip = obstacleBeside(straightPath, TREE_METRES_FROM_PATH, NEAR_THE_START_METRES)
        val atEndOfStrip = obstacleBeside(straightPath, TREE_METRES_FROM_PATH, NEAR_THE_END_METRES)
        assertNull(straightPath.plannedEscape(atStartOfStrip, turnTowardsWalkerRadians = towardsWalker))
        assertNotNull(straightPath.plannedEscape(atStartOfStrip, turnTowardsWalkerRadians = awayFromWalker))
        assertNull(straightPath.plannedEscape(atEndOfStrip, turnTowardsWalkerRadians = awayFromWalker))
        assertNotNull(straightPath.plannedEscape(atEndOfStrip, turnTowardsWalkerRadians = towardsWalker))
    }

    @Test
    fun `waits clearly to one side of the tree, as the walker sees it`() {
        // Seen from above, with the walk going up the page. The dots are the distance wanted.
        //
        //     tree ------ squirrel -------- path
        //        \         .                 |
        //          \     .                   |
        //            \ .                     |
        //              \                     |
        //                \                   |
        //   line of sight  \                 |
        //                    \               |
        //                      \             |
        //                        \           |
        //                          \         |
        //                            \       |
        //                              \     |
        //                                \   |
        //                                  walker
        //
        // Two lines leave the tree: the one across the top, and the line of sight. Go down the line of sight to the
        // walker, and by the end you're as far from the top line as the walker is. Share that out over the length of
        // the line of sight, and you have how far apart the two lines get for each metre you go. Going along the top
        // line instead, you leave the line of sight at the same rate, because the angle between them is the same.
        val metresApartPerMetreAlong = WALKER_TO_SQUIRREL_METRES / WALKER_TO_TREE_METRES
        // The squirrel is SQUIRREL_METRES_FROM_TREE along the top line.
        val metresFromLineOfSight = SQUIRREL_METRES_FROM_TREE * metresApartPerMetreAlong
        fun escapeAtLeast(metres: Double) = straightPath.plannedEscape(tree, leastMetresFromLineOfSight = metres)
        assertNotNull(escapeAtLeast(metresFromLineOfSight - JUST_METRES))
        assertNull(escapeAtLeast(metresFromLineOfSight + JUST_METRES))
    }

    @Test
    fun `doesn't run far back towards the walker to reach the tree`() {
        val turnDegrees = 30.0
        val awayFromWalker = -Math.toRadians(turnDegrees)
        val metresBackToTree = SQUIRREL_METRES_FROM_TREE * sin(Math.toRadians(turnDegrees))
        fun escapeGoingBackAtMost(metres: Double) =
            straightPath.plannedEscape(
                tree,
                turnTowardsWalkerRadians = awayFromWalker,
                mostMetresBackTowardsWalker = metres,
            )
        assertNotNull(escapeGoingBackAtMost(metresBackToTree + JUST_METRES))
        assertNull(escapeGoingBackAtMost(metresBackToTree - JUST_METRES))
    }

    @Test
    fun `runs through nothing solid, but may pass beside it, leave it behind or stop short of it`() {
        val clearanceMetres = 1.0
        val outOfReachMetres = 2 * clearanceMetres
        val escape = straightPath.plannedEscape(tree)!!
        val halfWay = (escape.start + escape.end) * 0.5
        val outOfReachAlongRun = (escape.end - escape.start).normalised() * outOfReachMetres
        fun planWithObstacleAt(position: Point) =
            straightPath.plannedEscape(tree, others = listOf(Obstacle(position, clearanceMetres)))
        assertNull("in the way", planWithObstacleAt(halfWay))
        assertNotNull("beside the run", planWithObstacleAt(halfWay - Point(0.0, 0.0, outOfReachMetres)))
        assertNotNull("behind the squirrel", planWithObstacleAt(escape.start - outOfReachAlongRun))
        assertNotNull("beyond the end of the run", planWithObstacleAt(escape.end + outOfReachAlongRun))
    }

    @Test
    fun `doesn't run through the tree it's hiding behind`() {
        // The rear is so close behind the trunk that a straight run there would brush it.
        assertNull(straightPath.plannedEscape(tree, metresBehindClearance = 0.0))
    }

    @Test
    fun `waits nearer the tree or further off, and to either side of it, depending on the rolls`() {
        val tree = obstacleBeside(straightPath, SUITABLE_METRES_FROM_PATH)
        fun startFor(roll: Double) =
            straightPath.planSquirrelEscape(STRIP, listOf(tree), emptyList(), FixedRandomiser(roll))!!.start
        val low = startFor(LOW_ROLL)
        val high = startFor(HIGH_ROLL)
        assertTrue(metresBetween(low, tree.position) < metresBetween(high, tree.position))
        assertTrue("further along the walk than the tree", low.z > tree.position.z)
        assertTrue("nearer the walker than the tree", high.z < tree.position.z)
    }

    @Test
    fun `hides only behind trees near the path`() {
        val furthestMetres = 5.0
        fun escapeBehindTreeAt(metresToTheLeft: Double) = slantingPath.planSquirrelEscape(
            STRIP,
            trees = listOf(obstacleBeside(slantingPath, metresToTheLeft)),
            otherObstacles = emptyList(),
            FixedRandomiser(MIDDLE_ROLL),
            furthestTreeFromPathMetres = furthestMetres,
        )
        for (side in listOf(-1, 1)) {
            assertNotNull(escapeBehindTreeAt(side * (furthestMetres - JUST_METRES)))
            assertNull(escapeBehindTreeAt(side * (furthestMetres + JUST_METRES)))
        }
    }

    @Test
    fun `has nowhere to go without a tree, even if there's a rock`() {
        val rock = obstacleBeside(straightPath, SUITABLE_METRES_FROM_PATH)
        val escape =
            straightPath.planSquirrelEscape(STRIP, trees = emptyList(), listOf(rock), FixedRandomiser(MIDDLE_ROLL))
        assertNull(escape)
    }

    @Test
    fun `hides behind another tree when that one is in the way of the first`() {
        val further = obstacleBeside(straightPath, SUITABLE_METRES_FROM_PATH)
        fun escapeAmong(trees: List<Obstacle>) =
            straightPath.planSquirrelEscape(STRIP, trees, otherObstacles = emptyList(), FixedRandomiser(MIDDLE_ROLL))!!
        val unblocked = escapeAmong(listOf(further))
        val halfWay = (unblocked.start + unblocked.end) * 0.5
        val treeInTheWay = Obstacle(halfWay, TREE_CLEARANCE_METRES)
        // Which tree is tried first depends on the order they're given in.
        for (trees in listOf(listOf(further, treeInTheWay), listOf(treeInTheWay, further))) {
            assertEquals(treeInTheWay.position, escapeAmong(trees).tree)
        }
    }

    @Test
    fun `tries another spot when the first is no good`() {
        // Low rolls put the spot further along the walk than the tree, which here is past the end of the strip.
        val atEndOfStrip = obstacleBeside(straightPath, SUITABLE_METRES_FROM_PATH, NEAR_THE_END_METRES)
        fun escapeWith(random: Randomiser) =
            straightPath.planSquirrelEscape(STRIP, listOf(atEndOfStrip), emptyList(), random)
        assertNull(escapeWith(FixedRandomiser(LOWEST_ROLL)))
        assertNotNull(escapeWith(RisingRandomiser()))
    }
}
