package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// The run given to planDashFrom. It's chosen for easy sums, and needn't match a real animal's.
private const val STRIP = 0
private const val WAITS_AT_METRES_ALONG = 8.0
private const val WAITS_METRES_FROM_PATH = 1.0
private const val METRES_PER_SECOND = 4.0
private const val STRAIGHT_AHEAD_RADIANS = 0.0
private const val TURN_DEGREES = 30.0
private val METRES_SIDEWAYS_PER_METRE_RUN = sin(Math.toRadians(TURN_DEGREES))

private const val LOOKS_FOR_TREES_METRES = 12.0
private const val TREE_CLEARANCE_METRES = 1.0
private const val PART_WAY_METRES = LOOKS_FOR_TREES_METRES / 2
private const val BEYOND_WHERE_IT_LOOKS_METRES = LOOKS_FOR_TREES_METRES + 2 * TREE_CLEARANCE_METRES

private const val ZIGZAG_DEGREES = 20.0
private val MIDDLING_ZIGS = listOf(Zig(strength = 0.5, length = 0.5))

/** Long enough to be at a full run, and facing the way it's going. */
private const val WELL_UNDER_WAY_SECONDS = 2.0
private const val SECONDS_BETWEEN_CHECKS = 0.05

private const val LOWEST_ROLL = 0.0
private const val MIDDLE_ROLL = 0.5
private const val HIGHEST_ROLL = 0.999

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/** An animal eases into its run, so it's a hair behind where a sum says it should be. */
private const val WITHIN_A_MILLIMETRE = 0.001

/** The way is made of short steps, and the animal cuts the corner between them. */
private const val CORNER_CUT_METRES = 0.02

/**
 * A dash is the run that a rabbit or lizard makes. It waits beside the path, and when the walker comes close, it runs
 * across the path and away. The whole run is planned before the animal sets off, so that it can steer round trees.
 *
 * The world is built in strips, each a short length of the walk. An animal's position is measured in metres: x to the
 * left of straight ahead, y upwards, and z along the walk from the start of its strip.
 */
class DashTest {
    private fun World.planRun(
        waitsAtOffset: Double = WAITS_METRES_FROM_PATH,
        facing: Double = STRAIGHT_AHEAD_RADIANS,
        zigzagDegrees: Double = 0.0,
        ownTrees: List<Tree> = emptyList(),
    ) = planDashFrom(
        STRIP,
        Detail.LOW,
        ownTrees,
        WAITS_AT_METRES_ALONG,
        waitsAtOffset,
        facing,
        TURN_DEGREES,
        METRES_PER_SECOND,
        zigzagDegrees,
        MIDDLING_ZIGS,
        clearOfTreesMetres = LOOKS_FOR_TREES_METRES,
        clearanceOf = { TREE_CLEARANCE_METRES },
    )

    private fun Dash.locationAlongRun(metresRun: Double) = poseAt(secondsToRun(metresRun, METRES_PER_SECOND)).footing.at

    private fun Dash.locationsAlongRun() =
        generateSequence(0.0) { it + SECONDS_BETWEEN_CHECKS }
            .takeWhile { it < GONE_AFTER_SECONDS }
            .map { poseAt(it).footing.at }
            .toList()

    private fun metresBetween(one: Point, other: Point) = hypot(one.x - other.x, one.z - other.z)

    private fun treeAt(location: Point, size: Double = 1.0) =
        Tree(TreeKind.BIRCH, Biome.BIRCH_WOOD, location, size, seed = 0)

    private fun assertRunsTheSameWay(expected: Dash, actual: Dash) =
        assertEquals(expected.locationsAlongRun(), actual.locationsAlongRun())

    private fun assertKeepsClearOf(tree: Tree, run: Dash) {
        val nearest = run.locationsAlongRun().minOf { metresBetween(it, tree.position) }
        assertTrue("came within $nearest m", nearest >= TREE_CLEARANCE_METRES - CORNER_CUT_METRES)
    }

    @Test
    fun `waits still where it's put, facing the way it's told to`() {
        val facingBackwards = TURN_RADIANS / 2
        val pose = ScriptedWorld().planRun(facing = facingBackwards).poseAt(secondsSinceLeaving = null)
        assertEquals(WAITS_METRES_FROM_PATH, pose.footing.at.x, EXACTLY)
        assertEquals(WAITS_AT_METRES_ALONG, pose.footing.at.z, EXACTLY)
        assertEquals(facingBackwards, pose.heading, EXACTLY)
        assertEquals(0.0, pose.running, EXACTLY)
        assertEquals(0.0, pose.metresRun, EXACTLY)
    }

