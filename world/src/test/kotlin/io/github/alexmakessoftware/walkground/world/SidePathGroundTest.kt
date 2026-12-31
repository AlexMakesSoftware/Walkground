package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PATH_OFFSET = 10.0
private const val PATH_EDGE_METRES = 0.8
private const val VERGE_EDGE_METRES = 1.4
private val CUT_OFFSETS = listOf(-VERGE_EDGE_METRES, -PATH_EDGE_METRES, 0.0, PATH_EDGE_METRES, VERGE_EDGE_METRES)
    .map { PATH_OFFSET + it }

private const val HEIGHT_PER_METRE_ACROSS = 0.3
private const val HEIGHT_PER_METRE_ALONG = -0.2
private const val EXACTLY = 1e-9

private const val ROW_METRES = 2.0
private const val FIRST_STRIP = 4
private const val PATH_STRIPS = 13
private const val LEAST_SLANT = 0.45
private const val MOST_SLANT = 0.85

/** How near to a line a point must be to count as on it. */
private const val ON_A_LINE = 1e-6

/** Long after the start, where the straight path has its full width. */
private const val FAR_ALONG = 100.0

class SidePathGroundTest {
    /** It runs straight, so it's cut at the same offsets everywhere. */
    private val straight =
        SidePath(meetsAtDistance = 0.0, meetsAtOffset = PATH_OFFSET, side = 1, joins = false, steepestSlant = 0.0)

    private val curved = SidePath(FAR_ALONG - 10, meetsAtOffset = 0.0, side = 1, joins = false, steepestSlant = 0.6)

    /** On a sloping plane. */
    private fun corner(offset: Double, metresFurther: Double): GroundCorner {
        val distance = FAR_ALONG + metresFurther
        return GroundCorner(offset, distance, Point(offset, planeHeight(offset, distance), distance))
    }

    private fun planeHeight(offset: Double, distance: Double) =
        offset * HEIGHT_PER_METRE_ACROSS + distance * HEIGHT_PER_METRE_ALONG

    /** Twice the area seen from above, positive for one winding and negative for the other. */
    private fun GroundTriangle.doubleArea(): Double =
        (second.offset - first.offset) * (third.distance - first.distance) -
            (third.offset - first.offset) * (second.distance - first.distance)

    private val GroundTriangle.corners get() = listOf(first, second, third)

    private val wide = GroundTriangle(corner(0.0, 0.0), corner(20.0, 0.0), corner(20.0, 2.0))

    @Test
    fun `cuts a wide triangle that the path crosses the middle of, though its corners are well away`() {
        val pieces = wide.cutAlong(straight)
        val offsets = pieces.flatMap { it.corners }.map { it.offset }
        for (cut in CUT_OFFSETS) assertTrue("$cut in $offsets", offsets.any { abs(it - cut) < EXACTLY })
    }

    @Test
    fun `leaves no piece lying across an edge of the path or its middle`() {
        for (piece in wide.cutAlong(straight)) {
            for (cut in CUT_OFFSETS) {
                val across = piece.corners.map { it.offset - cut }
                assertTrue("$cut: $across", across.all { it > -EXACTLY } || across.all { it < EXACTLY })
            }
        }
    }

    @Test
    fun `covers the same area as the triangle, in the same plane and facing the same way`() {
        val pieces = wide.cutAlong(straight)
        assertEquals(wide.doubleArea(), pieces.sumOf { it.doubleArea() }, EXACTLY)
        for (piece in pieces) assertTrue(piece.doubleArea() * wide.doubleArea() > 0)
        for (corner in pieces.flatMap { it.corners }) {
            assertEquals(planeHeight(corner.offset, corner.distance), corner.point.y, EXACTLY)
            assertEquals(corner.offset, corner.point.x, EXACTLY)
            assertEquals(corner.distance, corner.point.z, EXACTLY)
        }
    }

