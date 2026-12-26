package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val METRE_TOLERANCE = 1e-9
private const val DRIFT_TOLERANCE = 1e-6
private const val CLOUDS = 7
private const val FOOTHILL_SNOW_HEIGHT = -1f
private val SNOW_HEIGHTS = -0.5f..1.5f
private val SEEDS = listOf(0, 1, 7, 1234, -5)

class FarSceneryTest {
    private fun mountains(world: World): Mesh = Mesh().also { world.buildMountains(it) }

    private fun foothills(world: World): Mesh = Mesh().also { world.buildFoothills(it) }

    private fun Mesh.extras(): List<Float> = List(cornerCount) { vertices[it * FLOATS_PER_CORNER + FLOATS_PER_CORNER - 1] }

    @Test
    fun `has the prototype's mountains and foothills`() {
        for (expected in prototypeFarScenery()) {
            val world = World(expected.seed)
            assertMatches(expected.mountains, mountains(world))
            assertMatches(expected.foothills, foothills(world))
        }
    }

    @Test
    fun `has the prototype's clouds`() {
        for (expected in prototypeFarScenery()) {
            val clouds = World(expected.seed).clouds()
            assertEquals(expected.clouds.size, clouds.size)
            for ((wanted, cloud) in expected.clouds.zip(clouds)) {
                assertEquals(wanted.x, cloud.start.x, METRE_TOLERANCE)
                assertEquals(wanted.y, cloud.start.y, METRE_TOLERANCE)
                assertEquals(wanted.z, cloud.start.z, METRE_TOLERANCE)
                assertEquals(wanted.speed, cloud.speed, METRE_TOLERANCE)
                assertMatches(wanted.mesh, cloud.mesh)
            }
        }
    }

    @Test
    fun `drifts the clouds as the prototype does`() {
        for (expected in prototypeCloudPositions()) {
            val clouds = World(expected.seed).clouds()
            assertEquals(expected.positions.size, clouds.size)
            for ((wanted, cloud) in expected.positions.zip(clouds)) {
                val position = cloud.positionAt(expected.seconds)
                assertEquals(wanted.x, position.x, DRIFT_TOLERANCE)
                assertEquals(wanted.y, position.y, METRE_TOLERANCE)
                assertEquals(wanted.z, position.z, METRE_TOLERANCE)
            }
        }
    }

    @Test
    fun `never lets foothills turn white, and keeps snow heights in range`() {
        for (seed in SEEDS) {
            val world = World(seed)
            assertTrue(foothills(world).extras().all { it == FOOTHILL_SNOW_HEIGHT })
            assertTrue(mountains(world).extras().all { it in SNOW_HEIGHTS })
        }
    }

    @Test
    fun `makes only real numbers`() {
        for (seed in SEEDS) {
            val world = World(seed)
            val clouds = world.clouds()
            assertEquals(CLOUDS, clouds.size)
            for (mesh in listOf(mountains(world), foothills(world)) + clouds.map { it.mesh }) {
                for (index in 0 until mesh.floatCount) assertTrue(mesh.vertices[index].isFinite())
            }
        }
    }

    @Test
    fun `builds the same into a used mesh`() {
        val world = World(7)
        val used = foothills(world)
        used.clear()
        world.buildMountains(used)
        assertSameMesh(mountains(world), used)
    }
}
