package io.github.alexmakessoftware.walkground.world

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_STARTS_AT_METRES = STRIP * STRIP_METRES

private const val TREE_METRES_FROM_PATH = 4.0
private const val TREE_METRES_INTO_STRIP = 8.0

/** A tree's size is how many times bigger it is than the usual one of its kind. */
private const val USUAL_TREE_SIZE = 1.0
private const val HUGE_TREE_SIZE = 3.0

private const val BESIDE_THE_RUN_METRES = 1.0

/** A rock or shrub's size is roughly how far it reaches from its middle. */
private const val TOO_SMALL_TO_REACH_THE_RUN_METRES = BESIDE_THE_RUN_METRES / 4
private const val BIG_ENOUGH_TO_BLOCK_THE_RUN_METRES = BESIDE_THE_RUN_METRES * 1.5

private const val LOG_HALF_LENGTH_METRES = 2.5

/** Given to a squirrel made by hand. It's chosen for easy sums, and needn't match the app's. */
private const val BOUNDS_PER_SECOND = 2.0
private const val METRES_PER_BOUND = SQUIRREL_METRES_PER_SECOND / BOUNDS_PER_SECOND

private const val MIDDLE_ROLL = 0.5
private const val HIGH_ROLL = 0.75

private const val FAR_OFF_METRES = 40.0
private const val ABOUT_TO_LEAVE_METRES = 0.0
private const val WELL_OFF_PATH_METRES = 5.0

/**
 * Some tests check a squirrel at many moments, because it fidgets only now and then. The checks go on for 10 seconds,
 * which is long enough for it to fidget and rest. They're a quarter of a second apart, which is less time than
 * a flick of its tail takes, so that isn't missed.
 */
private const val CHECKS = 40
private const val CHECKS_PER_SECOND = 4

/**
 * When the first check is. For a running squirrel, it's counted from when it leaves, and by now it's at a full run.
 * For a waiting one, it's counted from the start of the walk, and any time would do.
 */
private const val FIRST_CHECK_SECONDS = 1.0

/** The moments at which a test checks a squirrel. */
private val CHECK_TIMES_SECONDS =
    List(CHECKS) { check -> FIRST_CHECK_SECONDS + check.toDouble() / CHECKS_PER_SECOND }

/** The walk has been going on for a while when the squirrel leaves, so the two times can't be mixed up. */
private const val LEAVES_AT_SECONDS = 500.0

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

private val ANY_COLOUR = colourOf(0x808080)

/**
 * A squirrel waits in the open near a tree, fidgeting a little: it nods as it nibbles, and flicks its tail. It keeps
 * still as the walker comes near, then runs behind the tree and is gone.
 *
 * It disappears at the hiding line, which goes from the walker's eye through the middle of the tree. Whatever part of
 * the squirrel is past the line isn't drawn, so it never comes out of the other side.
 *
 * The world is built in strips, each a short length of the walk, and has a biome, which is a kind of landscape. A
 * squirrel's position is measured in metres: x to the left of straight ahead, y upwards, and z along the walk from the
 * start of its strip. A tree's z is measured from the start of the walk instead.
 *
 * A squirrel's place, looks and route are rolled at random when its strip is built. A roll is a number from 0 up to 1.
 * These tests supply it, and it's the same for everything about that squirrel. How the route is chosen is in
 * SquirrelEscapeTest.
 */
class SquirrelTest {
    private val treeInStrip = Point(TREE_METRES_FROM_PATH, 0.0, TREE_METRES_INTO_STRIP)

    private fun treeBeside(world: World, size: Double = USUAL_TREE_SIZE): Tree {
        val distance = STRIP_STARTS_AT_METRES + TREE_METRES_INTO_STRIP
        val position = Point(world.pathCentre(distance) + TREE_METRES_FROM_PATH, 0.0, distance)
        return Tree(TreeKind.BROADLEAF, Biome.WOODLAND, position, size, seed = 0)
    }

    /** Null if something is in the way of its run to the tree. */
    private fun squirrelAmong(cover: GroundCover): Squirrel? {
        val world = ScriptedWorld()
        return world.createSquirrel(STRIP, listOf(treeBeside(world)), cover, FixedRandomiser(MIDDLE_ROLL))
    }

    private fun squirrel(
        roll: Double = MIDDLE_ROLL,
        world: World = ScriptedWorld(),
        treeSize: Double = USUAL_TREE_SIZE,
    ): Squirrel =
        world.createSquirrel(STRIP, listOf(treeBeside(world, treeSize)), NO_GROUND_COVER, FixedRandomiser(roll))!!

    private fun eyeOfWalkerWhoStartles(squirrel: Squirrel) =
        Point(0.0, 0.0, squirrel.waitsAt.z - squirrel.leavesWithin)

    private fun waitingPose(squirrel: Squirrel, seconds: Double = 0.0, metresUntilItLeaves: Double = FAR_OFF_METRES) =
        squirrel.poseAt(
            AnimalMoment(seconds, metresUntilItLeaves, secondsSinceLeaving = null, eyeOfWalkerWhoStartles(squirrel)),
        )