    @Test
    fun `leaves a triangle away from the path as it is`() {
        val away = GroundTriangle(corner(0.0, 0.0), corner(2.0, 0.0), corner(2.0, 2.0))
        assertSame(away, away.cutAlong(straight).single())
    }

    @Test
    fun `makes no slivers when a corner is all but on a line`() {
        // Just short of the line, so that it would be cut without the tolerance.
        val almost = PATH_OFFSET + PATH_EDGE_METRES - ON_A_LINE / 10
        val triangle = GroundTriangle(corner(almost, 0.0), corner(20.0, 0.0), corner(20.0, 2.0))
        for (piece in triangle.cutAlong(straight)) {
            assertTrue("${piece.doubleArea()}", abs(piece.doubleArea()) > ON_A_LINE)
        }
    }

    @Test
    fun `cuts the edge two triangles share at exactly the same points`() {
        val from = corner(-0.3, 0.1)
        val to = corner(3.1, 1.9)
        val oneSide = GroundTriangle(from, to, corner(-1.0, 2.0)).cutAlong(curved)
        val otherSide = GroundTriangle(to, from, corner(3.0, 0.0)).cutAlong(curved)
        fun onTheEdge(pieces: List<GroundTriangle>) = pieces.flatMap { it.corners }
            .filter {
                val crossed = (to.offset - from.offset) * (it.distance - from.distance) -
                    (to.distance - from.distance) * (it.offset - from.offset)
                abs(crossed) < EXACTLY
            }
            .map { it.point }
            .toSet()
        assertTrue("${onTheEdge(oneSide)}", onTheEdge(oneSide).size > 2)
        assertEquals(onTheEdge(oneSide), onTheEdge(otherSide))
    }

    @Test
    fun `ends no cut partway along the edge shared with the strip before, where it starts`() {
        val world = ScriptedWorld()
        val meeting = world.middleCornerAtStartOf(FIRST_STRIP)
        forEachShape(meeting, joins = false) { path -> assertStripEdgeUncut(world, FIRST_STRIP, meeting.distance, path) }
    }

    @Test
    fun `ends no cut partway along the edge shared with the strip after, where it joins`() {
        val world = ScriptedWorld()
        val meeting = world.middleCornerAtStartOf(FIRST_STRIP + PATH_STRIPS)
        forEachShape(meeting, joins = true) { path ->
            assertStripEdgeUncut(world, FIRST_STRIP + PATH_STRIPS - 1, meeting.distance, path)
        }
    }

    private fun forEachShape(meeting: GroundCorner, joins: Boolean, check: (SidePath) -> Unit) {
        for (side in listOf(-1, 1)) {
            for (slant in listOf(LEAST_SLANT, MOST_SLANT)) {
                check(SidePath(meeting.distance, meeting.offset, side, joins, slant))
            }
        }
    }

    /** The edge is the one of [strip] at [edgeDistance] or so, where its corners stray up to half a row. */
    private fun assertStripEdgeUncut(world: World, strip: Int, edgeDistance: Double, path: SidePath) {
        fun onTheEdge(triangles: List<GroundTriangle>) = triangles.flatMap { it.corners }
            .filter { abs(it.distance - edgeDistance) < ROW_METRES / 2 }
            .map { it.point }
            .toSet()
        val whole = world.groundTrianglesIn(strip)
        val cut = whole.flatMap { it.cutAlong(path) }
        assertNotEquals("nothing was cut", whole.size, cut.size)
        // New points near the edge may be on the next row of cells: only those on the edge itself count.
        val edge = onTheEdge(whole).sortedBy { it.x }
        for (point in onTheEdge(cut) - onTheEdge(whole)) {
            val onASegment = edge.zipWithNext().any { (a, b) ->
                point.x in a.x..b.x &&
                    abs((b.x - a.x) * (point.z - a.z) - (b.z - a.z) * (point.x - a.x)) < ON_A_LINE
            }
            assertTrue("$point, $path", !onASegment)
        }
    }
}
