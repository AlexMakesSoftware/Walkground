package io.github.alexmakessoftware.walkground.world

/** [grass] holds two shades. */
enum class Season(val zenith: Colour, val horizon: Colour, val grass: List<Colour>) {
    EARLY_SUMMER(
        zenith = colourOf(0x5F9FC9),
        horizon = colourOf(0xD8E7DE),
        grass = listOf(colourOf(0x8FAE4F), colourOf(0x7A9F47)),
    ),
    AUTUMN(
        zenith = colourOf(0x6F9FBD),
        horizon = colourOf(0xEFE3CB),
        grass = listOf(colourOf(0xA9A04D), colourOf(0x939247)),
    ),
    SPRING(
        zenith = colourOf(0x6FB0D6),
        horizon = colourOf(0xE6EBE4),
        grass = listOf(colourOf(0x9BBF5A), colourOf(0x88B153)),
    ),
}
