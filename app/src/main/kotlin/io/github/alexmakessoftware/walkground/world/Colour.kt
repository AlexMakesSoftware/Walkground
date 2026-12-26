package io.github.alexmakessoftware.walkground.world

private const val FULL_CHANNEL = 255f

/** Each channel runs from 0 to 1. */
data class Colour(val red: Float, val green: Float, val blue: Float)

/** From the usual 0xRRGGBB notation. */
internal fun colourOf(rgb: Int): Colour = Colour(
    red = (rgb shr 16 and 0xFF) / FULL_CHANNEL,
    green = (rgb shr 8 and 0xFF) / FULL_CHANNEL,
    blue = (rgb and 0xFF) / FULL_CHANNEL,
)

internal fun Colour.scaled(factor: Double): Colour =
    Colour((red * factor).toFloat(), (green * factor).toFloat(), (blue * factor).toFloat())

internal fun lerp(from: Colour, to: Colour, progress: Double): Colour = Colour(
    red = lerp(from.red.toDouble(), to.red.toDouble(), progress).toFloat(),
    green = lerp(from.green.toDouble(), to.green.toDouble(), progress).toFloat(),
    blue = lerp(from.blue.toDouble(), to.blue.toDouble(), progress).toFloat(),
)
