package io.github.alexmakessoftware.walkground

import android.opengl.GLES30
import android.util.Log
import kotlin.math.PI
import kotlin.math.cos

private const val TAG = "SkyRenderer"

private const val SECONDS_PER_BRIGHTNESS_CYCLE = 20f
private const val FULL_BRIGHTNESS = 1f
private const val DIMMEST_BRIGHTNESS = 0.75f

/** One triangle, large enough to cover the whole screen. */
private const val VERTEX_COUNT = 3

private const val VERTEX_SHADER = """#version 300 es
out float height;
void main() {
    vec2 corner = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    height = corner.y;
    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);
}
"""

private const val FRAGMENT_SHADER = """#version 300 es
precision highp float;
const vec3 BLUE = vec3(0.373, 0.624, 0.788);
const vec3 CREAM = vec3(0.937, 0.890, 0.796);
uniform float brightness;
in float height;
out vec4 colour;
void main() {
    colour = vec4(mix(CREAM, BLUE, height) * brightness, 1.0);
}
"""

/** A plain sky, cream at the bottom and blue at the top, that brightens and dims very slowly. */
class SkyRenderer : SceneRenderer {

    private var program = 0
    private var brightnessLocation = 0
    private var secondsIntoCycle = 0f

    override fun onGraphicsReady() {
        program = linkProgram()
        brightnessLocation = GLES30.glGetUniformLocation(program, "brightness")
    }

    override fun onResized(width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
    }

    override fun draw(elapsedSeconds: Float) {
        secondsIntoCycle = (secondsIntoCycle + elapsedSeconds) % SECONDS_PER_BRIGHTNESS_CYCLE
        GLES30.glUseProgram(program)
        GLES30.glUniform1f(brightnessLocation, currentBrightness())
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, VERTEX_COUNT)
    }

    private fun currentBrightness(): Float {
        val angle = 2 * PI.toFloat() * secondsIntoCycle / SECONDS_PER_BRIGHTNESS_CYCLE
        val dimming = (1 - cos(angle)) / 2
        return FULL_BRIGHTNESS - dimming * (FULL_BRIGHTNESS - DIMMEST_BRIGHTNESS)
    }

    private fun linkProgram(): Int {
        val vertexShader = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragmentShader = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        val linkedProgram = GLES30.glCreateProgram()
        GLES30.glAttachShader(linkedProgram, vertexShader)
        GLES30.glAttachShader(linkedProgram, fragmentShader)
        GLES30.glLinkProgram(linkedProgram)
        GLES30.glDeleteShader(vertexShader)
        GLES30.glDeleteShader(fragmentShader)

        val linked = IntArray(1)
        GLES30.glGetProgramiv(linkedProgram, GLES30.GL_LINK_STATUS, linked, 0)
        if (linked[0] == GLES30.GL_FALSE) {
            Log.e(TAG, "Couldn't link the sky program: ${GLES30.glGetProgramInfoLog(linkedProgram)}")
        }
        return linkedProgram
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)

        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == GLES30.GL_FALSE) {
            Log.e(TAG, "Couldn't compile a sky shader: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
