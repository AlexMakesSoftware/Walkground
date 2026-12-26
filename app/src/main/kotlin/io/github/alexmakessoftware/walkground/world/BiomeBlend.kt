package io.github.alexmakessoftware.walkground.world

/** Where the walk is between two biomes. [progress] runs from 0, all [from], to 1, all [to]. */
data class BiomeBlend(val from: Biome, val to: Biome, val progress: Double)

/** One of the two biomes, the further into the blend the likelier it is [BiomeBlend.to]. */
fun BiomeBlend.pick(random: SeededRandom): Biome = if (random.nextFraction() < progress) to else from
