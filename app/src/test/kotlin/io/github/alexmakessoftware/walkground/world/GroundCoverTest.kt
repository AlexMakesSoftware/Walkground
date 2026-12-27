package io.github.alexmakessoftware.walkground.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOLERANCE = 1e-5
private const val SHARE_OF_SLOPE_FOLLOWED = 0.8
private const val SLOPE_ACROSS = 0.3
private const val SLOPE_ALONG = -0.5
private const val TOP_ABOVE_FOOT = 0.408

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

    @Test
    fun `says where the top of the log lies`() {
        for (seed in SEEDS) {
            var log: FallenLog? = null
            val mesh = Mesh().also { log = it.log(FOOT, SeededRandom(seed), ::evenSlope) }
            val (topMiddle, toFarEnd) = log!!.topMiddle to log!!.toFarEnd
            val corners = logOn(seed, ::evenSlope)
            val nearEnd = corners[NEAR_END_CORNER]
            val farEnd = corners[FAR_END_CORNER]

            assertTrue(mesh.floatCount > 0)
            assertEquals(FOOT.x, topMiddle.x, TOLERANCE)
            assertEquals(FOOT.z, topMiddle.z, TOLERANCE)
            assertEquals(FOOT.y + TOP_ABOVE_FOOT, topMiddle.y, TOLERANCE)
            assertEquals((farEnd.x - nearEnd.x) / 2, toFarEnd.x, TOLERANCE)
            assertEquals((farEnd.y - nearEnd.y) / 2, toFarEnd.y, TOLERANCE)
            assertEquals((farEnd.z - nearEnd.z) / 2, toFarEnd.z, TOLERANCE)
        }
    }
}
