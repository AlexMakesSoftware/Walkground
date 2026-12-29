package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRIP = 3
private const val STRIP_STARTS_AT_METRES = STRIP * STRIP_METRES

// The settings given to the animals. They're chosen for easy sums, and needn't match the app's.
private const val METRES_PER_SECOND = 4.0
private const val BOUNDS_PER_SECOND = 2.0
private const val STRIDES_PER_SECOND = 2.5
private const val METRES_PER_BOUND = METRES_PER_SECOND / BOUNDS_PER_SECOND
private const val METRES_PER_STRIDE = METRES_PER_SECOND / STRIDES_PER_SECOND

private const val LOWEST_ROLL = 0.0
private const val MIDDLE_ROLL = 0.5
private const val HIGHEST_ROLL = 0.999

private const val FAR_OFF_METRES = 40.0
private const val ABOUT_TO_LEAVE_METRES = 0.0

/**
 * Some tests check an animal at many moments, because it fidgets only now and then. The checks go on for 10 seconds,
 * which is long enough for it to fidget and rest. They're a quarter of a second apart, which is less time than
 * a flick of a rabbit's ear takes, so that isn't missed.
 */
private const val CHECKS = 40
private const val CHECKS_PER_SECOND = 4

/**
 * When the first check is. For a running animal, it's counted from when it leaves, and by now it's at a full run,
 * facing the way it's going. For a waiting one, it's counted from the start of the walk, and any time would do.
 */
private const val FIRST_CHECK_SECONDS = 1.0

/** The moments at which a test checks an animal. */
private val CHECK_TIMES_SECONDS =
    List(CHECKS) { check -> FIRST_CHECK_SECONDS + check.toDouble() / CHECKS_PER_SECOND }

/** The walk has been going on for a while when the animal leaves, so the two times can't be mixed up. */
private const val LEAVES_AT_SECONDS = 500.0

private const val PART_WAY_METRES = 6.0
private const val WELL_OFF_PATH_METRES = 5.0

/** Only allows for rounding in the sums. */
private const val EXACTLY = 1e-6

/** Only the squirrel looks at where the walker's eye is. */
private val ANYWHERE = Point(0.0, 0.0, 0.0)

/**
 * The dashing animals are the rabbit and the lizard. Each waits beside the path, fidgeting a little: a rabbit nibbles
 * and flicks its ears, and a lizard does push-ups. It keeps still as the walker comes near, then dashes across the path
 * and away. A rabbit bounds along in a zigzag, and a lizard scuttles straight.
 *
 * The world is built in strips, each a short length of the walk, and has a biome, which is a kind of landscape. An
 * animal's position is measured in metres: x to the left of straight ahead, y upwards, and z along the walk from the
 * start of its strip. A tree's z is measured from the start of the walk instead.
 *
 * An animal's place, looks and way across are rolled at random when its strip is built. A roll is a number from 0 up to
 * 1. These tests supply it, and it's the same for everything about that animal. How the run is planned is in DashTest.
 */
class DashingAnimalTest {
    private fun rabbit(
        roll: Double = MIDDLE_ROLL,
        world: World = ScriptedWorld(),
        ownTrees: List<Tree> = emptyList(),
    ): Rabbit = world.createRabbit(STRIP, Detail.HIGH, ownTrees, FixedRandomiser(roll), METRES_PER_SECOND)

    private fun lizard(
        roll: Double = MIDDLE_ROLL,
        world: World = ScriptedWorld(),
        ownTrees: List<Tree> = emptyList(),
    ): Lizard = world.createLizard(STRIP, Detail.HIGH, ownTrees, FixedRandomiser(roll), METRES_PER_SECOND)

    private fun waitingMoment(seconds: Double = 0.0, metresUntilItLeaves: Double = FAR_OFF_METRES) =
        AnimalMoment(seconds, metresUntilItLeaves, secondsSinceLeaving = null, ANYWHERE)

