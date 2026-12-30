package io.github.alexmakessoftware.walkground.world

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_STARTS_AT_METRES = STRIP * STRIP_METRES

private const val LOWEST_ROLL = 0.0
private const val MIDDLE_ROLL = 0.5
private const val HIGHEST_ROLL = 0.999

private const val LOG_METRES_FROM_PATH = 2.0
private const val LOG_HEIGHT_METRES = 0.5
private const val LOG_METRES_INTO_STRIP = 8.0

// The flight given to a bird made by hand. It's chosen for easy sums, and needn't match the app's.
private const val METRES_PER_SECOND = 4.0
private const val WINGBEATS_PER_SECOND = 3
private val CLIMB_RADIANS = Math.toRadians(30.0)
private val FLIGHT_HEADING_RADIANS = Math.toRadians(40.0)
private const val STRAIGHT_AHEAD_RADIANS = 0.0
private val SOMEWHERE_OFF_THE_GROUND = Point(x = 1.0, y = 2.0, z = 3.0)

/** Long enough to be at full speed, and facing the way it's going. */
private const val WELL_UNDER_WAY_SECONDS = 5.0

private const val FURTHEST_TRUNK_METRES = 7.0
private const val NEAR_TRUNK_METRES = 4.0
private const val TREE_METRES_INTO_STRIP = 8.0
private const val ALWAYS_A_TREE = 1.0
private const val PERCH_SWAY = 0.6
private const val SWAY_FADES_SECONDS = 0.5

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/** A bird eases up to its full speed, and never quite reaches it. */
private const val ALMOST_EXACTLY = 0.001

/**
 * A bird waits near the path: in a tree if there's a suitable one and the roll says so, otherwise on the strip's fallen
 * log if it has one, and otherwise on the ground. When the walker comes near, it flies off across the path and away.
 * The whole flight is settled before it leaves.
 *
 * A tree is suitable if it isn't a cactus, its trunk is near the path, and it has at least one perch, which is a place
 * on it where a bird can sit. A perch's sway is how much its leaves move in the wind.
 *
 * The world is built in strips, each a short length of the walk, and has a biome, which is a kind of landscape. A
 * bird's position is measured in metres: x to the left of straight ahead, y upwards, and z along the walk from the
 * start of its strip. A heading is an angle to the left of straight ahead.
 *
 * A bird's place, looks and flight are rolled at random when its strip is built. A roll is a number from 0 up to 1.
 * These tests supply it, and it's the same for everything about that bird.
 */
class BirdTest {
    private val straightPath = ScriptedWorld()

    private fun World.birdOnTheGround(roll: Double) =
        createBird(STRIP, emptyList(), emptyMap(), NO_GROUND_COVER, FixedRandomiser(roll))

    private fun World.birdOn(log: FallenLog, roll: Double = MIDDLE_ROLL) =
        createBird(STRIP, emptyList(), emptyMap(), NO_GROUND_COVER.copy(log = log), FixedRandomiser(roll))

    private fun treeAt(metresLeft: Double, kind: TreeKind = TreeKind.BROADLEAF): Tree {
        val foot = Point(metresLeft, 0.0, STRIP_STARTS_AT_METRES + TREE_METRES_INTO_STRIP)
        return Tree(kind, Biome.WOODLAND, foot, size = 1.0, seed = 0)
    }

    private fun perchAt(height: Double, x: Double = NEAR_TRUNK_METRES) =
        TreePerch(Point(x, height, TREE_METRES_INTO_STRIP), PERCH_SWAY)

    private fun World.birdAmong(
        perches: Map<Tree, List<TreePerch>>,
        roll: Double = LOWEST_ROLL,
        treeChance: Double = ALWAYS_A_TREE,
    ) = createBird(STRIP, perches.keys.toList(), perches, NO_GROUND_COVER, FixedRandomiser(roll), treeChance)

    private fun birdInATree() = straightPath.birdAmong(mapOf(treeAt(NEAR_TRUNK_METRES) to listOf(perchAt(3.0))))

