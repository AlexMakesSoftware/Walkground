package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val TUFT_BLADES = 3
private const val BLADE_HALF_WIDTH = 0.09
private const val BLADE_LEAN_RANGE = 0.3
private const val BLADE_SINK = 0.05
private const val TUFT_SWAY = 0.7

private const val STEM_HALF_WIDTH = 0.02
private const val SECOND_PETAL_HEIGHT = 1.6
private const val FLOWER_SWAY = 0.5

private const val ROCK_RAISE = 0.2
private const val ROCK_LENGTH = 1.2
private const val ROCK_HEIGHT = 0.8
private const val ROCK_ROUGHNESS = 0.4
private const val SNOW_CAP_RAISE = 0.55
private const val SNOW_CAP_LENGTH = 0.95
private const val SNOW_CAP_HEIGHT = 0.55
private const val SNOW_CAP_WIDTH = 0.8
private const val SNOW_CAP_ROUGHNESS = 0.3

private const val SHRUB_RAISE = 0.5
private const val SHRUB_LENGTH = 1.2
private const val SHRUB_HEIGHT = 0.85
private const val SHRUB_WIDTH = 1.1
private const val SHRUB_SWAY = 0.2

private const val LOG_SIDES = 7
private val LOG_BARK = Colour(0.45f, 0.35f, 0.27f)
private val LOG_WOOD = Colour(0.82f, 0.68f, 0.48f)

/** Grass and flowers are lit on whichever side of a face is turned away from a point this far below them. */
private const val UPRIGHT_REFERENCE_DEPTH = 9.0
private const val SWAY_ABOVE_GROUND = 0.1

internal fun Mesh.addGroundCoverToMesh(cover: GroundCover) {
    cover.tufts.forEach(::addTuftToMesh)
    cover.flowers.forEach(::addFlowerToMesh)
    cover.rocks.forEach(::addRockToMesh)
    cover.shrubs.forEach(::addShrubToMesh)
    cover.log?.let(::addLogToMesh)
}

private fun Mesh.addTuftToMesh(tuft: Tuft) {
    val random = SeededRandom(tuft.seed)
    val foot = tuft.position
    repeat(TUFT_BLADES) {
        val angle = random.nextFraction() * ANY_TURN_RADIANS
        val dx = cos(angle) * BLADE_HALF_WIDTH
        val dz = sin(angle) * BLADE_HALF_WIDTH
        val lean = (random.nextFraction() - 0.5) * BLADE_LEAN_RANGE
        addTriangle(
            Point(foot.x - dx, foot.y - BLADE_SINK, foot.z - dz),
            Point(foot.x + dx, foot.y - BLADE_SINK, foot.z + dz),
            Point(foot.x + lean, foot.y + tuft.height, foot.z + dx),
            tuft.colour,
            swayingAbove(foot.y, TUFT_SWAY),
            below(foot),
        )
    }
}

private fun Mesh.addFlowerToMesh(flower: Flower) {
    val foot = flower.position
    val size = flower.headSize
    val top = foot.y + flower.height
    addTriangle(
        Point(foot.x - STEM_HALF_WIDTH, foot.y, foot.z),
        Point(foot.x + STEM_HALF_WIDTH, foot.y, foot.z),
        Point(foot.x, top, foot.z),
        flower.stemColour,
        swayingAbove(foot.y, FLOWER_SWAY),
        below(foot),
    )
    addTriangle(
        Point(foot.x - size, top, foot.z - size),
        Point(foot.x + size, top, foot.z - size),
        Point(foot.x, top + size, foot.z + size),
        flower.colour,
        { FLOWER_SWAY },
        below(foot),
    )
    addTriangle(
        Point(foot.x - size, top, foot.z + size),
        Point(foot.x + size, top, foot.z + size),
        Point(foot.x, top + size * SECOND_PETAL_HEIGHT, foot.z - size),
        flower.colour,
        { FLOWER_SWAY },
        below(foot),
    )
}

private fun Mesh.addRockToMesh(rock: Rock) {
    val random = SeededRandom(rock.seed)
    val foot = rock.position
    val size = rock.size
    val centre = Point(foot.x, foot.y + size * ROCK_RAISE, foot.z)
    addBlob(centre, size * ROCK_LENGTH, size * ROCK_HEIGHT, size, rock.colour, random, roughness = ROCK_ROUGHNESS)
    if (rock.hasSnowCap) {
        val cap = Point(foot.x, foot.y + size * SNOW_CAP_RAISE, foot.z)
        val length = size * SNOW_CAP_LENGTH
        val height = size * SNOW_CAP_HEIGHT
        addBlob(cap, length, height, size * SNOW_CAP_WIDTH, SNOW_WHITE, random, roughness = SNOW_CAP_ROUGHNESS)
    }
}

private fun Mesh.addShrubToMesh(shrub: Shrub) {
    val foot = shrub.position
    val size = shrub.size
    val centre = Point(foot.x, foot.y + size * SHRUB_RAISE, foot.z)
    val height = size * SHRUB_HEIGHT
    val random = SeededRandom(shrub.seed)
    addBlob(centre, size * SHRUB_LENGTH, height, size * SHRUB_WIDTH, shrub.colour, random, { SHRUB_SWAY })
}

internal fun Mesh.addLogToMesh(log: FallenLog) {
    val middle = Point(log.topMiddle.x, log.topMiddle.y - LOG_RADIUS, log.topMiddle.z)
    val nearEnd = middle - log.toFarEnd
    val farEnd = middle + log.toFarEnd
    val halfLength = hypot(log.toFarEnd.x, log.toFarEnd.z)
    val dx = log.toFarEnd.x / halfLength
    val dz = log.toFarEnd.z / halfLength
    fun ringAround(end: Point): List<Point> = List(LOG_SIDES) {
        val angle = it.toDouble() / LOG_SIDES * TURN_RADIANS
        val across = cos(angle) * LOG_RADIUS
        Point(end.x - dz * across, end.y + sin(angle) * LOG_RADIUS, end.z + dx * across)
    }
    val near = ringAround(nearEnd)
    val far = ringAround(farEnd)
    for (side in 0 until LOG_SIDES) {
        val next = (side + 1) % LOG_SIDES
        addTriangle(near[side], near[next], far[next], LOG_BARK, outwardFrom = middle)
        addTriangle(near[side], far[next], far[side], LOG_BARK, outwardFrom = middle)
        addTriangle(near[side], near[next], nearEnd, LOG_WOOD, outwardFrom = middle)
        addTriangle(far[next], far[side], farEnd, LOG_WOOD, outwardFrom = middle)
    }
}

private fun swayingAbove(groundHeight: Double, sway: Double): (Point) -> Double =
    { if (it.y > groundHeight + SWAY_ABOVE_GROUND) sway else 0.0 }

private fun below(foot: Point): Point = Point(foot.x, foot.y - UPRIGHT_REFERENCE_DEPTH, foot.z)
