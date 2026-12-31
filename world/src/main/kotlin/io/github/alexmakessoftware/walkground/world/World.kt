package io.github.alexmakessoftware.walkground.world

import kotlin.math.atan2

private const val BARENESS_SCALE = 0.022
private const val BARENESS_NOISE_ROW = 5.0
private const val BARENESS_SEED_OFFSET = 60
private const val BIOME_BARENESS_WEIGHT = 0.45
private const val GRASSY_BELOW = 0.3
private const val BARE_ABOVE = 0.62

/** The path's direction is taken between this far behind and this far ahead. */
private const val PATH_DIRECTION_METRES = 2.0

/**
 * The lie of the land and what's on it. Distances are metres walked from the start, and may be negative. Strips are
 * numbered from the start too. Safe to ask from several threads at once.
 */
interface World {
    /** Decides small variations in how things look, such as the speckle in the ground's colour. */
    val seed: Int

    val season: Season

    /** How far sideways the path is. */
    fun pathCentre(distance: Double): Double

    fun pathHeight(distance: Double): Double

    /** [offset] is metres to the side of the path. */
    fun groundHeight(offset: Double, distance: Double): Double

    fun biomesAt(distance: Double): BiomeBlend

    /** The side path passing through one strip, or null. */
    fun sidePathIn(strip: Int): SidePath?

    /** The trees standing in one strip. */
    fun treesIn(strip: Int, detail: Detail): List<Tree>

    /** Grass, flowers, rocks, shrubs and the odd fallen log. */
    fun groundCoverIn(strip: Int, detail: Detail): GroundCover

    /** Now and then one cluster of mushrooms beside the path, but usually none. */
    fun mushroomsIn(strip: Int): List<Mushroom>

    /** The animal waiting on a strip, usually null. [treePerches] is where a bird can sit on each of its trees. */
    fun spawnAnimal(
        strip: Int,
        detail: Detail,
        treePerches: Map<Tree, List<TreePerch>>,
        trees: List<Tree> = treesIn(strip, detail),
        cover: GroundCover = groundCoverIn(strip, detail),
    ): Animal?
}

/** The way the path is heading, in radians to the left of straight ahead. */
internal fun World.pathDirection(distance: Double): Double = atan2(
    pathCentre(distance + PATH_DIRECTION_METRES) - pathCentre(distance - PATH_DIRECTION_METRES),
    2 * PATH_DIRECTION_METRES,
)

/** 0 is grass, 1 is bare earth. */
fun World.pathBareness(distance: Double): Double {
    val blend = biomesAt(distance)
    val lean = lerp(blend.biomeBehind.bare, blend.biomeAhead.bare, blend.progress)
    val patches = valueNoise(distance * BARENESS_SCALE, BARENESS_NOISE_ROW, seed + BARENESS_SEED_OFFSET)
    return smoothStep(GRASSY_BELOW, BARE_ABOVE, patches + lean * BIOME_BARENESS_WEIGHT)
}

fun World.themeAt(distance: Double): Theme {
    val (biomeBehind, biomeAhead, progress) = biomesAt(distance)
    fun blended(colourOf: (Biome) -> Colour) = lerp(colourOf(biomeBehind), colourOf(biomeAhead), progress)
    return Theme(
        zenith = blended { it.zenith ?: season.zenith },
        horizon = blended { it.horizon ?: season.horizon },
        grass = season.grass.indices.map { shade -> blended { (it.grass ?: season.grass)[shade] } },
        earth = blended { it.earth },
        mount = blended { it.mount },
        hill = blended { it.hill },
        snowline = lerp(biomeBehind.snowline, biomeAhead.snowline, progress),
        snow = lerp(biomeBehind.snow, biomeAhead.snow, progress),
    )
}
