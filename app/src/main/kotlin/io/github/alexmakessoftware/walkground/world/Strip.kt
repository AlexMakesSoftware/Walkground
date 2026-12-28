package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

internal const val STRIP_METRES = 16.0

private const val STRIPS_BEHIND = 1
private const val STRIPS_AHEAD = 11

private const val GROUND_SEED_ROW = 3

private const val ROW_METRES = 2.0
private const val ROWS_PER_STRIP = 8

/** Where the ground's corners are across the path, closer together near it. */
private val COLUMN_OFFSETS = doubleArrayOf(
    -80.0, -58.0, -42.0, -31.0, -23.0, -17.0, -12.5, -9.0, -6.4, -4.4, -2.6, -1.6, -0.85, 0.0,
    0.85, 1.6, 2.6, 4.4, 6.4, 9.0, 12.5, 17.0, 23.0, 31.0, 42.0, 58.0, 80.0,
)

private const val NEAR_PATH_METRES = 2.0
private const val NEAR_PATH_JITTER = 0.35
private const val JITTER = 0.7
private const val FIRST_COLUMN_WIDTH = 20.0
private const val MOST_JITTER_WIDTH = 6.0
private const val JITTER_SHARE_ACROSS = 0.5
private const val JITTER_SHARE_ALONG = 0.6
private const val ACROSS_SEED_OFFSET = 20
private const val ALONG_SEED_OFFSET = 21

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
/** How far outside a column's own edges its jittered and bending triangles can reach. */
private const val COLUMN_REACH_METRES = 2.5

/** Lets a point on an edge between two triangles count as inside them. */
private const val EDGE_SLACK = 1e-6

private const val LEAST_VERGE_GRASS = 0.5
private const val VERGE_GRASS_RANGE = 0.4

/** The strips that should exist when the walker is [distance] metres along: one behind, their own and 11 ahead. */
fun stripsAround(distance: Double): IntRange {
    val own = stripAt(distance)
    return own - STRIPS_BEHIND..own + STRIPS_AHEAD
}

/** The nearest strip that should exist but isn't among those [held], or null when none is missing. */
fun nextStripToBuild(distance: Double, held: Set<Int>): Int? {
    val own = stripAt(distance)
    return stripsAround(distance).filter { it !in held }.minByOrNull { abs(it - own) }
}

private fun stripAt(distance: Double): Int = floor(distance / STRIP_METRES).toInt()

/** The animal waiting on a strip, usually null. The first kind to turn up is the only one. */
internal fun World.spawnAnimal(
    strip: Int,
    detail: Detail,
    trees: List<Tree> = treesIn(strip, detail),
    cover: GroundCover = groundCoverIn(strip, detail),
): PathAnimal? =
    spawnBird(strip, cover)
        ?: spawnSquirrel(strip, trees, cover)
        ?: spawnRabbit(strip, detail, trees)
        ?: spawnLizard(strip, detail, trees)

/** Adds one strip of ground and everything growing or lying on it, but not its animal. */
internal fun World.buildStrip(
    strip: Int,
    detail: Detail,
    into: Mesh,
    trees: List<Tree> = treesIn(strip, detail),
    cover: GroundCover = groundCoverIn(strip, detail),
) {
    val shading = treesIn(strip - 1, detail) + trees + treesIn(strip + 1, detail)
    addGround(strip, shading, into)
    for (tree in trees) addTree(tree, strip * STRIP_METRES, into)
    into.addGroundCoverToMesh(cover)
    mushroomsIn(strip).forEach(into::addMushroomToMesh)
}

/** [point] is the corner as it goes in the mesh; [offset] and [distance] say where it is along the walk. */
private class GroundCorner(val offset: Double, val distance: Double, val point: Point)

private fun World.groundCorner(row: Int, column: Int, stripStart: Double): GroundCorner {
    val jitter = if (abs(COLUMN_OFFSETS[column]) < NEAR_PATH_METRES) NEAR_PATH_JITTER else JITTER
    val width = if (column == 0) FIRST_COLUMN_WIDTH else COLUMN_OFFSETS[column] - COLUMN_OFFSETS[column - 1]
    val offset = COLUMN_OFFSETS[column] + (hashNoise(row, column, seed + ACROSS_SEED_OFFSET) - 0.5) *
        min(width, MOST_JITTER_WIDTH) * JITTER_SHARE_ACROSS * jitter
    val distance = (row + (hashNoise(row, column, seed + ALONG_SEED_OFFSET) - 0.5) * JITTER_SHARE_ALONG) * ROW_METRES
    val point = Point(pathCentre(distance) + offset, groundHeight(offset, distance), distance - stripStart)
    return GroundCorner(offset, distance, point)
}

/**
 * The height of the ground as it's drawn, in flat faces, which [World.groundHeight] can be 4 cm off. [distance] is
 * along the walk.
 */