    /** It sometimes leaves with the walker still far off, when it's about to slip off the side of the screen. */
    private fun runningPose(squirrel: Squirrel, secondsSinceLeaving: Double) =
        squirrel.poseAt(
            AnimalMoment(
                LEAVES_AT_SECONDS + secondsSinceLeaving,
                FAR_OFF_METRES,
                secondsSinceLeaving,
                eyeOfWalkerWhoStartles(squirrel),
            ),
        )

    private fun halfWayAlongRun(): Point {
        val squirrel = squirrel()
        return runningPose(squirrel, squirrel.goneAfterSeconds / 2).dash.footing.at
    }

    @Test
    fun `lives in snowy pines, pine forest, birch woods and woodland, if the roll is low`() {
        fun biomesWithSquirrels(firstRoll: Double) = Biome.entries.filter { biome ->
            val world = ScriptedWorld(biome = biome)
            // The first roll decides whether there's a squirrel. The rest rise from there, to give it a good spot.
            val rolls = RisingRandomiser(firstRoll)
            world.spawnSquirrel(STRIP, listOf(treeBeside(world)), NO_GROUND_COVER, rolls) != null
        }
        val homes = setOf(Biome.SNOWY_PINES, Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND)
        assertEquals(homes, biomesWithSquirrels(firstRoll = 0.0).toSet())
        assertEquals(emptySet<Biome>(), biomesWithSquirrels(firstRoll = HIGH_ROLL).toSet())
    }

    @Test
    fun `is the same squirrel every time for the same rolls`() {
        for (seconds in CHECK_TIMES_SECONDS) {
            assertEquals(waitingPose(squirrel(), seconds), waitingPose(squirrel(), seconds))
        }
    }

    @Test
    fun `waits where its run will start, and leaves in time to hide from the walker`() {
        val squirrel = squirrel()
        assertEquals(squirrel.waitsAt, runningPose(squirrel, secondsSinceLeaving = 0.0).dash.footing.at)
        assertEquals(SQUIRREL_LEAVES_WITHIN_METRES, squirrel.leavesWithin, EXACTLY)
    }

    @Test
    fun `faces a quarter turn further round for a roll that's a quarter higher`() {
        val quarterTurnRadians = TURN_RADIANS / 4
        val facing = waitingPose(squirrel(MIDDLE_ROLL)).dash.heading
        val facingFurtherRound = waitingPose(squirrel(MIDDLE_ROLL + 0.25)).dash.heading
        assertEquals(facing + quarterTurnRadians, facingFurtherRound, EXACTLY)
    }

    @Test
    fun `has a shadow that's less green on the path than on the grass beside it`() {
        // The path slants, so where the path is on another strip, there's grass on this one.
        val slantingPath = ScriptedWorld(pathCentres = { distance -> distance / 2 })
        val squirrel = squirrel(world = slantingPath)
        val metresIntoStrip = squirrel.waitsAt.z
        val onPath = Point(slantingPath.pathCentre(STRIP_STARTS_AT_METRES + metresIntoStrip), 0.0, metresIntoStrip)
        val onGrass = onPath + Point(WELL_OFF_PATH_METRES, 0.0, 0.0)
        val shadow = squirrel.shadowColours
        assertTrue(greennessOf(shadow.under(onPath)) < greennessOf(shadow.under(onGrass)))
    }

    /** How much more green than red there is in a colour. Grass has more than bare earth. */
    private fun greennessOf(colour: Colour) = colour.green - colour.red

    @Test
    fun `hides behind its own tree, but only once it runs`() {
        val squirrel = squirrel()
        val behindTheTree = HidingLine(eyeOfWalkerWhoStartles(squirrel), treeInStrip, comesFrom = squirrel.waitsAt)
        assertNull(waitingPose(squirrel).hidingLine)
        assertEquals(behindTheTree, runningPose(squirrel, secondsSinceLeaving = 1.0).hidingLine)
    }

    @Test
    fun `is past the hiding line, and no sooner, when it's gone`() {
        val squirrel = squirrel()
        val halfWay = runningPose(squirrel, squirrel.goneAfterSeconds / 2)
        val gone = runningPose(squirrel, squirrel.goneAfterSeconds)
        assertFalse(halfWay.hidingLine!!.isPast(halfWay.dash.footing.at))
        assertTrue(gone.hidingLine!!.isPast(gone.dash.footing.at))
    }

    @Test
    fun `ends its run further from the middle of a bigger tree`() {
        fun metresFromTreeWhenGone(squirrel: Squirrel): Double {
            val end = runningPose(squirrel, squirrel.goneAfterSeconds).dash.footing.at
            return hypot(end.x - treeInStrip.x, end.z - treeInStrip.z)
        }
        val usual = metresFromTreeWhenGone(squirrel(treeSize = USUAL_TREE_SIZE))
        val huge = metresFromTreeWhenGone(squirrel(treeSize = HUGE_TREE_SIZE))
        assertTrue("$huge m, not $usual m", huge > usual)
    }

