package io.github.alexmakessoftware.walkground.world

import kotlin.math.sin

private const val BIRD_COUNT = 5
private val BIRD_GREY = Colour(0.24f, 0.27f, 0.3f)

private const val FLAP_RATE = 5.2
private const val FLAP_STAGGER = 1.9
private const val FLAP_HEIGHT = 0.9

/** Now and then a bird stops flapping and glides, its wings hardly moving. */
private const val GLIDE_RATE = 0.5
private const val GLIDE_BELOW = -0.3
private const val GLIDE_FLAP_SHARE = 0.25

/** Birds cross the view at this many metres a second, then start again from the other side. */
private const val BIRD_SPEED = 2.2
private const val BIRD_SPACING = 4
private const val CROSSING_METRES = 150
private const val HALF_CROSSING_METRES = CROSSING_METRES / 2

private const val LOWEST_BIRD = 24
private const val HEIGHT_LEVELS = 3
private const val LEVEL_HEIGHT = 2.2
private const val DRIFT_RATE = 0.3
private const val DRIFT_HEIGHT = 1.3
private const val NEAREST_BIRD = 72
private const val BIRD_DEPTH_SPACING = 3.1

private const val TAIL_LENGTH = 0.35
private const val BEAK_LENGTH = 0.4
private const val WINGTIP_FORWARD = 0.2
private const val WINGTIP_LIFT = 0.8
private const val WING_LENGTH = 1.5

/** Adds a small flock as it is after [seconds] of walking, two triangles a bird, placed as seen from the walker. */
fun buildBackgroundBirds(seconds: Double, into: Mesh) {
    for (bird in 0 until BIRD_COUNT) {
        val flapShare = if (sin(seconds * GLIDE_RATE + bird) > GLIDE_BELOW) 1.0 else GLIDE_FLAP_SHARE
        val flap = sin(seconds * FLAP_RATE + bird * FLAP_STAGGER) * FLAP_HEIGHT * flapShare
        val x = (seconds * BIRD_SPEED + bird * BIRD_SPACING) % CROSSING_METRES - HALF_CROSSING_METRES
        val y = LOWEST_BIRD + bird % HEIGHT_LEVELS * LEVEL_HEIGHT + sin(seconds * DRIFT_RATE + bird) * DRIFT_HEIGHT
        val z = NEAREST_BIRD + bird * BIRD_DEPTH_SPACING
        for (side in listOf(-1, 1)) {
            into.addTriangle(
                Point(x, y, z - TAIL_LENGTH),
                Point(x, y, z + BEAK_LENGTH),
                Point(x + WINGTIP_FORWARD, y + flap * WINGTIP_LIFT, z + side * WING_LENGTH),
                BIRD_GREY,
            )
        }
    }
}
