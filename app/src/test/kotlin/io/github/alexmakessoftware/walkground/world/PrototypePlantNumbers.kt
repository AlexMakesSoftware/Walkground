package io.github.alexmakessoftware.walkground.world

// Taken by running the functions in design/walkthrough-poc.html, with the whole-metre rounding in its look(z) replaced
// by blendLook(z). Regenerate the same way; don't edit by hand.

class PrototypeBiomePlants(
    val biome: Biome,
    val treeMix: Map<TreeKind, Double>,
    val trees: Double,
    val tufts: Double,
    val flowerAmount: Double,
    val shrubs: Double,
    val pine: Colour,
    val rock: Colour,
    val leaf: List<Colour>?,
    val flowers: List<Colour>?,
)

class PrototypeSeasonPlants(val season: Season, val leaf: List<Colour>, val flowers: List<Colour>)

internal val PROTOTYPE_BIOME_PLANTS = listOf(
    PrototypeBiomePlants(
        biome = Biome.SNOWY_PINES,
        treeMix = mapOf(TreeKind.PINE to 1.0),
        trees = 0.75,
        tufts = 0.12,
        flowerAmount = 0.0,
        shrubs = 0.5,
        pine = colourOf(0x3B6A63),
        rock = colourOf(0x8D949B),
        leaf = listOf(colourOf(0xC9D6D8), colourOf(0xDFE7EA), colourOf(0xB7C7C9)),
        flowers = null,
    ),
    PrototypeBiomePlants(
        biome = Biome.PINE_FOREST,
        treeMix = mapOf(TreeKind.PINE to 0.9, TreeKind.BROADLEAF to 0.03, TreeKind.BIRCH to 0.07),
        trees = 1.0,
        tufts = 0.8,
        flowerAmount = 0.3,
        shrubs = 1.0,
        pine = colourOf(0x2F5F55),
        rock = colourOf(0x8B9296),
        leaf = listOf(colourOf(0x6D8F4C), colourOf(0x8A9C4B), colourOf(0x5F8148)),
        flowers = null,
    ),
    PrototypeBiomePlants(
        biome = Biome.BIRCH_WOOD,
        treeMix = mapOf(TreeKind.PINE to 0.08, TreeKind.BROADLEAF to 0.1, TreeKind.BIRCH to 0.82),
        trees = 0.9,
        tufts = 1.0,
        flowerAmount = 0.6,
        shrubs = 0.8,
        pine = colourOf(0x3F7355),
        rock = colourOf(0xA3A49B),
        leaf = null,
        flowers = null,
    ),
    PrototypeBiomePlants(
        biome = Biome.WOODLAND,
        treeMix = mapOf(TreeKind.PINE to 0.22, TreeKind.BROADLEAF to 0.6, TreeKind.BIRCH to 0.18),
        trees = 0.95,
        tufts = 1.0,
        flowerAmount = 0.5,
        shrubs = 1.1,
        pine = colourOf(0x3F7355),
        rock = colourOf(0x9B9C93),
        leaf = null,
        flowers = null,
    ),
    PrototypeBiomePlants(
        biome = Biome.MEADOW,
        treeMix = mapOf(TreeKind.PINE to 0.1, TreeKind.BROADLEAF to 0.75, TreeKind.BIRCH to 0.15),
        trees = 0.14,
        tufts = 1.9,
        flowerAmount = 3.0,
        shrubs = 0.5,
        pine = colourOf(0x4B8263),
        rock = colourOf(0xA5A59D),
        leaf = null,
        flowers = null,
    ),
    PrototypeBiomePlants(
        biome = Biome.SAVANNA,
        treeMix = mapOf(TreeKind.BROADLEAF to 0.06, TreeKind.ACACIA to 0.94),
        trees = 0.3,
        tufts = 1.9,
        flowerAmount = 0.0,
        shrubs = 0.6,
        pine = colourOf(0x6D7F45),
        rock = colourOf(0xA88E74),
        leaf = listOf(colourOf(0x8A9A45), colourOf(0x9AA64D), colourOf(0x7B8C40)),
        flowers = null,
    ),
    PrototypeBiomePlants(
        biome = Biome.DESERT,
        treeMix = mapOf(TreeKind.ACACIA to 0.05, TreeKind.CACTUS to 0.95),
        trees = 0.24,
        tufts = 0.3,
        flowerAmount = 0.15,
        shrubs = 0.12,
        pine = colourOf(0x6D8F5A),
        rock = colourOf(0xB9835C),
        leaf = listOf(colourOf(0xA9A05C), colourOf(0xB3A566), colourOf(0x97914F)),
        flowers = listOf(colourOf(0xE36F8F), colourOf(0xF0C24F), colourOf(0xF4EFE2)),
    ),
)

internal val PROTOTYPE_SEASON_PLANTS = listOf(
    PrototypeSeasonPlants(
        season = Season.EARLY_SUMMER,
        leaf = listOf(colourOf(0x6F9C3F), colourOf(0x86AD48), colourOf(0x5B8B41)),
        flowers = listOf(colourOf(0xF3EFE0), colourOf(0xE9C84F), colourOf(0xC98BB8)),
    ),
    PrototypeSeasonPlants(
        season = Season.AUTUMN,
        leaf = listOf(colourOf(0xCF7F35), colourOf(0xDBA23F), colourOf(0xB5532F)),
        flowers = listOf(colourOf(0xE8DCC0), colourOf(0xC9693F), colourOf(0xD9A441)),
    ),
    PrototypeSeasonPlants(
        season = Season.SPRING,
        leaf = listOf(colourOf(0xA4C65A), colourOf(0xE6B3C0), colourOf(0x8FB953)),
        flowers = listOf(colourOf(0xFFFFFF), colourOf(0xF0D35C), colourOf(0x9D8FD0)),
    ),
)
