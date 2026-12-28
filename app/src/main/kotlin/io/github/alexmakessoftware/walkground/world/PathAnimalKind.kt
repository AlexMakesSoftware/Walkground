package io.github.alexmakessoftware.walkground.world

/** All the animals together. */
private const val ANIMAL_CHANCE_PER_STRIP = 1.0 / 25

/** The animals found near the path, and the biomes each lives in. */
internal enum class PathAnimalKind(val livesIn: Set<Biome>) {
    PATH_BIRD(Biome.entries.toSet() - Biome.DESERT),
    SQUIRREL(setOf(Biome.SNOWY_PINES, Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND)),
    RABBIT(setOf(Biome.BIRCH_WOOD, Biome.WOODLAND, Biome.MEADOW)),
    LIZARD(setOf(Biome.DESERT)),
}

/** The chance that this strip has one, before allowing for anything else it needs, such as a tree to climb. */
internal fun World.chanceOf(kind: PathAnimalKind, strip: Int): Double {
    val biome = biomesAt(strip * STRIP_METRES).mostly
    if (biome !in kind.livesIn) return 0.0
    return ANIMAL_CHANCE_PER_STRIP / PathAnimalKind.entries.count { biome in it.livesIn }
}
