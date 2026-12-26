package io.github.alexmakessoftware.walkground.world

/** How much grows: plant amounts are multiplied by [plantMultiplier]. */
enum class Detail(val plantMultiplier: Double) {
    LOW(0.5),
    MEDIUM(1.0),
    HIGH(1.6),
}
