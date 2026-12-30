package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs

private const val SCREEN_EDGES_CHECKED_WITHIN_METRES = 20.0

/** A plain fraction of the way from the middle of the view to its side or top. */
private const val NEAR_THE_EDGE = 0.9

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
interface Animal {
    val waitsAt: Point

    /** In metres along the path. */
    val leavesWithin: Double

    /** In metres ahead: from further off, it doesn't mind being near the edge of the screen. */
    val screenEdgesCheckedWithin: Double get() = SCREEN_EDGES_CHECKED_WITHIN_METRES

    /** Whether it leaves when near the top of the screen, as well as the sides. */
    val leavesNearTopOfScreen: Boolean get() = false

    /** How long after leaving it's no longer drawn. */
    val goneAfterSeconds: Double get() = GONE_AFTER_SECONDS
}

/** An animal as it is in one frame. */
class AnimalInView(val strip: Int, val animal: Animal, val moment: AnimalMoment)

/**
 * The animals in the strips held, and when each one left. With [ignoreWalker] none ever leaves, and they fidget as if
 * the walker were far off.
 */
class Animals(private val ignoreWalker: Boolean = false) {
    private class HeldAnimal(val animal: Animal) {
        /** Whether it has been checked for the walker being too close. */
        var seen = false

        /** Null while it waits. */
        var leftAt: Double? = null
    }

    private val held = mutableMapOf<Int, HeldAnimal>()

    /** The moment [letAnimalsLeave] was last called for. */
    private var lastCheckedSeconds: Double? = null

    fun put(strip: Int, animal: Animal) {
        held[strip] = HeldAnimal(animal)
    }

    fun keepOnly(strips: IntRange) {
        held.keys.retainAll { it in strips }
    }

    fun clear() = held.clear()

    /** Makes any animal leave that the walker has come too close to, and drops those that have gone. */
    fun letAnimalsLeave(seconds: Double, camera: Camera, view: FieldOfView) {
        lastCheckedSeconds = seconds
        val each = held.iterator()
        while (each.hasNext()) {
            val (strip, one) = each.next()
            val eye = camera.position - Point(0.0, 0.0, strip * STRIP_METRES)
            val fromCamera = one.animal.waitsAt - eye
            val tooClose = !ignoreWalker && one.leftAt == null && isTooClose(one.animal, fromCamera, camera, view)
            // One that's too close when first asked about is never shown.
            val neverShown = tooClose && !one.seen
            one.seen = true
            if (tooClose) one.leftAt = seconds
            val hasGone = one.leftAt?.let { seconds - it >= one.animal.goneAfterSeconds } ?: false
            if (neverShown || hasGone) each.remove()
        }
    }

    /** Changes nothing. */
    fun animalsInView(seconds: Double, camera: Camera): List<AnimalInView> {
        check(seconds == lastCheckedSeconds) { "letAnimalsLeave wasn't last called for $seconds seconds" }
        // One put in since then hasn't been checked for the walker being too close.
        return held.filterValues { it.seen }.map { (strip, one) ->
            val eye = camera.position - Point(0.0, 0.0, strip * STRIP_METRES)
            val metresUntilItLeaves = if (ignoreWalker) {
                Double.POSITIVE_INFINITY
            } else {
                (one.animal.waitsAt - eye).z - one.animal.leavesWithin
            }
            val secondsSinceLeaving = one.leftAt?.let { seconds - it }
            AnimalInView(strip, one.animal, AnimalMoment(seconds, metresUntilItLeaves, secondsSinceLeaving, eye))
        }
    }

    private fun isTooClose(animal: Animal, fromCamera: Point, camera: Camera, view: FieldOfView): Boolean {
        val metresAhead = fromCamera.z
        if (metresAhead <= animal.leavesWithin) return true
        if (metresAhead > animal.screenEdgesCheckedWithin) return false
        val depth = fromCamera dot camera.forward
        val nearTheSide = abs(fromCamera dot camera.right) > NEAR_THE_EDGE * depth * view.tanAcross
        val nearTheTop = animal.leavesNearTopOfScreen &&
            (fromCamera dot camera.up) > NEAR_THE_EDGE * depth * view.tanUp
        return nearTheSide || nearTheTop
    }
}
