package io.github.alexmakessoftware.walkground.world

import kotlin.math.sqrt

data class Point(val x: Double, val y: Double, val z: Double)

internal operator fun Point.plus(other: Point): Point = Point(x + other.x, y + other.y, z + other.z)

internal operator fun Point.minus(other: Point): Point = Point(x - other.x, y - other.y, z - other.z)

internal infix fun Point.dot(other: Point): Double = x * other.x + y * other.y + z * other.z

internal infix fun Point.cross(other: Point): Point =
    Point(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)

internal operator fun Point.times(factor: Double): Point = Point(x * factor, y * factor, z * factor)

/** The same direction, one metre long. A point at the origin stays there. */
internal fun Point.normalised(): Point {
    val length = sqrt(this dot this)
    return if (length == 0.0) this else Point(x / length, y / length, z / length)
}
