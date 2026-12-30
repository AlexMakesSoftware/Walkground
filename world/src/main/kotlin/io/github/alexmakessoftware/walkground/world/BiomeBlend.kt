package io.github.alexmakessoftware.walkground.world

private const val HALFWAY = 0.5

/** Where the walk is between two biomes. [progress] runs from 0, all [biomeBehind], to 1, all [biomeAhead]. */
data class BiomeBlend(val biomeBehind: Biome, val biomeAhead: Biome, val progress: Double)

/** Whichever of the two biomes there is more of. */
val BiomeBlend.mostly: Biome get() = if (progress < HALFWAY) biomeBehind else biomeAhead

/** One of the two biomes, the further into the blend the likelier it is [BiomeBlend.biomeAhead]. */
fun BiomeBlend.pick(random: Randomiser): Biome = if (random.nextFraction() < progress) biomeAhead else biomeBehind
