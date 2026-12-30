package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin

private const val LEAST_CONE_RADIUS = 0.88
private const val CONE_RADIUS_RANGE = 0.24
private const val SKIRT_DROOP = 0.12
private const val LEAST_CONE_SHADE = 0.93
private const val CONE_SHADE_RANGE = 0.14
private const val CONE_REFERENCE_HEIGHT = 0.3
private const val CAP_HEIGHT = 0.12
private const val CAP_SHADE = 0.62

private const val DEFAULT_ROUGHNESS = 0.22
private const val LEAST_BLOB_SHADE = 0.94
private const val BLOB_SHADE_RANGE = 0.12
private const val BLOB_SOFTNESS = 0.25

/**
 * A ring of [sides] slightly uneven faces around an upright axis, from [base] up by [height]. A [topRadius] of 0
 * makes a point, closed underneath when [capped].
 */
internal fun Mesh.addCone(
    base: Point,
    bottomRadius: Double,
    topRadius: Double,
    height: Double,
    sides: Int,
    colour: Colour,
    random: SeededRandom,
    extra: (corner: Point) -> Double = { 0.0 },
    capped: Boolean = true,
) {
    val outwardFrom = Point(base.x, base.y + height * CONE_REFERENCE_HEIGHT, base.z)
    val turn = random.nextFraction() * ANY_TURN_RADIANS
    val bottom = ArrayList<Point>(sides)
    val top = ArrayList<Point>(sides)
    for (side in 0 until sides) {
        val angle = turn + side.toDouble() / sides * TURN_RADIANS
        val radius = LEAST_CONE_RADIUS + random.nextFraction() * CONE_RADIUS_RANGE
        val droop = if (topRadius != 0.0) 0.0 else random.nextFraction() * SKIRT_DROOP * bottomRadius
        bottom.add(
            Point(
                base.x + cos(angle) * bottomRadius * radius,
                base.y - droop,
                base.z + sin(angle) * bottomRadius * radius,
            ),
        )
        top.add(Point(base.x + cos(angle) * topRadius, base.y + height, base.z + sin(angle) * topRadius))
    }
    for (side in 0 until sides) {
        val next = (side + 1) % sides
        val shade = colour.scaled(LEAST_CONE_SHADE + random.nextFraction() * CONE_SHADE_RANGE)
        if (topRadius != 0.0) {
            addTriangle(bottom[side], bottom[next], top[next], shade, extra, outwardFrom)
            addTriangle(bottom[side], top[next], top[side], shade, extra, outwardFrom)
        } else {
            addTriangle(bottom[side], bottom[next], top[side], shade, extra, outwardFrom)
            if (capped) {
                val middle = Point(base.x, base.y + height * CAP_HEIGHT, base.z)
                addTriangle(bottom[side], bottom[next], middle, colour.scaled(CAP_SHADE), extra, outwardFrom)
            }
        }
    }
}

/** A lumpy ball with the given radii. [fine] gives it four times as many faces. */
internal fun Mesh.addBlob(
    centre: Point,
    radiusX: Double,
    radiusY: Double,
    radiusZ: Double,
    colour: Colour,
    random: SeededRandom,
    extra: (corner: Point) -> Double = { 0.0 },
    fine: Boolean = false,
    roughness: Double = DEFAULT_ROUGHNESS,
) {
    val ball = if (fine) FINE_BALL else COARSE_BALL
    val turn = random.nextFraction() * ANY_TURN_RADIANS
    val cosine = cos(turn)
    val sine = sin(turn)
    val corners = ball.corners.map { unit ->
        val lump = 1 - roughness / 2 + random.nextFraction() * roughness
        Point(
            centre.x + (unit.x * cosine - unit.z * sine) * radiusX * lump,
            centre.y + unit.y * radiusY * lump,
            centre.z + (unit.x * sine + unit.z * cosine) * radiusZ * lump,
        )
    }
    for (face in ball.faces) {
        val shade = colour.scaled(LEAST_BLOB_SHADE + random.nextFraction() * BLOB_SHADE_RANGE)
        addTriangle(corners[face.a], corners[face.b], corners[face.c], shade, extra, centre, BLOB_SOFTNESS)
    }
}

internal class Face(val a: Int, val b: Int, val c: Int)

internal class Ball(val corners: List<Point>, val faces: List<Face>)

private const val GOLDEN_RATIO = 1.618

/** An icosahedron. */
internal val COARSE_BALL: Ball = run {
    val g = GOLDEN_RATIO
    val corners = listOf(
        Point(-1.0, g, 0.0), Point(1.0, g, 0.0), Point(-1.0, -g, 0.0), Point(1.0, -g, 0.0),
        Point(0.0, -1.0, g), Point(0.0, 1.0, g), Point(0.0, -1.0, -g), Point(0.0, 1.0, -g),
        Point(g, 0.0, -1.0), Point(g, 0.0, 1.0), Point(-g, 0.0, -1.0), Point(-g, 0.0, 1.0),
    ).map { it.normalised() }
    val faces = listOf(
        Face(0, 11, 5), Face(0, 5, 1), Face(0, 1, 7), Face(0, 7, 10), Face(0, 10, 11),
        Face(1, 5, 9), Face(5, 11, 4), Face(11, 10, 2), Face(10, 7, 6), Face(7, 1, 8),
        Face(3, 9, 4), Face(3, 4, 2), Face(3, 2, 6), Face(3, 6, 8), Face(3, 8, 9),
        Face(4, 9, 5), Face(2, 4, 11), Face(6, 2, 10), Face(8, 6, 7), Face(9, 8, 1),
    )
    Ball(corners, faces)
}

/** [COARSE_BALL] with each face split into four. */
private val FINE_BALL: Ball = run {
    val corners = COARSE_BALL.corners.toMutableList()
    val middles = mutableMapOf<Pair<Int, Int>, Int>()
    fun middle(a: Int, b: Int): Int = middles.getOrPut(minOf(a, b) to maxOf(a, b)) {
        corners.add((corners[a] + corners[b]).normalised())
        corners.size - 1
    }
    val faces = COARSE_BALL.faces.flatMap { face ->
        val ab = middle(face.a, face.b)
        val bc = middle(face.b, face.c)
        val ca = middle(face.c, face.a)
        listOf(Face(face.a, ab, ca), Face(ab, face.b, bc), Face(ca, bc, face.c), Face(ab, bc, ca))
    }
    Ball(corners, faces)
}
