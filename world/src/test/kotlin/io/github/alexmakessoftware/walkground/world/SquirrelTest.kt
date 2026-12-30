package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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

private const val LOWEST_ROLL = 0.0
private const val MIDDLE_ROLL = 0.5
private const val HIGHEST_ROLL = 0.999

/** How far a squirrel with nowhere to hide turns from straight ahead, for a middle roll. */
private const val TURN_IN_THE_OPEN_DEGREES = 70.0

/** A phone's screen, in pixels. */
private const val SHORTER_SIDE_PIXELS = 1080
private const val LONGER_SIDE_PIXELS = 2400

/** Far enough along a run in the open that a tree there is too far from the path to hide behind. */
private const val PART_WAY_METRES = 9.0

/** Long enough to be at a full run, and facing the way it's going. */
private const val WELL_UNDER_WAY_SECONDS = 2.0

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
 * When the first check is, counted from the start of the walk. Any time would do.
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
 * still as the walker comes near, then runs behind the tree and is gone. With nowhere to hide, it waits beside the
 * path instead, and runs across it and away.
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

    private fun squirrelAmong(cover: GroundCover): Squirrel {
        val world = ScriptedWorld()
        val trees = listOf(treeBeside(world))
        return world.createSquirrel(STRIP, Detail.HIGH, trees, cover, FixedRandomiser(MIDDLE_ROLL))
    }

    private fun squirrelWithNoTree(roll: Double = MIDDLE_ROLL, world: World = ScriptedWorld()): Squirrel =
        world.createSquirrel(STRIP, Detail.HIGH, emptyList(), NO_GROUND_COVER, FixedRandomiser(roll))

    private fun squirrel(
        roll: Double = MIDDLE_ROLL,
        world: World = ScriptedWorld(),
        treeSize: Double = USUAL_TREE_SIZE,
    ): Squirrel {
        val trees = listOf(treeBeside(world, treeSize))
        return world.createSquirrel(STRIP, Detail.HIGH, trees, NO_GROUND_COVER, FixedRandomiser(roll))
    }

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
        assertEquals(treeInStrip, squirrel.tree)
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
    fun `runs in the open if a rock beside its way to the tree is big enough to block it`() {
        val beside = halfWayAlongRun() + Point(0.0, 0.0, BESIDE_THE_RUN_METRES)
        fun rock(size: Double) = Rock(beside, size, ANY_COLOUR, hasSnowCap = false, seed = 0)
        val smallRock = NO_GROUND_COVER.copy(rocks = listOf(rock(TOO_SMALL_TO_REACH_THE_RUN_METRES)))
        val bigRock = NO_GROUND_COVER.copy(rocks = listOf(rock(BIG_ENOUGH_TO_BLOCK_THE_RUN_METRES)))
        assertEquals(treeInStrip, squirrelAmong(smallRock).tree)
        assertRunsAcrossInTheOpen(squirrelAmong(bigRock))
    }

    @Test
    fun `runs in the open if a shrub beside its way to the tree is big enough to block it`() {
        val beside = halfWayAlongRun() + Point(0.0, 0.0, BESIDE_THE_RUN_METRES)
        fun shrub(size: Double) = Shrub(beside, size, ANY_COLOUR, seed = 0)
        val smallShrub = NO_GROUND_COVER.copy(shrubs = listOf(shrub(TOO_SMALL_TO_REACH_THE_RUN_METRES)))
        val bigShrub = NO_GROUND_COVER.copy(shrubs = listOf(shrub(BIG_ENOUGH_TO_BLOCK_THE_RUN_METRES)))
        assertEquals(treeInStrip, squirrelAmong(smallShrub).tree)
        assertRunsAcrossInTheOpen(squirrelAmong(bigShrub))
    }

    @Test
    fun `runs in the open if any part of a fallen log lies across its way to the tree`() {
        // 0 is the log's middle, and -1 and 1 are its ends.
        for (partAcrossTheRun in listOf(-0.9, -0.25, 0.0, 0.25, 0.9)) {
            val fromMiddleToRun = Point(0.0, 0.0, partAcrossTheRun * LOG_HALF_LENGTH_METRES)
            val log = FallenLog(
                topMiddle = halfWayAlongRun() - fromMiddleToRun,
                toFarEnd = Point(0.0, 0.0, LOG_HALF_LENGTH_METRES),
            )
            assertRunsAcrossInTheOpen(squirrelAmong(NO_GROUND_COVER.copy(log = log)))
        }
    }

    private fun assertRunsAcrossInTheOpen(squirrel: Squirrel) {
        val halfWay = runningPose(squirrel, squirrel.goneAfterSeconds / 2)
        assertNull(squirrel.tree)
        assertNull(halfWay.hidingLine)
        // The path runs along x = 0, so the two sides of it have opposite signs.
        assertTrue("crosses the path", halfWay.dash.footing.at.x * squirrel.waitsAt.x < 0)
    }

    @Test
    fun `still appears with no tree to hide behind, and runs across the path`() {
        assertRunsAcrossInTheOpen(squirrelWithNoTree())
    }

    @Test
    fun `runs straight, well across the path, at its usual speed, with nowhere to hide`() {
        val squirrel = squirrelWithNoTree()
        val early = runningPose(squirrel, WELL_UNDER_WAY_SECONDS).dash
        val late = runningPose(squirrel, squirrel.goneAfterSeconds - 1).dash
        val gone = runningPose(squirrel, squirrel.goneAfterSeconds).dash
        // A middle roll puts it on the left of the path, so it turns right.
        val heading = -Math.toRadians(TURN_IN_THE_OPEN_DEGREES)
        assertEquals(0.0, shortestTurn(heading, early.heading), EXACTLY)
        assertEquals(0.0, shortestTurn(heading, late.heading), EXACTLY)
        val lastSecondMetres = hypot(gone.footing.at.x - late.footing.at.x, gone.footing.at.z - late.footing.at.z)
        assertEquals(SQUIRREL_METRES_PER_SECOND, lastSecondMetres, EXACTLY)
        assertEquals(GONE_AFTER_SECONDS, squirrel.goneAfterSeconds, EXACTLY)
        assertEquals(SQUIRREL_LEAVES_WITHIN_METRES, squirrel.leavesWithin, EXACTLY)
    }

    @Test
    fun `runs off the side of the view with nowhere to hide, with the phone upright or on its side`() {
        val upright = fieldOfView(SHORTER_SIDE_PIXELS, LONGER_SIDE_PIXELS)
        val onItsSide = fieldOfView(LONGER_SIDE_PIXELS, SHORTER_SIDE_PIXELS)
        val world = ScriptedWorld()
        for (roll in listOf(LOWEST_ROLL, MIDDLE_ROLL, HIGHEST_ROLL)) {
            val squirrel = squirrelWithNoTree(roll, world)
            // The walker stops where it startles the squirrel. Walking on would only narrow the view beside it.
            val walksTo = STRIP_STARTS_AT_METRES + squirrel.waitsAt.z - squirrel.leavesWithin
            val camera = world.cameraAt(walksTo)
            val eye = camera.position - Point(0.0, 0.0, STRIP_STARTS_AT_METRES)
            val locations = (0 until squirrel.goneAfterSeconds.toInt() * CHECKS_PER_SECOND)
                .map { runningPose(squirrel, it.toDouble() / CHECKS_PER_SECOND).dash.footing.at }
            for (view in listOf(upright, onItsSide)) {
                val leavesTheView = locations.any {
                    val fromEye = it - eye
                    abs(fromEye dot camera.right) > (fromEye dot camera.forward) * view.tanAcross
                }
                assertTrue("roll $roll, ${view.tanAcross} across", leavesTheView)
            }
        }
    }

    @Test
    fun `runs another way in the open when a tree in its own strip is in the way`() {
        val usuallyAt = locationPartWay(squirrelWithNoTree())
        val trees = listOf(treeAt(usuallyAt))
        val squirrel = ScriptedWorld()
            .createSquirrel(STRIP, Detail.HIGH, trees, NO_GROUND_COVER, FixedRandomiser(MIDDLE_ROLL))
        assertNull(squirrel.tree)
        assertNotEquals(usuallyAt, locationPartWay(squirrel))
    }

    @Test
    fun `runs another way for a tree in the next strip, even one only drawn at its own level of detail`() {
        // The highest roll puts it at the end of its strip, so part-way along its run it's in the next.
        val usuallyAt = locationPartWay(squirrelWithNoTree(HIGHEST_ROLL))
        assertTrue("in the next strip", usuallyAt.z > STRIP_METRES)
        for (detail in Detail.entries) {
            val world = ScriptedWorld(trees = listOf(treeAt(usuallyAt)), treesOnlyAt = detail)
            val squirrel = world
                .createSquirrel(STRIP, detail, emptyList(), NO_GROUND_COVER, FixedRandomiser(HIGHEST_ROLL))
            assertNotEquals("$detail", usuallyAt, locationPartWay(squirrel))
        }
    }

    private fun locationPartWay(squirrel: Squirrel): Point {
        val seconds = secondsToRun(PART_WAY_METRES, SQUIRREL_METRES_PER_SECOND)
        return runningPose(squirrel, seconds).dash.footing.at
    }

    /** [location] is measured from the start of the squirrel's strip. */
    private fun treeAt(location: Point): Tree {
        val fromStartOfWalk = location + Point(0.0, 0.0, STRIP_STARTS_AT_METRES)
        return Tree(TreeKind.BIRCH, Biome.BIRCH_WOOD, fromStartOfWalk, USUAL_TREE_SIZE, seed = 0)
    }

    @Test
    fun `runs through grass and flowers`() {
        val tuft = Tuft(halfWayAlongRun(), height = 0.5, ANY_COLOUR, seed = 0)
        val flower = Flower(halfWayAlongRun(), height = 0.5, headSize = 0.1, ANY_COLOUR, stemColour = ANY_COLOUR)
        val plants = NO_GROUND_COVER.copy(tufts = listOf(tuft), flowers = listOf(flower))
        assertEquals(treeInStrip, squirrelAmong(plants).tree)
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
}
