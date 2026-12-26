package io.github.alexmakessoftware.walkground.world

/**
 * The plant amounts are relative: the next ticket uses them to decide how much grows. [treeMix] is the chance of each
 * kind of tree: pine, broadleaf, birch, acacia and cactus, in that order. [bare] leans the path towards bare earth.
 * A biome with no sky or grass of its own takes the season's.
 */
enum class Biome(
    val treeMix: List<Double>,
    val trees: Double,
    val tufts: Double,
    val flowerAmount: Double,
    val shrubs: Double,
    val bare: Double,
    val relief: Double,
    val snowline: Double,
    val snow: Double,
    val zenith: Colour? = null,
    val horizon: Colour? = null,
    val grass: List<Colour>? = null,
    val earth: Colour,
    val mount: Colour,
    val hill: Colour,
) {
    SNOWY_PINES(
        treeMix = listOf(1.0, 0.0, 0.0, 0.0, 0.0),
        trees = 0.75,
        tufts = 0.12,
        flowerAmount = 0.0,
        shrubs = 0.5,
        bare = -0.55,
        relief = 1.1,
        snowline = 0.3,
        snow = 1.0,
        zenith = colourOf(0x7FA9C9),
        horizon = colourOf(0xE6EDF0),
        grass = listOf(colourOf(0xEEF3F6), colourOf(0xDFE8EE)),
        earth = colourOf(0xB9B3A8),
        mount = colourOf(0x7F8C9C),
        hill = colourOf(0xB4C5CD),
    ),
    PINE_FOREST(
        treeMix = listOf(0.9, 0.03, 0.07, 0.0, 0.0),
        trees = 1.0,
        tufts = 0.8,
        flowerAmount = 0.3,
        shrubs = 1.0,
        bare = 0.1,
        relief = 1.15,
        snowline = 0.52,
        snow = 0.0,
        zenith = colourOf(0x5688AD),
        horizon = colourOf(0xD3DEDF),
        grass = listOf(colourOf(0x77935A), colourOf(0x688653)),
        earth = colourOf(0xA08A6B),
        mount = colourOf(0x728494),
        hill = colourOf(0x4F7D76),
    ),
    BIRCH_WOOD(
        treeMix = listOf(0.08, 0.1, 0.82, 0.0, 0.0),
        trees = 0.9,
        tufts = 1.0,
        flowerAmount = 0.6,
        shrubs = 0.8,
        bare = 0.0,
        relief = 0.9,
        snowline = 0.62,
        snow = 0.0,
        earth = colourOf(0xBBA07A),
        mount = colourOf(0x8492A0),
        hill = colourOf(0x6F977F),
    ),
    WOODLAND(
        treeMix = listOf(0.22, 0.6, 0.18, 0.0, 0.0),
        trees = 0.95,
        tufts = 1.0,
        flowerAmount = 0.5,
        shrubs = 1.1,
        bare = 0.25,
        relief = 1.0,
        snowline = 0.62,
        snow = 0.0,
        earth = colourOf(0xB8976C),
        mount = colourOf(0x8492A0),
        hill = colourOf(0x6F977F),
    ),
    MEADOW(
        treeMix = listOf(0.1, 0.75, 0.15, 0.0, 0.0),
        trees = 0.14,
        tufts = 1.9,
        flowerAmount = 3.0,
        shrubs = 0.5,
        bare = -0.4,
        relief = 0.75,
        snowline = 0.62,
        snow = 0.0,
        earth = colourOf(0xC2A377),
        mount = colourOf(0x8795A5),
        hill = colourOf(0x7BA383),
    ),
    SAVANNA(
        treeMix = listOf(0.0, 0.06, 0.0, 0.94, 0.0),
        trees = 0.3,
        tufts = 1.9,
        flowerAmount = 0.0,
        shrubs = 0.6,
        bare = 0.2,
        relief = 0.5,
        snowline = 1.05,
        snow = 0.0,
        zenith = colourOf(0x6BA3C4),
        horizon = colourOf(0xF0E6CC),
        grass = listOf(colourOf(0xC9B363), colourOf(0xB8A355)),
        earth = colourOf(0xC39362),
        mount = colourOf(0xA08D83),
        hill = colourOf(0xA9A272),
    ),
    DESERT(
        treeMix = listOf(0.0, 0.0, 0.0, 0.05, 0.95),
        trees = 0.24,
        tufts = 0.3,
        flowerAmount = 0.15,
        shrubs = 0.12,
        bare = -0.2,
        relief = 0.85,
        snowline = 1.6,
        snow = 0.0,
        zenith = colourOf(0x5F9EC6),
        horizon = colourOf(0xF4E3C6),
        grass = listOf(colourOf(0xE3C58E), colourOf(0xD9B67C)),
        earth = colourOf(0xCAA06B),
        mount = colourOf(0xB9775A),
        hill = colourOf(0xD0A077),
    ),
    ;

    /** The biomes this one can turn into. Their order matters: the route picks from it by position. */
    val neighbours: List<Biome>
        get() = when (this) {
            SNOWY_PINES -> listOf(PINE_FOREST)
            PINE_FOREST -> listOf(SNOWY_PINES, BIRCH_WOOD, WOODLAND)
            BIRCH_WOOD -> listOf(PINE_FOREST, WOODLAND, MEADOW)
            WOODLAND -> listOf(PINE_FOREST, BIRCH_WOOD, MEADOW)
            MEADOW -> listOf(BIRCH_WOOD, WOODLAND, SAVANNA)
            SAVANNA -> listOf(MEADOW, DESERT)
            DESERT -> listOf(SAVANNA)
        }
}
