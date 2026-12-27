package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs

private const val SIDE_CHECK_METRES = 20.0

/** A plain fraction of the half-width of the view. */
private const val NEAR_THE_SIDE = 0.9

private const val GONE_AFTER_SECONDS = 14.0

/** An animal that waits near the path until the walker comes close, then leaves. Positions are as in its strip's mesh. */
interface PathAnimal {
    val waitsAt: Point

    /** In metres along the path. */
    val leavesWithin: Double

    /** [secondsSinceLeaving] is null while it waits. */
    fun addTo(mesh: Mesh, secondsSinceLeaving: Double?)
}

/** An animal as it is in one frame. */
class AnimalInView(val strip: Int, val animal: PathAnimal, val secondsSinceLeaving: Double?)

/** The animals in the strips held, and when each one left. */
class PathAnimals {
    private class Held(val animal: PathAnimal) {
        var seen = false

        /** Null while it waits. */
        var leftAt: Double? = null
    }

    private val held = mutableMapOf<Int, Held>()

    fun put(strip: Int, animal: PathAnimal) {
        held[strip] = Held(animal)
    }

    fun keepOnly(strips: IntRange) {
        held.keys.retainAll { it in strips }
    }

    fun clear() = held.clear()

    /** Makes any animal leave that the walker has come too close to. [seconds] is how long the walk has lasted. */
    fun animalsAt(seconds: Double, camera: Camera, view: FieldOfView): List<AnimalInView> {
        val inView = mutableListOf<AnimalInView>()
        val each = held.iterator()
        while (each.hasNext()) {
            val (strip, one) = each.next()
            val tooClose = one.leftAt == null && isTooClose(one.animal, strip, camera, view)
            // One that's too close when first asked about is never shown.
            if (tooClose && !one.seen) {
                each.remove()
                continue
            }
            one.seen = true
            if (tooClose) one.leftAt = seconds
            val secondsSinceLeaving = one.leftAt?.let { seconds - it }
            if (secondsSinceLeaving != null && secondsSinceLeaving >= GONE_AFTER_SECONDS) {
                each.remove()
                continue
            }
            inView.add(AnimalInView(strip, one.animal, secondsSinceLeaving))
        }
        return inView
    }

    private fun isTooClose(animal: PathAnimal, strip: Int, camera: Camera, view: FieldOfView): Boolean {
        val fromCamera = animal.waitsAt + Point(0.0, 0.0, strip * STRIP_METRES) - camera.position
        val metresAhead = fromCamera.z
        if (metresAhead <= animal.leavesWithin) return true
        if (metresAhead > SIDE_CHECK_METRES) return false
        val halfWidth = (fromCamera dot camera.forward) * view.tanAcross
        return abs(fromCamera dot camera.right) > NEAR_THE_SIDE * halfWidth
    }
}
