package io.github.alexmakessoftware.walkground.world

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Each way from the middle. Kept tiny, so that watching it doesn't make anyone feel sick. */
private const val SWAY_METRES = 0.01
private const val BOB_METRES = 0.01

/** About 1.8 steps a second at the medium walking speed. */
private const val STEP_METRES = 0.68

private const val FADE_SECONDS = 1.5

/** How far the head is from its usual place, in metres. */
internal class HeadShift(val across: Double, val up: Double)

/** The slight sway and bob of someone walking. */
internal class HeadMovement {
    private var stepsTaken = 0.0
    private var sway = 0.0
    private var bob = 0.0

    /** [metresWalked] is the distance covered in this frame. */
    fun nextShift(frameSeconds: Double, metresWalked: Double, on: Boolean): HeadShift {
        stepsTaken += metresWalked / STEP_METRES
        sway = eased(sway, if (on) SWAY_METRES else 0.0, frameSeconds, FADE_SECONDS)
        bob = eased(bob, if (on) BOB_METRES else 0.0, frameSeconds, FADE_SECONDS)
        // One sway every two steps and one bob a step, both furthest out halfway through a step.
        return HeadShift(across = sway * sin(PI * stepsTaken), up = -bob * cos(2 * PI * stepsTaken))
    }
}
