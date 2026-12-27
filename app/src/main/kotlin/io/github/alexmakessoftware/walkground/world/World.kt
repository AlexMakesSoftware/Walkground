package io.github.alexmakessoftware.walkground.world

import kotlin.math.abs
import kotlin.math.sin

private const val SECTION_METRES = 170.0

/** How far one biome takes to turn into the next, half each side of the boundary between their sections. */
private const val BLEND_METRES = 50.0

private const val PHASE_COUNT = 5
private const val LEAST_HILLINESS = 5.0
private const val HILLINESS_RANGE = 7.0

private class Wave(val height: Double, val frequency: Double) {
    fun at(distance: Double, phase: Double): Double = height * sin(distance * frequency + phase)
}

private val SIDEWAYS_WAVES = listOf(Wave(8.0, 0.022), Wave(3.0, 0.05), Wave(0.8, 0.11))
private val CLIMBING_WAVES = listOf(Wave(1.6, 0.02), Wave(0.6, 0.053))

private const val PATH_HILL_HEIGHT_METRES = 24.0
private const val PATH_HILL_LENGTH_METRES = 45.0
private const val PATH_HILL_MIDDLE = 0.5
private const val PATH_HILL_NOISE_ROW = 9.0
private const val PATH_HILL_SEED_OFFSET = 61

/** The ground is level with the path near it, and the hills come in fully further out. */
private const val HILLS_START_METRES = 2.0
private const val HILLS_FULL_METRES = 26.0

private const val BROAD_HILL_SCALE = 0.045
private const val BROAD_HILL_MIDDLE = 0.35
private const val BUMP_SCALE = 0.16
private const val BUMP_MIDDLE = 0.5
private const val BUMP_HEIGHT = 1.6

/** The path sits a little lower than its verges. */
private const val VERGE_START_METRES = 0.8
private const val VERGE_END_METRES = 2.4
private const val VERGE_RISE_METRES = 0.18

private const val BARENESS_SCALE = 0.022
private const val BARENESS_NOISE_ROW = 5.0
private const val BARENESS_SEED_OFFSET = 60
private const val BIOME_BARENESS_WEIGHT = 0.45
private const val GRASSY_BELOW = 0.3
private const val BARE_ABOVE = 0.62

/**
 * The lie of the land for one seed. Distances are metres walked from the start, and may be negative. Safe to ask from
 * several threads at once.
 */
class World(internal val seed: Int) {
    val season: Season
    private val route: BiomeRoute
    private val phases: List<Double>
    private val hilliness: Double

    init {
        // The order of these draws decides which world a seed gives.
        val random = SeededRandom(seed)
        season = Season.entries[(random.nextFraction() * Season.entries.size).toInt()]
        route = BiomeRoute(seed, first = Biome.entries[(random.nextFraction() * Biome.entries.size).toInt()])
        phases = List(PHASE_COUNT) { random.nextFraction() * TURN_RADIANS }
        hilliness = LEAST_HILLINESS + random.nextFraction() * HILLINESS_RANGE
    }

    /** How far sideways the path is. */
    fun pathCentre(distance: Double): Double =
        SIDEWAYS_WAVES.indices.sumOf { SIDEWAYS_WAVES[it].at(distance, phases[it]) }

    fun pathHeight(distance: Double): Double {
        val waves = CLIMBING_WAVES.indices.sumOf { CLIMBING_WAVES[it].at(distance, phases[SIDEWAYS_WAVES.size + it]) }
        val hillNoise =
            valueNoise(distance / PATH_HILL_LENGTH_METRES, PATH_HILL_NOISE_ROW, seed + PATH_HILL_SEED_OFFSET)
        return waves + (hillNoise - PATH_HILL_MIDDLE) * PATH_HILL_HEIGHT_METRES
    }

    /** 0 is grass, 1 is bare earth. */
    fun pathBareness(distance: Double): Double {
        val blend = biomesAt(distance)
        val lean = lerp(blend.from.bare, blend.to.bare, blend.progress)
        val patches = valueNoise(distance * BARENESS_SCALE, BARENESS_NOISE_ROW, seed + BARENESS_SEED_OFFSET)
        return smoothStep(GRASSY_BELOW, BARE_ABOVE, patches + lean * BIOME_BARENESS_WEIGHT)
    }

    /** [offset] is metres to the side of the path. */
    fun groundHeight(offset: Double, distance: Double): Double {
        val x = pathCentre(distance) + offset
        val hills = (valueNoise(x * BROAD_HILL_SCALE, distance * BROAD_HILL_SCALE, seed) - BROAD_HILL_MIDDLE) *
            hilliness * reliefAt(distance)
        val bumps = (valueNoise(x * BUMP_SCALE, distance * BUMP_SCALE, seed + 1) - BUMP_MIDDLE) * BUMP_HEIGHT
        return pathHeight(distance) +
            smoothStep(HILLS_START_METRES, HILLS_FULL_METRES, abs(offset)) * (hills + bumps) +
            smoothStep(VERGE_START_METRES, VERGE_END_METRES, abs(offset)) * VERGE_RISE_METRES
    }

    fun biomesAt(distance: Double): BiomeBlend {
        val section = (distance / SECTION_METRES).toInt().coerceAtLeast(0)
        val into = distance - section * SECTION_METRES
        val halfBlend = BLEND_METRES / 2
        return when {
            into > SECTION_METRES - halfBlend -> BiomeBlend(
                from = route.biomeAt(section),
                to = route.biomeAt(section + 1),
                progress = smoothStep(SECTION_METRES - halfBlend, SECTION_METRES + halfBlend, into),
            )
            section > 0 && into < halfBlend -> BiomeBlend(
                from = route.biomeAt(section - 1),
                to = route.biomeAt(section),
                progress = smoothStep(-halfBlend, halfBlend, into),
            )
            else -> route.biomeAt(section).let { BiomeBlend(from = it, to = it, progress = 0.0) }
        }
    }

    fun lookAt(distance: Double): Look {
        val (from, to, progress) = biomesAt(distance)
        fun blended(colourOf: (Biome) -> Colour) = lerp(colourOf(from), colourOf(to), progress)
        return Look(
            zenith = blended { it.zenith ?: season.zenith },
            horizon = blended { it.horizon ?: season.horizon },
            grass = season.grass.indices.map { shade -> blended { (it.grass ?: season.grass)[shade] } },
            earth = blended { it.earth },
            mount = blended { it.mount },
            hill = blended { it.hill },
            snowline = lerp(from.snowline, to.snowline, progress),
            snow = lerp(from.snow, to.snow, progress),
        )
    }

    private fun reliefAt(distance: Double): Double {
        val blend = biomesAt(distance)
        return lerp(blend.from.relief, blend.to.relief, blend.progress)
    }
}
