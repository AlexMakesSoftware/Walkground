package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertArrayEquals

internal const val FLOATS_PER_CORNER = 7
private const val CORNERS_PER_TRIANGLE = 3

internal val Mesh.cornerCount: Int get() = floatCount / FLOATS_PER_CORNER
internal val Mesh.triangleCount: Int get() = cornerCount / CORNERS_PER_TRIANGLE
internal val Mesh.usedVertices: FloatArray get() = vertices.copyOf(floatCount)
internal val Mesh.corners: List<Point>
    get() = List(cornerCount) {
        val at = it * FLOATS_PER_CORNER
        Point(vertices[at].toDouble(), vertices[at + 1].toDouble(), vertices[at + 2].toDouble())
    }

internal fun assertSameMesh(expected: Mesh, actual: Mesh) =
    assertArrayEquals(expected.usedVertices, actual.usedVertices, 0f)
