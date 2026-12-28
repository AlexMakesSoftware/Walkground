package io.github.alexmakessoftware.walkground.world

import org.junit.Test

class BirdsTest {
    @Test
    fun `builds the same into a used mesh`() {
        val used = Mesh().also { buildBirds(3.0, it) }
        used.clear()
        buildBirds(9.0, used)
        assertSameMesh(Mesh().also { buildBirds(9.0, it) }, used)
    }
}
