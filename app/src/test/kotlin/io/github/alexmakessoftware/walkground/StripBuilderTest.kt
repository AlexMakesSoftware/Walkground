package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Animal
import io.github.alexmakessoftware.walkground.world.Biome
import io.github.alexmakessoftware.walkground.world.Detail
import io.github.alexmakessoftware.walkground.world.GeneratedWorld
import io.github.alexmakessoftware.walkground.world.GroundCover
import io.github.alexmakessoftware.walkground.world.Mesh
import io.github.alexmakessoftware.walkground.world.Point
import io.github.alexmakessoftware.walkground.world.STRIP_METRES
import io.github.alexmakessoftware.walkground.world.ScriptedWorld
import io.github.alexmakessoftware.walkground.world.Tree
import io.github.alexmakessoftware.walkground.world.TreeKind
import io.github.alexmakessoftware.walkground.world.TreePerch
import io.github.alexmakessoftware.walkground.world.World
import io.github.alexmakessoftware.walkground.world.buildStrip
import io.github.alexmakessoftware.walkground.world.nearestMissingStrip
import io.github.alexmakessoftware.walkground.world.scriptedRabbit
import io.github.alexmakessoftware.walkground.world.stripsAround
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SEED = 1234
private const val THREAD_NAME = "StripBuilder"
private const val LONGEST_WAIT_MILLIS = 10_000L
private const val LONG_ENOUGH_TO_BUILD_MILLIS = 300L
private const val LONG_WALK_METRES = 1600
private const val TREE_STRIP = 3
private const val TREE_METRES_FROM_PATH = 5.0
private const val TREE_METRES_INTO_STRIP = STRIP_METRES / 2

/** As [world], but notes the perches it was last given for an animal. */
private class PerchNotingWorld(private val world: World) : World by world {
    @Volatile
    var perchesGiven: Map<Tree, List<TreePerch>>? = null

    override fun spawnAnimal(
        strip: Int,
        detail: Detail,
        treePerches: Map<Tree, List<TreePerch>>,
        trees: List<Tree>,
        cover: GroundCover,
    ): Animal? {
        perchesGiven = treePerches
        return null
    }
}

class StripBuilderTest {
    private val world = GeneratedWorld(SEED)
    private val builder = StripBuilder(world)

    @After
    fun finishBuilder() = builder.finish()

    private fun waitForStrip(from: StripBuilder = builder): BuiltStrip {
        val deadline = System.currentTimeMillis() + LONGEST_WAIT_MILLIS
        while (System.currentTimeMillis() < deadline) {
            from.takeStripOrNull()?.let { return it }
            Thread.sleep(1)
        }
        throw AssertionError("No strip was finished in time")
    }

    private fun assertBuilt(strip: Int, built: BuiltStrip, detail: Detail = Detail.MEDIUM) {
        val expected = Mesh().also { world.buildStrip(strip, detail, it) }
        assertEquals(strip, built.strip)
        assertEquals(detail, built.detail)
        assertArrayEquals(expected.usedNumbers(), built.mesh.usedNumbers(), 0f)
    }

    private fun Mesh.usedNumbers(): FloatArray = vertices.copyOf(floatCount)

    @Test
    fun `has nothing finished before it is asked`() {
        assertNull(builder.takeStripOrNull())
    }

    @Test
    fun `builds the same triangles as buildStrip, and hands them over once`() {
        builder.buildIfFree(3, Detail.MEDIUM)
        assertBuilt(3, waitForStrip())
        assertNull(builder.takeStripOrNull())
    }

    @Test
    fun `builds at the detail asked for each time, and says which it was`() {
        for (detail in listOf(Detail.HIGH, Detail.LOW, Detail.MEDIUM)) {
            builder.buildIfFree(3, detail)
            val built = waitForStrip()
            assertBuilt(3, built, detail)
            builder.release()
        }
    }

    @Test
    fun `ignores requests until its strip has been taken and released`() {
        builder.buildIfFree(3, Detail.MEDIUM)
        builder.buildIfFree(4, Detail.MEDIUM)
        Thread.sleep(LONG_ENOUGH_TO_BUILD_MILLIS)
        builder.buildIfFree(5, Detail.MEDIUM)
        val built = waitForStrip()
        builder.buildIfFree(6, Detail.MEDIUM)
        Thread.sleep(LONG_ENOUGH_TO_BUILD_MILLIS)
        assertBuilt(3, built)
        assertNull(builder.takeStripOrNull())
    }

    @Test
    fun `hands over the animal in its strip`() {
        val rabbit = scriptedRabbit()
        val builderWithRabbit = StripBuilder(ScriptedWorld(animal = rabbit))
        try {
            builderWithRabbit.buildIfFree(3, Detail.MEDIUM)
            assertSame(rabbit, waitForStrip(builderWithRabbit).animal)
        } finally {
            builderWithRabbit.finish()
        }
    }

    @Test
    fun `gives its animal the perches on the trees it built`() {
        val position = Point(TREE_METRES_FROM_PATH, 0.0, TREE_STRIP * STRIP_METRES + TREE_METRES_INTO_STRIP)
        val tree = Tree(TreeKind.PINE, Biome.PINE_FOREST, position, size = 1.0, seed = 0)
        val scripted = ScriptedWorld(trees = listOf(tree))
        val noting = PerchNotingWorld(scripted)
        val builderWithTree = StripBuilder(noting)
        try {
            builderWithTree.buildIfFree(TREE_STRIP, Detail.MEDIUM)
            waitForStrip(builderWithTree)
            val built = scripted.buildStrip(TREE_STRIP, Detail.MEDIUM, Mesh()).getValue(tree)
            assertTrue(built.isNotEmpty())
            assertEquals(built.map { it.at }, noting.perchesGiven?.get(tree)?.map { it.at })
        } finally {
            builderWithTree.finish()
        }
    }

    @Test
    fun `reuses a released mesh`() {
        builder.buildIfFree(3, Detail.MEDIUM)
        val first = waitForStrip()
        builder.release()
        builder.buildIfFree(4, Detail.MEDIUM)
        val second = waitForStrip()
        assertSame(first.mesh, second.mesh)
        assertBuilt(4, second)
    }

    @Test
    fun `hands over every strip in a long walk`() {
        val held = mutableSetOf<Int>()
        for (metre in 0..LONG_WALK_METRES) {
            val distance = metre.toDouble()
            held.retainAll(stripsAround(distance).toSet())
            while (true) {
                val strip = nearestMissingStrip(distance, held) ?: break
                builder.buildIfFree(strip, Detail.MEDIUM)
                val built = waitForStrip()
                assertBuilt(strip, built)
                builder.release()
                held.add(strip)
            }
            assertEquals(stripsAround(distance).toSet(), held)
        }
    }

    @Test
    fun `ends its thread`() {
        val alreadyRunning = builderThreads()
        builder.buildIfFree(3, Detail.MEDIUM)
        val thread = (builderThreads() - alreadyRunning).singleOrNull()
        assertNotNull(thread)
        builder.finish()
        thread!!.join(LONGEST_WAIT_MILLIS)
        assertFalse(thread.isAlive)
    }

    private fun builderThreads(): Set<Thread> = Thread.getAllStackTraces().keys.filter { it.name == THREAD_NAME }.toSet()
}
