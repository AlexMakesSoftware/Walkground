package io.github.alexmakessoftware.walkground

import android.hardware.display.DisplayManager
import android.service.wallpaper.WallpaperService
import android.view.Display
import android.view.SurfaceHolder
import io.github.alexmakessoftware.walkground.world.GeneratedWorld
import kotlin.random.Random

private const val MAX_FRAMES_PER_SECOND = 30

/** How many different worlds there are. */
private const val SEED_COUNT = 1 shl 24

/** What Android starts to show the wallpaper. */
class WalkgroundService : WallpaperService() {

    override fun onCreateEngine(): Engine = WalkgroundEngine()

    /** One running wallpaper. The preview and the applied wallpaper can run side by side, each with its own world. */
    private inner class WalkgroundEngine : Engine() {
        private val screen = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        private val savedSettings = SavedSettings(defaultPreferences())

        // Android holds on to closed engines, so onDestroy lets go of these two, which use nearly all the memory.
        private var renderer: WalkRenderer?
        private var renderThread: RenderThread?

        init {
            // Read only here, so that a wallpaper already running keeps its walk.
            val diagnostics = savedDiagnostics(defaultPreferences())
            val world = GeneratedWorld(Random.nextInt(SEED_COUNT), diagnostics.biomes, diagnostics.animal)
            val newRenderer = WalkRenderer(world, savedSettings.read(), diagnostics.animalsIgnoreWalker)
            renderer = newRenderer
            renderThread = RenderThread(
                newRenderer,
                FramePacer(MAX_FRAMES_PER_SECOND),
                screenRefreshRate = { screen.refreshRate },
            )
        }

        private val holdStillWatcher = HoldStillWatcher(this@WalkgroundService) { reason ->
            renderThread?.setHoldStill(reason != null)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            renderThread?.onSurfaceReady(holder.surface, width, height)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            renderThread?.onSurfaceLost()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) {
                renderer?.settings = savedSettings.read()
                holdStillWatcher.start()
                renderThread?.resume()
            } else {
                holdStillWatcher.stop()
                renderThread?.pause()
            }
        }

        override fun onDestroy() {
            holdStillWatcher.stop()
            renderThread?.finish()
            renderThread = null
            renderer = null
        }
    }
}
