package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Detail

/** The names are saved on the phone, so renaming one loses the user's choice. */
enum class WalkingSpeed(val metresPerSecond: Double) {
    SLOW(0.8),
    MEDIUM(1.2),
    FAST(1.8),
}

/** What the user has chosen. */
data class WalkSettings(
    val speed: WalkingSpeed = WalkingSpeed.MEDIUM,
    val detail: Detail = Detail.MEDIUM,
    val realisticMovement: Boolean = true,
    val speedChangesOnHills: Boolean = true,
)
