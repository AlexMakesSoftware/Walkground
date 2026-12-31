package io.github.alexmakessoftware.walkground.world

/** Which strips are held, and which is needed next. */
internal class StripQueue {
    private val held = mutableSetOf<Int>()

    val strips: Set<Int>
        get() = held

    fun nearestMissing(metresFromStart: Double): Int? = nearestMissingStrip(metresFromStart, held)

    fun isWaitingFor(strip: Int, metresFromStart: Double): Boolean =
        strip !in held && strip in stripsAround(metresFromStart)

    fun add(strip: Int) {
        held.add(strip)
    }

    fun dropPassed(metresFromStart: Double) {
        val around = stripsAround(metresFromStart)
        held.retainAll { it in around }
    }

    fun clear() = held.clear()
}
