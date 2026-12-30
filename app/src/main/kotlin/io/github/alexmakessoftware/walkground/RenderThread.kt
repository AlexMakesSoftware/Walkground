package io.github.alexmakessoftware.walkground

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import java.util.concurrent.CountDownLatch
import kotlin.math.roundToInt

private const val TAG = "RenderThread"

private const val OPENGL_ES_VERSION = 3
private const val BITS_PER_COLOUR = 8
private const val DEPTH_BITS = 24

/** How many points inside each pixel are checked for edges. More looks smoother and costs more. */
private const val ANTIALIASING_SAMPLES = 4
private const val NO_ANTIALIASING = 0

/** Enough to get over losing the graphics once, without retrying for ever on a phone that can't draw. */
private const val MAX_FAILED_FRAMES_IN_A_ROW = 3

private const val NANOS_PER_SECOND = 1_000_000_000f

/**
 * Owns the graphics connection and draws, on a thread of its own.
 *
 * The public functions may be called from any thread. Everything private runs on the drawing thread only.
 */
class RenderThread(
    private val sceneRenderer: SceneRenderer,
    private val framePacer: FramePacer,
    private val screenRefreshRate: () -> Float,
) {
    private val thread = HandlerThread(TAG, Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val handler = Handler(thread.looper)

    private val choreographer by lazy { Choreographer.getInstance() }
    private val onScreenRefresh = Choreographer.FrameCallback(::drawIfFrameIsDue)

    private var resumed = false
    private var holdStill = false
    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0

    private var previousFrameNanos: Long? = null
    private var failedFramesInARow = 0

    private var eglDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var eglSurface = EGL14.EGL_NO_SURFACE

    fun resume() {
        handler.post {
            resumed = true
            startDrawing()
        }
    }

    fun pause() {
        handler.post {
            resumed = false
            stopDrawing()
        }
    }

    /** While holding still, frames are drawn only until there is a complete picture to leave showing. */
    fun setHoldStill(holdStill: Boolean) {
        handler.post {
            if (holdStill == this.holdStill) return@post
            this.holdStill = holdStill
            startDrawing()
        }
    }

    fun onSurfaceReady(surface: Surface, width: Int, height: Int) {
        handler.post {
            disconnectFromSurface()
            this.surface = surface
            surfaceWidth = width
            surfaceHeight = height
            startDrawing()
        }
    }

    /** Waits for the drawing thread, because Android may destroy the surface as soon as this returns. */
    fun onSurfaceLost() = runAndWait {
        stopDrawing()
        disconnectFromSurface()
        surface = null
    }

    /** Releases everything. Nothing can be drawn afterwards. */
    fun finish() {
        runAndWait {
            stopDrawing()
            sceneRenderer.finish()
            releaseGraphics()
            surface = null
        }
        thread.quitSafely()
    }

    private fun runAndWait(action: () -> Unit) {
        val done = CountDownLatch(1)
        val accepted = handler.post {
            action()
            done.countDown()
        }
        if (accepted) done.await()
    }

    private fun startDrawing() {
        stopDrawing()
        if (resumed && surface != null) choreographer.postFrameCallback(onScreenRefresh)
    }

    private fun stopDrawing() {
        choreographer.removeFrameCallback(onScreenRefresh)
        previousFrameNanos = null
        failedFramesInARow = 0
    }

    private fun drawIfFrameIsDue(refreshNanos: Long) {
        if (isFrameDue(refreshNanos)) {
            val frameShown = drawFrame(refreshNanos)
            if (frameShown && holdStill && sceneRenderer.canHoldStill) return
        }
        if (failedFramesInARow < MAX_FAILED_FRAMES_IN_A_ROW) {
            choreographer.postFrameCallback(onScreenRefresh)
        } else {
            Log.e(TAG, "Giving up drawing until the wallpaper is next shown")
        }
    }

    /** Goes by time, because this thread isn't told about refreshes that happen while it's busy drawing. */
    private fun isFrameDue(refreshNanos: Long): Boolean {
        val previousNanos = previousFrameNanos ?: return true
        val refreshRate = screenRefreshRate()
        val refreshesSincePrevious = ((refreshNanos - previousNanos) / NANOS_PER_SECOND * refreshRate).roundToInt()
        return refreshesSincePrevious >= framePacer.refreshesPerFrame(refreshRate)
    }

    /** Returns whether the frame reached the screen. */
    private fun drawFrame(refreshNanos: Long): Boolean {
        val elapsedNanos = refreshNanos - (previousFrameNanos ?: refreshNanos)
        previousFrameNanos = refreshNanos

        if (connectToSurface()) {
            sceneRenderer.draw(elapsedNanos / NANOS_PER_SECOND)
            if (EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                failedFramesInARow = 0
                return true
            }
        }
        Log.w(TAG, "Couldn't draw a frame, EGL error 0x${EGL14.eglGetError().toString(16)}")
        failedFramesInARow++
        releaseGraphics()
        return false
    }

    private fun connectToSurface(): Boolean {
        if (eglSurface != EGL14.EGL_NO_SURFACE) return true
        val validSurface = surface?.takeIf { it.isValid } ?: return false

        val contextIsNew = eglContext == EGL14.EGL_NO_CONTEXT
        if (contextIsNew && !createContext()) return false

        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, validSurface, intArrayOf(EGL14.EGL_NONE), 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) return false
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return false

        if (contextIsNew) sceneRenderer.onGraphicsReady()
        sceneRenderer.onResized(surfaceWidth, surfaceHeight)
        return true
    }

    private fun createContext(): Boolean {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

        eglConfig = chooseConfig() ?: return false
        val contextAttributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, OPENGL_ES_VERSION, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttributes, 0)
        return eglContext != EGL14.EGL_NO_CONTEXT
    }

    private fun chooseConfig(): EGLConfig? =
        chooseConfig(ANTIALIASING_SAMPLES) ?: chooseConfig(NO_ANTIALIASING)

    /** EGL lists the deepest colours first, so asking for 8 bits can return 10. This picks exactly 8. */
    private fun chooseConfig(antialiasingSamples: Int): EGLConfig? {
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RED_SIZE, BITS_PER_COLOUR,
            EGL14.EGL_GREEN_SIZE, BITS_PER_COLOUR,
            EGL14.EGL_BLUE_SIZE, BITS_PER_COLOUR,
            EGL14.EGL_DEPTH_SIZE, DEPTH_BITS,
            EGL14.EGL_SAMPLES, antialiasingSamples,
            EGL14.EGL_NONE,
        )
        val count = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, wanted, 0, null, 0, 0, count, 0)
        val configs = arrayOfNulls<EGLConfig>(count[0])
        EGL14.eglChooseConfig(eglDisplay, wanted, 0, configs, 0, configs.size, count, 0)
        return configs.firstOrNull { redBits(it) == BITS_PER_COLOUR }
    }

    private fun redBits(config: EGLConfig?): Int {
        val bits = IntArray(1)
        EGL14.eglGetConfigAttrib(eglDisplay, config, EGL14.EGL_RED_SIZE, bits, 0)
        return bits[0]
    }

    private fun disconnectFromSurface() {
        if (eglSurface == EGL14.EGL_NO_SURFACE) return
        EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(eglDisplay, eglSurface)
        eglSurface = EGL14.EGL_NO_SURFACE
    }

    private fun releaseGraphics() {
        disconnectFromSurface()
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return
        if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
        EGL14.eglReleaseThread()
        EGL14.eglTerminate(eglDisplay)
        eglContext = EGL14.EGL_NO_CONTEXT
        eglDisplay = EGL14.EGL_NO_DISPLAY
    }
}