    /** So short that a bird can only be in one place on it. */
    private fun stumpAt(x: Double) = FallenLog(
        topMiddle = Point(x, LOG_HEIGHT_METRES, LOG_METRES_INTO_STRIP),
        toFarEnd = Point(0.0, 0.0, 0.0),
    )

    private fun birdMadeByHand(
        facing: Double = STRAIGHT_AHEAD_RADIANS,
        flightHeading: Double = FLIGHT_HEADING_RADIANS,
    ) = Bird(
        waitsAt = SOMEWHERE_OFF_THE_GROUND,
        facing,
        Plumage.ROBIN,
        flightHeading,
        CLIMB_RADIANS,
        METRES_PER_SECOND,
        WINGBEATS_PER_SECOND,
    )

    private fun Bird.poseAfter(secondsSinceLeaving: Double?): BirdPose {
        // The walk has been going on for a while, so its time can't be mixed up with the time since the bird left.
        val walkHasLastedSeconds = 500.0
        val eye = Point(0.0, 0.0, 0.0)
        return poseAt(AnimalMoment(walkHasLastedSeconds, metresUntilItLeaves = 0.0, secondsSinceLeaving, eye))
    }

    private fun Bird.perchedPose() = poseAfter(secondsSinceLeaving = null)

    /** How a bird moves in one second at full speed. A heading is 0 straight ahead, and a climb is 0 on the level. */
    private class Flight(val metres: Double, val headingRadians: Double, val climbRadians: Double)

    private fun oneSecondOfFlight(bird: Bird): Flight {
        val before = bird.poseAfter(WELL_UNDER_WAY_SECONDS).at
        val after = bird.poseAfter(WELL_UNDER_WAY_SECONDS + 1).at
        val metresAlong = metresOverGround(before, after)
        val metresUp = after.y - before.y
        return Flight(
            metres = hypot(metresAlong, metresUp),
            headingRadians = atan2(after.x - before.x, after.z - before.z),
            climbRadians = atan2(metresUp, metresAlong),
        )
    }

    private fun metresOverGround(one: Point, other: Point) = hypot(other.x - one.x, other.z - one.z)

    @Test
    fun `is the same bird every time for the same rolls`() {
        val bird = straightPath.birdOnTheGround(MIDDLE_ROLL)
        val again = straightPath.birdOnTheGround(MIDDLE_ROLL)
        assertEquals(bird.plumage, again.plumage)
        assertEquals(bird.perchedPose(), again.perchedPose())
        assertEquals(bird.poseAfter(WELL_UNDER_WAY_SECONDS), again.poseAfter(WELL_UNDER_WAY_SECONDS))
    }

    @Test
    fun `waits on top of the log, anywhere along it but the very ends`() {
        // The far end is to the left of the middle, a little higher, and nearer the walker.
        val toFarEnd = Point(x = 1.2, y = 0.3, z = -1.6)
        val topMiddle = Point(x = LOG_METRES_FROM_PATH, y = LOG_HEIGHT_METRES, z = LOG_METRES_INTO_STRIP)
        val log = FallenLog(topMiddle, toFarEnd)
        val towardsNearEnd = straightPath.birdOn(log, LOWEST_ROLL).waitsAt
        val towardsFarEnd = straightPath.birdOn(log, HIGHEST_ROLL).waitsAt
        assertEquals(topMiddle, straightPath.birdOn(log, MIDDLE_ROLL).waitsAt)
        assertIsStraightBetween(topMiddle - toFarEnd, topMiddle, towardsNearEnd)
        assertIsStraightBetween(topMiddle, topMiddle + toFarEnd, towardsFarEnd)
    }

    private fun assertIsStraightBetween(oneEnd: Point, otherEnd: Point, point: Point) {
        fun metresBetween(one: Point, other: Point) = sqrt((one - other) dot (one - other))
        val byWayOfThePoint = metresBetween(oneEnd, point) + metresBetween(point, otherEnd)
        assertEquals("no further by way of it", metresBetween(oneEnd, otherEnd), byWayOfThePoint, EXACTLY)
        assertTrue("not at either end", point != oneEnd && point != otherEnd)
    }

