package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val SHADOW_RAISE_METRES = 0.02
private const val SHADOW_SIDES = 8
private const val SHADOW_REFERENCE_DEPTH = 9.0
private const val SHADOW_SHADE = 0.58
private const val SHADOW_PATH_EARTH = 0.2

/** A shadow is the colour of the path this near its middle, and of grass this far out, blending between. */
private const val SHADOW_ON_PATH_METRES = 0.8
private const val SHADOW_OFF_PATH_METRES = 1.5

/** Faces pointing further down than this take the belly's colour. */
private const val BELLY_BELOW = -0.3

private const val LIMB_SIDES = 4

/**
 * The small movements stop once the walker is the first distance from making the animal leave, and fade from the
 * second.
 */
private const val STILL_WITHIN_METRES = 1.5
private const val MOVING_BEYOND_METRES = 3.0

/** From 1 with the walker far off to 0 shortly before the animal leaves: how much it moves about while it waits. */
internal fun AnimalMoment.restlessness(): Double =
    smoothStep(STILL_WITHIN_METRES, MOVING_BEYOND_METRES, metresUntilItLeaves)

/** A length that's one thing sitting and another running. */
internal class Posed(val sitting: Double, val running: Double)

/** The radii of a ball. */
internal class BallSize(val forward: Double, val side: Double, val up: Double)

/** How far [forward], to the [side] and [up] one point is from another. */
internal class Offset(val forward: Double, val side: Double, val up: Double)

/** Turns distances forward, sideways and up from an animal's feet into a point. The ground's slope tilts it. */
internal class BodyFrame(footing: Footing, heading: Double, private val scale: Double) {
    private val feet = footing.at
    val up = footing.groundUp
    private val level = Point(sin(heading), 0.0, cos(heading))
    val forward = (level - up * (level dot up)).normalised()
    val side = up cross forward

    fun point(forwards: Double, sideways: Double, upwards: Double): Point =
        feet + (forward * forwards + side * sideways + up * upwards) * scale

    /** A length in the units of the animal's shape, in metres. */
    fun metres(length: Double): Double = length * scale
}

/**
 * A tube of flat faces through the points of [line], with a ring of [sides] around each: [wide] to the sides and [tall]
 * up and down. A radius of 0 ends it in a point.
 */
internal fun Mesh.tube(
    frame: BodyFrame,
    line: List<Point>,
    wide: List<Double>,
    tall: List<Double>,
    sides: Int,
    colour: Colour,
    belly: Colour = colour,
) {
    val rings = line.mapIndexed { index, middle ->
        val along = (line[minOf(index + 1, line.size - 1)] - line[maxOf(index - 1, 0)]).normalised()
        val across = (frame.side - along * (frame.side dot along)).normalised()
        val over = along cross across
        List(sides) {
            val angle = (it + 0.5) / sides * TURN_RADIANS
            middle + across * (cos(angle) * frame.metres(wide[index])) +
                over * (sin(angle) * frame.metres(tall[index]))
        }
    }
    for (ring in 0 until line.size - 1) {
        val inside = (line[ring] + line[ring + 1]) * 0.5
        for (side in 0 until sides) {
            val next = (side + 1) % sides
            val isUnderneath = sin((side + 1.0) / sides * TURN_RADIANS) < BELLY_BELOW
            val face = if (isUnderneath) belly else colour
            if (wide[ring] > 0) {
                triangle(rings[ring][side], rings[ring][next], rings[ring + 1][next], face, outwardFrom = inside)
            }
            if (wide[ring + 1] > 0) {
                triangle(rings[ring][side], rings[ring + 1][next], rings[ring + 1][side], face, outwardFrom = inside)
            }
        }
    }
}

/** A ball around [centre] with the radius given each way. */
internal fun Mesh.ball(
    frame: BodyFrame,
    centre: Point,
    forwardRadius: Double,
    sideRadius: Double,
    upRadius: Double,
    colour: Colour,
) {
    val corners = COARSE_BALL.corners.map {
        centre + frame.forward * frame.metres(it.z * forwardRadius) +
            frame.side * frame.metres(it.x * sideRadius) +
            frame.up * frame.metres(it.y * upRadius)
    }
    for (face in COARSE_BALL.faces) {
        triangle(corners[face.a], corners[face.b], corners[face.c], colour, outwardFrom = centre)
    }
}

/** A thin four-sided tube, as thick as [radii] at each point of [line]. */
internal fun Mesh.limb(frame: BodyFrame, line: List<Point>, radii: List<Double>, colour: Colour) =
    tube(frame, line, radii, radii, LIMB_SIDES, colour)

/** A flat patch lying along the ground, its middle [forwardOfFeet] of the feet. */
internal fun Mesh.shadowUnder(
    frame: BodyFrame,
    halfLength: Double,
    halfWidth: Double,
    forwardOfFeet: Double,
    colour: Colour,
) {
    fun onGround(forwards: Double, sideways: Double) =
        frame.point(forwards, sideways, 0.0) + frame.up * SHADOW_RAISE_METRES
    val middle = onGround(forwardOfFeet, 0.0)
    val rim = List(SHADOW_SIDES) {
        val angle = it.toDouble() / SHADOW_SIDES * TURN_RADIANS
        onGround(forwardOfFeet + cos(angle) * halfLength, sin(angle) * halfWidth)
    }
    val below = Point(middle.x, middle.y - SHADOW_REFERENCE_DEPTH, middle.z)
    for (side in 0 until SHADOW_SIDES) {
        triangle(middle, rim[side], rim[(side + 1) % SHADOW_SIDES], colour, outwardFrom = below)
    }
}

/** The two colours a shadow can be, worked out before the animal is drawn. */
internal class ShadowColours(
    private val world: World,
    private val stripStart: Double,
    private val onPath: Colour,
    private val offPath: Colour,
) {
    /** [at] is as in the strip's mesh. */
    fun under(at: Point): Colour {
        val offset = abs(at.x - world.pathCentre(stripStart + at.z))
        return lerp(onPath, offPath, smoothStep(SHADOW_ON_PATH_METRES, SHADOW_OFF_PATH_METRES, offset))
    }
}

/** The shadow colours for an animal of this [strip] waiting [at] this place in its mesh. */
internal fun World.shadowColours(strip: Int, at: Point): ShadowColours {
    val stripStart = strip * STRIP_METRES
    val distance = stripStart + at.z
    val look = lookAt(distance)
    val grass = look.grass[0]
    val path = lerp(lerp(grass, look.earth, SHADOW_PATH_EARTH), look.earth, pathBareness(distance))
    return ShadowColours(this, stripStart, path.scaled(SHADOW_SHADE), grass.scaled(SHADOW_SHADE))
}
