package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

private const val STRIP = 0
private const val MIDDLE_ROLL = 0.5
private const val ANY_SEED = 1234
private const val STRIPS_WALKED = 30

private val A_TREE = Tree(TreeKind.BROADLEAF, Biome.WOODLAND, Point(4.0, 0.0, 8.0), size = 1.0, seed = 0)

private val ANIMAL_OF_KIND = mapOf(
    AnimalKind.BIRD to Bird::class,
    AnimalKind.SQUIRREL to Squirrel::class,
    AnimalKind.RABBIT to Rabbit::class,
    AnimalKind.LIZARD to Lizard::class,
)

class OnlyAnimalTest {
    private fun createIn(world: World, kind: AnimalKind, trees: List<Tree>): Animal =
        world.createAnimal(kind, STRIP, Detail.HIGH, emptyMap(), trees, NO_GROUND_COVER, FixedRandomiser(MIDDLE_ROLL))

    @Test
    fun `creates every kind anywhere, even where it doesn't live`() {
        for (biome in Biome.entries) {
            for (kind in AnimalKind.entries) {
                val animal = createIn(ScriptedWorld(biome = biome), kind, listOf(A_TREE))
                assertEquals("$kind in $biome", ANIMAL_OF_KIND.getValue(kind), animal::class)
            }
        }
    }

    @Test
    fun `has the only animal asked for in strip after strip`() {
        for (kind in AnimalKind.entries) {
            val world = GeneratedWorld(ANY_SEED, onlyAnimal = kind)
            for (strip in 0 until STRIPS_WALKED) {
                val animal = world.spawnAnimal(strip, Detail.LOW, emptyMap(), emptyList(), NO_GROUND_COVER)
                assertEquals("strip $strip", ANIMAL_OF_KIND.getValue(kind), animal?.let { it::class })
            }
        }
    }

    @Test
    fun `puts a bird in a tree on one of the perches given`() {
        val perch = TreePerch(Point(4.0, 3.0, 8.0), sway = 0.5)
        val treeRoll = FixedRandomiser(0.25)
        val bird = ScriptedWorld().createAnimal(
            AnimalKind.BIRD, STRIP, Detail.HIGH, mapOf(A_TREE to listOf(perch)), listOf(A_TREE), NO_GROUND_COVER,
            treeRoll,
        )
        assertEquals(perch.at, bird.waitsAt)
    }

    /** The same tree and perch are given to every strip, so that the strips whose bird picks a tree have one. */
    @Test
    fun `passes the trees and their perches on to the only animal`() {
        val world = GeneratedWorld(ANY_SEED, onlyAnimal = AnimalKind.BIRD)
        val metresIntoWalk = 8.0
        val foot = Point(world.pathCentre(metresIntoWalk) + 4.0, 0.0, metresIntoWalk)
        val tree = A_TREE.copy(position = foot)
        val perches = mapOf(tree to listOf(TreePerch(Point(foot.x, 3.0, foot.z), sway = 0.5)))
        for (strip in 0 until STRIPS_WALKED) {
            val random = world.randomiserFor(strip, RandomStream.ANIMAL)
            val expected = world.createAnimal(
                AnimalKind.BIRD, strip, Detail.LOW, perches, listOf(tree), NO_GROUND_COVER, random,
            )
            val animal = world.spawnAnimal(strip, Detail.LOW, perches, listOf(tree), NO_GROUND_COVER)
            assertEquals("strip $strip", expected.waitsAt, animal?.waitsAt)
        }
    }

    @Test
    fun `gives each strip's animal its own random numbers`() {
        val world = GeneratedWorld(ANY_SEED, onlyAnimal = AnimalKind.RABBIT)
        fun metresIntoStrip(strip: Int) =
            world.spawnAnimal(strip, Detail.LOW, emptyMap(), emptyList(), NO_GROUND_COVER)!!.waitsAt.z
        assertNotEquals(metresIntoStrip(STRIP), metresIntoStrip(STRIP + 1))
    }

    /** Only lizards live in the desert, so there the usual animals are a lizard now and then. */
    @Test
    fun `has the usual animals when no only animal is asked for`() {
        val world = GeneratedWorld(ANY_SEED, biomes = setOf(Biome.DESERT))
        for (strip in 0 until STRIPS_WALKED) {
            val random = world.randomiserFor(strip, RandomStream.ANIMAL)
            val usual = chooseAnimalKindFor(Biome.DESERT, random.nextFraction())
                ?.let { world.createAnimal(it, strip, Detail.LOW, emptyMap(), emptyList(), NO_GROUND_COVER, random) }
            val animal = world.spawnAnimal(strip, Detail.LOW, emptyMap(), emptyList(), NO_GROUND_COVER)
            assertEquals("strip $strip", usual?.waitsAt, animal?.waitsAt)
        }
    }
}
