package io.github.alexmakessoftware.walkground.world

import org.junit.Test

class BackgroundBirdsTest {
    @Test
    fun `builds the same into a used mesh`() {
        val used = Mesh().also { buildBackgroundBirds(3.0, it) }
        used.clear()
        buildBackgroundBirds(9.0, used)
        assertSameMesh(Mesh().also { buildBackgroundBirds(9.0, it) }, used)
    }
}
