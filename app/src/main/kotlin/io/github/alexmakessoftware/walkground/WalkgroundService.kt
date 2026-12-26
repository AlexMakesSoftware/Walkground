package io.github.alexmakessoftware.walkground

import android.hardware.display.DisplayManager
import android.service.wallpaper.WallpaperService
import android.view.Display
import android.view.SurfaceHolder

private const val MAX_FRAMES_PER_SECOND = 30

/** What Android starts to show the wallpaper. */
class WalkgroundService : WallpaperService() {

    override fun onCreateEngine(): Engine = WalkgroundEngine()

    /** One running wallpaper. The preview and the applied wallpaper can run side by side, each with its own. */
    private inner class WalkgroundEngine : Engine() {
        private val screen = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        private val renderThread = RenderThread(
            SkyRenderer(),
            FramePacer(MAX_FRAMES_PER_SECOND),
            screenRefreshRate = { screen.refreshRate },
        )

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            renderThread.surfaceReady(holder.surface, width, height)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            renderThread.surfaceLost()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) renderThread.resume() else renderThread.pause()
        }

        override fun onDestroy() {
            renderThread.finish()
        }
    }
}