    /** An animal sometimes leaves with the walker still far off, when it's about to slip off the side of the screen. */
    private fun runningMoment(secondsSinceLeaving: Double) =
        AnimalMoment(LEAVES_AT_SECONDS + secondsSinceLeaving, FAR_OFF_METRES, secondsSinceLeaving, ANYWHERE)

    private fun momentAfterRunning(metres: Double) = runningMoment(secondsToRun(metres, METRES_PER_SECOND))

    @Test
    fun `rabbits live in birch woods, woodland and meadows, if the roll is low`() {
        fun biomesWithRabbits(roll: Double) = Biome.entries.filter { biome ->
            val world = ScriptedWorld(biome = biome)
            world.spawnRabbit(STRIP, Detail.HIGH, emptyList(), FixedRandomiser(roll)) != null
        }
        assertEquals(setOf(Biome.BIRCH_WOOD, Biome.WOODLAND, Biome.MEADOW), biomesWithRabbits(LOWEST_ROLL).toSet())
        assertEquals(emptySet<Biome>(), biomesWithRabbits(HIGHEST_ROLL).toSet())
    }

    @Test
    fun `lizards live in the desert, if the roll is low`() {
        fun biomesWithLizards(roll: Double) = Biome.entries.filter { biome ->
            val world = ScriptedWorld(biome = biome)
            world.spawnLizard(STRIP, Detail.HIGH, emptyList(), FixedRandomiser(roll)) != null
        }
        assertEquals(setOf(Biome.DESERT), biomesWithLizards(LOWEST_ROLL).toSet())
        assertEquals(emptySet<Biome>(), biomesWithLizards(HIGHEST_ROLL).toSet())
    }

    @Test
    fun `comes in every one of its kind's colours, depending on the roll`() {
        val coats = setOf(rabbit(LOWEST_ROLL).coat, rabbit(HIGHEST_ROLL).coat)
        val skins = setOf(lizard(LOWEST_ROLL).skin, lizard(MIDDLE_ROLL).skin, lizard(HIGHEST_ROLL).skin)
        assertEquals(Coat.entries.toSet(), coats)
        assertEquals(Skin.entries.toSet(), skins)
    }

    @Test
    fun `is the same animal every time for the same rolls`() {
        assertEquals(rabbit().coat, rabbit().coat)
        assertEquals(lizard().skin, lizard().skin)
        for (seconds in CHECK_TIMES_SECONDS) {
            assertEquals(rabbit().poseAt(waitingMoment(seconds)), rabbit().poseAt(waitingMoment(seconds)))
            assertEquals(lizard().poseAt(waitingMoment(seconds)), lizard().poseAt(waitingMoment(seconds)))
        }
    }

    @Test
    fun `faces a quarter turn further round for a roll that's a quarter higher`() {
        val quarterTurnRadians = TURN_RADIANS / 4
        val facing = rabbit(MIDDLE_ROLL).poseAt(waitingMoment()).dash.heading
        val facingFurtherRound = rabbit(MIDDLE_ROLL + 0.25).poseAt(waitingMoment()).dash.heading
        assertEquals(facing + quarterTurnRadians, facingFurtherRound, EXACTLY)
    }

    @Test
    fun `waits where its run will start, in its own strip, until the walker startles it`() {
        val metresIntoStrip = MIDDLE_ROLL * STRIP_METRES
        val rabbit = rabbit(MIDDLE_ROLL)
        assertEquals(metresIntoStrip, rabbit.waitsAt.z, EXACTLY)
        assertEquals(rabbit.waitsAt, rabbit.poseAt(runningMoment(secondsSinceLeaving = 0.0)).dash.footing.at)
        assertEquals(STARTLE_PROXIMITY_METERS, rabbit.leavesWithin, EXACTLY)
        val lizard = lizard(MIDDLE_ROLL)
        assertEquals(metresIntoStrip, lizard.waitsAt.z, EXACTLY)
        assertEquals(lizard.waitsAt, lizard.poseAt(runningMoment(secondsSinceLeaving = 0.0)).dash.footing.at)
        assertEquals(STARTLE_PROXIMITY_METERS, lizard.leavesWithin, EXACTLY)
    }

