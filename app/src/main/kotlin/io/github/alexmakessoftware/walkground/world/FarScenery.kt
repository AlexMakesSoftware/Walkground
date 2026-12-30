package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** A band of hilly ground far away, curving round in front of the walker. */
private class Range(
    val columns: Int,
    val rows: Int,
    val innerMetres: Double,
    val depthMetres: Double,
    /** How far into the band, from 0 to 1, the ground reaches its full height. */
    val fullHeightAt: Double,
)

private val MOUNTAINS = Range(columns = 125, rows = 13, innerMetres = 960.0, depthMetres = 560.0, fullHeightAt = 0.72)
private val FOOTHILLS = Range(columns = 80, rows = 6, innerMetres = 820.0, depthMetres = 220.0, fullHeightAt = 0.6)

private const val SPREAD_RADIANS = 2.5
private const val BASE_HEIGHT = -30.0
private const val NEVER_WHITE = -1.0

private const val ANGLE_SEED_OFFSET = 41
private const val DEPTH_SEED_OFFSET = 42
private const val FOOTHILL_SEED_OFFSET = 43
private const val FOOTHILL_DETAIL_SEED_OFFSET = 44
private const val PEAK_SEED_OFFSET = 45
private const val RIDGE_SEED_OFFSET = 46
private const val CREST_SEED_OFFSET = 47
private const val SHADE_SEED_OFFSET = 48
private const val SNOW_SPECKLE_SEED_OFFSET = 49
private const val SNOW_PATCH_SEED_OFFSET = 50

private const val CLOUD_LAYOUT_SEED_OFFSET = 77
private const val CLOUD_SHAPE_SEED_OFFSET = 500
private const val CLOUD_COUNT = 7
private val CLOUD_WHITE = Colour(1f, 1f, 0.99f)

private const val ANGLE_JITTER = 0.012
private const val DEPTH_JITTER = 0.6
private const val LEAST_GREY = 0.95
private const val GREY_RANGE = 0.1
private const val WHOLE_SNOW_HEIGHT_METRES = 330
private const val SNOW_SPECKLE_RANGE = 0.2
private const val SNOW_PATCH_SCALE = 0.3
private const val SNOW_PATCH_RANGE = 0.5

private const val LEAST_FOOTHILL = 30
private const val BROAD_FOOTHILL = 95
private const val SMALL_FOOTHILL = 30
private const val FOOTHILL_SCALE = 0.006
private const val BUMP_SCALE = 0.02

private const val LEAST_PEAK = 60
private const val PEAK_RANGE = 300
private const val PEAK_SCALE = 0.0034
private const val PEAK_SHARPNESS = 1.25
private const val LEAST_RIDGE_SHARE = 0.55
private const val RIDGE_SHARE_RANGE = 0.6
private const val RIDGE_SCALE = 0.0065
private const val CREST_HEIGHT = 75
private const val CREST_SCALE = 0.017
private const val PEAK_DROP = 40

private const val LEAST_PUFFS = 4
private const val PUFF_COUNT_RANGE = 4
private const val LEAST_CLOUD_WIDTH = 40
private const val CLOUD_WIDTH_RANGE = 45
private const val MIDDLE_PUFF_SIZE = 0.5
private const val PUFF_TAPER = 0.27
private const val LEAST_PUFF_VARIATION = 0.85
private const val PUFF_VARIATION_RANGE = 0.3
private const val PUFF_SPREAD = 1.15
private const val PUFF_RAISE = 0.35
private const val CLOUD_DEPTH_METRES = 20
private const val PUFF_LENGTH = 1.25
private const val PUFF_HEIGHT = 0.62
private const val PUFF_ROUGHNESS = 0.12

private const val RIGHTMOST_CLOUD = -700
private const val CLOUD_SPACING = 200
private const val CLOUD_X_RANGE = 110
private const val LOWEST_CLOUD = 210
private const val CLOUD_HEIGHT_RANGE = 330
private const val NEAREST_CLOUD = 640
private const val CLOUD_DISTANCE_RANGE = 160
private const val SLOWEST_CLOUD = 1.2
private const val CLOUD_SPEED_RANGE = 1.4

/** Clouds that drift this far left of the middle come back in from the same distance on the right. */
private const val CLOUD_LIMIT_METRES = 800
private const val CLOUD_WRAP_METRES = 2 * CLOUD_LIMIT_METRES

/** A cloud, where it starts and how fast it drifts, in metres a second. */
class Cloud(val mesh: Mesh, val start: Point, val speed: Double)

/** Where it has drifted to, seen from the walker, after [seconds] of walking. */
fun Cloud.positionAt(seconds: Double): Point {
    val drifted = start.x + seconds * speed
    return start.copy(x = (drifted + CLOUD_LIMIT_METRES) % CLOUD_WRAP_METRES - CLOUD_LIMIT_METRES)
}

/** Adds the mountains. Each corner's extra number is how snowy its face is, a plain number of about -0.4 to 1.4. */
fun World.buildMountains(into: Mesh) = buildRange(MOUNTAINS, into) { height, column, row ->
    val speckle = hashNoise(column.face, row, seed + SNOW_SPECKLE_SEED_OFFSET)
    val patch = valueNoise(column.index * SNOW_PATCH_SCALE, row * SNOW_PATCH_SCALE, seed + SNOW_PATCH_SEED_OFFSET)
    height / WHOLE_SNOW_HEIGHT_METRES + (speckle - 0.5) * SNOW_SPECKLE_RANGE + (patch - 0.5) * SNOW_PATCH_RANGE
}

