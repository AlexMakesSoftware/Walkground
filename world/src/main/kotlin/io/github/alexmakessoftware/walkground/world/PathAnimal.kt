package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs

private const val SIDE_CHECK_METRES = 20.0

/** A plain fraction of the half-width of the view. */
private const val NEAR_THE_SIDE = 0.9

internal const val GONE_AFTER_SECONDS = 14.0

/**
 * The small movements stop once the walker is the first distance from making the animal leave, and fade from the
 * second.
 */
private const val STILL_WITHIN_METRES = 1.5
private const val MOVING_BEYOND_METRES = 3.0

/** Waiting animals start their small movements at different times. */
private const val MOST_CLOCK_OFFSET_SECONDS = 50.0

/** What decides where an animal is and how it holds itself in one frame. */
class AnimalMoment(
    /** How long the walk has lasted. */
    val seconds: Double,
    /** How much nearer the walker may come before it leaves. */
    val metresUntilItLeaves: Double,
    /** Null while it waits. */
    val secondsSinceLeaving: Double?,
    /** Where the walker's eye is, positioned as in the strip's mesh. */
    val eye: Point,
)

/**
 * How much an animal fidgets as it waits: from 1 with the walker far off to 0 shortly before it leaves. [running] is 0
 * while it waits and 1 at a full run, when it doesn't fidget at all.
 */
internal fun AnimalMoment.restlessness(running: Double): Double =
    (1 - running) * smoothStep(STILL_WITHIN_METRES, MOVING_BEYOND_METRES, metresUntilItLeaves)

/** Added to the time, so that animals don't fidget in step with each other. */
internal fun Randomiser.nextClockOffsetSeconds(mostSeconds: Double = MOST_CLOCK_OFFSET_SECONDS): Double =
    nextFraction() * mostSeconds

/**
 * An animal that waits near the path until the walker comes close, then leaves. Positions are as in its strip's mesh.
 */
interface PathAnimal {
    val waitsAt: Point

    /** In metres along the path. */
    val leavesWithin: Double

    /** How long after leaving it's no longer drawn. */
    val goneAfterSeconds: Double get() = GONE_AFTER_SECONDS
}

/** An animal as it is in one frame. */
class AnimalInView(val strip: Int, val animal: PathAnimal, val moment: AnimalMoment)

/**
 * The animals in the strips held, and when each one left. With [ignoreWalker] none ever leaves, and they fidget as if
 * the walker were far off.
 */
class PathAnimals(private val ignoreWalker: Boolean = false) {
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
            val eye = camera.position - Point(0.0, 0.0, strip * STRIP_METRES)
            val fromCamera = one.animal.waitsAt - eye
            val tooClose = !ignoreWalker && one.leftAt == null && isTooClose(one.animal, fromCamera, camera, view)
            // One that's too close when first asked about is never shown.
            if (tooClose && !one.seen) {
                each.remove()
                continue
            }
            one.seen = true
            if (tooClose) one.leftAt = seconds
            val secondsSinceLeaving = one.leftAt?.let { seconds - it }
            if (secondsSinceLeaving != null && secondsSinceLeaving >= one.animal.goneAfterSeconds) {
                each.remove()
                continue
            }
            val metresUntilItLeaves =
                if (ignoreWalker) Double.POSITIVE_INFINITY else fromCamera.z - one.animal.leavesWithin
            val moment = AnimalMoment(seconds, metresUntilItLeaves, secondsSinceLeaving, eye)
            inView.add(AnimalInView(strip, one.animal, moment))
        }
        return inView
    }

    private fun isTooClose(animal: PathAnimal, fromCamera: Point, camera: Camera, view: FieldOfView): Boolean {
        val metresAhead = fromCamera.z
        if (metresAhead <= animal.leavesWithin) return true
        if (metresAhead > SIDE_CHECK_METRES) return false
        val halfWidth = (fromCamera dot camera.forward) * view.tanAcross
        return abs(fromCamera dot camera.right) > NEAR_THE_SIDE * halfWidth
    }
}
