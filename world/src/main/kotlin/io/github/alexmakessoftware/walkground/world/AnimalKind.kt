package io.github.alexmakessoftware.walkground.world

/** For every animal near the path. Its own, so that animals don't affect what else goes in a strip. */
internal const val ANIMAL_RANDOM_STREAM = 18

/** All the animals together. */
private const val ANIMAL_CHANCE_PER_STRIP = 1.0 / 3

/** The animals found near the path, and the biomes each lives in. */
enum class AnimalKind(val livesIn: Set<Biome>) {
    BIRD(Biome.entries.toSet() - Biome.DESERT),
    SQUIRREL(setOf(Biome.SNOWY_PINES, Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND)),
    RABBIT(setOf(Biome.BIRCH_WOOD, Biome.WOODLAND, Biome.MEADOW)),
    LIZARD(setOf(Biome.DESERT)),
}

/**
 * Which kind of animal a strip has, if any. A [roll] below [chancePerStrip] is shared equally among the kinds that live
 * in the [biome], in the order they're listed.
 */
internal fun chooseAnimalKindFor(
    biome: Biome,
    roll: Double,
    chancePerStrip: Double = ANIMAL_CHANCE_PER_STRIP,
): AnimalKind? {
    if (roll >= chancePerStrip) return null
    val living = AnimalKind.entries.filter { biome in it.livesIn }
    return living[(roll / chancePerStrip * living.size).toInt()]
}

/** As above, for the biome that the start of the [strip] is mostly in. */
internal fun World.chooseAnimalKindFor(strip: Int, roll: Double): AnimalKind? =
    chooseAnimalKindFor(biomesAt(strip * STRIP_METRES).mostly, roll)

/** An animal of [kind], wherever the strip is. */
internal fun World.createAnimal(
    kind: AnimalKind,
    strip: Int,
    detail: Detail,
    trees: List<Tree>,
    cover: GroundCover,
    random: Randomiser,
): Animal = when (kind) {
    AnimalKind.BIRD -> createBird(strip, cover, random)
    AnimalKind.SQUIRREL -> createSquirrel(strip, detail, trees, cover, random)
    AnimalKind.RABBIT -> createRabbit(strip, detail, trees, random)
    AnimalKind.LIZARD -> createLizard(strip, detail, trees, random)
}
