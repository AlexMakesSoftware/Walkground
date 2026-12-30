package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin

private const val SINK_METRES = 0.15

/**
 * A bird can only sit on a face whose one-metre outward normal points up by more than this. It rules out trunks, but
 * keeps the steep top of a pine.
 */
private const val LEAST_PERCH_UPWARDS = 0.15
private const val FINE_WITHIN_METRES = 14.0

private val PINE_BARK = Colour(0.42f, 0.32f, 0.25f)
private val ACACIA_BARK = Colour(0.47f, 0.37f, 0.28f)
private val BROADLEAF_BARK = Colour(0.45f, 0.35f, 0.27f)
private val BIRCH_BARK = Colour(0.93f, 0.91f, 0.86f)
private val CACTUS_GREEN = Colour(0.42f, 0.58f, 0.36f)
private val BIRCH_YELLOW = Colour(0.9f, 0.85f, 0.4f)
internal val SNOW_WHITE = Colour(0.95f, 0.97f, 1f)

private const val PINE_HEIGHT = 8.5
private const val PINE_HEIGHT_RANGE = 3
private const val LEAST_PINE_TRUNK = 1.1
private const val PINE_TRUNK_RANGE = 0.9
private const val PINE_TRUNK_HIDDEN = 1.2
private const val PINE_TRUNK_TOP = 0.12
private const val PINE_TRUNK_SIDES = 5
private const val LEAST_PINE_SHADE = 0.9
private const val PINE_SHADE_RANGE = 0.25
private const val PINE_TIERS = 3
private const val FINE_PINE_TIERS = 4
private const val PINE_SIDES = 6
private const val FINE_PINE_SIDES = 8
private const val TIER_OVERLAP = 1.65
private const val TIER_SPACING = 0.93
private const val LOWEST_TIER_RADIUS = 2.1
private const val HIGHEST_TIER_RADIUS = 0.8
private const val LOWEST_TIER_SWAY = 0.25
private const val TIER_SWAY_RANGE = 0.6
private const val LOWEST_TIER_SHADE = 0.9
private const val TIER_SHADE_RANGE = 0.25
private const val SNOW_RAISE = 0.36
private const val SNOW_RADIUS = 0.85
private const val SNOW_HEIGHT = 0.7

private const val ACACIA_HEIGHT = 3.6
private const val ACACIA_HEIGHT_PER_SIZE = 1.8
private const val ACACIA_TRUNK_TOP = 0.15
private const val ACACIA_TRUNK_SIDES = 6
private const val ACACIA_CLUMPS = 3
private const val ACACIA_SIDE_CLUMP_OUT = 1.7
private const val ACACIA_MIDDLE_RADIUS = 2.5
private const val ACACIA_SIDE_RADIUS = 1.7
private const val ACACIA_CLUMP_DEPTH = 0.5
private const val MIDDLE_CLUMP_LIFT = 0.35
private const val LEAST_SIDE_CLUMP_LIFT = -0.25
private const val SIDE_CLUMP_LIFT_RANGE = 0.5
private const val LEAST_ACACIA_SHADE = 0.92
private const val ACACIA_SHADE_RANGE = 0.16
private const val ACACIA_SWAY = 0.3

private const val LEAST_CACTUS_HEIGHT = 2
private const val CACTUS_HEIGHT_RANGE = 2.2
private const val LEAST_CACTUS_SHADE = 0.9
private const val CACTUS_SHADE_RANGE = 0.2
private const val CACTUS_TAPER = 0.92
private const val CACTUS_TIP_HEIGHT = 0.9
private const val CACTUS_SIDES = 7
private const val ARM_CHANCE = 0.75
private const val ARM_RADIUS = 0.16
private const val LOWEST_ELBOW = 0.35
private const val ELBOW_RANGE = 0.25
private const val ELBOW_OUT = 0.36
private const val ELBOW_LENGTH = 0.3
private const val ELBOW_ROUGHNESS = 0.1
private const val ARM_OUT = 0.58
private const val ARM_DROP = 0.06
private const val SHORTEST_ARM = 0.25
private const val ARM_RANGE = 0.25

