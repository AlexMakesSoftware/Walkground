package io.github.alexmakessoftware.walkground.world

private const val FULL_CHANNEL = 255f

/** Each channel runs from 0 to 1. */
data class Colour(val red: Float, val green: Float, val blue: Float)

/** From the usual 0xRRGGBB notation. */
fun colourOf(rgb: Int): Colour = Colour(
    red = (rgb shr 16 and 0xFF) / FULL_CHANNEL,
    green = (rgb shr 8 and 0xFF) / FULL_CHANNEL,
    blue = (rgb and 0xFF) / FULL_CHANNEL,
)

fun Colour.scaled(factor: Double): Colour =
    Colour((red * factor).toFloat(), (green * factor).toFloat(), (blue * factor).toFloat())

fun lerp(start: Colour, end: Colour, progress: Double): Colour = Colour(
    red = lerp(start.red.toDouble(), end.red.toDouble(), progress).toFloat(),
    green = lerp(start.green.toDouble(), end.green.toDouble(), progress).toFloat(),
    blue = lerp(start.blue.toDouble(), end.blue.toDouble(), progress).toFloat(),
)
