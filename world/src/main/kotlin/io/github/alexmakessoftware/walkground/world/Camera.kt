package io.github.alexmakessoftware.walkground.world

import kotlin.math.max
import kotlin.math.tan

private const val EYE_HEIGHT_METRES = 1.75

/**
 * The walker looks towards the average of the path's position at these distances ahead, which smooths out its bends.
 */
private const val NEAR_LOOK_METRES = 7
private const val MIDDLE_LOOK_METRES = 13
private const val FAR_LOOK_METRES = 20
private const val AVERAGE_LOOK_METRES = 13.3

/** The view tilts with only part of the slope ahead, and always a little upwards. */
private const val SLOPE_SHARE = 0.55
private const val UPWARD_METRES = 1.9

private const val LONGER_SIDE_HALF_ANGLE_DEGREES = 34.0

private const val NUMBERS_PER_COLUMN = 4

private val STRAIGHT_UP = Point(0.0, 1.0, 0.0)

/** The walker's eye. The three directions are each one metre long. */
class Camera(val position: Point, val forward: Point, val right: Point, val up: Point)

/** Moves where the camera is, not where it points, so the far hills stay still. */
internal fun Camera.shiftedBy(shift: HeadShift): Camera =
    Camera(position + right * shift.across + STRAIGHT_UP * shift.up, forward, right, up)

fun World.cameraAt(distance: Double): Camera {
    val position = Point(pathCentre(distance), pathHeight(distance) + EYE_HEIGHT_METRES, distance)
    val pathAhead = (
        pathCentre(distance + NEAR_LOOK_METRES) +
            pathCentre(distance + MIDDLE_LOOK_METRES) +
            pathCentre(distance + FAR_LOOK_METRES)
        ) / 3
    val climbAhead = pathHeight(distance + MIDDLE_LOOK_METRES) - pathHeight(distance)
    val forward = Point(pathAhead - position.x, climbAhead * SLOPE_SHARE + UPWARD_METRES, AVERAGE_LOOK_METRES)
        .normalised()
    val right = (forward cross STRAIGHT_UP).normalised()
    return Camera(position, forward, right, up = right cross forward)
}

/** How much can be seen: the tangents of the angles from the middle of the screen to its side and top. */
class FieldOfView(val tanAcross: Double, val tanUp: Double)

fun fieldOfView(width: Int, height: Int): FieldOfView {
    val tanOfLongerSide = tan(Math.toRadians(LONGER_SIDE_HALF_ANGLE_DEGREES))
    val longerSide = max(width, height)
    return FieldOfView(tanAcross = tanOfLongerSide * width / longerSide, tanUp = tanOfLongerSide * height / longerSide)
}

/**
 * Writes the 4 by 4 matrix that turns positions measured from the camera into positions on the screen, a column at a
 * time as OpenGL expects. Anything nearer than [near] or further than [far] metres is cut off.
 */
fun Camera.writeViewMatrix(view: FieldOfView, near: Double, far: Double, into: FloatArray) {
    val depthScale = (far + near) / (far - near)
    val depthOffset = -2 * far * near / (far - near)
    fun writeColumn(column: Int, x: Double, y: Double, z: Double, w: Double) {
        val start = column * NUMBERS_PER_COLUMN
        into[start] = x.toFloat()
        into[start + 1] = y.toFloat()
        into[start + 2] = z.toFloat()
        into[start + 3] = w.toFloat()
    }
    writeColumn(0, right.x / view.tanAcross, up.x / view.tanUp, forward.x * depthScale, forward.x)
    writeColumn(1, right.y / view.tanAcross, up.y / view.tanUp, forward.y * depthScale, forward.y)
    writeColumn(2, right.z / view.tanAcross, up.z / view.tanUp, forward.z * depthScale, forward.z)
    writeColumn(3, 0.0, 0.0, depthOffset, 0.0)
}
