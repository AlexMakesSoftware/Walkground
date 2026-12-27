package io.github.alexmakessoftware.walkground.world

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val TUFTS = 170
private const val TUFT_BLADES = 3
private const val MOST_TUFTS_AMOUNT = 1.9
private const val FLOWER_PATCHES = 70
private const val MOST_FLOWER_AMOUNT = 3
private const val FLOWER_PATCH_SCALE = 0.12
private const val FLOWER_PATCH_SEED_OFFSET = 30
private const val LEAST_FLOWER_PATCH = 0.42
private const val ROCKS = 5
private const val SHRUBS = 8
private const val MOST_SHRUBS_AMOUNT = 1.1
internal const val LOG_CHANCE = 0.22

private const val NEAREST_TUFT = 1.05
private const val TUFT_REACH = 13
private const val TUFT_TOWARDS_PATH_POWER = 2
private const val LEAST_TUFT_HEIGHT = 0.22
private const val TUFT_HEIGHT_RANGE = 0.4
private const val LEAST_TUFT_SHADE = 0.9
private const val TUFT_SHADE_RANGE = 0.3
private const val BLADE_HALF_WIDTH = 0.09
private const val BLADE_LEAN_RANGE = 0.3
private const val BLADE_SINK = 0.05
private const val TUFT_SWAY = 0.7

private const val NEAREST_FLOWER = 1.3
private const val FLOWER_REACH = 11
private const val FLOWER_TOWARDS_PATH_POWER = 1.5
private const val LEAST_FLOWER_HEIGHT = 0.22
private const val FLOWER_HEIGHT_RANGE = 0.28
private const val LEAST_HEAD_SIZE = 0.06
private const val HEAD_SIZE_RANGE = 0.06
private const val STEM_HALF_WIDTH = 0.02
private const val STEM_SHADE = 0.85
private const val SECOND_PETAL_HEIGHT = 1.6
private const val FLOWER_SWAY = 0.5

private const val LEAST_ROCK_SIZE = 0.18
private const val ROCK_SIZE_RANGE = 1.3
private const val SMALL_ROCKS_POWER = 3
private const val NEAREST_ROCK = 2.2
private const val ROCK_REACH = 14
private const val ROCK_RAISE = 0.2
private const val ROCK_LENGTH = 1.2
private const val ROCK_HEIGHT = 0.8
private const val ROCK_ROUGHNESS = 0.4
private const val SNOW_CAP_RAISE = 0.55
private const val SNOW_CAP_LENGTH = 0.95
private const val SNOW_CAP_HEIGHT = 0.55
private const val SNOW_CAP_WIDTH = 0.8
private const val SNOW_CAP_ROUGHNESS = 0.3

private const val LEAST_SHRUB_SIZE = 0.35
private const val SHRUB_SIZE_RANGE = 0.5
private const val NEAREST_SHRUB = 2.6
private const val SHRUB_REACH = 16
private const val SHRUB_RAISE = 0.5
private const val SHRUB_LENGTH = 1.2
private const val SHRUB_HEIGHT = 0.85
private const val SHRUB_WIDTH = 1.1
private const val SHRUB_SHADE = 0.9
private const val SHRUB_SWAY = 0.2

private const val NEAREST_LOG = 2.9
private const val LOG_REACH = 2
private const val LEAST_LOG_HALF_LENGTH = 1.3
private const val LOG_HALF_LENGTH_RANGE = 1.2
private const val LOG_RAISE = 0.7

/** Less than all of it leaves some logs sticking up a little, as in a real wood. */
private const val LOG_SLOPE_SHARE = 0.8

/** Grass and flowers are lit on whichever side of a face is turned away from a point this far below them. */
private const val UPRIGHT_REFERENCE_DEPTH = 9.0
private const val SWAY_ABOVE_GROUND = 0.1

private val SNOWY_GRASS = Colour(0.72f, 0.68f, 0.52f)
private val LOG_BARK = Colour(0.45f, 0.35f, 0.27f)
private val LOG_WOOD = Colour(0.82f, 0.68f, 0.48f)

private const val LOG_RADIUS = 0.24
private const val LOG_SIDES = 7
private const val RANDOM_HALF_TURN_RADIANS = 3.14

/** Where a log lies. [toFarEnd] goes from the middle of its top to the far end of its top. */
internal class FallenLog(val topMiddle: Point, val toFarEnd: Point)

/** Something low that stands in the way. [position] is on the ground, as in its strip's mesh. A tuft's size is its height. */
internal class LowCover(val kind: Kind, val position: Point, val size: Double) {
    enum class Kind { ROCK, SHRUB, TUFT }
}

/** What lies on one strip. */
internal class GroundCover(val low: List<LowCover>, val log: FallenLog?)

/** Grass, flowers, rocks, shrubs and the odd fallen log. They share one run of random numbers, so keep their order. */
internal fun World.addGroundCover(stripStart: Double, detail: Detail, random: SeededRandom, into: Mesh): GroundCover {
    val ground = Ground(this, stripStart, random)
    repeat(detail.countOf(TUFTS)) { ground.addTuft(into) }
    repeat(detail.countOf(FLOWER_PATCHES)) { ground.addFlower(into) }
    repeat(ROCKS) { ground.addRock(into) }
    repeat(detail.countOf(SHRUBS)) { ground.addShrub(into) }
    val log = ground.maybeAddLog(into)
    return GroundCover(ground.low, log)
}

