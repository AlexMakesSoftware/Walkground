package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.AnimalKind
import io.github.alexmakessoftware.walkground.world.Biome

/**
 * What a debug build has been told to show all the time, to look at it. The defaults are the walk as normal, which is
 * all a release build ever has.
 */
data class Diagnostics(
    val animal: AnimalKind? = null,
    val landscape: Biome? = null,
    val animalsIgnoreWalker: Boolean = false,
    val sidePathsOften: Boolean = false,
    /** The speed on level ground. Null means the user's own setting. */
    val metresPerSecond: Double? = null,
) {
    /** The landscapes the walk may pass through: the [usual] ones, unless a landscape or an animal is chosen here. */
    fun biomesOr(usual: Set<Biome>): Set<Biome> = landscape?.let(::setOf) ?: animal?.livesIn ?: usual

    /** In metres a second, on level ground: the [usual] speed, unless one is chosen here. */
    fun levelSpeedOr(usual: Double): Double = metresPerSecond ?: usual
}
