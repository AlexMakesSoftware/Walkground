package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.max

private const val GRASS_PATCH_SCALE = 0.12
private const val GRASS_PATCH_SEED_OFFSET = 2
private const val PATH_EDGE_METRES = 0.8
private const val VERGE_EDGE_METRES = 1.4

private const val TREE_SHADE_REACH = 2.4
private const val TREE_SHADE_RADIUS = 2.5
private const val MOST_SHADE = 0.42
private const val FULL_SHADE_AT = 0.6

private const val LEAST_GROUND_SHADE = 0.95
private const val GROUND_SHADE_RANGE = 0.1
private const val GRASS_PATCH_CONTRAST = 1.5
private const val GRASS_PATCH_CUT = 0.25
private const val TRODDEN_SHADE = 1.1
private const val SNOWY_TRODDEN_SHADE = 0.93
private const val TRODDEN_EARTH = 0.2
private const val SNOW_HIDES_EARTH = 0.1
private const val PATH_GRASS_BELOW = 0.1
private const val PATH_EARTH_ABOVE = 0.9
private const val PATH_SPECKLE = 0.3
private const val LEAST_VERGE_GRASS = 0.5
private const val VERGE_GRASS_RANGE = 0.4

/**
 * Adds one strip of ground and everything growing or lying on it, but not its animal. Returns where a bird can sit on
 * each of its trees.
 */
internal fun World.buildStrip(
    strip: Int,
    detail: Detail,
    into: Mesh,
    trees: List<Tree> = treesIn(strip, detail),
    cover: GroundCover = groundCoverIn(strip, detail),
): Map<Tree, List<TreePerch>> {
    val shading = treesIn(strip - 1, detail) + trees + treesIn(strip + 1, detail)
    addGround(strip, shading, into)
    val treePerches = trees.associateWith { addTree(it, strip * STRIP_METRES, into) }
    into.addGroundCoverToMesh(cover)
    mushroomsIn(strip).forEach(into::addMushroomToMesh)
    return treePerches
}

private fun World.addGround(strip: Int, shading: List<Tree>, into: Mesh) {
    val random = randomiserFor(strip, RandomStream.GROUND)
    for (triangle in groundTrianglesIn(strip)) addGroundTriangle(triangle, shading, random, into)
}

private fun World.addGroundTriangle(
    triangle: GroundTriangle,
    shading: List<Tree>,
    random: Randomiser,
    into: Mesh,
) {
    val (a, b, c) = triangle
    val offset = (a.offset + b.offset + c.offset) / 3
    val distance = (a.distance + b.distance + c.distance) / 3
    val x = pathCentre(distance) + offset
    val colour = pickGroundColour(offset, x, distance, random)
    var shade = 0.0
    for (tree in shading) {
        // Shadows fall away from the sun.
        val dx = x - (tree.position.x - SUN.x * TREE_SHADE_REACH)
        val dz = distance - (tree.position.z - SUN.z * TREE_SHADE_REACH)
        val radius = TREE_SHADE_RADIUS * tree.size
        shade = max(shade, 1 - (dx * dx + dz * dz) / (radius * radius))
    }
    val speckle = LEAST_GROUND_SHADE + random.nextFraction() * GROUND_SHADE_RANGE
    val brightness = speckle * (1 - MOST_SHADE * smoothStep(0.0, FULL_SHADE_AT, shade))
    into.addTriangle(a.point, b.point, c.point, colour.scaled(brightness))
}

/** Grass, or near the middle the trodden path. */
private fun World.pickGroundColour(offset: Double, x: Double, distance: Double, random: Randomiser): Colour {
    val theme = themeAt(distance)
    val patch = valueNoise(x * GRASS_PATCH_SCALE, distance * GRASS_PATCH_SCALE, seed + GRASS_PATCH_SEED_OFFSET)
    val grass =
        lerp(theme.grass[0], theme.grass[1], (patch * GRASS_PATCH_CONTRAST - GRASS_PATCH_CUT).coerceIn(0.0, 1.0))
    if (abs(offset) >= VERGE_EDGE_METRES) return grass
    val bare = pathBareness(distance)
    val earthShowing = TRODDEN_EARTH - SNOW_HIDES_EARTH * theme.snow
    val trodden = lerp(grass.scaled(lerp(TRODDEN_SHADE, SNOWY_TRODDEN_SHADE, theme.snow)), theme.earth, earthShowing)
    return if (abs(offset) < PATH_EDGE_METRES) {
        val speckled = bare + (random.nextFraction() - 0.5) * PATH_SPECKLE
        lerp(trodden, theme.earth, smoothStep(PATH_GRASS_BELOW, PATH_EARTH_ABOVE, speckled))
    } else {
        lerp(lerp(trodden, theme.earth, bare), grass, LEAST_VERGE_GRASS + VERGE_GRASS_RANGE * random.nextFraction())
    }
}