private const val BROADLEAF_HEIGHT = 2.6
private const val BROADLEAF_HEIGHT_PER_SIZE = 1.5
private const val BROADLEAF_TRUNK_HIDDEN = 0.6
private const val BROADLEAF_TRUNK_TOP = 0.17
private const val BROADLEAF_TRUNK_SIDES = 6
private const val CROWN_RAISE = 1.3
private const val CROWN_RADIUS = 2.2
private const val CROWN_DEPTH = 1.9
private const val BROADLEAF_CLUMPS = 3
private const val CLUMP_OUT = 1.4
private const val LEAST_CLUMP_LIFT = 0.5
private const val CLUMP_LIFT_RANGE = 1.9
private const val CLUMP_RADIUS = 1.35
private const val CLUMP_DEPTH = 1.15
private const val LEAST_BROADLEAF_SHADE = 0.93
private const val BROADLEAF_SHADE_RANGE = 0.16
private const val BROADLEAF_SWAY = 0.5

private const val BIRCH_HEIGHT = 4.4
private const val BIRCH_HEIGHT_PER_SIZE = 2.6
private const val BIRCH_YELLOWING = 0.18
private const val BIRCH_TRUNK_HIDDEN = 0.5
private const val BIRCH_TRUNK_TOP = 0.07
private const val BIRCH_TRUNK_SIDES = 5
private const val BIRCH_TRUNK_SWAY_PER_METRE = 0.04
private const val BIRCH_CLUMPS = 4
private const val BIRCH_SCATTER = 1.3
private const val LOWEST_BIRCH_CLUMP = 0.55
private const val BIRCH_CLUMP_STEP = 0.17
private const val LOWEST_BIRCH_RADIUS = 1.2
private const val BIRCH_RADIUS_STEP = 0.17
private const val BIRCH_CLUMP_DEPTH = 1.15
private const val LEAST_BIRCH_SHADE = 0.9
private const val BIRCH_SHADE_RANGE = 0.2
private const val LOWEST_BIRCH_SWAY = 0.4
private const val BIRCH_SWAY_STEP = 0.1

/**
 * Adds one tree to the strip that starts [stripStart] metres along the walk. Returns where a bird can sit on it: the
 * faces that look upwards and towards the path.
 */
internal fun World.addTree(tree: Tree, stripStart: Double, into: Mesh): List<TreePerch> {
    val firstFloat = into.floatCount
    val random = SeededRandom(tree.seed)
    val foot = Point(tree.position.x, tree.position.y - SINK_METRES, tree.position.z - stripStart)
    val fine = abs(tree.position.x - pathCentre(tree.position.z)) < FINE_WITHIN_METRES
    val leaf = tree.biome.leaf ?: season.leaf
    when (tree.kind) {
        TreeKind.PINE -> into.addPine(foot, tree, fine, random)
        TreeKind.ACACIA -> into.addAcacia(foot, tree, leaf, fine, random)
        TreeKind.CACTUS -> into.addCactus(foot, tree, random)
        TreeKind.BROADLEAF -> into.addBroadleaf(foot, tree, leaf, fine, random)
        TreeKind.BIRCH -> into.addBirch(foot, tree, leaf, random)
    }
    val towardsPath = sign(pathCentre(tree.position.z) - tree.position.x)
    return into.facesFrom(firstFloat)
        .filter { it.normal.y > LEAST_PERCH_UPWARDS && it.normal.x * towardsPath > 0 }
        .map { TreePerch(it.middle, it.extra) }
}