    @Test
    fun `waits beside the path when there's no log, on either side and anywhere in the strip`() {
        val metresLeftPerMetreAhead = 0.5
        val world = ScriptedWorld(pathCentres = { distance -> metresLeftPerMetreAhead * distance })
        fun metresToTheLeftOfPath(perch: Point) = perch.x - world.pathCentre(STRIP_STARTS_AT_METRES + perch.z)
        val lowest = world.birdOnTheGround(LOWEST_ROLL).waitsAt
        val highest = world.birdOnTheGround(HIGHEST_ROLL).waitsAt
        assertEquals(LOWEST_ROLL * STRIP_METRES, lowest.z, EXACTLY)
        assertEquals(HIGHEST_ROLL * STRIP_METRES, highest.z, EXACTLY)
        val metresRightWhenLowest = -metresToTheLeftOfPath(lowest)
        val metresLeftWhenHighest = metresToTheLeftOfPath(highest)
        assertTrue("$metresRightWhenLowest m to the right", metresRightWhenLowest > 0)
        assertTrue("some are further out", metresLeftWhenHighest > metresRightWhenLowest + EXACTLY)
    }

    @Test
    fun `stands on the ground as it's drawn, in flat faces, so its feet meet it`() {
        // The flat faces cut across the bottom of a dip, so the ground is drawn higher than it really is there.
        val dip = ScriptedWorld(pathHeights = { distance ->
            val fromBottom = distance - STRIP_STARTS_AT_METRES
            fromBottom * fromBottom
        })
        val perch = dip.birdOnTheGround(MIDDLE_ROLL).waitsAt
        val distance = STRIP_STARTS_AT_METRES + perch.z
        val heightAsDrawn = dip.drawnGroundHeight(perch.x, distance)
        assertNotEquals(dip.pathHeight(distance), heightAsDrawn, ALMOST_EXACTLY)
        assertEquals(heightAsDrawn, perch.y, EXACTLY)
    }

    @Test
    fun `is any of the kinds of bird, depending on the roll`() {
        val howManyKinds = Plumage.entries.size
        val evenlySpreadRolls = List(howManyKinds) { (it + 0.5) / howManyKinds }
        val kinds = evenlySpreadRolls.map { straightPath.birdOnTheGround(it).plumage }
        assertEquals(Plumage.entries.toSet(), kinds.toSet())
    }

    @Test
    fun `faces a quarter turn further round for a roll that's a quarter higher`() {
        val quarterTurnRadians = TURN_RADIANS / 4
        val facing = straightPath.birdOnTheGround(MIDDLE_ROLL).perchedPose().heading
        val facingFurtherRound = straightPath.birdOnTheGround(MIDDLE_ROLL + 0.25).perchedPose().heading
        assertEquals(facing + quarterTurnRadians, facingFurtherRound, EXACTLY)
    }

    @Test
    fun `leaves before the walker reaches it, and flies across the path and away, from either side`() {
        for (startsAtX in listOf(-LOG_METRES_FROM_PATH, LOG_METRES_FROM_PATH)) {
            val bird = straightPath.birdOn(stumpAt(startsAtX))
            val walker = Point(0.0, 0.0, bird.waitsAt.z - bird.leavesWithin)
            val oneSecondLater = bird.poseAfter(1.0).at
            val wellUnderWay = bird.poseAfter(WELL_UNDER_WAY_SECONDS).at
            assertTrue("leaves before the walker reaches it", bird.leavesWithin > 0)
            assertTrue("away", metresOverGround(walker, oneSecondLater) > metresOverGround(walker, bird.waitsAt))
            assertTrue("on the other side of the path", wellUnderWay.x * startsAtX < 0)
        }
    }

