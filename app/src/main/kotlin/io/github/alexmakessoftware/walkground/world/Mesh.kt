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

    /** Removes every triangle with a hidden corner. */
    fun dropTriangles(isHidden: (corner: Point) -> Boolean) {
        val floatsPerTriangle = CORNERS_PER_TRIANGLE * FLOATS_PER_CORNER
        var kept = 0
        for (start in 0 until floatCount step floatsPerTriangle) {
            val hasHiddenCorner = (start until start + floatsPerTriangle step FLOATS_PER_CORNER).any {
                isHidden(Point(storage[it].toDouble(), storage[it + 1].toDouble(), storage[it + 2].toDouble()))
            }
            if (hasHiddenCorner) continue
            storage.copyInto(storage, kept, start, start + floatsPerTriangle)
            kept += floatsPerTriangle
        }
        floatCount = kept
    }

    /**
     * Adds a triangle, lit by the sun as it goes in. Its face points away from [outwardFrom], or upwards without one.
     * [softness] lets the light wrap round a little onto faces turned from the sun.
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
        if (outwardness < 0) normal = normal * -1.0
        val sunShare = max(0.0, ((normal dot SUN) + softness) / (1 + softness))
        val skyShare = 0.5 + 0.5 * normal.y
        val red = (colour.red * RED_LIGHT.on(skyShare, sunShare)).toFloat()
        val green = (colour.green * GREEN_LIGHT.on(skyShare, sunShare)).toFloat()
        val blue = (colour.blue * BLUE_LIGHT.on(skyShare, sunShare)).toFloat()
        makeRoomForATriangle()
        add(a, red, green, blue, extra(a))
        add(b, red, green, blue, extra(b))
        add(c, red, green, blue, extra(c))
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