    @Test
    fun `has a shadow that's less green on the path than on the grass beside it`() {
        // The path slants, so where the path is on another strip, there's grass on this one.
        val slantingPath = ScriptedWorld(pathCentres = { distance -> distance })
        val metresIntoStrip = MIDDLE_ROLL * STRIP_METRES
        val onPath = Point(slantingPath.pathCentre(STRIP_STARTS_AT_METRES + metresIntoStrip), 0.0, metresIntoStrip)
        val onGrass = onPath + Point(WELL_OFF_PATH_METRES, 0.0, 0.0)
        val rabbitShadow = rabbit(world = slantingPath).shadowColours
        val lizardShadow = lizard(world = slantingPath).shadowColours
        assertTrue(greennessOf(rabbitShadow.under(onPath)) < greennessOf(rabbitShadow.under(onGrass)))
        assertTrue(greennessOf(lizardShadow.under(onPath)) < greennessOf(lizardShadow.under(onGrass)))
    }

    /** How much more green than red there is in a colour. Grass has more than bare earth. */
    private fun greennessOf(colour: Colour) = colour.green - colour.red

    @Test
    fun `fidgets while the walker is far off, and is still when it's about to leave`() {
        val rabbitFarOff = CHECK_TIMES_SECONDS.map { rabbit().poseAt(waitingMoment(it, FAR_OFF_METRES)) }
        assertTrue("head moves", rabbitFarOff.any { it.nibbling > 0 })
        assertTrue("left ear moves", rabbitFarOff.any { it.leftEarTwitch > 0 })
        assertTrue("right ear moves", rabbitFarOff.any { it.rightEarTwitch > 0 })
        val lizardFarOff = CHECK_TIMES_SECONDS.map { lizard().poseAt(waitingMoment(it, FAR_OFF_METRES)) }
        assertTrue("does push-ups", lizardFarOff.any { it.pushUp > 0 })
        for (seconds in CHECK_TIMES_SECONDS) {
            assertIsStill(rabbit().poseAt(waitingMoment(seconds, ABOUT_TO_LEAVE_METRES)))
            assertIsStill(lizard().poseAt(waitingMoment(seconds, ABOUT_TO_LEAVE_METRES)))
        }
    }

    private fun assertIsStill(rabbit: RabbitPose) {
        assertEquals("head", 0.0, rabbit.nibbling, EXACTLY)
        assertEquals("left ear", 0.0, rabbit.leftEarTwitch, EXACTLY)
        assertEquals("right ear", 0.0, rabbit.rightEarTwitch, EXACTLY)
    }

    private fun assertIsStill(lizard: LizardPose) = assertEquals("push-up", 0.0, lizard.pushUp, EXACTLY)

    @Test
    fun `doesn't fidget as it runs`() {
        for (seconds in CHECK_TIMES_SECONDS) {
            assertIsStill(rabbit().poseAt(runningMoment(seconds)))
            assertIsStill(lizard().poseAt(runningMoment(seconds)))
        }
    }

    @Test
    fun `doesn't fidget in time with others of its kind`() {
        fun nibblingOf(rabbit: Rabbit) = CHECK_TIMES_SECONDS.map { rabbit.poseAt(waitingMoment(it)).nibbling }
        fun pushUpsOf(lizard: Lizard) = CHECK_TIMES_SECONDS.map { lizard.poseAt(waitingMoment(it)).pushUp }
        assertNotEquals(nibblingOf(rabbit(LOWEST_ROLL)), nibblingOf(rabbit(MIDDLE_ROLL)))
        assertNotEquals(pushUpsOf(lizard(LOWEST_ROLL)), pushUpsOf(lizard(MIDDLE_ROLL)))
    }

