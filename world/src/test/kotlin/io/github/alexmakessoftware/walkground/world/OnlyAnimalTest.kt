package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val STRIP = 0
private const val MIDDLE_ROLL = 0.5
private const val ANY_SEED = 1234
private const val STRIPS_WALKED = 30

/** The lowest roll turns a kind up where it lives, whatever its chance. The other is above any kind's chance. */
private const val TURNS_UP_ROLL = 0.0
private const val STAYS_AWAY_ROLL = 0.99

private val A_TREE = Tree(TreeKind.BROADLEAF, Biome.WOODLAND, Point(4.0, 0.0, 8.0), size = 1.0, seed = 0)

private val ANIMAL_OF_KIND = mapOf(
    PathAnimalKind.PATH_BIRD to PathBird::class,
    PathAnimalKind.SQUIRREL to Squirrel::class,
    PathAnimalKind.RABBIT to Rabbit::class,
    PathAnimalKind.LIZARD to Lizard::class,
)

class OnlyAnimalTest {
    private fun createIn(world: World, kind: PathAnimalKind, trees: List<Tree>): PathAnimal? =
        world.createAnimal(kind, STRIP, Detail.HIGH, trees, NO_GROUND_COVER, FixedRandomiser(MIDDLE_ROLL))

    @Test
    fun `creates the kind asked for, even where it doesn't live`() {
        for (kind in PathAnimalKind.entries) {
            val elsewhere = Biome.entries.first { it !in kind.livesIn }
            val animal = createIn(ScriptedWorld(biome = elsewhere), kind, listOf(A_TREE))
            assertEquals("$kind", ANIMAL_OF_KIND.getValue(kind), animal!!::class)
        }
    }

    @Test
    fun `creates no squirrel when it has nowhere to hide`() {
        assertNull(createIn(ScriptedWorld(), PathAnimalKind.SQUIRREL, trees = emptyList()))
    }

    @Test
    fun `has the only animal asked for in strip after strip`() {
        val world = GeneratedWorld(ANY_SEED, onlyAnimal = PathAnimalKind.LIZARD)
        for (strip in 0 until STRIPS_WALKED) {
            val animal = world.spawnAnimal(strip, Detail.LOW, emptyList(), NO_GROUND_COVER)
            assertEquals("strip $strip", Lizard::class, animal?.let { it::class })
        }
    }

    @Test
    fun `can have every kind among the usual animals`() {
        for (kind in PathAnimalKind.entries) {
            val home = ScriptedWorld(biome = kind.livesIn.first())
            val animal = home.spawnOnlyOrUsualAnimal(null, STRIP, Detail.HIGH, listOf(A_TREE), NO_GROUND_COVER) {
                FixedRandomiser(if (it == kind) TURNS_UP_ROLL else STAYS_AWAY_ROLL)
            }
            assertEquals("$kind", ANIMAL_OF_KIND.getValue(kind), animal?.let { it::class })
        }
    }

    @Test
    fun `has no other animal where the only one has no room`() {
        val woodland = ScriptedWorld(biome = Biome.WOODLAND)
        val animal = woodland.spawnOnlyOrUsualAnimal(
            PathAnimalKind.SQUIRREL, STRIP, Detail.HIGH, trees = emptyList(), NO_GROUND_COVER,
        ) { FixedRandomiser(TURNS_UP_ROLL) }
        assertNull(animal)
    }

    @Test
    fun `gives each strip's only animal its own random numbers`() {
        val world = ScriptedWorld()
        fun waitsAt(strip: Int) = world
            .createAnimal(PathAnimalKind.RABBIT, strip, Detail.HIGH, emptyList(), NO_GROUND_COVER)!!
            .waitsAt
        assertNotEquals(waitsAt(STRIP), waitsAt(STRIP + 1))
    }

    /** Only lizards live in the desert, so there the usual animals are a lizard now and then. */
    @Test
    fun `has the usual animals when no only animal is asked for`() {
        val world = GeneratedWorld(ANY_SEED, biomes = setOf(Biome.DESERT))
        for (strip in 0 until STRIPS_WALKED) {
            val usual = world.spawnLizard(strip, Detail.LOW, emptyList())
            val animal = world.spawnAnimal(strip, Detail.LOW, emptyList(), NO_GROUND_COVER)
            assertEquals("strip $strip", usual?.waitsAt, animal?.waitsAt)
        }
    }
}
