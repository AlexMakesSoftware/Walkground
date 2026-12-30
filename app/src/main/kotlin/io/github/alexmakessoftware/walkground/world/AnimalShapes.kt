package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin

private const val SHADOW_RAISE_METRES = 0.02
private const val SHADOW_SIDES = 8
private const val SHADOW_REFERENCE_DEPTH = 9.0

/** Faces pointing further down than this take the belly's colour. */
private const val BELLY_BELOW = -0.3

private const val LIMB_SIDES = 4

internal fun Mesh.addAnimalToMesh(animal: Animal, moment: AnimalMoment) = when (animal) {
    is Bird -> addBirdToMesh(animal, animal.poseAt(moment))
    is Squirrel -> addSquirrelToMesh(animal, animal.poseAt(moment))
    is Rabbit -> addRabbitToMesh(animal, animal.poseAt(moment))
    is Lizard -> addLizardToMesh(animal, animal.poseAt(moment))
    else -> error("No shape for $animal")
}

/** A length that's one thing sitting and another running. */
internal class PosedLength(val sitting: Double, val running: Double)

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
internal fun Mesh.addTube(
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
                addTriangle(rings[ring][side], rings[ring][next], rings[ring + 1][next], face, outwardFrom = inside)
            }
            if (wide[ring + 1] > 0) {
                addTriangle(rings[ring][side], rings[ring + 1][next], rings[ring + 1][side], face, outwardFrom = inside)
            }
        }
    }
}

/** A ball around [centre] with the radius given each way. */
internal fun Mesh.addBall(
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
        addTriangle(corners[face.a], corners[face.b], corners[face.c], colour, outwardFrom = centre)
    }
}

/** A thin four-sided tube, as thick as [radii] at each point of [line]. */
internal fun Mesh.addLimb(frame: BodyFrame, line: List<Point>, radii: List<Double>, colour: Colour) =
    addTube(frame, line, radii, radii, LIMB_SIDES, colour)

/** A flat patch lying along the ground, its middle [forwardOfFeet] of the feet. */
internal fun Mesh.addShadowUnder(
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
        addTriangle(middle, rim[side], rim[(side + 1) % SHADOW_SIDES], colour, outwardFrom = below)
    }
}
