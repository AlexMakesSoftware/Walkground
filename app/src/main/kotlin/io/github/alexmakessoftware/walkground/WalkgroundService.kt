package io.github.alexmakessoftware.walkground

import android.hardware.display.DisplayManager
import android.service.wallpaper.WallpaperService
import android.view.Display
import android.view.SurfaceHolder
import io.github.alexmakessoftware.walkground.world.Biome
import io.github.alexmakessoftware.walkground.world.GeneratedWorld
import io.github.alexmakessoftware.walkground.world.SIDE_PATH_STRETCH_STRIPS
import kotlin.random.Random

private const val MAX_FRAMES_PER_SECOND = 30

/** About one side path every 3 minutes, and usually one in sight from the start: for looking at them. */
private const val OFTEN_SIDE_PATH_STRETCH_STRIPS = 14

/** How many different worlds there are. */
private const val SEED_COUNT = 1 shl 24

/** What Android starts to show the wallpaper. */
class WalkgroundService : WallpaperService() {

    override fun onCreateEngine(): Engine = WalkgroundEngine()

    /** One running wallpaper. The preview and the applied wallpaper can run side by side, each with its own world. */
    private inner class WalkgroundEngine : Engine() {
        private val screen = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        private val savedSettings = SavedSettings(defaultPreferences())

        /** Android holds on to closed engines, so [onDestroy] lets go of this, which uses nearly all the memory. */
        private var currentWalk: CurrentWalk? = startWalk(savedSettings.read())

        private val holdStillWatcher = HoldStillWatcher(this@WalkgroundService) { reason ->
            currentWalk?.renderThread?.setHoldStill(reason != null)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            currentWalk?.renderThread?.onSurfaceReady(holder.surface, width, height)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            currentWalk?.renderThread?.onSurfaceLost()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) {
                applySettings(savedSettings.read())
                holdStillWatcher.start()
                currentWalk?.renderThread?.resume()
            } else {
                holdStillWatcher.stop()
                currentWalk?.renderThread?.pause()
            }
        }

        override fun onDestroy() {
            holdStillWatcher.stop()
            currentWalk?.renderThread?.finish()
            currentWalk = null
        }

        /** Only a change to the biomes allowed needs a new walk. */
        private fun applySettings(settings: WalkSettings) {
            val walk = currentWalk ?: return
            if (settings.biomeSwitches.biomes == walk.biomes) {
                walk.renderer.settings = settings
                walk.renderer.levelSpeed = savedDiagnostics(defaultPreferences()).levelSpeedFor(settings)
            } else {
                replaceWalk(walk, settings)
            }
        }

        private fun replaceWalk(oldWalk: CurrentWalk, settings: WalkSettings) {
            // Finished first, because only one thread at a time can be connected to the surface.
            oldWalk.renderThread.finish()
            val newWalk = startWalk(settings)
            currentWalk = newWalk
            // Without a surface yet, onSurfaceChanged hands it over when there is one.
            val holder = surfaceHolder
            if (holder.surface.isValid) {
                val size = holder.surfaceFrame
                newWalk.renderThread.onSurfaceReady(holder.surface, size.width(), size.height())
            }
        }

        private fun startWalk(settings: WalkSettings): CurrentWalk {
            val biomes = settings.biomeSwitches.biomes
            // Apart from the speed, these are used only here, so that a walk already under way isn't changed.
            val diagnostics = savedDiagnostics(defaultPreferences())
            val world = GeneratedWorld(
                Random.nextInt(SEED_COUNT),
                diagnostics.biomesOr(biomes),
                diagnostics.animal,
                if (diagnostics.sidePathsOften) OFTEN_SIDE_PATH_STRETCH_STRIPS else SIDE_PATH_STRETCH_STRIPS,
            )
            val renderer = WalkRenderer(
                world,
                settings,
                diagnostics.levelSpeedFor(settings),
                diagnostics.animalsIgnoreWalker,
            )
            val renderThread = RenderThread(
                renderer,
                FramePacer(MAX_FRAMES_PER_SECOND),
                screenRefreshRate = { screen.refreshRate },
            )
            return CurrentWalk(biomes, renderer, renderThread)
        }

        private fun Diagnostics.levelSpeedFor(settings: WalkSettings): Double =
            levelSpeedOr(settings.speed.metresPerSecond)
    }

    /** [biomes] are those the user's settings allowed when it started, whatever the diagnostics then made of them. */
    private class CurrentWalk(val biomes: Set<Biome>, val renderer: WalkRenderer, val renderThread: RenderThread)
}
