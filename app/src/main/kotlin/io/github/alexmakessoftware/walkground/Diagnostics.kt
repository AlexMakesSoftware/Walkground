package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Biome
import io.github.alexmakessoftware.walkground.world.PathAnimalKind

/**
 * What a debug build has been told to show all the time, to look at it. The defaults are the walk as normal, which is
 * all a release build ever has.
 */
data class Diagnostics(
    val animal: PathAnimalKind? = null,
    val landscape: Biome? = null,
    val animalsIgnoreWalker: Boolean = false,
) {
    /** The landscapes the walk may pass through. */
    val biomes: Set<Biome>
        get() = landscape?.let(::setOf) ?: animal?.livesIn ?: Biome.entries.toSet()
}
