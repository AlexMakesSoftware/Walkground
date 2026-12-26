package io.github.alexmakessoftware.walkground

import android.opengl.GLES30
import android.util.Log
import io.github.alexmakessoftware.walkground.world.Colour
import io.github.alexmakessoftware.walkground.world.Point

private const val TAG = "ShaderProgram"

/**
 * A small program run by the graphics chip. Its uniforms (the inputs that stay the same for a whole draw call) are set
 * by name, and only while it's in use.
 */
class ShaderProgram(vertexSource: String, fragmentSource: String) {
    private val program = link(vertexSource, fragmentSource)
    private val uniformLocations = mutableMapOf<String, Int>()

    fun use() = GLES30.glUseProgram(program)

    fun set(uniform: String, value: Float) = GLES30.glUniform1f(locationOf(uniform), value)

    fun set(uniform: String, x: Float, y: Float) = GLES30.glUniform2f(locationOf(uniform), x, y)

    fun set(uniform: String, colour: Colour) =
        GLES30.glUniform3f(locationOf(uniform), colour.red, colour.green, colour.blue)

    fun set(uniform: String, point: Point) =
        GLES30.glUniform3f(locationOf(uniform), point.x.toFloat(), point.y.toFloat(), point.z.toFloat())

    fun setMatrix(uniform: String, matrix: FloatArray) =
        GLES30.glUniformMatrix4fv(locationOf(uniform), 1, false, matrix, 0)

    private fun locationOf(uniform: String): Int =
        uniformLocations.getOrPut(uniform) { GLES30.glGetUniformLocation(program, uniform) }

    private fun link(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compile(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val linkedProgram = GLES30.glCreateProgram()
        GLES30.glAttachShader(linkedProgram, vertexShader)
        GLES30.glAttachShader(linkedProgram, fragmentShader)
        GLES30.glLinkProgram(linkedProgram)
        GLES30.glDeleteShader(vertexShader)
        GLES30.glDeleteShader(fragmentShader)

        val linked = IntArray(1)
        GLES30.glGetProgramiv(linkedProgram, GLES30.GL_LINK_STATUS, linked, 0)
        if (linked[0] == GLES30.GL_FALSE) {
            Log.e(TAG, "Couldn't link a program: ${GLES30.glGetProgramInfoLog(linkedProgram)}")
        }
        return linkedProgram
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)

        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == GLES30.GL_FALSE) {
            Log.e(TAG, "Couldn't compile a shader: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