private fun Mesh.addPine(foot: Point, tree: Tree, fine: Boolean, random: SeededRandom) {
    val size = tree.size
    val height = PINE_HEIGHT * size + random.nextFraction() * PINE_HEIGHT_RANGE
    val trunkHeight = LEAST_PINE_TRUNK + random.nextFraction() * PINE_TRUNK_RANGE
    val tiers = if (fine) FINE_PINE_TIERS else PINE_TIERS
    val sides = if (fine) FINE_PINE_SIDES else PINE_SIDES
    val colour = tree.biome.pine.scaled(LEAST_PINE_SHADE + random.nextFraction() * PINE_SHADE_RANGE)
    val trunkTop = trunkHeight + PINE_TRUNK_HIDDEN
    addCone(foot, tree.trunkRadius, PINE_TRUNK_TOP * size, trunkTop, PINE_TRUNK_SIDES, PINE_BARK, random)
    for (tier in 0 until tiers) {
        val up = tier.toDouble() / tiers
        val tierHeight = (height - trunkHeight) / tiers * TIER_OVERLAP
        val radius = lerp(LOWEST_TIER_RADIUS, HIGHEST_TIER_RADIUS, up) * size
        val bottom = foot.y + trunkHeight + up * (height - trunkHeight) * TIER_SPACING
        val sway = LOWEST_TIER_SWAY + up * TIER_SWAY_RANGE
        val shade = colour.scaled(LOWEST_TIER_SHADE + up * TIER_SHADE_RANGE)
        addCone(Point(foot.x, bottom, foot.z), radius, 0.0, tierHeight, sides, shade, random, { sway })
        if (tree.biome.snow != 0.0) {
            val snowBase = Point(foot.x, bottom + tierHeight * SNOW_RAISE, foot.z)
            val snowRadius = radius * SNOW_RADIUS
            val snowDepth = tierHeight * SNOW_HEIGHT
            addCone(snowBase, snowRadius, 0.0, snowDepth, sides, SNOW_WHITE, random, { sway }, capped = false)
        }
    }
}

private fun Mesh.addAcacia(foot: Point, tree: Tree, leaf: List<Colour>, fine: Boolean, random: SeededRandom) {
    val size = tree.size
    val height = ACACIA_HEIGHT + ACACIA_HEIGHT_PER_SIZE * size
    val colour = leaf[(random.nextFraction() * leaf.size).toInt()]
    addCone(foot, tree.trunkRadius, ACACIA_TRUNK_TOP * size, height, ACACIA_TRUNK_SIDES, ACACIA_BARK, random)
    for (clump in 0 until ACACIA_CLUMPS) {
        val angle = random.nextFraction() * ANY_TURN_RADIANS
        val out = if (clump != 0) ACACIA_SIDE_CLUMP_OUT * size else 0.0
        val lift = if (clump != 0) {
            LEAST_SIDE_CLUMP_LIFT + random.nextFraction() * SIDE_CLUMP_LIFT_RANGE
        } else {
            MIDDLE_CLUMP_LIFT
        }
        val centre = Point(foot.x + cos(angle) * out, foot.y + height + lift, foot.z + sin(angle) * out)
        val radius = (if (clump != 0) ACACIA_SIDE_RADIUS else ACACIA_MIDDLE_RADIUS) * size
        val shade = colour.scaled(LEAST_ACACIA_SHADE + random.nextFraction() * ACACIA_SHADE_RANGE)
        val depth = ACACIA_CLUMP_DEPTH * size
        addBlob(centre, radius, depth, radius, shade, random, { ACACIA_SWAY }, fine = fine && clump == 0)
    }
}

private fun Mesh.addCactus(foot: Point, tree: Tree, random: SeededRandom) {
    val size = tree.size
    val height = (LEAST_CACTUS_HEIGHT + random.nextFraction() * CACTUS_HEIGHT_RANGE) * size
    val green = CACTUS_GREEN.scaled(LEAST_CACTUS_SHADE + random.nextFraction() * CACTUS_SHADE_RANGE)
    fun addPost(base: Point, radius: Double, postHeight: Double) {
        addCone(base, radius, radius * CACTUS_TAPER, postHeight, CACTUS_SIDES, green, random)
        val top = Point(base.x, base.y + postHeight, base.z)
        val tip = radius * CACTUS_TIP_HEIGHT
        addCone(top, radius * CACTUS_TAPER, 0.0, tip, CACTUS_SIDES, green, random, capped = false)
    }
    addPost(foot, tree.trunkRadius, height)
    for (side in intArrayOf(-1, 1)) {
        if (random.nextFraction() >= ARM_CHANCE) continue
        val elbowHeight = height * (LOWEST_ELBOW + random.nextFraction() * ELBOW_RANGE)
        val radius = ARM_RADIUS * size
        val elbow = Point(foot.x + side * ELBOW_OUT * size, foot.y + elbowHeight, foot.z)
        addBlob(elbow, ELBOW_LENGTH * size, radius, radius, green, random, roughness = ELBOW_ROUGHNESS)
        val arm = Point(foot.x + side * ARM_OUT * size, foot.y + elbowHeight - ARM_DROP, foot.z)
        addPost(arm, radius, height * (SHORTEST_ARM + random.nextFraction() * ARM_RANGE))
    }
}