    @Test
    fun `climbs and turns more for a higher roll, but never steeply`() {
        val log = stumpAt(-LOG_METRES_FROM_PATH)
        val low = oneSecondOfFlight(straightPath.birdOn(log, LOWEST_ROLL))
        val high = oneSecondOfFlight(straightPath.birdOn(log, HIGHEST_ROLL))
        val steepRadians = Math.toRadians(45.0)
        assertTrue("climbs", low.climbRadians > 0)
        assertTrue("climbs more", high.climbRadians > low.climbRadians)
        assertTrue("not steeply", high.climbRadians < steepRadians)
        assertTrue("turns more", high.headingRadians > low.headingRadians)
    }

    @Test
    fun `turns from the way the path goes, not from straight ahead`() {
        val bendRadians = Math.toRadians(20.0)
        val metresLeftPerMetreAhead = tan(bendRadians)
        val pathThatBends = ScriptedWorld(
            pathCentres = { distance -> metresLeftPerMetreAhead * max(0.0, distance - STRIP_STARTS_AT_METRES) },
        )
        fun flightHeadingIn(world: World, metresLeftOfPath: Double): Double {
            val pathAtLog = world.pathCentre(STRIP_STARTS_AT_METRES + LOG_METRES_INTO_STRIP)
            val bird = world.birdOn(stumpAt(pathAtLog + metresLeftOfPath))
            return oneSecondOfFlight(bird).headingRadians
        }
        for (metresLeftOfPath in listOf(-LOG_METRES_FROM_PATH, LOG_METRES_FROM_PATH)) {
            val headingOnStraightPath = flightHeadingIn(straightPath, metresLeftOfPath)
            val headingOnBend = flightHeadingIn(pathThatBends, metresLeftOfPath)
            assertEquals(headingOnStraightPath + bendRadians, headingOnBend, EXACTLY)
        }
    }

    @Test
    fun `goes in a tree for half of the rolls, when there's a suitable one`() {
        val perches = mapOf(treeAt(NEAR_TRUNK_METRES) to listOf(perchAt(3.0)))
        val rolls = 10
        val inTrees = List(rolls) { (it + 0.5) / rolls }.count {
            val random = FixedRandomiser(it)
            val bird = straightPath.createBird(STRIP, perches.keys.toList(), perches, NO_GROUND_COVER, random)
            bird.perchKind == PerchKind.TREE
        }
        assertEquals(rolls / 2, inTrees)
    }

    @Test
    fun `sits on the perch in a tree, on either side of the path`() {
        for (side in listOf(-1, 1)) {
            val perch = perchAt(3.0, side * NEAR_TRUNK_METRES)
            val bird = straightPath.birdAmong(mapOf(treeAt(side * NEAR_TRUNK_METRES) to listOf(perch)))
            assertEquals(PerchKind.TREE, bird.perchKind)
            assertEquals(perch.at, bird.waitsAt)
            assertTrue("flies across", bird.poseAfter(WELL_UNDER_WAY_SECONDS).at.x * side < 0)
        }
    }

    @Test
    fun `waits low when no tree is suitable`() {
        val perches = listOf(perchAt(3.0))
        val justTooFar = FURTHEST_TRUNK_METRES + 0.1
        val unsuitable = mapOf(
            "no trees" to emptyMap(),
            "only cacti" to mapOf(treeAt(NEAR_TRUNK_METRES, TreeKind.CACTUS) to perches),
            "only trunks too far out" to mapOf(treeAt(justTooFar) to perches, treeAt(-justTooFar) to perches),
            "only trees with no perches" to mapOf(treeAt(NEAR_TRUNK_METRES) to emptyList()),
        )
        for ((why, trees) in unsuitable) {
            assertEquals(why, PerchKind.LOW, straightPath.birdAmong(trees).perchKind)
        }
    }

    @Test
    fun `measures how far out a trunk is from where the path is beside that tree`() {
        val metresLeftPerMetreAhead = 0.5
        val world = ScriptedWorld(
            pathCentres = { distance -> metresLeftPerMetreAhead * (distance - STRIP_STARTS_AT_METRES) },
        )
        val pathAtTree = metresLeftPerMetreAhead * TREE_METRES_INTO_STRIP
        fun kindBy(metresLeftOfPath: Double) =
            world.birdAmong(mapOf(treeAt(pathAtTree + metresLeftOfPath) to listOf(perchAt(3.0)))).perchKind
        assertEquals(PerchKind.TREE, kindBy(FURTHEST_TRUNK_METRES - 0.1))
        assertEquals(PerchKind.LOW, kindBy(FURTHEST_TRUNK_METRES + 0.1))
    }

