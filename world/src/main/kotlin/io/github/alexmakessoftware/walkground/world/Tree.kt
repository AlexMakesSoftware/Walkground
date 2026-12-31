package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

enum class TreeKind { PINE, BROADLEAF, BIRCH, ACACIA, CACTUS }

/** [position] is where its foot is, z being the distance walked. [seed] decides its shape. */
data class Tree(val kind: TreeKind, val biome: Biome, val position: Point, val size: Double, val seed: Int)

private const val TREE_TRIES = 52

private const val LEAST_TRUNK_OFFSET = 3.7
private const val LEAST_WIDE_TRUNK_OFFSET = 5.2
private const val TRUNK_OFFSET_RANGE = 62.0
private const val TOWARDS_PATH_POWER = 1.7

private const val LEAST_TREE_SIZE = 0.75
private const val TREE_SIZE_RANGE = 0.55
private const val TREE_SEED_RANGE = 1e9

private const val CLEARING_SCALE = 0.035
private const val CLEARING_SEED_OFFSET = 5
private const val LEAST_CLEARING = 0.27
private const val CLEARING_RANGE = 0.2
private const val LEAST_TREE_SPACING = 2.6

private const val GROVE_SCALE = 0.02
private const val GROVE_SEED_OFFSET = 9
private const val GROVE_MIDDLE = 0.5
private const val GROVE_STRENGTH = 0.5
private const val MOST_PICK = 0.999

private const val PINE_TRUNK_FOOT = 0.24
private const val ACACIA_TRUNK_FOOT = 0.26
private const val CACTUS_RADIUS = 0.26
private const val BROADLEAF_TRUNK_FOOT = 0.33
private const val BIRCH_TRUNK_FOOT = 0.15

/** Broadleaf and acacia trees spread so far that their trunks stand further from a path. */
private val TreeKind.isWide: Boolean
    get() = this == TreeKind.BROADLEAF || this == TreeKind.ACACIA

/** At its foot. */
val Tree.trunkRadius: Double
    get() = size * when (kind) {
        TreeKind.PINE -> PINE_TRUNK_FOOT
        TreeKind.ACACIA -> ACACIA_TRUNK_FOOT
        TreeKind.CACTUS -> CACTUS_RADIUS
        TreeKind.BROADLEAF -> BROADLEAF_TRUNK_FOOT
        TreeKind.BIRCH -> BIRCH_TRUNK_FOOT
    }

internal fun World.spawnTrees(
    strip: Int,
    detail: Detail,
    random: Randomiser = randomiserFor(strip, RandomStream.TREES),
    leastClearing: Double = LEAST_CLEARING,
    clearingRange: Double = CLEARING_RANGE,
    groveStrength: Double = GROVE_STRENGTH,
): List<Tree> {
    val trees = mutableListOf<Tree>()
    repeat((TREE_TRIES * detail.plantMultiplier).roundToInt()) {
        // The order of these draws decides what grows.
        val side = random.nextSide()
        val offset = side *
            (LEAST_TRUNK_OFFSET + random.nextFraction().pow(TOWARDS_PATH_POWER) * TRUNK_OFFSET_RANGE)
        val distance = (strip + random.nextFraction()) * STRIP_METRES
        val x = pathCentre(distance) + offset
        val pick = random.nextFraction()
        val size = LEAST_TREE_SIZE + random.nextFraction() * TREE_SIZE_RANGE
        val shapeSeed = (random.nextFraction() * TREE_SEED_RANGE).toInt()
        val biome = biomesAt(distance).pick(random)
        if (random.nextFraction() > biome.trees ||
            isInClearing(x, distance, random.nextFraction(), leastClearing, clearingRange)
        ) {
            return@repeat
        }
        if (trees.any { hypot(it.position.x - x, it.position.z - distance) < LEAST_TREE_SPACING }) return@repeat
        val kind = kindFor(biome, pick, x, distance, groveStrength) ?: return@repeat
        if (kind.isWide && abs(offset) < LEAST_WIDE_TRUNK_OFFSET) return@repeat
        val position = Point(x, groundHeight(offset, distance), distance)
        trees.add(Tree(kind, biome, position, size, shapeSeed))
    }
    return trees
}

/** The strip's trees that aren't too near its side path. */
@JvmName("clearTreesOfSidePath")
internal fun World.clearOfSidePath(
    strip: Int,
    trees: List<Tree>,
    leastTrunkOffset: Double = LEAST_TRUNK_OFFSET,
    leastWideTrunkOffset: Double = LEAST_WIDE_TRUNK_OFFSET,
): List<Tree> {
    val sidePath = sidePathIn(strip) ?: return trees
    // A tree's z is the distance walked, not measured from its strip.
    return trees.filter {
        val least = if (it.kind.isWide) leastWideTrunkOffset else leastTrunkOffset
        isClearOf(sidePath, it.position, stripStart = 0.0, leastMetres = least)
    }
}

/** The [roll] raises the cut-off by up to [clearingRange], so that clearings have ragged edges. */
private fun World.isInClearing(
    x: Double,
    distance: Double,
    roll: Double,
    leastClearing: Double,
    clearingRange: Double,
): Boolean =
    valueNoise(x * CLEARING_SCALE, distance * CLEARING_SCALE, seed + CLEARING_SEED_OFFSET) <
        leastClearing + roll * clearingRange

/** Kinds are shifted by place, so that they grow in groves of one kind. */
private fun World.kindFor(biome: Biome, pick: Double, x: Double, distance: Double, groveStrength: Double): TreeKind? {
    val noise = valueNoise(x * GROVE_SCALE, distance * GROVE_SCALE, seed + GROVE_SEED_OFFSET)
    var rest = (pick + (noise - GROVE_MIDDLE) * groveStrength).coerceIn(0.0, MOST_PICK)
    for (kind in TreeKind.entries) {
        val chance = biome.treeMix[kind] ?: 0.0
        if (rest < chance) return kind
        rest -= chance
    }
    return null
}
