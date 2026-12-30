package io.github.alexmakessoftware.walkground.world

/**
 * The colours at one point of the walk. [grass] holds two shades, [mount] is the mountains and [hill] the foothills.
 * Mountain faces above [snowline] are white; [snow] is how snowy the ground is, from 0 to 1.
 */
data class Theme(
    val zenith: Colour,
    val horizon: Colour,
    val grass: List<Colour>,
    val earth: Colour,
    val mount: Colour,
    val hill: Colour,
    val snowline: Double,
    val snow: Double,
)
