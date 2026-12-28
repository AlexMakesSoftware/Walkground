package io.github.alexmakessoftware.walkground.world

private const val HALFWAY = 0.5

/** Where the walk is between two biomes. [progress] runs from 0, all [from], to 1, all [to]. */
data class BiomeBlend(val from: Biome, val to: Biome, val progress: Double)

/** Whichever of the two biomes there is more of. */
val BiomeBlend.mostly: Biome get() = if (progress < HALFWAY) from else to

/** One of the two biomes, the further into the blend the likelier it is [BiomeBlend.to]. */
fun BiomeBlend.pick(random: SeededRandom): Biome = if (random.nextFraction() < progress) to else from