    @Test
    fun `stays on the ground, and square to it, as it runs up a hill`() {
        val metresUpPerMetre = 0.25
        val hill = ScriptedWorld(pathHeights = { distance -> metresUpPerMetre * distance })
        val footing = hill.planRun().poseAt(WELL_UNDER_WAY_SECONDS).footing
        assertEquals(metresUpPerMetre * footing.at.z, footing.at.y, EXACTLY)
        val alongTheSlope = Point(0.0, metresUpPerMetre, 1.0)
        assertEquals(0.0, footing.groundUp dot alongTheSlope, EXACTLY)
        assertTrue(footing.groundUp.y > 0)
    }

    @Test
    fun `runs ahead and across the path, from either side`() {
        val metresRun = 10.0
        val metresAcross = metresRun * METRES_SIDEWAYS_PER_METRE_RUN
        val fromTheLeft = ScriptedWorld().planRun(waitsAtOffset = WAITS_METRES_FROM_PATH).locationAlongRun(metresRun)
        val fromTheRight = ScriptedWorld().planRun(waitsAtOffset = -WAITS_METRES_FROM_PATH).locationAlongRun(metresRun)
        assertEquals(WAITS_METRES_FROM_PATH - metresAcross, fromTheLeft.x, WITHIN_A_MILLIMETRE)
        assertEquals(-WAITS_METRES_FROM_PATH + metresAcross, fromTheRight.x, WITHIN_A_MILLIMETRE)
        assertTrue(fromTheLeft.z > WAITS_AT_METRES_ALONG)
        assertTrue(fromTheRight.z > WAITS_AT_METRES_ALONG)
    }

    @Test
    fun `turns from the way the path goes, not from straight ahead`() {
        // The path heads left by as much as an animal on its left turns right, so the two cancel out.
        val metresLeftPerMetreAhead = tan(Math.toRadians(TURN_DEGREES))
        val pathHeadingLeft = ScriptedWorld(pathCentres = { distance -> metresLeftPerMetreAhead * distance })
        val run = pathHeadingLeft.planRun(waitsAtOffset = WAITS_METRES_FROM_PATH)
        assertEquals(run.poseAt(null).footing.at.x, run.poseAt(WELL_UNDER_WAY_SECONDS).footing.at.x, EXACTLY)
    }

    @Test
    fun `gathers itself, then runs at its full speed until it's gone`() {
        val run = ScriptedWorld().planRun()
        val firstSecond = metresBetween(run.poseAt(0.0).footing.at, run.poseAt(1.0).footing.at)
        val lastSecond = metresBetween(
            run.poseAt(GONE_AFTER_SECONDS - 1).footing.at,
            run.poseAt(GONE_AFTER_SECONDS).footing.at,
        )
        assertTrue("$firstSecond m in the first second", firstSecond < METRES_PER_SECOND)
        assertEquals(METRES_PER_SECOND, lastSecond, EXACTLY)
        assertEquals(1.0, run.poseAt(WELL_UNDER_WAY_SECONDS).running, EXACTLY)
    }

    @Test
    fun `turns from the way it waited to face where it's going`() {
        val facingLeft = TURN_RADIANS / 4
        val run = ScriptedWorld().planRun(waitsAtOffset = -WAITS_METRES_FROM_PATH, facing = facingLeft)
        assertEquals(facingLeft, run.poseAt(0.0).heading, EXACTLY)
        assertEquals(Math.toRadians(TURN_DEGREES), run.poseAt(WELL_UNDER_WAY_SECONDS).heading, EXACTLY)
    }

    @Test
    fun `starts a new stride each time it has covered the length of one`() {
        val stridesPerSecond = 2.0
        val metresPerStride = METRES_PER_SECOND / stridesPerSecond
        val wholeStrides = 10
        val shareOfTheNext = 0.25
        val metresRun = (wholeStrides + shareOfTheNext) * metresPerStride
        assertEquals(shareOfTheNext, ScriptedWorld().planRun().stridePhase(metresRun, stridesPerSecond), EXACTLY)
    }

    @Test
    fun `steers round a tree in its own strip`() {
        val runWithNoTrees = ScriptedWorld().planRun()
        val treeInTheWay = treeAt(runWithNoTrees.locationAlongRun(PART_WAY_METRES))
        val runWithTheTree = ScriptedWorld().planRun(ownTrees = listOf(treeInTheWay))
        assertKeepsClearOf(treeInTheWay, runWithTheTree)
    }

    @Test
    fun `steers round a tree in the next strip`() {
        val runWithNoTrees = ScriptedWorld().planRun()
        val treeInTheWay = treeAt(runWithNoTrees.locationAlongRun(LOOKS_FOR_TREES_METRES))
        val runWithTheTree = ScriptedWorld(trees = listOf(treeInTheWay)).planRun()
        assertEquals(STRIP + 1, stripAt(treeInTheWay.position.z))
        assertKeepsClearOf(treeInTheWay, runWithTheTree)
    }

