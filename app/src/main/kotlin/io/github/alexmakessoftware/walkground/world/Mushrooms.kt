package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val MUSHROOM_SEED_ROW = 11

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
internal data class Mushroom(val position: Point, val height: Double, val colour: Colour, val seed: Int)

/** Now and then one cluster of mushrooms beside the path, but usually none. */
internal fun World.mushroomsIn(strip: Int): List<Mushroom> {
    val random = SeededRandom((hashNoise(strip, MUSHROOM_SEED_ROW, seed) * SEED_RANGE).toInt())
    if (random.nextFraction() >= CLUSTER_CHANCE) return emptyList()
    val stripStart = strip * STRIP_METRES
    // Far enough from both ends of the strip and both limits from the path for the whole cluster to fit.
    val middleAlong = CLUSTER_RADIUS + random.nextFraction() * (STRIP_METRES - 2 * CLUSTER_RADIUS)
    val side = random.nextSide()
    val middleOut = NEAREST_TO_PATH + CLUSTER_RADIUS +
        random.nextFraction() * (FURTHEST_FROM_PATH - NEAREST_TO_PATH - 2 * CLUSTER_RADIUS)
    if (!biomesAt(stripStart + middleAlong).pick(random).mushrooms) return emptyList()
    val cap = CAP_COLOURS[(random.nextFraction() * CAP_COLOURS.size).toInt()]
    val count = FEWEST_IN_CLUSTER + (random.nextFraction() * (MOST_IN_CLUSTER - FEWEST_IN_CLUSTER + 1)).toInt()
    return List(count) {
        val angle = random.nextFraction() * ANY_TURN_RADIANS
        // The square root spreads them evenly over the circle instead of crowding the middle.
        val reach = sqrt(random.nextFraction()) * CLUSTER_RADIUS
        val offset = side * middleOut + cos(angle) * reach
        val distance = stripStart + middleAlong + sin(angle) * reach
        val foot = Point(pathCentre(distance) + offset, groundHeight(offset, distance), distance - stripStart)
        Mushroom(foot, LEAST_HEIGHT + random.nextFraction() * HEIGHT_RANGE, cap, random.nextShapeSeed())
    }
}
