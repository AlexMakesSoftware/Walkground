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

/** The stem's share of the height; the cap has the rest. */
private const val STEM_SHARE = 0.55

/** Radii as shares of the height. */
private const val STEM_RADIUS_SHARE = 0.11
private const val CAP_RADIUS_SHARE = 0.42
/** The drawn ground can lie a little below the foot, so the stem starts under it, as grass does. */
private const val STEM_SINK = 0.05
private const val STEM_SIDES = 5
private const val CAP_SIDES = 7

private val STEM_COLOUR = colourOf(0xF1ECDD)
private val CAP_COLOURS = listOf(colourOf(0xC23B2A), colourOf(0x8A5A36), colourOf(0xE6D3A8))

/** Now and then adds one cluster of mushrooms beside the path. */
internal fun World.addMushrooms(strip: Int, into: Mesh) {
    val random = SeededRandom((hashNoise(strip, MUSHROOM_SEED_ROW, seed) * SEED_RANGE).toInt())
    if (random.nextFraction() >= CLUSTER_CHANCE) return
    val stripStart = strip * STRIP_METRES
    // Far enough from both ends of the strip and both limits from the path for the whole cluster to fit.
    val middleAlong = CLUSTER_RADIUS + random.nextFraction() * (STRIP_METRES - 2 * CLUSTER_RADIUS)
    val side = random.nextSide()
    val middleOut = NEAREST_TO_PATH + CLUSTER_RADIUS +
        random.nextFraction() * (FURTHEST_FROM_PATH - NEAREST_TO_PATH - 2 * CLUSTER_RADIUS)
    if (!biomesAt(stripStart + middleAlong).pick(random).mushrooms) return
    val cap = CAP_COLOURS[(random.nextFraction() * CAP_COLOURS.size).toInt()]
    val count = FEWEST_IN_CLUSTER + (random.nextFraction() * (MOST_IN_CLUSTER - FEWEST_IN_CLUSTER + 1)).toInt()
    repeat(count) {
        val angle = random.nextFraction() * ANY_TURN_RADIANS
        // The square root spreads them evenly over the circle instead of crowding the middle.
        val reach = sqrt(random.nextFraction()) * CLUSTER_RADIUS
        val offset = side * middleOut + cos(angle) * reach
        val distance = stripStart + middleAlong + sin(angle) * reach
        val foot = Point(pathCentre(distance) + offset, groundHeight(offset, distance), distance - stripStart)
        into.mushroom(foot, LEAST_HEIGHT + random.nextFraction() * HEIGHT_RANGE, cap, random)
    }
}

/** A pale stem under a wider pointed cap, reaching [height] above [foot]. The stem carries on a little below it. */
internal fun Mesh.mushroom(foot: Point, height: Double, cap: Colour, random: SeededRandom) {
    val stemHeight = height * STEM_SHARE
    val stemRadius = height * STEM_RADIUS_SHARE
    val stemBase = Point(foot.x, foot.y - STEM_SINK, foot.z)
    cone(stemBase, stemRadius, stemRadius, stemHeight + STEM_SINK, STEM_SIDES, STEM_COLOUR, random)
    val capBase = Point(foot.x, foot.y + stemHeight, foot.z)
    cone(capBase, height * CAP_RADIUS_SHARE, 0.0, height - stemHeight, CAP_SIDES, cap, random)
}
