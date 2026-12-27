package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOLERANCE = 1e-5
private const val SHARE_OF_SLOPE_FOLLOWED = 0.8
private const val SLOPE_ACROSS = 0.3
private const val SLOPE_ALONG = -0.5

private const val CORNERS_PER_SIDE = 12
private const val NEAR_END_CORNER = 8
private const val FAR_END_CORNER = 11

private val FOOT = Point(4.0, 2.0, 7.0)
private val SEEDS = 0 until 20

class GroundCoverTest {
    private fun logOn(seed: Int, groundHeightAt: (x: Double, z: Double) -> Double): List<Point> {
        val mesh = Mesh().also { it.log(FOOT, SeededRandom(seed), groundHeightAt) }
        return List(mesh.floatCount / FLOATS_PER_CORNER) {
            val start = it * FLOATS_PER_CORNER
            Point(
                mesh.vertices[start].toDouble(),
                mesh.vertices[start + 1].toDouble(),
                mesh.vertices[start + 2].toDouble(),
            )
        }
    }

    private fun evenSlope(x: Double, z: Double): Double = FOOT.y + SLOPE_ACROSS * (x - FOOT.x) + SLOPE_ALONG * (z - FOOT.z)

    @Test
    fun `lies level on level ground`() {
        for (seed in SEEDS) {
            val corners = logOn(seed) { _, _ -> FOOT.y }
            for (side in corners.chunked(CORNERS_PER_SIDE)) {
                assertEquals(side[NEAR_END_CORNER].y, side[FAR_END_CORNER].y, TOLERANCE)
            }
        }
    }

    @Test
    fun `follows 80 percent of an even slope`() {
        for (seed in SEEDS) {
            val level = logOn(seed) { _, _ -> FOOT.y }
            val sloped = logOn(seed, ::evenSlope)
            val nearEnd = level[NEAR_END_CORNER]
            val farEnd = level[FAR_END_CORNER]
            val farLift = SHARE_OF_SLOPE_FOLLOWED * (evenSlope(farEnd.x, farEnd.z) - evenSlope(nearEnd.x, nearEnd.z)) / 2

            assertEquals(farEnd.y + farLift, sloped[FAR_END_CORNER].y, TOLERANCE)
            assertEquals(nearEnd.y - farLift, sloped[NEAR_END_CORNER].y, TOLERANCE)
            for ((flat, tilted) in level.zip(sloped)) {
                assertEquals(flat.x, tilted.x, TOLERANCE)
                assertEquals(flat.z, tilted.z, TOLERANCE)
                val isFarEnd = (flat - FOOT) dot (farEnd - nearEnd) > 0
                assertEquals(flat.y + if (isFarEnd) farLift else -farLift, tilted.y, TOLERANCE)
            }
        }
    }
}