    @Test
    fun `a rabbit starts a new bound each time it has covered the length of one`() {
        val anyRabbit = rabbit()
        val rabbit = Rabbit(
            anyRabbit.dash, anyRabbit.coat, clockOffsetSeconds = 0.0, anyRabbit.shadowColours, BOUNDS_PER_SECOND,
        )
        val wholeBounds = 10
        val shareOfTheNext = 0.25
        val pose = rabbit.poseAt(momentAfterRunning((wholeBounds + shareOfTheNext) * METRES_PER_BOUND))
        assertEquals(shareOfTheNext, pose.bound, EXACTLY)
    }

    @Test
    fun `a lizard's body bends in a wave that starts again with each stride`() {
        val anyLizard = lizard()
        val lizard = Lizard(
            anyLizard.dash, anyLizard.skin, clockOffsetSeconds = 0.0, anyLizard.shadowColours, STRIDES_PER_SECOND,
        )
        val wholeStrides = 10
        val shareOfTheNext = 0.25
        val pose = lizard.poseAt(momentAfterRunning((wholeStrides + shareOfTheNext) * METRES_PER_STRIDE))
        // The wave is an angle, and a whole wave is a whole turn.
        assertEquals(shareOfTheNext * TURN_RADIANS, pose.wave, EXACTLY)
    }

    @Test
    fun `a rabbit zigzags, and a lizard runs straight`() {
        val rabbitHeadings = CHECK_TIMES_SECONDS.map { rabbit().poseAt(runningMoment(it)).dash.heading }
        val lizardHeadings = CHECK_TIMES_SECONDS.map { lizard().poseAt(runningMoment(it)).dash.heading }
        assertNotEquals(rabbitHeadings.min(), rabbitHeadings.max(), EXACTLY)
        assertEquals(lizardHeadings.min(), lizardHeadings.max(), EXACTLY)
    }

    @Test
    fun `runs another way when a tree in its own strip is in the way`() {
        val partWay = momentAfterRunning(PART_WAY_METRES)
        val rabbitUsuallyAt = rabbit().poseAt(partWay).dash.footing.at
        val rabbitWithTree = rabbit(ownTrees = listOf(treeAt(rabbitUsuallyAt)))
        assertNotEquals(rabbitUsuallyAt, rabbitWithTree.poseAt(partWay).dash.footing.at)
        val lizardUsuallyAt = lizard().poseAt(partWay).dash.footing.at
        val lizardWithTree = lizard(ownTrees = listOf(treeAt(lizardUsuallyAt)))
        assertNotEquals(lizardUsuallyAt, lizardWithTree.poseAt(partWay).dash.footing.at)
    }

    @Test
    fun `runs another way for a tree in the next strip, even one only drawn at its own level of detail`() {
        // The highest roll puts the animal at the end of its strip, so part-way along its run it's in the next.
        val partWay = momentAfterRunning(PART_WAY_METRES)
        fun worldWithTreeAt(location: Point) =
            ScriptedWorld(trees = listOf(treeAt(location)), treesOnlyAt = Detail.HIGH)
        val rabbitUsuallyAt = rabbit(HIGHEST_ROLL).poseAt(partWay).dash.footing.at
        val rabbitWithTree = rabbit(HIGHEST_ROLL, worldWithTreeAt(rabbitUsuallyAt))
        assertNotEquals(rabbitUsuallyAt, rabbitWithTree.poseAt(partWay).dash.footing.at)
        val lizardUsuallyAt = lizard(HIGHEST_ROLL).poseAt(partWay).dash.footing.at
        val lizardWithTree = lizard(HIGHEST_ROLL, worldWithTreeAt(lizardUsuallyAt))
        assertNotEquals(lizardUsuallyAt, lizardWithTree.poseAt(partWay).dash.footing.at)
    }

    /** [location] is measured from the start of the animal's strip. */
    private fun treeAt(location: Point): Tree {
        val fromStartOfWalk = location + Point(0.0, 0.0, STRIP_STARTS_AT_METRES)
        return Tree(TreeKind.BIRCH, Biome.BIRCH_WOOD, fromStartOfWalk, size = 1.0, seed = 0)
    }
}