internal fun World.drawnGroundHeight(x: Double, distance: Double): Double {
    val offset = x - pathCentre(distance)
    val nearestRow = floor(distance / ROW_METRES).toInt()
    // Jitter can push a neighbouring row's triangles over the point.
    for (row in intArrayOf(nearestRow, nearestRow - 1, nearestRow + 1)) {
        for (column in 0 until COLUMN_OFFSETS.size - 1) {
            if (offset < COLUMN_OFFSETS[column] - COLUMN_REACH_METRES) continue
            if (offset > COLUMN_OFFSETS[column + 1] + COLUMN_REACH_METRES) continue
            val a = groundCorner(row, column, stripStart = 0.0)
            val b = groundCorner(row, column + 1, stripStart = 0.0)
            val d = groundCorner(row + 1, column, stripStart = 0.0)
            val e = groundCorner(row + 1, column + 1, stripStart = 0.0)
            for ((first, second, third) in trianglesOfCell(row, column, a, b, d, e)) {
                heightOn(first.point, second.point, third.point, x, distance)?.let { return it }
            }
        }
    }
    return groundHeight(offset, distance)
}

/** The two triangles of the cell between corners [a] and [b] of one row and [d] and [e] of the next. */
private fun trianglesOfCell(
    row: Int,
    column: Int,
    a: GroundCorner,
    b: GroundCorner,
    d: GroundCorner,
    e: GroundCorner,
): List<Triple<GroundCorner, GroundCorner, GroundCorner>> =
    // The diagonals alternate. The remainder is -1 for some negative rows.
    if ((row + column) % 2 != 0) {
        listOf(Triple(a, b, d), Triple(b, e, d))
    } else {
        listOf(Triple(a, b, e), Triple(a, e, d))
    }

/** The height at [x] and [z] of the flat triangle given, or null outside it. */
private fun heightOn(a: Point, b: Point, c: Point, x: Double, z: Double): Double? {
    val area = (b.z - c.z) * (a.x - c.x) + (c.x - b.x) * (a.z - c.z)
    val shareOfA = ((b.z - c.z) * (x - c.x) + (c.x - b.x) * (z - c.z)) / area
    val shareOfB = ((c.z - a.z) * (x - c.x) + (a.x - c.x) * (z - c.z)) / area
    val shareOfC = 1 - shareOfA - shareOfB
    if (shareOfA < -EDGE_SLACK || shareOfB < -EDGE_SLACK || shareOfC < -EDGE_SLACK) return null
    return shareOfA * a.y + shareOfB * b.y + shareOfC * c.y
}

private fun World.addGround(strip: Int, shading: List<Tree>, into: Mesh) {
    val random = SeededRandom((hashNoise(strip, GROUND_SEED_ROW, seed) * SEED_RANGE).toInt())
    val firstRow = strip * ROWS_PER_STRIP
    val corners = List(ROWS_PER_STRIP + 1) { row ->
        List(COLUMN_OFFSETS.size) { column -> groundCorner(firstRow + row, column, strip * STRIP_METRES) }
    }
    for (row in 0 until ROWS_PER_STRIP) {
        for (column in 0 until COLUMN_OFFSETS.size - 1) {
            val a = corners[row][column]
            val b = corners[row][column + 1]
            val d = corners[row + 1][column]
            val e = corners[row + 1][column + 1]
            for ((first, second, third) in trianglesOfCell(firstRow + row, column, a, b, d, e)) {
                addGroundTriangle(first, second, third, shading, random, into)
            }
        }
    }
}

private fun World.addGroundTriangle(
    a: GroundCorner,
    b: GroundCorner,
    c: GroundCorner,
    shading: List<Tree>,
    random: SeededRandom,
    into: Mesh,
) {
    val offset = (a.offset + b.offset + c.offset) / 3
    val distance = (a.distance + b.distance + c.distance) / 3
    val x = pathCentre(distance) + offset
    val colour = groundColour(offset, x, distance, random)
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
    into.triangle(a.point, b.point, c.point, colour.scaled(brightness))
}

/** Grass, or near the middle the trodden path. */
private fun World.groundColour(offset: Double, x: Double, distance: Double, random: SeededRandom): Colour {
    val look = lookAt(distance)
    val patch = valueNoise(x * GRASS_PATCH_SCALE, distance * GRASS_PATCH_SCALE, seed + GRASS_PATCH_SEED_OFFSET)
    val grass = lerp(look.grass[0], look.grass[1], (patch * GRASS_PATCH_CONTRAST - GRASS_PATCH_CUT).coerceIn(0.0, 1.0))
    if (abs(offset) >= VERGE_EDGE_METRES) return grass
    val bare = pathBareness(distance)
    val earthShowing = TRODDEN_EARTH - SNOW_HIDES_EARTH * look.snow
    val trodden = lerp(grass.scaled(lerp(TRODDEN_SHADE, SNOWY_TRODDEN_SHADE, look.snow)), look.earth, earthShowing)
    return if (abs(offset) < PATH_EDGE_METRES) {
        val speckled = bare + (random.nextFraction() - 0.5) * PATH_SPECKLE
        lerp(trodden, look.earth, smoothStep(PATH_GRASS_BELOW, PATH_EARTH_ABOVE, speckled))
    } else {
        lerp(lerp(trodden, look.earth, bare), grass, LEAST_VERGE_GRASS + VERGE_GRASS_RANGE * random.nextFraction())
    }
}
