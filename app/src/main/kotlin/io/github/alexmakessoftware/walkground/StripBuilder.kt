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
 * Builds strips on a thread of its own, one at a time, reusing one mesh. It never says when a strip is ready:
 * [buildIfFree] and [takeStripOrNull] are designed to be polled, such as once a frame. Every function must be called
 * from the same thread, and none of them waits.
 */
class StripBuilder(private val world: World) {
    private val builderThread = Executors.newSingleThreadExecutor { work ->
        Thread(work, THREAD_NAME).apply { priority = THREAD_PRIORITY }
    }

    private val mesh = Mesh()

    /** From when a strip is asked for until it's released. */
    private var meshIsInUse = false

    @Volatile
    private var builtStrip: BuiltStrip? = null

    /** Does nothing unless the previous strip has been taken and released. */
    fun buildIfFree(strip: Int, detail: Detail) {
        if (meshIsInUse) return
        meshIsInUse = true
        builderThread.execute {
            mesh.clear()
            val trees = world.treesIn(strip, detail)
            val cover = world.groundCoverIn(strip, detail)
            val treePerches = world.buildStrip(strip, detail, mesh, trees, cover)
            val animal = world.spawnAnimal(strip, detail, treePerches, trees, cover)
            builtStrip = BuiltStrip(strip, detail, mesh, animal)
        }
    }

    /** Hands a strip over once. Null when none is ready. */
    fun takeStripOrNull(): BuiltStrip? {
        // Clearing it when there's none could lose a strip that's finished at that moment.
        val taken = builtStrip ?: return null
        builtStrip = null
        return taken
    }

    /** The mesh may be used for the next strip, so the taken strip's mesh must not be read afterwards. */
    fun release() {
        meshIsInUse = false
    }

    /** Ends the thread, after any strip it's still building. Nothing can be built afterwards. */
    fun finish() = builderThread.shutdown()
}
