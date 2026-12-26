package io.github.alexmakessoftware.walkground

/** Anything that can draw a scene. Always called on the drawing thread, with OpenGL ready for use. */
interface SceneRenderer {

    /** Called before the first frame, and again if Android takes the graphics away and everything must be rebuilt. */
    fun onGraphicsReady()

    fun onResized(width: Int, height: Int)

    /** [elapsedSeconds] is the time since the previous frame. Time spent hidden isn't counted. */
    fun draw(elapsedSeconds: Float)
}