/** The prototype loops while the count is below the amount, so part of one counts as a whole one. */
private fun Detail.countOf(amount: Int): Int = ceil(amount * plantMultiplier).toInt()

/** One strip's ground, as somewhere to put things. */
private class Ground(private val world: World, private val stripStart: Double, private val random: SeededRandom) {
    val low = mutableListOf<LowCover>()

    private fun distanceAlong(): Double = stripStart + random.nextFraction() * STRIP_METRES

    private fun at(offset: Double, distance: Double): Point =
        Point(world.pathCentre(distance) + offset, world.groundHeight(offset, distance), distance - stripStart)

    private fun biomeAt(distance: Double): Biome = world.biomesAt(distance).pick(random)

    /** [x] and [z] are as they are in the strip's mesh. */
    private fun heightAt(x: Double, z: Double): Double {
        val distance = stripStart + z
        return world.groundHeight(x - world.pathCentre(distance), distance)
    }

    fun addTuft(into: Mesh) {
        val distance = distanceAlong()
        val side = random.nextSide()
        val offset = side * (NEAREST_TUFT + random.nextFraction().pow(TUFT_TOWARDS_PATH_POWER) * TUFT_REACH)
        val foot = at(offset, distance)
        val height = LEAST_TUFT_HEIGHT + random.nextFraction() * TUFT_HEIGHT_RANGE
        val biome = biomeAt(distance)
        if (random.nextFraction() * MOST_TUFTS_AMOUNT > biome.tufts) return
        val grass = if (biome.snow != 0.0) {
            SNOWY_GRASS
        } else {
            (biome.grass ?: world.season.grass)[if (random.nextFraction() < 0.5) 0 else 1]
        }
        low.add(LowCover(LowCover.Kind.TUFT, foot, height))
        val colour = grass.scaled(LEAST_TUFT_SHADE + random.nextFraction() * TUFT_SHADE_RANGE)
        repeat(TUFT_BLADES) {
            val angle = random.nextFraction() * ANY_TURN_RADIANS
            val dx = cos(angle) * BLADE_HALF_WIDTH
            val dz = sin(angle) * BLADE_HALF_WIDTH
            val lean = (random.nextFraction() - 0.5) * BLADE_LEAN_RANGE
            into.triangle(
                Point(foot.x - dx, foot.y - BLADE_SINK, foot.z - dz),
                Point(foot.x + dx, foot.y - BLADE_SINK, foot.z + dz),
                Point(foot.x + lean, foot.y + height, foot.z + dx),
                colour,
                swayingAbove(foot.y, TUFT_SWAY),
                below(foot),
            )
        }
    }

    fun addFlower(into: Mesh) {
        val distance = distanceAlong()
        val side = random.nextSide()
        val offset = side * (NEAREST_FLOWER + random.nextFraction().pow(FLOWER_TOWARDS_PATH_POWER) * FLOWER_REACH)
        val biome = biomeAt(distance)
        if (random.nextFraction() * MOST_FLOWER_AMOUNT > biome.flowerAmount) return
        val patch = valueNoise(
            (world.pathCentre(distance) + offset) * FLOWER_PATCH_SCALE,
            distance * FLOWER_PATCH_SCALE,
            world.seed + FLOWER_PATCH_SEED_OFFSET,
        )
        if (patch < LEAST_FLOWER_PATCH) return
        val foot = at(offset, distance)
        val height = LEAST_FLOWER_HEIGHT + random.nextFraction() * FLOWER_HEIGHT_RANGE
        val flowers = biome.flowers ?: world.season.flowers
        val colour = flowers[(random.nextFraction() * flowers.size).toInt()]
        val size = LEAST_HEAD_SIZE + random.nextFraction() * HEAD_SIZE_RANGE
        val top = foot.y + height
        val stem = (biome.grass ?: world.season.grass)[1].scaled(STEM_SHADE)
        into.triangle(
            Point(foot.x - STEM_HALF_WIDTH, foot.y, foot.z),
            Point(foot.x + STEM_HALF_WIDTH, foot.y, foot.z),
            Point(foot.x, top, foot.z),
            stem,
            swayingAbove(foot.y, FLOWER_SWAY),
            below(foot),
        )
        into.triangle(
            Point(foot.x - size, top, foot.z - size),
            Point(foot.x + size, top, foot.z - size),
            Point(foot.x, top + size, foot.z + size),
            colour,
            { FLOWER_SWAY },
            below(foot),
        )
        into.triangle(
            Point(foot.x - size, top, foot.z + size),
            Point(foot.x + size, top, foot.z + size),
            Point(foot.x, top + size * SECOND_PETAL_HEIGHT, foot.z - size),
            colour,
            { FLOWER_SWAY },
            below(foot),
        )
    }

