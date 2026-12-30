package io.github.alexmakessoftware.walkground.world

import kotlin.math.cos
import kotlin.math.sin

private const val WINGBEAT_REACH = 0.95
private const val WINGBEAT_MIDDLE = 0.15
private const val WINGTIP_LAG = 1.0
private const val WINGTIP_EXTRA_REACH = 0.55
private const val WINGTIP_SHADE = 0.85

/** The robin's length in the units its shape is given in below. */
private const val SHAPE_LENGTH = 0.295

private const val PERCHED_LIFT = 0.045

private const val BODY_SIDES = 6
private const val BACK_SIDES = 3

/** A ring of the body: how far [forward] of its middle, its [radius] and how far [up] its own middle is. */
private class Ring(val forward: Double, val radius: Double, val up: Double)

private val BODY = listOf(
    Ring(-0.075, 0.012, 0.008),
    Ring(-0.02, 0.042, 0.0),
    Ring(0.04, 0.045, 0.002),
    Ring(0.078, 0.026, 0.022),
)

private const val HEAD_FORWARD = 0.092
private const val HEAD_UP = 0.036
private const val HEAD_LENGTH_RADIUS = 0.033
private const val HEAD_RADIUS = 0.031

/**
 * A corner of the bird's shape: how far [forward], [out] to the side and [up] it is from the middle. A wing's corner
 * is mirrored for the other wing.
 */
private class Corner(val forward: Double, val out: Double, val up: Double)

private val BEAK_BASE = listOf(Corner(0.118, -0.01, 0.034), Corner(0.118, 0.01, 0.034), Corner(0.118, 0.0, 0.046))
private val BEAK_TIP = Corner(0.145, 0.0, 0.03)
private val INSIDE_BEAK = Corner(0.125, 0.0, 0.036)

private val TAIL_ROOT_LEFT = Corner(-0.055, 0.01, 0.01)
private val TAIL_ROOT_RIGHT = Corner(-0.055, -0.01, 0.01)

/** The tail ends behind the body, further back the longer it is. */
private const val TAIL_END_FORWARD = -0.06
private const val ROBIN_TAIL_LENGTH = 0.09
private const val TAIL_END_HALF_WIDTH = 0.024
private const val TAIL_END_UP = 0.004

private val FOLDED_SHOULDER = Corner(0.05, 0.043, 0.022)
private val FOLDED_LOWER_EDGE = Corner(-0.02, 0.05, -0.012)
private val FOLDED_UPPER_EDGE = Corner(-0.02, 0.034, 0.034)
private val FOLDED_TIP = Corner(-0.115, 0.014, 0.012)

/** Where an open wing joins the body. */
private val WING_ROOT_FRONT = Corner(0.055, 0.03, 0.015)
private val WING_ROOT_BACK = Corner(-0.035, 0.03, 0.015)

/** An open wing bends at a joint, this far from its root, and reaches this much further to its tip. */
private const val INNER_WING_LENGTH = 0.1
private const val OUTER_WING_LENGTH = 0.12
private const val JOINT_FRONT_FORWARD = 0.065
private const val JOINT_BACK_FORWARD = -0.04
private const val WINGTIP_FORWARD = -0.015

internal fun Mesh.addBirdToMesh(bird: Bird, pose: BirdPose) =
    BirdShape(this, bird.plumage, bird.perchKind.lengthMetres, pose).add()

