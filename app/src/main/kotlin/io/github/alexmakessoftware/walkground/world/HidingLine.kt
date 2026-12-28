package io.github.alexmakessoftware.walkground.world

/** From the walker's eye through the middle of a tree, seen from above. */
internal data class HidingLine(private val eye: Point, private val tree: Point, private val comesFrom: Point) {
    private val comesFromSide = sideOf(comesFrom)

    /** Whether [point] is on the other side from where the squirrel comes. */
    fun isPast(point: Point): Boolean = sideOf(point) * comesFromSide < 0

    /** Positive to one side of the line and negative to the other. */
    private fun sideOf(point: Point): Double =
        (tree.x - eye.x) * (point.z - eye.z) - (tree.z - eye.z) * (point.x - eye.x)
}