    fun addRock(into: Mesh) {
        val distance = distanceAlong()
        val size = LEAST_ROCK_SIZE + random.nextFraction().pow(SMALL_ROCKS_POWER) * ROCK_SIZE_RANGE
        val foot = at(random.nextSide() * (NEAREST_ROCK + size + random.nextFraction() * ROCK_REACH), distance)
        val biome = biomeAt(distance)
        low.add(LowCover(LowCover.Kind.ROCK, foot, size))
        val centre = Point(foot.x, foot.y + size * ROCK_RAISE, foot.z)
        into.blob(centre, size * ROCK_LENGTH, size * ROCK_HEIGHT, size, biome.rock, random, roughness = ROCK_ROUGHNESS)
        if (biome.snow != 0.0) {
            val cap = Point(foot.x, foot.y + size * SNOW_CAP_RAISE, foot.z)
            val length = size * SNOW_CAP_LENGTH
            val height = size * SNOW_CAP_HEIGHT
            into.blob(cap, length, height, size * SNOW_CAP_WIDTH, SNOW_WHITE, random, roughness = SNOW_CAP_ROUGHNESS)
        }
    }

    fun addShrub(into: Mesh) {
        val distance = distanceAlong()
        val size = LEAST_SHRUB_SIZE + random.nextFraction() * SHRUB_SIZE_RANGE
        val biome = biomeAt(distance)
        if (random.nextFraction() * MOST_SHRUBS_AMOUNT > biome.shrubs) return
        val foot = at(random.nextSide() * (NEAREST_SHRUB + size + random.nextFraction() * SHRUB_REACH), distance)
        low.add(LowCover(LowCover.Kind.SHRUB, foot, size))
        val centre = Point(foot.x, foot.y + size * SHRUB_RAISE, foot.z)
        val colour = (biome.leaf ?: world.season.leaf)[0].scaled(SHRUB_SHADE)
        val height = size * SHRUB_HEIGHT
        into.blob(centre, size * SHRUB_LENGTH, height, size * SHRUB_WIDTH, colour, random, { SHRUB_SWAY })
    }

    fun maybeAddLog(into: Mesh): FallenLog? {
        if (random.nextFraction() >= LOG_CHANCE) return null
        if (world.biomesAt(stripStart).mostly == Biome.DESERT) return null
        val distance = distanceAlong()
        val foot = at(random.nextSide() * (NEAREST_LOG + random.nextFraction() * LOG_REACH), distance)
        return into.log(foot, random, ::heightAt)
    }

    private fun swayingAbove(groundHeight: Double, sway: Double): (Point) -> Double =
        { if (it.y > groundHeight + SWAY_ABOVE_GROUND) sway else 0.0 }

    private fun below(foot: Point): Point = Point(foot.x, foot.y - UPRIGHT_REFERENCE_DEPTH, foot.z)
}

/** A fallen trunk lying on [foot], pointing any way and tilted with the ground under its ends. */
internal fun Mesh.log(foot: Point, random: SeededRandom, groundHeightAt: (x: Double, z: Double) -> Double): FallenLog {
    val heading = random.nextFraction() * RANDOM_HALF_TURN_RADIANS
    val halfLength = LEAST_LOG_HALF_LENGTH + random.nextFraction() * LOG_HALF_LENGTH_RANGE
    val dx = cos(heading)
    val dz = sin(heading)
    val axisHeight = foot.y + LOG_RADIUS * LOG_RAISE
    val groundRise = groundHeightAt(foot.x + dx * halfLength, foot.z + dz * halfLength) -
        groundHeightAt(foot.x - dx * halfLength, foot.z - dz * halfLength)
    val farEndLift = groundRise / 2 * LOG_SLOPE_SHARE
    fun ring(end: Int): List<Point> = List(LOG_SIDES) {
        val angle = it.toDouble() / LOG_SIDES * TURN_RADIANS
        val across = cos(angle) * LOG_RADIUS
        val up = sin(angle) * LOG_RADIUS + LOG_RADIUS * LOG_RAISE
        Point(
            foot.x + end * dx * halfLength - dz * across,
            foot.y + up + end * farEndLift,
            foot.z + end * dz * halfLength + dx * across,
        )
    }
    val near = ring(-1)
    val far = ring(1)
    val middle = Point(foot.x, axisHeight, foot.z)
    val nearEnd = Point(foot.x - dx * halfLength, axisHeight - farEndLift, foot.z - dz * halfLength)
    val farEnd = Point(foot.x + dx * halfLength, axisHeight + farEndLift, foot.z + dz * halfLength)
    for (side in 0 until LOG_SIDES) {
        val next = (side + 1) % LOG_SIDES
        triangle(near[side], near[next], far[next], LOG_BARK, outwardFrom = middle)
        triangle(near[side], far[next], far[side], LOG_BARK, outwardFrom = middle)
        triangle(near[side], near[next], nearEnd, LOG_WOOD, outwardFrom = middle)
        triangle(far[side], far[next], farEnd, LOG_WOOD, outwardFrom = middle)
    }
    return FallenLog(
        topMiddle = Point(middle.x, middle.y + LOG_RADIUS, middle.z),
        toFarEnd = farEnd - middle,
    )
}
