package io.github.alexmakessoftware.walkground

/**
 * Anything that can draw a scene. Always called on the drawing thread, with OpenGL ready for use unless it says
 * otherwise.
 */
interface SceneRenderer {

    /** True once the scene is complete and clear of the opening haze, so the last frame drawn can be left showing. */
    val canHoldStill: Boolean

    /** Called before the first frame, and again if Android takes the graphics away and everything must be rebuilt. */
    fun onGraphicsReady()

    fun onResized(width: Int, height: Int)

    /** [elapsedSeconds] is the time since the previous frame. Time spent hidden isn't counted. */
    fun draw(elapsedSeconds: Float)

    /** Called once, after which nothing is drawn. The graphics may already be gone, so OpenGL mustn't be used. */
    fun finish()
}
