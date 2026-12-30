package io.github.alexmakessoftware.walkground

import io.github.alexmakessoftware.walkground.world.Biome
import io.github.alexmakessoftware.walkground.world.Detail

/** The names are saved on the phone, so renaming one loses the user's choice. */
enum class WalkingSpeed(val metresPerSecond: Double) {
    SLOW(0.8),
    MEDIUM(1.2),
    FAST(1.8),
}

/** Which landscapes the user has left on. */
data class BiomeSwitches(val forest: Boolean = true, val snow: Boolean = true, val hotPlaces: Boolean = true) {
    /** The biomes the walk may pass through. The snowy pines are reached only through the pine forest. */
    val biomes: Set<Biome>
        get() = buildSet {
            add(Biome.MEADOW)
            if (forest) addAll(listOf(Biome.PINE_FOREST, Biome.BIRCH_WOOD, Biome.WOODLAND))
            if (forest && snow) add(Biome.SNOWY_PINES)
            if (hotPlaces) addAll(listOf(Biome.SAVANNA, Biome.DESERT))
        }
}

/** What the user has chosen. */
data class WalkSettings(
    val speed: WalkingSpeed = WalkingSpeed.MEDIUM,
    val detail: Detail = Detail.MEDIUM,
    val realisticMovement: Boolean = true,
    val speedChangesOnHills: Boolean = true,
    val biomeSwitches: BiomeSwitches = BiomeSwitches(),
)
