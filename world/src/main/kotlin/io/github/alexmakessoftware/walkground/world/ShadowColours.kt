package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.min

private const val SHADOW_SHADE = 0.58
private const val SHADOW_PATH_EARTH = 0.2

/** A shadow is the colour of the path this near its middle, and of grass this far out, blending between. */
private const val SHADOW_ON_PATH_METRES = 0.8
private const val SHADOW_OFF_PATH_METRES = 1.5

/** The two colours a shadow can be, worked out before the animal is drawn. */
class ShadowColours internal constructor(
    private val world: World,
    private val stripStart: Double,
    private val sidePath: SidePath?,
    private val onPath: Colour,
    private val offPath: Colour,
) {
    /** [at] is as in the strip's mesh. */
    fun under(at: Point): Colour {
        val distance = stripStart + at.z
        val offset = at.x - world.pathCentre(distance)
        val fromPath = min(abs(offset), sidePath?.metresFrom(offset, distance) ?: Double.POSITIVE_INFINITY)
        return lerp(onPath, offPath, smoothStep(SHADOW_ON_PATH_METRES, SHADOW_OFF_PATH_METRES, fromPath))
    }
}

/** The shadow colours for an animal of this [strip] waiting [at] this place in its mesh. */
internal fun World.shadowColours(strip: Int, at: Point): ShadowColours {
    val stripStart = strip * STRIP_METRES
    val distance = stripStart + at.z
    val theme = themeAt(distance)
    val grass = theme.grass[0]
    val path = lerp(lerp(grass, theme.earth, SHADOW_PATH_EARTH), theme.earth, pathBareness(distance))
    return ShadowColours(this, stripStart, sidePathIn(strip), path.scaled(SHADOW_SHADE), grass.scaled(SHADOW_SHADE))
}
