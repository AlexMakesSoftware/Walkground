package io.github.alexmakessoftware.walkground.world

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

/** A pale stem under a wider pointed cap. The stem carries on a little below the foot. */
internal fun Mesh.addMushroomToMesh(mushroom: Mushroom) {
    val random = SeededRandom(mushroom.seed)
    val foot = mushroom.position
    val height = mushroom.height
    val stemHeight = height * STEM_SHARE
    val stemRadius = height * STEM_RADIUS_SHARE
    val stemBase = Point(foot.x, foot.y - STEM_SINK, foot.z)
    addCone(stemBase, stemRadius, stemRadius, stemHeight + STEM_SINK, STEM_SIDES, STEM_COLOUR, random)
    val capBase = Point(foot.x, foot.y + stemHeight, foot.z)
    addCone(capBase, height * CAP_RADIUS_SHARE, 0.0, height - stemHeight, CAP_SIDES, mushroom.colour, random)
}
