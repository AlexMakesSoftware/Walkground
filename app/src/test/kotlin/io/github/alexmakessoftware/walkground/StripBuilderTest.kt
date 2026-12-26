package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Detail
import io.github.alexmakessoftware.walkground.world.Mesh
import io.github.alexmakessoftware.walkground.world.World
import io.github.alexmakessoftware.walkground.world.buildStrip
import io.github.alexmakessoftware.walkground.world.nextStripToBuild
import io.github.alexmakessoftware.walkground.world.stripsAround
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

private const val SEED = 1234
private const val THREAD_NAME = "StripBuilder"
private const val LONGEST_WAIT_MILLIS = 10_000L
private const val LONG_ENOUGH_TO_BUILD_MILLIS = 300L
private const val LONG_WALK_METRES = 1600

class StripBuilderTest {
    private val world = World(SEED)
    private val builder = StripBuilder(world, Detail.MEDIUM)

    @After
    fun finishBuilder() = builder.finish()

    private fun waitForStrip(): BuiltStrip {
        val deadline = System.currentTimeMillis() + LONGEST_WAIT_MILLIS
        while (System.currentTimeMillis() < deadline) {
            builder.finishedStrip()?.let { return it }
            Thread.sleep(1)
        }
        throw AssertionError("No strip was finished in time")
    }

    private fun assertBuilt(strip: Int, built: BuiltStrip) {
        val expected = Mesh().also { world.buildStrip(strip, Detail.MEDIUM, it) }
        assertEquals(strip, built.strip)
        assertArrayEquals(expected.usedNumbers(), built.mesh.usedNumbers(), 0f)
    }

    private fun Mesh.usedNumbers(): FloatArray = vertices.copyOf(floatCount)

    @Test
    fun `has nothing finished before it is asked`() {
        assertNull(builder.finishedStrip())
    }

    @Test
    fun `builds the same triangles as buildStrip, and hands them over once`() {
        builder.startBuilding(3)
        assertBuilt(3, waitForStrip())
        assertNull(builder.finishedStrip())
    }

    @Test
    fun `ignores requests until its strip has been taken and released`() {
        builder.startBuilding(3)
        builder.startBuilding(4)
        Thread.sleep(LONG_ENOUGH_TO_BUILD_MILLIS)
        builder.startBuilding(5)
        val built = waitForStrip()
        builder.startBuilding(6)
        Thread.sleep(LONG_ENOUGH_TO_BUILD_MILLIS)
        assertBuilt(3, built)
        assertNull(builder.finishedStrip())
    }

    @Test
    fun `reuses a released mesh`() {
        builder.startBuilding(3)
        val first = waitForStrip()
        builder.release(first)
        builder.startBuilding(4)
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
                val strip = nextStripToBuild(distance, held) ?: break
                builder.startBuilding(strip)
                val built = waitForStrip()
                assertBuilt(strip, built)
                builder.release(built)
                held.add(strip)
            }
            assertEquals(stripsAround(distance).toSet(), held)
        }
    }

    @Test
    fun `ends its thread`() {
        val alreadyRunning = builderThreads()
        builder.startBuilding(3)
        val thread = (builderThreads() - alreadyRunning).singleOrNull()
        assertNotNull(thread)
        builder.finish()
        thread!!.join(LONGEST_WAIT_MILLIS)
        assertFalse(thread.isAlive)
    }

    private fun builderThreads(): Set<Thread> = Thread.getAllStackTraces().keys.filter { it.name == THREAD_NAME }.toSet()
}
