package io.github.alexmakessoftware.walkground

import android.opengl.GLES30
import io.github.alexmakessoftware.walkground.world.Mesh
import java.nio.FloatBuffer

/** How a [Mesh] lays out each corner: position, colour, then one extra number. The shaders use the same locations. */
private const val POSITION_LOCATION = 0
private const val COLOUR_LOCATION = 1
private const val EXTRA_LOCATION = 2
private const val POSITION_FLOATS = 3
private const val COLOUR_FLOATS = 3
private const val EXTRA_FLOATS = 1
private const val FLOATS_PER_CORNER = POSITION_FLOATS + COLOUR_FLOATS + EXTRA_FLOATS

/** A mesh copied into graphics memory, ready to draw. Another mesh can be uploaded over it. */
class MeshBuffer {
    private val vertexArray = IntArray(1).also { GLES30.glGenVertexArrays(1, it, 0) }[0]
    private val buffer = IntArray(1).also { GLES30.glGenBuffers(1, it, 0) }[0]
    private var cornerCount = 0

    init {
        GLES30.glBindVertexArray(vertexArray)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffer)
        describe(POSITION_LOCATION, POSITION_FLOATS, floatsBefore = 0)
        describe(COLOUR_LOCATION, COLOUR_FLOATS, floatsBefore = POSITION_FLOATS)
        describe(EXTRA_LOCATION, EXTRA_FLOATS, floatsBefore = POSITION_FLOATS + COLOUR_FLOATS)
    }

    fun upload(mesh: Mesh) {
        val bytes = mesh.floatCount * Float.SIZE_BYTES
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffer)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, bytes, FloatBuffer.wrap(mesh.vertices), GLES30.GL_STATIC_DRAW)
        cornerCount = mesh.floatCount / FLOATS_PER_CORNER
    }

    fun draw() {
        GLES30.glBindVertexArray(vertexArray)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, cornerCount)
    }

    private fun describe(location: Int, floats: Int, floatsBefore: Int) {
        val bytesPerCorner = FLOATS_PER_CORNER * Float.SIZE_BYTES
        val offset = floatsBefore * Float.SIZE_BYTES
        GLES30.glEnableVertexAttribArray(location)
        GLES30.glVertexAttribPointer(location, floats, GLES30.GL_FLOAT, false, bytesPerCorner, offset)
    }
}
