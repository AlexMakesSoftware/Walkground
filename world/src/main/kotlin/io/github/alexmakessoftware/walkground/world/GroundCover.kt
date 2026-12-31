package io.github.alexmakessoftware.walkground.world

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val TUFTS = 170
private const val MOST_TUFTS_AMOUNT = 1.9
private const val FLOWER_PATCHES = 70
private const val MOST_FLOWER_AMOUNT = 3.0
private const val FLOWER_PATCH_SCALE = 0.12
private const val FLOWER_PATCH_SEED_OFFSET = 30
private const val LEAST_FLOWER_PATCH = 0.42
private const val ROCKS = 5
private const val SHRUBS = 8
private const val MOST_SHRUBS_AMOUNT = 1.1
private const val LOG_CHANCE = 0.22

private const val NEAREST_TUFT = 1.05
private const val TUFT_REACH = 13
private const val TUFT_TOWARDS_PATH_POWER = 2
private const val LEAST_TUFT_HEIGHT = 0.22
private const val TUFT_HEIGHT_RANGE = 0.4
private const val LEAST_TUFT_SHADE = 0.9
private const val TUFT_SHADE_RANGE = 0.3

private const val NEAREST_FLOWER = 1.3
private const val FLOWER_REACH = 11
private const val FLOWER_TOWARDS_PATH_POWER = 1.5
private const val LEAST_FLOWER_HEIGHT = 0.22
private const val FLOWER_HEIGHT_RANGE = 0.28
private const val LEAST_HEAD_SIZE = 0.06
private const val HEAD_SIZE_RANGE = 0.06
private const val STEM_SHADE = 0.85

private const val LEAST_ROCK_SIZE = 0.18
private const val ROCK_SIZE_RANGE = 1.3
private const val SMALL_ROCKS_POWER = 3
private const val NEAREST_ROCK = 2.2
private const val ROCK_REACH = 14

private const val LEAST_SHRUB_SIZE = 0.35
private const val SHRUB_SIZE_RANGE = 0.5
private const val NEAREST_SHRUB = 2.6
private const val SHRUB_REACH = 16
private const val SHRUB_SHADE = 0.9

private const val NEAREST_LOG = 2.9
private const val LOG_REACH = 2
private const val LEAST_LOG_HALF_LENGTH = 1.3
private const val LOG_HALF_LENGTH_RANGE = 1.2
private const val LOG_RAISE = 0.7
const val LOG_RADIUS = 0.24
private const val RANDOM_HALF_TURN_RADIANS = 3.14

/** Less than all of it leaves some logs sticking up a little, as in a real wood. */
private const val LOG_SLOPE_SHARE = 0.8

private val SNOWY_GRASS = Colour(0.72f, 0.68f, 0.52f)

/** A tuft of grass. [position] is where its foot is, as in its strip's mesh. [seed] decides its shape. */
data class Tuft(val position: Point, val height: Double, val colour: Colour, val seed: Int)

/** [position] is where its foot is, as in its strip's mesh. [height] is the stem's, up to the head. */
data class Flower(
    val position: Point,
    val height: Double,
    val headSize: Double,
    val colour: Colour,
    val stemColour: Colour,
)

/** [position] is on the ground, as in its strip's mesh. [seed] decides its shape. */
data class Rock(
    val position: Point,
    val size: Double,
    val colour: Colour,
    val hasSnowCap: Boolean,
    val seed: Int,
)

/** [position] is on the ground, as in its strip's mesh. [seed] decides its shape. */
data class Shrub(val position: Point, val size: Double, val colour: Colour, val seed: Int)

/** Where a log lies. [toFarEnd] goes from the middle of its top to the far end of its top. */
data class FallenLog(val topMiddle: Point, val toFarEnd: Point)

/** What grows or lies on one strip, apart from its trees and mushrooms. */
data class GroundCover(
    val tufts: List<Tuft>,
    val flowers: List<Flower>,
    val rocks: List<Rock>,
    val shrubs: List<Shrub>,
    val log: FallenLog?,
)

