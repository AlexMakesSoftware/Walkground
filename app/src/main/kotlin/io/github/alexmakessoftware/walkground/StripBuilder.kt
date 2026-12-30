package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Animal
import io.github.alexmakessoftware.walkground.world.Detail
import io.github.alexmakessoftware.walkground.world.Mesh
import io.github.alexmakessoftware.walkground.world.World
import io.github.alexmakessoftware.walkground.world.buildStrip
import java.util.concurrent.Executors

private const val THREAD_NAME = "StripBuilder"

/** Android runs this as background work, which can't hold up the drawing thread. */
private const val THREAD_PRIORITY = Thread.NORM_PRIORITY - 1

/** A strip's number, the detail it was built at, its triangles and any animal waiting in it. */
class BuiltStrip(val strip: Int, val detail: Detail, val mesh: Mesh, val animal: Animal?)

/**
 * Builds strips on a thread of its own, one at a time, reusing one mesh. Every function must be called from the same
 * thread, and none of them waits.
 */
class StripBuilder(private val world: World) {
    private val builderThread = Executors.newSingleThreadExecutor { work ->
        Thread(work, THREAD_NAME).apply { priority = THREAD_PRIORITY }
    }

    private val mesh = Mesh()

    /** From when a strip is asked for until it's released. */
    private var meshIsInUse = false

    @Volatile
    private var finished: BuiltStrip? = null

    /** Does nothing unless the previous strip has been taken and released. */
    fun startBuilding(strip: Int, detail: Detail) {
        if (meshIsInUse) return
        meshIsInUse = true
        builderThread.execute {
            mesh.clear()
            val trees = world.treesIn(strip, detail)
            val cover = world.groundCoverIn(strip, detail)
            world.buildStrip(strip, detail, mesh, trees, cover)
            val animal = world.spawnAnimal(strip, detail, trees, cover)
            finished = BuiltStrip(strip, detail, mesh, animal)
        }
    }

    /** Hands a strip over once. Null when none is ready. */
    fun takeFinishedStrip(): BuiltStrip? {
        // Clearing it when there's none could lose a strip that's finished at that moment.
        val strip = finished ?: return null
        finished = null
        return strip
    }

    /** The mesh may be used for the next strip, so the taken strip's mesh must not be read afterwards. */
    fun release() {
        meshIsInUse = false
    }

    /** Ends the thread, after any strip it's still building. Nothing can be built afterwards. */
    fun finish() = builderThread.shutdown()
}
