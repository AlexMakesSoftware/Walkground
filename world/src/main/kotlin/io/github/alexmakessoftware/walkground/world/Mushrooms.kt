package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** For each strip: about one every 40 seconds at the default speed, often enough to notice in short looks. */
private const val CLUSTER_CHANCE = 1.0 / 3
private const val FEWEST_IN_CLUSTER = 3
private const val MOST_IN_CLUSTER = 6
private const val CLUSTER_RADIUS = 0.35

private const val NEAREST_TO_PATH = 1.2
private const val FURTHEST_FROM_PATH = 2.2

private const val LEAST_HEIGHT = 0.12
private const val HEIGHT_RANGE = 0.15

private val CAP_COLOURS = listOf(colourOf(0xC23B2A), colourOf(0x8A5A36), colourOf(0xE6D3A8))

/** [position] is where its foot is, as in its strip's mesh. [colour] is its cap's. [seed] decides its shape. */
data class Mushroom(val position: Point, val height: Double, val colour: Colour, val seed: Int)

/** The strip's mushrooms that aren't too near its side path. */
internal fun World.clearOfSidePath(
    strip: Int,
    mushrooms: List<Mushroom>,
    nearestToPath: Double = NEAREST_TO_PATH,
): List<Mushroom> {
    val sidePath = sidePathIn(strip) ?: return mushrooms
    return mushrooms.filter { isClearOf(sidePath, it.position, strip * STRIP_METRES, nearestToPath) }
}

/** One cluster, or usually none. */
internal fun World.spawnMushrooms(
    strip: Int,
    random: Randomiser = randomiserFor(strip, RandomStream.MUSHROOMS),
    clusterChance: Double = CLUSTER_CHANCE,
    fewestInCluster: Int = FEWEST_IN_CLUSTER,
    mostInCluster: Int = MOST_IN_CLUSTER,
    clusterRadius: Double = CLUSTER_RADIUS,
    nearestToPath: Double = NEAREST_TO_PATH,
    furthestFromPath: Double = FURTHEST_FROM_PATH,
    capColours: List<Colour> = CAP_COLOURS,
): List<Mushroom> {
    if (random.nextFraction() >= clusterChance) return emptyList()
    val stripStart = strip * STRIP_METRES
    // Far enough from both ends of the strip and both limits from the path for the whole cluster to fit.
    val middleAlong = clusterRadius + random.nextFraction() * (STRIP_METRES - 2 * clusterRadius)
    val side = random.nextSide()
    val middleOut = nearestToPath + clusterRadius +
        random.nextFraction() * (furthestFromPath - nearestToPath - 2 * clusterRadius)
    if (!biomesAt(stripStart + middleAlong).pick(random).mushrooms) return emptyList()
    val cap = capColours[(random.nextFraction() * capColours.size).toInt()]
    val count = fewestInCluster + (random.nextFraction() * (mostInCluster - fewestInCluster + 1)).toInt()
    return List(count) {
        val angle = random.nextFraction() * ANY_TURN_RADIANS
        // The square root spreads them evenly over the circle instead of crowding the middle.
        val reach = sqrt(random.nextFraction()) * clusterRadius
        val offset = side * middleOut + cos(angle) * reach
        val distance = stripStart + middleAlong + sin(angle) * reach
        val foot = Point(pathCentre(distance) + offset, groundHeight(offset, distance), distance - stripStart)
        Mushroom(foot, LEAST_HEIGHT + random.nextFraction() * HEIGHT_RANGE, cap, random.nextShapeSeed())
    }
}
