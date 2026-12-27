package io.github.alexmakessoftware.walkground.world

private const val STRIP_METRES = 16.0
private const val GROUND_TRIANGLES = 8 * 26 * 2
private const val FLOATS_PER_TRIANGLE = 3 * FLOATS_PER_CORNER
private const val SWAY_AT = FLOATS_PER_CORNER - 1

/** Grass and flowers sway more at the top than at the foot, or more than this. */
private const val MOST_SOLID_SWAY = 0.2f

/** Something counts as in the way only when it's nearer than what's looked at by at least this share. */
private const val NEARER_SHARE = 1e-6
private const val PARALLEL = 1e-12

internal val Mesh.corners: List<Point>
    get() = List(cornerCount) {
        val at = it * FLOATS_PER_CORNER
        Point(vertices[at].toDouble(), vertices[at + 1].toDouble(), vertices[at + 2].toDouble())
    }

/** One drawn triangle. [solid] is false for grass and flowers. */
private class Facet(val a: Point, val b: Point, val c: Point, val solid: Boolean) {
    val nearest = minOf(a.z, b.z, c.z)
    val furthest = maxOf(a.z, b.z, c.z)
}

/** The triangles really drawn for the strips around [strip], with positions as in its own mesh. */
internal class DrawnScenery(world: World, strip: Int, detail: Detail) {
    private val facets: List<Facet> = (strip - 1..strip + 1).flatMap { near ->
        val mesh = Mesh().also { world.addScenery(near, detail, it) }
        val trees = Mesh().also { into -> world.treesIn(near, detail).forEach { world.addTree(it, 0.0, into) } }
        val groundAndTrees = GROUND_TRIANGLES + trees.triangleCount
        val shift = Point(0.0, 0.0, (near - strip) * STRIP_METRES)
        val corners = mesh.corners.map { it + shift }
        List(mesh.triangleCount) { triangle ->
            val sways = List(3) { mesh.vertices[triangle * FLOATS_PER_TRIANGLE + it * FLOATS_PER_CORNER + SWAY_AT] }
            Facet(
                corners[triangle * 3],
                corners[triangle * 3 + 1],
                corners[triangle * 3 + 2],
                solid = triangle < groundAndTrees || (sways.distinct().size == 1 && sways[0] <= MOST_SOLID_SWAY),
            )
        }
    }

    /** Those of [points], all ahead of [eye], that can be seen past the scenery. Grass hides nothing if [onlySolid]. */
    fun seenFrom(eye: Point, points: List<Point>, onlySolid: Boolean): List<Point> {
        /** How far to the side, for each metre ahead. */
        fun slant(point: Point) = (point.x - eye.x) / (point.z - eye.z)
        val left = points.minOf(::slant)
        val right = points.maxOf(::slant)
        val furthest = points.maxOf { it.z }
        fun mightBeBetween(facet: Facet): Boolean {
            if (onlySolid && !facet.solid) return false
            if (facet.furthest <= eye.z || facet.nearest >= furthest) return false
            if (facet.nearest <= eye.z) return true
            val a = slant(facet.a)
            val b = slant(facet.b)
            val c = slant(facet.c)
            return maxOf(a, b, c) >= left && minOf(a, b, c) <= right
        }
        val between = facets.filter(::mightBeBetween)
        return points.filter { point -> between.none { it.isBetween(eye, point) } }
    }

    private fun Facet.isBetween(eye: Point, point: Point): Boolean {
        val sight = point - eye
        val ab = b - a
        val ac = c - a
        val across = sight cross ac
        val size = ab dot across
        if (size in -PARALLEL..PARALLEL) return false
        val fromA = eye - a
        val shareOfB = (fromA dot across) / size
        if (shareOfB !in 0.0..1.0) return false
        val along = fromA cross ab
        val shareOfC = (sight dot along) / size
        if (shareOfC < 0 || shareOfB + shareOfC > 1) return false
        return (ac dot along) / size in 0.0..1 - NEARER_SHARE
    }
}
