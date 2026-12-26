package io.github.alexmakessoftware.walkground.world

import org.junit.Test

class BirdsTest {
    @Test
    fun `flies the prototype's birds`() {
        for (expected in prototypeBirds()) {
            assertMatches(expected.mesh, Mesh().also { buildBirds(expected.seconds, it) })
        }
    }

    @Test
    fun `builds the same into a used mesh`() {
        val used = Mesh().also { buildBirds(3.0, it) }
        used.clear()
        buildBirds(9.0, used)
        assertSameMesh(Mesh().also { buildBirds(9.0, it) }, used)
    }
}
