package io.github.alexmakessoftware.walkground.world

import kotlin.math.max

private const val FLOATS_PER_CORNER = 7
private const val CORNERS_PER_TRIANGLE = 3
private const val INITIAL_TRIANGLES = 256

internal val SUN = Point(-0.62, 0.62, -0.48).normalised()

/** Light on a face: a base amount, plus some from the sky above and some from the sun, for each of red, green, blue. */
private class Light(val base: Double, val sky: Double, val sun: Double) {
    fun on(skyShare: Double, sunShare: Double): Double = base + sky * skyShare + sun * sunShare
}

private val RED_LIGHT = Light(base = 0.36, sky = 0.17, sun = 0.62)
private val GREEN_LIGHT = Light(base = 0.40, sky = 0.19, sun = 0.54)
private val BLUE_LIGHT = Light(base = 0.50, sky = 0.21, sun = 0.38)

/** One triangle of a mesh: its [middle], its one-metre [normal], and the average of its corners' extra numbers. */
class MeshFace(val middle: Point, val normal: Point, val extra: Double)

/**
 * A growable list of coloured triangles, ready for the graphics chip. Each corner is seven numbers: x, y, z, red,
 * green, blue and an extra one, whose meaning depends on what the mesh is for.
 */
class Mesh {
    private var storage = FloatArray(INITIAL_TRIANGLES * CORNERS_PER_TRIANGLE * FLOATS_PER_CORNER)

    /** Only the first [floatCount] are in use. */
    val vertices: FloatArray get() = storage

    var floatCount = 0
        private set

    /** Empties it but keeps the memory. */
    fun clear() {
        floatCount = 0
    }

    /** The triangles from [firstFloat] on. Their normals point outwards. */
    fun facesFrom(firstFloat: Int): List<MeshFace> =
        (firstFloat until floatCount step CORNERS_PER_TRIANGLE * FLOATS_PER_CORNER).map { start ->
            val a = cornerAt(start)
            val b = cornerAt(start + FLOATS_PER_CORNER)
            val c = cornerAt(start + 2 * FLOATS_PER_CORNER)
            val extras = List(CORNERS_PER_TRIANGLE) { storage[start + (it + 1) * FLOATS_PER_CORNER - 1].toDouble() }
            val middle = (a + b + c) * (1.0 / CORNERS_PER_TRIANGLE)
            MeshFace(middle, ((b - a) cross (c - a)).normalised(), extras.average())
        }

    private fun cornerAt(start: Int): Point =
        Point(storage[start].toDouble(), storage[start + 1].toDouble(), storage[start + 2].toDouble())

    /** Removes every triangle with a hidden corner. */
    fun dropTriangles(isHidden: (corner: Point) -> Boolean) {
        val floatsPerTriangle = CORNERS_PER_TRIANGLE * FLOATS_PER_CORNER
        var kept = 0
        for (start in 0 until floatCount step floatsPerTriangle) {
            val hasHiddenCorner = (start until start + floatsPerTriangle step FLOATS_PER_CORNER).any {
                isHidden(cornerAt(it))
            }
            if (hasHiddenCorner) continue
            storage.copyInto(storage, kept, start, start + floatsPerTriangle)
            kept += floatsPerTriangle
        }
        floatCount = kept
    }

    /**
     * Adds a triangle, lit by the sun as it goes in. Its face points away from [outwardFrom], or upwards without one.
     * [softness] lets the light wrap round a little onto faces turned from the sun. The corners are stored in the order
     * that gives an outward normal, which may swap [b] and [c].
     */
    fun addTriangle(
        a: Point,
        b: Point,
        c: Point,
        colour: Colour,
        extra: (corner: Point) -> Double = { 0.0 },
        outwardFrom: Point? = null,
        softness: Double = 0.0,
    ) {
        var normal = ((b - a) cross (c - a)).normalised()
        val outwardness = if (outwardFrom == null) {
            normal.y
        } else {
            (normal.x * ((a.x + b.x + c.x) / CORNERS_PER_TRIANGLE - outwardFrom.x)) +
                (normal.y * ((a.y + b.y + c.y) / CORNERS_PER_TRIANGLE - outwardFrom.y)) +
                (normal.z * ((a.z + b.z + c.z) / CORNERS_PER_TRIANGLE - outwardFrom.z))
        }
        val facesInwards = outwardness < 0
        if (facesInwards) normal = normal * -1.0
        val sunShare = max(0.0, ((normal dot SUN) + softness) / (1 + softness))
        val skyShare = 0.5 + 0.5 * normal.y
        val red = (colour.red * RED_LIGHT.on(skyShare, sunShare)).toFloat()
        val green = (colour.green * GREEN_LIGHT.on(skyShare, sunShare)).toFloat()
        val blue = (colour.blue * BLUE_LIGHT.on(skyShare, sunShare)).toFloat()
        makeRoomForATriangle()
        add(a, red, green, blue, extra(a))
        val (second, third) = if (facesInwards) c to b else b to c
        add(second, red, green, blue, extra(second))
        add(third, red, green, blue, extra(third))
    }

    private fun makeRoomForATriangle() {
        if (floatCount + CORNERS_PER_TRIANGLE * FLOATS_PER_CORNER > storage.size) {
            storage = storage.copyOf(storage.size * 2)
        }
    }

    private fun add(corner: Point, red: Float, green: Float, blue: Float, extra: Double) {
        storage[floatCount++] = corner.x.toFloat()
        storage[floatCount++] = corner.y.toFloat()
        storage[floatCount++] = corner.z.toFloat()
        storage[floatCount++] = red
        storage[floatCount++] = green
        storage[floatCount++] = blue
        storage[floatCount++] = extra.toFloat()
    }
}