/** What's left of the strip's ground cover once nothing is too near its side path. */
internal fun World.clearOfSidePath(
    strip: Int,
    cover: GroundCover,
    leastTuftMetres: Double = NEAREST_TUFT,
    leastFlowerMetres: Double = NEAREST_FLOWER,
    leastRockMetres: Double = NEAREST_ROCK,
    leastShrubMetres: Double = NEAREST_SHRUB,
    leastLogMetres: Double = NEAREST_LOG,
): GroundCover {
    val sidePath = sidePathIn(strip) ?: return cover
    fun isClear(foot: Point, leastMetres: Double) = isClearOf(sidePath, foot, strip * STRIP_METRES, leastMetres)
    return GroundCover(
        tufts = cover.tufts.filter { isClear(it.position, leastTuftMetres) },
        flowers = cover.flowers.filter { isClear(it.position, leastFlowerMetres) },
        rocks = cover.rocks.filter { isClear(it.position, leastRockMetres + it.size) },
        shrubs = cover.shrubs.filter { isClear(it.position, leastShrubMetres + it.size) },
        log = cover.log?.takeIf { isClear(it.topMiddle, leastLogMetres) },
    )
}

/** They share one run of random numbers. */
internal fun World.spawnGroundCover(
    strip: Int,
    detail: Detail,
    random: Randomiser = randomiserFor(strip, RandomStream.GROUND_COVER),
    mostTuftsAmount: Double = MOST_TUFTS_AMOUNT,
    leastTuftShade: Double = LEAST_TUFT_SHADE,
    tuftShadeRange: Double = TUFT_SHADE_RANGE,
    snowyGrass: Colour = SNOWY_GRASS,
    mostFlowerAmount: Double = MOST_FLOWER_AMOUNT,
    flowerPatchScale: Double = FLOWER_PATCH_SCALE,
    leastFlowerPatch: Double = LEAST_FLOWER_PATCH,
    stemShade: Double = STEM_SHADE,
    leastRockSize: Double = LEAST_ROCK_SIZE,
    mostShrubsAmount: Double = MOST_SHRUBS_AMOUNT,
    leastShrubSize: Double = LEAST_SHRUB_SIZE,
    shrubShade: Double = SHRUB_SHADE,
    logChance: Double = LOG_CHANCE,
    logSlopeShare: Double = LOG_SLOPE_SHARE,
): GroundCover {
    val ground = Ground(this, strip * STRIP_METRES, random)
    // The order of these decides what each one gets.
    return GroundCover(
        tufts = upTo(detail.countOf(TUFTS)) {
            ground.spawnTuft(mostTuftsAmount, leastTuftShade, tuftShadeRange, snowyGrass)
        },
        flowers = upTo(detail.countOf(FLOWER_PATCHES)) {
            ground.spawnFlower(mostFlowerAmount, flowerPatchScale, leastFlowerPatch, stemShade)
        },
        rocks = List(ROCKS) { ground.spawnRock(leastRockSize) },
        shrubs = upTo(detail.countOf(SHRUBS)) { ground.spawnShrub(mostShrubsAmount, leastShrubSize, shrubShade) },
        log = ground.spawnFallenLog(logChance, logSlopeShare),
    )
}

/** Part of one counts as a whole one. */
private fun Detail.countOf(amount: Int): Int = ceil(amount * plantMultiplier).toInt()

private fun <T : Any> upTo(most: Int, spawnOne: () -> T?): List<T> = (0 until most).mapNotNull { spawnOne() }

/** One strip's ground, as somewhere to put things. */
private class Ground(private val world: World, private val stripStart: Double, private val random: Randomiser) {
    private fun nextDistance(): Double = stripStart + random.nextFraction() * STRIP_METRES

    private fun at(offset: Double, distance: Double): Point =
        Point(world.pathCentre(distance) + offset, world.groundHeight(offset, distance), distance - stripStart)

    private fun pickBiomeAt(distance: Double): Biome = world.biomesAt(distance).pick(random)

    /** [x] and [z] are as they are in the strip's mesh. */
    private fun heightAt(x: Double, z: Double): Double {
        val distance = stripStart + z
        return world.groundHeight(x - world.pathCentre(distance), distance)
    }

    /** Null means the tuft didn't spawn. */
    fun spawnTuft(
        mostTuftsAmount: Double,
        leastTuftShade: Double,
        tuftShadeRange: Double,
        snowyGrass: Colour,
    ): Tuft? {
        val distance = nextDistance()
        val side = random.nextSide()
        val offset = side * (NEAREST_TUFT + random.nextFraction().pow(TUFT_TOWARDS_PATH_POWER) * TUFT_REACH)
        val height = LEAST_TUFT_HEIGHT + random.nextFraction() * TUFT_HEIGHT_RANGE
        val biome = pickBiomeAt(distance)
        if (random.nextFraction() * mostTuftsAmount > biome.tufts) return null
        val grass = if (biome.snow != 0.0) {
            snowyGrass
        } else {
            (biome.grass ?: world.season.grass)[if (random.nextFraction() < 0.5) 0 else 1]
        }
        val colour = grass.scaled(leastTuftShade + random.nextFraction() * tuftShadeRange)
        return Tuft(at(offset, distance), height, colour, random.nextShapeSeed())
    }

