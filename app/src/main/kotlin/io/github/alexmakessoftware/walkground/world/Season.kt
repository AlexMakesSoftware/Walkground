package io.github.alexmakessoftware.walkground.world

/** [grass] holds two shades, [leaf] and [flowers] three. */
enum class Season(
    val zenith: Colour,
    val horizon: Colour,
    val grass: List<Colour>,
    val leaf: List<Colour>,
    val flowers: List<Colour>,
) {
    EARLY_SUMMER(
        zenith = colourOf(0x5F9FC9),
        horizon = colourOf(0xD8E7DE),
        grass = listOf(colourOf(0x8FAE4F), colourOf(0x7A9F47)),
        leaf = listOf(colourOf(0x6F9C3F), colourOf(0x86AD48), colourOf(0x5B8B41)),
        flowers = listOf(colourOf(0xF3EFE0), colourOf(0xE9C84F), colourOf(0xC98BB8)),
    ),
    AUTUMN(
        zenith = colourOf(0x6F9FBD),
        horizon = colourOf(0xEFE3CB),
        grass = listOf(colourOf(0xA9A04D), colourOf(0x939247)),
        leaf = listOf(colourOf(0xCF7F35), colourOf(0xDBA23F), colourOf(0xB5532F)),
        flowers = listOf(colourOf(0xE8DCC0), colourOf(0xC9693F), colourOf(0xD9A441)),
    ),
    SPRING(
        zenith = colourOf(0x6FB0D6),
        horizon = colourOf(0xE6EBE4),
        grass = listOf(colourOf(0x9BBF5A), colourOf(0x88B153)),
        leaf = listOf(colourOf(0xA4C65A), colourOf(0xE6B3C0), colourOf(0x8FB953)),
        flowers = listOf(colourOf(0xFFFFFF), colourOf(0xF0D35C), colourOf(0x9D8FD0)),
    ),
}