    @Test
    fun `takes no notice of a tree further on than it looks`() {
        val runWithNoTrees = ScriptedWorld().planRun()
        val treeFurtherOn = treeAt(runWithNoTrees.locationAlongRun(BEYOND_WHERE_IT_LOOKS_METRES))
        val runWithTheTree = ScriptedWorld(trees = listOf(treeFurtherOn)).planRun()
        assertRunsTheSameWay(runWithNoTrees, runWithTheTree)
    }

    @Test
    fun `runs its usual way when trees block every way`() {
        // This is so rare that running through a tree was judged not worth preventing.
        val runWithNoTrees = ScriptedWorld().planRun()
        val treeWhereItWaits = treeAt(runWithNoTrees.poseAt(null).footing.at)
        val runWithTheTree = ScriptedWorld().planRun(ownTrees = listOf(treeWhereItWaits))
        assertRunsTheSameWay(runWithNoTrees, runWithTheTree)
    }

    @Test
    fun `keeps further from a bigger tree, and always clear of its trunk`() {
        val somewhere = Point(0.0, 0.0, 0.0)
        val small = treeAt(somewhere, size = 1.0)
        val big = treeAt(somewhere, size = 2.0)
        assertTrue(trunkClearance(big) > trunkClearance(small))
        for (kind in TreeKind.entries) {
            val tree = big.copy(kind = kind)
            assertTrue("$kind", trunkClearance(tree) > tree.trunkRadius)
        }
    }

    @Test
    fun `swerves to both sides of its way when it zigzags, and to neither when it doesn't`() {
        val usualHeading = -Math.toRadians(TURN_DEGREES)
        fun swervesOf(run: Dash) =
            generateSequence(WELL_UNDER_WAY_SECONDS) { it + SECONDS_BETWEEN_CHECKS }
                .takeWhile { it < GONE_AFTER_SECONDS }
                .map { run.poseAt(it).heading - usualHeading }
                .toList()
        val straight = swervesOf(ScriptedWorld().planRun(zigzagDegrees = 0.0))
        val zigzag = swervesOf(ScriptedWorld().planRun(zigzagDegrees = ZIGZAG_DEGREES))
        val mostSwerve = Math.toRadians(ZIGZAG_DEGREES)
        assertTrue(straight.all { abs(it) < EXACTLY })
        assertTrue("${zigzag.min()}", zigzag.min() < -mostSwerve / 2)
        assertTrue("${zigzag.max()}", zigzag.max() > mostSwerve / 2)
        assertTrue(zigzag.all { abs(it) <= mostSwerve })
    }

    @Test
    fun `crosses the path without coming nearer the walker, whatever the rolls`() {
        for (roll in listOf(LOWEST_ROLL, MIDDLE_ROLL, HIGHEST_ROLL)) {
            val run = ScriptedWorld().planDashAcrossPath(
                STRIP,
                Detail.LOW,
                ownTrees = emptyList(),
                FixedRandomiser(roll),
                METRES_PER_SECOND,
                ZIGZAG_DEGREES,
            )
            val locations = run.locationsAlongRun()
            val start = locations.first()
            val walker = Point(0.0, 0.0, start.z - STARTLE_PROXIMITY_METERS)
            val metresAway = locations.map { metresBetween(it, walker) }
            assertTrue("roll $roll", locations.last().x * start.x < 0)
            assertTrue("roll $roll", metresAway.all { it >= metresAway.first() })
        }
    }

    @Test
    fun `starts on either side of the path, anywhere in its strip, depending on the rolls`() {
        fun startFor(roll: Double) = ScriptedWorld().planDashAcrossPath(
            STRIP, Detail.LOW, ownTrees = emptyList(), FixedRandomiser(roll), METRES_PER_SECOND, ZIGZAG_DEGREES,
        ).poseAt(null).footing.at
        val lowest = startFor(LOWEST_ROLL)
        val highest = startFor(HIGHEST_ROLL)
        assertTrue(lowest.x < 0 && highest.x > 0)
        assertEquals(LOWEST_ROLL * STRIP_METRES, lowest.z, EXACTLY)
        assertEquals(HIGHEST_ROLL * STRIP_METRES, highest.z, EXACTLY)
    }

    @Test
    fun `follows a route it's given, corner and all, to the end`() {
        val start = Point(0.0, 0.0, 0.0)
        val corner = Point(0.0, 0.0, 6.0)
        val end = Point(4.0, 0.0, 6.0)
        val metresToTheCorner = metresBetween(start, corner)
        val metresToTheEnd = metresToTheCorner + metresBetween(corner, end)
        val run = ScriptedWorld().planDashAlong(
            listOf(start, corner, end), STRIP, STRAIGHT_AHEAD_RADIANS, METRES_PER_SECOND,
        )
        assertEquals(0.0, metresBetween(corner, run.locationAlongRun(metresToTheCorner)), WITHIN_A_MILLIMETRE)
        assertEquals(0.0, metresBetween(end, run.locationAlongRun(metresToTheEnd)), WITHIN_A_MILLIMETRE)
    }
}
