package io.github.alexmakessoftware.walkground.world

private const val ONLY_ANIMAL_SEED_ROW = 18

/** All the animals together. */
private const val ANIMAL_CHANCE_PER_STRIP = 1.0 / 3

/** The animals found near the path, and the biomes each lives in. */
enum class PathAnimalKind(val livesIn: Set<Biome>) {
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

/** An animal of [kind], wherever the strip is. Null only when it needs something the strip doesn't have. */
internal fun World.createAnimal(
    kind: PathAnimalKind,
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    cover: GroundCover,
    random: Randomiser = randomiserFor(strip, ONLY_ANIMAL_SEED_ROW),
): PathAnimal? = when (kind) {
    PathAnimalKind.PATH_BIRD -> createBird(strip, cover, random)
    PathAnimalKind.SQUIRREL -> createSquirrel(strip, trees, cover, random)
    PathAnimalKind.RABBIT -> createRabbit(strip, detail, trees, random)
    PathAnimalKind.LIZARD -> createLizard(strip, detail, trees, random)
}

/** With [onlyAnimal], that kind or nothing. Otherwise usually nothing, and each kind has its chance. */
internal fun World.spawnOnlyOrUsualAnimal(
    onlyAnimal: PathAnimalKind?,
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    cover: GroundCover,
    usualRandomiser: (PathAnimalKind) -> Randomiser = { randomiserFor(strip, usualSeedRow(it)) },
): PathAnimal? {
    if (onlyAnimal != null) return createAnimal(onlyAnimal, strip, detail, trees, cover)
    // The first kind to turn up is the only one.
    return spawnBird(strip, cover, usualRandomiser(PathAnimalKind.PATH_BIRD))
        ?: spawnSquirrel(strip, trees, cover, usualRandomiser(PathAnimalKind.SQUIRREL))
        ?: spawnRabbit(strip, detail, trees, usualRandomiser(PathAnimalKind.RABBIT))
        ?: spawnLizard(strip, detail, trees, usualRandomiser(PathAnimalKind.LIZARD))
}

private fun usualSeedRow(kind: PathAnimalKind): Int = when (kind) {
    PathAnimalKind.PATH_BIRD -> BIRD_SEED_ROW
    PathAnimalKind.SQUIRREL -> SQUIRREL_SEED_ROW
    PathAnimalKind.RABBIT -> RABBIT_SEED_ROW
    PathAnimalKind.LIZARD -> LIZARD_SEED_ROW
}
