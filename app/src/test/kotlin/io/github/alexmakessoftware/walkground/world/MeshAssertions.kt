package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals

internal const val FLOATS_PER_CORNER = 7
private const val CORNERS_PER_TRIANGLE = 3
private const val VALUE_TOLERANCE = 1e-5
private const val RELATIVE_TOLERANCE = 3e-7

internal val Mesh.cornerCount: Int get() = floatCount / FLOATS_PER_CORNER
internal val Mesh.triangleCount: Int get() = cornerCount / CORNERS_PER_TRIANGLE
internal val Mesh.usedVertices: FloatArray get() = vertices.copyOf(floatCount)

internal fun assertSameMesh(expected: Mesh, actual: Mesh) =
    assertArrayEquals(expected.usedVertices, actual.usedVertices, 0f)

/** [addedAfter] is what the app puts at the end of [actual] and the prototype doesn't have. */
internal fun assertMatches(expected: PrototypeMesh, actual: Mesh, addedAfter: Mesh = Mesh()) {
    val prototypeFloats = actual.floatCount - addedAfter.floatCount
    val prototypeCorners = prototypeFloats / FLOATS_PER_CORNER
    assertArrayEquals(addedAfter.usedVertices, actual.usedVertices.copyOfRange(prototypeFloats, actual.floatCount), 0f)
    assertEquals(expected.triangles, prototypeCorners / CORNERS_PER_TRIANGLE)
    val totals = DoubleArray(FLOATS_PER_CORNER)
    var largest = 1.0
    for (index in 0 until prototypeFloats) {
        totals[index % FLOATS_PER_CORNER] += actual.vertices[index].toDouble()
        largest = max(largest, abs(actual.vertices[index].toDouble()))
    }
    val totalTolerance = prototypeCorners * max(VALUE_TOLERANCE / 10, largest * RELATIVE_TOLERANCE / 10)
    for (value in 0 until FLOATS_PER_CORNER) {
        assertEquals("total of number $value", expected.totals[value], totals[value], totalTolerance)
    }
    for (corner in expected.corners) {
        for ((value, number) in corner.values.withIndex()) {
            assertEquals(
                "corner ${corner.index}, number $value",
                number,
                actual.vertices[corner.index * FLOATS_PER_CORNER + value].toDouble(),
                max(VALUE_TOLERANCE, abs(number) * RELATIVE_TOLERANCE),
            )
        }
    }
}