/** Adds the lower hills in front of the mountains, which are never white. */
fun World.buildFoothills(into: Mesh) = buildRange(FOOTHILLS, into) { _, _, _ -> NEVER_WHITE }

/** Which column a face is in, and which of its two halves. */
private class FaceColumn(val index: Int, half: Int) {
    val face = index * 2 + half
}

private fun World.buildRange(
    range: Range,
    into: Mesh,
    snowHeightOf: (height: Double, column: FaceColumn, row: Int) -> Double,
) {
    val corners = List(range.rows + 1) { row -> List(range.columns + 1) { column -> rangeCorner(range, column, row) } }
    for (row in 0 until range.rows) {
        for (column in 0 until range.columns) {
            val a = corners[row][column]
            val b = corners[row][column + 1]
            val c = corners[row + 1][column]
            val d = corners[row + 1][column + 1]
            fun addFace(half: Int, first: Point, second: Point, third: Point) {
                val face = FaceColumn(column, half)
                val height = (first.y + second.y + third.y) / 3
                val grey = (LEAST_GREY + hashNoise(face.face, row, seed + SHADE_SEED_OFFSET) * GREY_RANGE).toFloat()
                val snowHeight = snowHeightOf(height, face, row)
                into.addTriangle(first, second, third, Colour(grey, grey, grey), { snowHeight })
            }
            if ((column + row) % 2 != 0) {
                addFace(0, a, b, c)
                addFace(1, b, d, c)
            } else {
                addFace(0, a, b, d)
                addFace(1, a, d, c)
            }
        }
    }
}

private fun World.rangeCorner(range: Range, column: Int, row: Int): Point {
    val angle = (column.toDouble() / range.columns - 0.5) * SPREAD_RADIANS +
        (hashNoise(column, row, seed + ANGLE_SEED_OFFSET) - 0.5) * ANGLE_JITTER
    val depth = (row + (hashNoise(column, row, seed + DEPTH_SEED_OFFSET) - 0.5) * DEPTH_JITTER) / range.rows
    val away = range.innerMetres + depth * range.depthMetres
    val x = sin(angle) * away
    val z = cos(angle) * away
    val height = if (range === FOOTHILLS) foothillHeight(x, z) else mountainHeight(x, z)
    return Point(x, BASE_HEIGHT + smoothStep(0.0, range.fullHeightAt, depth) * height, z)
}

private fun World.foothillHeight(x: Double, z: Double): Double =
    LEAST_FOOTHILL + BROAD_FOOTHILL * valueNoise(x * FOOTHILL_SCALE, z * FOOTHILL_SCALE, seed + FOOTHILL_SEED_OFFSET) +
        SMALL_FOOTHILL * valueNoise(x * BUMP_SCALE, z * BUMP_SCALE, seed + FOOTHILL_DETAIL_SEED_OFFSET)

private fun World.mountainHeight(x: Double, z: Double): Double {
    fun ridge(scale: Double, seedOffset: Int) = 1 - abs(2 * valueNoise(x * scale, z * scale, seed + seedOffset) - 1)
    val peakNoise = valueNoise(x * PEAK_SCALE, z * PEAK_SCALE, seed + PEAK_SEED_OFFSET)
    val peak = LEAST_PEAK + PEAK_RANGE * peakNoise.pow(PEAK_SHARPNESS)
    return peak * (LEAST_RIDGE_SHARE + RIDGE_SHARE_RANGE * ridge(RIDGE_SCALE, RIDGE_SEED_OFFSET)) +
        CREST_HEIGHT * ridge(CREST_SCALE, CREST_SEED_OFFSET) - PEAK_DROP
}

/** The clouds, each in its own mesh, as they are at the start of the walk. */
fun World.clouds(): List<Cloud> {
    val random = SeededRandom(seed + CLOUD_LAYOUT_SEED_OFFSET)
    return List(CLOUD_COUNT) { number ->
        val mesh = cloudMesh(number)
        val x = RIGHTMOST_CLOUD + number * CLOUD_SPACING + random.nextFraction() * CLOUD_X_RANGE
        val y = LOWEST_CLOUD + random.nextFraction() * CLOUD_HEIGHT_RANGE
        val z = NEAREST_CLOUD + random.nextFraction() * CLOUD_DISTANCE_RANGE
        Cloud(mesh, Point(x, y, z), speed = SLOWEST_CLOUD + random.nextFraction() * CLOUD_SPEED_RANGE)
    }
}

private fun World.cloudMesh(number: Int): Mesh {
    val mesh = Mesh()
    val random = SeededRandom(seed + CLOUD_SHAPE_SEED_OFFSET + number)
    val puffs = LEAST_PUFFS + (random.nextFraction() * PUFF_COUNT_RANGE).toInt()
    val width = LEAST_CLOUD_WIDTH + random.nextFraction() * CLOUD_WIDTH_RANGE
    for (puff in 0 until puffs) {
        val along = if (puffs > 1) puff.toDouble() / (puffs - 1) * 2 - 1 else 0.0
        val size = width * (MIDDLE_PUFF_SIZE - PUFF_TAPER * abs(along)) *
            (LEAST_PUFF_VARIATION + random.nextFraction() * PUFF_VARIATION_RANGE)
        val depth = (random.nextFraction() - 0.5) * CLOUD_DEPTH_METRES
        val centre = Point(along * width * PUFF_SPREAD, size * PUFF_RAISE, depth)
        val length = size * PUFF_LENGTH
        val height = size * PUFF_HEIGHT
        mesh.addBlob(centre, length, height, size, CLOUD_WHITE, random, fine = true, roughness = PUFF_ROUGHNESS)
    }
    return mesh
}