private fun Mesh.addBroadleaf(foot: Point, tree: Tree, leaf: List<Colour>, fine: Boolean, random: SeededRandom) {
    val size = tree.size
    val height = BROADLEAF_HEIGHT + BROADLEAF_HEIGHT_PER_SIZE * size
    val colour = leaf[(random.nextFraction() * leaf.size).toInt()]
    val trunkTop = height + BROADLEAF_TRUNK_HIDDEN
    addCone(
        foot,
        tree.trunkRadius,
        BROADLEAF_TRUNK_TOP * size,
        trunkTop,
        BROADLEAF_TRUNK_SIDES,
        BROADLEAF_BARK,
        random,
    )
    val crown = Point(foot.x, foot.y + height + CROWN_RAISE * size, foot.z)
    val crownRadius = CROWN_RADIUS * size
    addBlob(crown, crownRadius, CROWN_DEPTH * size, crownRadius, colour, random, { BROADLEAF_SWAY }, fine = fine)
    for (clump in 0 until BROADLEAF_CLUMPS) {
        val angle = random.nextFraction() * ANY_TURN_RADIANS
        val centre = Point(
            foot.x + cos(angle) * CLUMP_OUT * size,
            foot.y + height + (LEAST_CLUMP_LIFT + random.nextFraction() * CLUMP_LIFT_RANGE) * size,
            foot.z + sin(angle) * CLUMP_OUT * size,
        )
        val shade = colour.scaled(LEAST_BROADLEAF_SHADE + random.nextFraction() * BROADLEAF_SHADE_RANGE)
        val radius = CLUMP_RADIUS * size
        addBlob(centre, radius, CLUMP_DEPTH * size, radius, shade, random, { BROADLEAF_SWAY })
    }
}

private fun Mesh.addBirch(foot: Point, tree: Tree, leaf: List<Colour>, random: SeededRandom) {
    val size = tree.size
    val height = BIRCH_HEIGHT + BIRCH_HEIGHT_PER_SIZE * size
    val colour = lerp(leaf[1], BIRCH_YELLOW, BIRCH_YELLOWING)
    val trunkTop = height + BIRCH_TRUNK_HIDDEN
    val trunkSway = { corner: Point -> (corner.y - foot.y) * BIRCH_TRUNK_SWAY_PER_METRE }
    addCone(
        foot,
        tree.trunkRadius,
        BIRCH_TRUNK_TOP * size,
        trunkTop,
        BIRCH_TRUNK_SIDES,
        BIRCH_BARK,
        random,
        trunkSway,
    )
    for (clump in 0 until BIRCH_CLUMPS) {
        val centre = Point(
            foot.x + (random.nextFraction() - 0.5) * BIRCH_SCATTER * size,
            foot.y + height * (LOWEST_BIRCH_CLUMP + clump * BIRCH_CLUMP_STEP),
            foot.z + (random.nextFraction() - 0.5) * BIRCH_SCATTER * size,
        )
        val radius = (LOWEST_BIRCH_RADIUS - clump * BIRCH_RADIUS_STEP) * size
        val shade = colour.scaled(LEAST_BIRCH_SHADE + random.nextFraction() * BIRCH_SHADE_RANGE)
        val sway = LOWEST_BIRCH_SWAY + clump * BIRCH_SWAY_STEP
        addBlob(centre, radius, BIRCH_CLUMP_DEPTH * size, radius, shade, random, { sway })
    }
}