    @Test
    fun `isn't there if a rock beside its run is big enough to block it`() {
        val beside = halfWayAlongRun() + Point(0.0, 0.0, BESIDE_THE_RUN_METRES)
        fun rock(size: Double) = Rock(beside, size, ANY_COLOUR, hasSnowCap = false, seed = 0)
        val smallRock = NO_GROUND_COVER.copy(rocks = listOf(rock(TOO_SMALL_TO_REACH_THE_RUN_METRES)))
        val bigRock = NO_GROUND_COVER.copy(rocks = listOf(rock(BIG_ENOUGH_TO_BLOCK_THE_RUN_METRES)))
        assertNotNull(squirrelAmong(smallRock))
        assertNull(squirrelAmong(bigRock))
    }

    @Test
    fun `isn't there if a shrub beside its run is big enough to block it`() {
        val beside = halfWayAlongRun() + Point(0.0, 0.0, BESIDE_THE_RUN_METRES)
        fun shrub(size: Double) = Shrub(beside, size, ANY_COLOUR, seed = 0)
        val smallShrub = NO_GROUND_COVER.copy(shrubs = listOf(shrub(TOO_SMALL_TO_REACH_THE_RUN_METRES)))
        val bigShrub = NO_GROUND_COVER.copy(shrubs = listOf(shrub(BIG_ENOUGH_TO_BLOCK_THE_RUN_METRES)))
        assertNotNull(squirrelAmong(smallShrub))
        assertNull(squirrelAmong(bigShrub))
    }

    @Test
    fun `isn't there if any part of a fallen log lies across its run`() {
        // 0 is the log's middle, and -1 and 1 are its ends.
        for (partAcrossTheRun in listOf(-0.9, -0.25, 0.0, 0.25, 0.9)) {
            val fromMiddleToRun = Point(0.0, 0.0, partAcrossTheRun * LOG_HALF_LENGTH_METRES)
            val log = FallenLog(
                topMiddle = halfWayAlongRun() - fromMiddleToRun,
                toFarEnd = Point(0.0, 0.0, LOG_HALF_LENGTH_METRES),
            )
            assertNull("$partAcrossTheRun", squirrelAmong(NO_GROUND_COVER.copy(log = log)))
        }
    }

    @Test
    fun `runs through grass and flowers`() {
        val tuft = Tuft(halfWayAlongRun(), height = 0.5, ANY_COLOUR, seed = 0)
        val flower = Flower(halfWayAlongRun(), height = 0.5, headSize = 0.1, ANY_COLOUR, stemColour = ANY_COLOUR)
        assertNotNull(squirrelAmong(NO_GROUND_COVER.copy(tufts = listOf(tuft), flowers = listOf(flower))))
    }

    @Test
    fun `fidgets while the walker is far off, and is still when it's about to leave`() {
        val whenFarOff = CHECK_TIMES_SECONDS.map { waitingPose(squirrel(), it, FAR_OFF_METRES) }
        assertTrue("head moves", whenFarOff.any { it.nibble != 0.0 })
        assertTrue("tail moves", whenFarOff.any { it.flick != 0.0 })
        for (seconds in CHECK_TIMES_SECONDS) assertIsStill(waitingPose(squirrel(), seconds, ABOUT_TO_LEAVE_METRES))
    }

    private fun assertIsStill(squirrel: SquirrelPose) {
        assertEquals("head", 0.0, squirrel.nibble, EXACTLY)
        assertEquals("tail", 0.0, squirrel.flick, EXACTLY)
    }

    @Test
    fun `doesn't fidget as it runs`() {
        for (seconds in CHECK_TIMES_SECONDS) assertIsStill(runningPose(squirrel(), seconds))
    }

    @Test
    fun `doesn't nibble in time with other squirrels`() {
        val one = CHECK_TIMES_SECONDS.map { waitingPose(squirrel(MIDDLE_ROLL), it).nibble }
        val another = CHECK_TIMES_SECONDS.map { waitingPose(squirrel(HIGH_ROLL), it).nibble }
        assertNotEquals(one, another)
    }

    @Test
    fun `starts a new bound each time it has covered the length of one`() {
        val any = squirrel()
        val squirrel = Squirrel(
            any.dash, any.tree, any.goneAfterSeconds, clockOffsetSeconds = 0.0, any.shadowColours, BOUNDS_PER_SECOND,
        )
        val wholeBounds = 10
        val shareOfTheNext = 0.25
        val metresRun = (wholeBounds + shareOfTheNext) * METRES_PER_BOUND
        val pose = runningPose(squirrel, secondsToRun(metresRun, SQUIRREL_METRES_PER_SECOND))
        assertEquals(shareOfTheNext, pose.bound, EXACTLY)
    }
}