    @Test
    fun `can pick any suitable tree`() {
        val first = perchAt(3.0)
        val second = perchAt(4.0, -NEAR_TRUNK_METRES)
        val trees = mapOf(treeAt(NEAR_TRUNK_METRES) to listOf(first), treeAt(-NEAR_TRUNK_METRES) to listOf(second))
        val picked = listOf(0.25, 0.75).map { straightPath.birdAmong(trees, it).waitsAt }
        assertEquals(listOf(first.at, second.at), picked)
    }

    @Test
    fun `can pick any perch in a tree`() {
        val perches = listOf(perchAt(3.0), perchAt(4.0))
        val trees = mapOf(treeAt(NEAR_TRUNK_METRES) to perches)
        val picked = listOf(0.25, 0.75).map { straightPath.birdAmong(trees, it).waitsAt }
        assertEquals(perches.map { it.at }, picked)
    }

    @Test
    fun `climbs less steeply from a tree than from the ground`() {
        val fromTree = oneSecondOfFlight(birdInATree()).climbRadians
        val fromGround = oneSecondOfFlight(straightPath.birdOnTheGround(LOWEST_ROLL)).climbRadians
        assertTrue("$fromTree from a tree, $fromGround from the ground", fromTree < fromGround)
        assertTrue("still climbs", fromTree > 0)
    }

    @Test
    fun `sways with its perch until it's under way`() {
        val bird = birdInATree()
        assertEquals(PERCH_SWAY, bird.perchedPose().sway, EXACTLY)
        assertEquals(PERCH_SWAY, bird.poseAfter(secondsSinceLeaving = 0.0).sway, EXACTLY)
        assertEquals(PERCH_SWAY / 2, bird.poseAfter(SWAY_FADES_SECONDS / 2).sway, EXACTLY)
        assertEquals(0.0, bird.poseAfter(SWAY_FADES_SECONDS).sway, EXACTLY)
    }

    @Test
    fun `waits with folded wings, and takes off from exactly how it was`() {
        val bird = birdMadeByHand()
        val perched = bird.perchedPose()
        assertEquals(bird.waitsAt, perched.at)
        assertEquals(STRAIGHT_AHEAD_RADIANS, perched.heading, EXACTLY)
        assertEquals(0.0, perched.wingsOpen, EXACTLY)
        assertEquals(perched, bird.poseAfter(secondsSinceLeaving = 0.0))
    }

    @Test
    fun `flies the way it's told to, at the speed and climb it's given, with open wings`() {
        val bird = birdMadeByHand()
        val flight = oneSecondOfFlight(bird)
        val pose = bird.poseAfter(WELL_UNDER_WAY_SECONDS)
        assertEquals(METRES_PER_SECOND, flight.metres, ALMOST_EXACTLY)
        assertEquals(CLIMB_RADIANS, flight.climbRadians, ALMOST_EXACTLY)
        assertEquals(FLIGHT_HEADING_RADIANS, flight.headingRadians, EXACTLY)
        assertEquals(FLIGHT_HEADING_RADIANS, pose.heading, EXACTLY)
        assertEquals(1.0, pose.wingsOpen, EXACTLY)
    }

    @Test
    fun `beats its wings at the rate it's given`() {
        val bird = birdMadeByHand()
        val beforeRadians = bird.poseAfter(WELL_UNDER_WAY_SECONDS).wingbeat
        val oneSecondLaterRadians = bird.poseAfter(WELL_UNDER_WAY_SECONDS + 1).wingbeat
        val wingbeats = (oneSecondLaterRadians - beforeRadians) / TURN_RADIANS
        assertEquals(WINGBEATS_PER_SECOND.toDouble(), wingbeats, EXACTLY)
    }
}
