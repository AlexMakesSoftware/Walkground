package io.github.alexmakessoftware.walkground.world

/** One part of an [AnimationCycle]. */
sealed interface AnimationStep {
    val seconds: Double
}

/** Goes from wherever the last move ended to [targetAmount], starting and ending gently. */
class Move(val targetAmount: Double, override val seconds: Double) : AnimationStep

/** Stays wherever the last move ended. */
class Pause(override val seconds: Double) : AnimationStep

/**
 * A movement that plays over and over, such as an ear that twitches now and then. It only says how far the movement has
 * got: 0 is at rest, and 1 and -1 are as far as it goes each way. Whoever uses it decides what moves.
 */
class AnimationCycle(private val steps: List<AnimationStep>) {
    private val cycleSeconds = steps.sumOf { it.seconds }
    private val endAmount = steps.filterIsInstance<Move>().last().targetAmount

    fun amount(clockSeconds: Double): Double {
        var secondsIntoStep = clockSeconds.mod(cycleSeconds)
        var startAmount = endAmount
        for (step in steps) {
            val targetAmount = if (step is Move) step.targetAmount else startAmount
            if (secondsIntoStep < step.seconds) {
                return lerp(startAmount, targetAmount, smoothStep(0.0, step.seconds, secondsIntoStep))
            }
            secondsIntoStep -= step.seconds
            startAmount = targetAmount
        }
        return endAmount
    }
}

/** These steps, [times] times over. */
internal fun List<AnimationStep>.repeated(times: Int): List<AnimationStep> = List(times) { this }.flatten()