/** One bird's triangles, in the pose given. */
private class BirdShape(
    private val mesh: Mesh,
    private val plumage: Plumage,
    lengthMetres: Double,
    private val pose: BirdPose,
) {
    private val scale = lengthMetres / SHAPE_LENGTH
    private val headingSine = sin(pose.heading)
    private val headingCosine = cos(pose.heading)
    private val pitchSine = sin(pose.pitch)
    private val pitchCosine = cos(pose.pitch)

    /** Its feet keep it this far above where it waits. */
    private val lift = if (pose.wingsOpen == 0.0) PERCHED_LIFT * scale else 0.0

    /** A point of the bird, given how far [forward], to the [side] and [up] it is from its middle. */
    private fun point(forward: Double, side: Double, up: Double): Point = Point(
        pose.at.x + scale *
            (forward * headingSine * pitchCosine + side * headingCosine - up * headingSine * pitchSine),
        pose.at.y + lift + scale * (forward * pitchSine + up * pitchCosine),
        pose.at.z + scale *
            (forward * headingCosine * pitchCosine - side * headingSine - up * headingCosine * pitchSine),
    )

    fun add() {
        addTrunk()
        addHead()
        addBeak()
        addTail()
        for (side in listOf(-1, 1)) {
            if (pose.wingsOpen == 0.0) addFoldedWing(side) else addBeatingWing(side)
        }
    }

    private fun addTrunk() {
        val rings = BODY.map { ring ->
            List(BODY_SIDES) {
                val angle = (it + 0.5) / BODY_SIDES * TURN_RADIANS
                point(ring.forward, cos(angle) * ring.radius, ring.up + sin(angle) * ring.radius)
            }
        }
        for (ring in 0 until BODY.size - 1) {
            val inside = point((BODY[ring].forward + BODY[ring + 1].forward) / 2, 0.0, 0.0)
            for (side in 0 until BODY_SIDES) {
                val next = (side + 1) % BODY_SIDES
                val colour = if (side < BACK_SIDES) plumage.back else plumage.breast
                addTriangle(rings[ring][side], rings[ring][next], rings[ring + 1][next], colour, inside)
                addTriangle(rings[ring][side], rings[ring + 1][next], rings[ring + 1][side], colour, inside)
            }
        }
    }

    private fun addHead() {
        val middle = point(HEAD_FORWARD, 0.0, HEAD_UP)
        val corners = COARSE_BALL.corners.map {
            point(
                HEAD_FORWARD + it.z * HEAD_LENGTH_RADIUS,
                it.x * HEAD_RADIUS,
                HEAD_UP + it.y * HEAD_RADIUS,
            )
        }
        for (face in COARSE_BALL.faces) {
            addTriangle(corners[face.a], corners[face.b], corners[face.c], plumage.head, middle)
        }
    }

    private fun addBeak() {
        val tip = point(BEAK_TIP)
        val base = BEAK_BASE.map { point(it) }
        val inside = point(INSIDE_BEAK)
        for (edge in base.indices) addTriangle(base[edge], base[(edge + 1) % base.size], tip, plumage.beak, inside)
    }

    private fun addTail() {
        val end = TAIL_END_FORWARD - ROBIN_TAIL_LENGTH * plumage.tail
        val rightRoot = point(TAIL_ROOT_RIGHT)
        val leftEnd = point(end, TAIL_END_HALF_WIDTH, TAIL_END_UP)
        addTriangle(rightRoot, point(TAIL_ROOT_LEFT), leftEnd, plumage.wing)
        addTriangle(rightRoot, leftEnd, point(end, -TAIL_END_HALF_WIDTH, TAIL_END_UP), plumage.wing)
    }

    private fun addFoldedWing(side: Int) {
        val inside = point(0.0, 0.0, 0.0)
        val shoulder = point(FOLDED_SHOULDER, side)
        val tip = point(FOLDED_TIP, side)
        addTriangle(shoulder, point(FOLDED_LOWER_EDGE, side), tip, plumage.wing, inside)
        addTriangle(shoulder, point(FOLDED_UPPER_EDGE, side), tip, plumage.wing, inside)
    }

    private fun addBeatingWing(side: Int) {
        val open = pose.wingsOpen
        val angle = sin(pose.wingbeat) * WINGBEAT_REACH + WINGBEAT_MIDDLE
        val tipAngle = angle + sin(pose.wingbeat - WINGTIP_LAG) * WINGTIP_EXTRA_REACH
        val jointOut = WING_ROOT_FRONT.out + INNER_WING_LENGTH * cos(angle) * open
        val jointUp = WING_ROOT_FRONT.up + INNER_WING_LENGTH * sin(angle) * open
        val tipOut = jointOut + OUTER_WING_LENGTH * cos(tipAngle) * open
        val tipUp = jointUp + OUTER_WING_LENGTH * sin(tipAngle) * open
        val rootFront = point(WING_ROOT_FRONT, side)
        val rootBack = point(WING_ROOT_BACK, side)
        val jointFront = point(JOINT_FRONT_FORWARD, side * jointOut, jointUp)
        val jointBack = point(JOINT_BACK_FORWARD, side * jointOut, jointUp)
        val tip = point(WINGTIP_FORWARD, side * tipOut, tipUp)
        addTriangle(rootFront, jointFront, jointBack, plumage.wing)
        addTriangle(rootFront, jointBack, rootBack, plumage.wing)
        addTriangle(jointFront, tip, jointBack, plumage.wing.scaled(WINGTIP_SHADE))
    }

    private fun point(corner: Corner, side: Int = 1): Point = point(corner.forward, side * corner.out, corner.up)

    private fun addTriangle(a: Point, b: Point, c: Point, colour: Colour, outwardFrom: Point? = null) =
        mesh.addTriangle(a, b, c, colour, { pose.sway }, outwardFrom)
}