    /** Null means the flower didn't spawn. */
    fun spawnFlower(
        mostFlowerAmount: Double,
        flowerPatchScale: Double,
        leastFlowerPatch: Double,
        stemShade: Double,
    ): Flower? {
        val distance = nextDistance()
        val side = random.nextSide()
        val offset = side * (NEAREST_FLOWER + random.nextFraction().pow(FLOWER_TOWARDS_PATH_POWER) * FLOWER_REACH)
        val biome = pickBiomeAt(distance)
        if (random.nextFraction() * mostFlowerAmount > biome.flowerAmount) return null
        val patch = valueNoise(
            (world.pathCentre(distance) + offset) * flowerPatchScale,
            distance * flowerPatchScale,
            world.seed + FLOWER_PATCH_SEED_OFFSET,
        )
        if (patch < leastFlowerPatch) return null
        val height = LEAST_FLOWER_HEIGHT + random.nextFraction() * FLOWER_HEIGHT_RANGE
        val flowers = biome.flowers ?: world.season.flowers
        val colour = flowers[(random.nextFraction() * flowers.size).toInt()]
        val headSize = LEAST_HEAD_SIZE + random.nextFraction() * HEAD_SIZE_RANGE
        val stemColour = (biome.grass ?: world.season.grass)[1].scaled(stemShade)
        return Flower(at(offset, distance), height, headSize, colour, stemColour)
    }

    fun spawnRock(leastRockSize: Double): Rock {
        val distance = nextDistance()
        val size = leastRockSize + random.nextFraction().pow(SMALL_ROCKS_POWER) * ROCK_SIZE_RANGE
        val offset = random.nextSide() * (NEAREST_ROCK + size + random.nextFraction() * ROCK_REACH)
        val biome = pickBiomeAt(distance)
        return Rock(at(offset, distance), size, biome.rock, hasSnowCap = biome.snow != 0.0, random.nextShapeSeed())
    }

    /** Null means the shrub didn't spawn. */
    fun spawnShrub(mostShrubsAmount: Double, leastShrubSize: Double, shrubShade: Double): Shrub? {
        val distance = nextDistance()
        val size = leastShrubSize + random.nextFraction() * SHRUB_SIZE_RANGE
        val biome = pickBiomeAt(distance)
        if (random.nextFraction() * mostShrubsAmount > biome.shrubs) return null
        val offset = random.nextSide() * (NEAREST_SHRUB + size + random.nextFraction() * SHRUB_REACH)
        val colour = (biome.leaf ?: world.season.leaf)[0].scaled(shrubShade)
        return Shrub(at(offset, distance), size, colour, random.nextShapeSeed())
    }

    /** Null means the log didn't spawn. */
    fun spawnFallenLog(logChance: Double, logSlopeShare: Double): FallenLog? {
        if (random.nextFraction() >= logChance) return null
        if (world.biomesAt(stripStart).mostly == Biome.DESERT) return null
        val distance = nextDistance()
        val foot = at(random.nextSide() * (NEAREST_LOG + random.nextFraction() * LOG_REACH), distance)
        return createLog(foot, random, logSlopeShare, ::heightAt)
    }
}

/** A fallen trunk lying on [foot], pointing any way and tilted with the ground under its ends. */
private fun createLog(
    foot: Point,
    random: Randomiser,
    logSlopeShare: Double,
    groundHeightAt: (x: Double, z: Double) -> Double,
): FallenLog {
    val heading = random.nextFraction() * RANDOM_HALF_TURN_RADIANS
    val halfLength = LEAST_LOG_HALF_LENGTH + random.nextFraction() * LOG_HALF_LENGTH_RANGE
    val dx = cos(heading) * halfLength
    val dz = sin(heading) * halfLength
    val groundRise = groundHeightAt(foot.x + dx, foot.z + dz) - groundHeightAt(foot.x - dx, foot.z - dz)
    return FallenLog(
        topMiddle = Point(foot.x, foot.y + LOG_RADIUS * LOG_RAISE + LOG_RADIUS, foot.z),
        toFarEnd = Point(dx, groundRise / 2 * logSlopeShare, dz),
    )
}
