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

/** 720 m, or 10 minutes at the default speed. Each holds one side path. */
const val SIDE_PATH_STRETCH_STRIPS = 45

/**
 * A world made up from its [seed]: the same seed always gives the same one. Its walk keeps to [biomes]. With
 * [onlyAnimal], that kind waits in every strip, and no other kind turns up.
 */
class GeneratedWorld(
    override val seed: Int,
    biomes: Set<Biome> = Biome.entries.toSet(),
    private val onlyAnimal: AnimalKind? = null,
    private val sidePathStretchStrips: Int = SIDE_PATH_STRETCH_STRIPS,
) : World {
    override val season: Season
    private val route: BiomeRoute
    private val phases: List<Double>
    private val hilliness: Double

    init {
        // The order of these draws decides which world a seed gives.
        val random = SeededRandom(seed)
        season = Season.entries[(random.nextFraction() * Season.entries.size).toInt()]
        // In the enum's order, whatever order the set is in.
        val firstChoices = Biome.entries.filter { it in biomes }
        val first = firstChoices[(random.nextFraction() * firstChoices.size).toInt()]
        route = BiomeRoute(seed, first, biomes)
        phases = List(PHASE_COUNT) { random.nextFraction() * TURN_RADIANS }
        hilliness = LEAST_HILLINESS + random.nextFraction() * HILLINESS_RANGE
    }

    override fun pathCentre(distance: Double): Double =
        SIDEWAYS_WAVES.indices.sumOf { SIDEWAYS_WAVES[it].at(distance, phases[it]) }

    override fun pathHeight(distance: Double): Double {
        val waves = CLIMBING_WAVES.indices.sumOf { CLIMBING_WAVES[it].at(distance, phases[SIDEWAYS_WAVES.size + it]) }
        val hillNoise =
            valueNoise(distance / PATH_HILL_LENGTH_METRES, PATH_HILL_NOISE_ROW, seed + PATH_HILL_SEED_OFFSET)
        return waves + (hillNoise - PATH_HILL_MIDDLE) * PATH_HILL_HEIGHT_METRES
    }

    override fun groundHeight(offset: Double, distance: Double): Double {
        val x = pathCentre(distance) + offset
        val hills = (valueNoise(x * BROAD_HILL_SCALE, distance * BROAD_HILL_SCALE, seed) - BROAD_HILL_MIDDLE) *
            hilliness * reliefAt(distance)
        val bumps = (valueNoise(x * BUMP_SCALE, distance * BUMP_SCALE, seed + 1) - BUMP_MIDDLE) * BUMP_HEIGHT
        return pathHeight(distance) +
            smoothStep(HILLS_START_METRES, HILLS_FULL_METRES, abs(offset)) * (hills + bumps) +
            smoothStep(VERGE_START_METRES, VERGE_END_METRES, abs(offset)) * VERGE_RISE_METRES
    }

    override fun biomesAt(distance: Double): BiomeBlend {
        val section = (distance / SECTION_METRES).toInt().coerceAtLeast(0)
        val into = distance - section * SECTION_METRES
        val halfBlend = BLEND_METRES / 2
        return when {
            into > SECTION_METRES - halfBlend -> BiomeBlend(
                biomeBehind = route.biomeAt(section),
                biomeAhead = route.biomeAt(section + 1),
                progress = smoothStep(SECTION_METRES - halfBlend, SECTION_METRES + halfBlend, into),
            )
            section > 0 && into < halfBlend -> BiomeBlend(
                biomeBehind = route.biomeAt(section - 1),
                biomeAhead = route.biomeAt(section),
                progress = smoothStep(-halfBlend, halfBlend, into),
            )
            else -> route.biomeAt(section).let { BiomeBlend(biomeBehind = it, biomeAhead = it, progress = 0.0) }
        }
    }

    override fun sidePathIn(strip: Int): SidePath? {
        val stretch = strip.floorDiv(sidePathStretchStrips)
        val random = randomiserFor(stretch, RandomStream.SIDE_PATH)
        val sidePath = spawnSidePath(stretch, sidePathStretchStrips, random)
        return sidePath.takeIf { strip in it.strips }
    }

    override fun treesIn(strip: Int, detail: Detail): List<Tree> = clearOfSidePath(strip, spawnTrees(strip, detail))

    override fun groundCoverIn(strip: Int, detail: Detail): GroundCover =
        clearOfSidePath(strip, spawnGroundCover(strip, detail))

    override fun mushroomsIn(strip: Int): List<Mushroom> = clearOfSidePath(strip, spawnMushrooms(strip))

    override fun spawnAnimal(
        strip: Int,
        detail: Detail,
        treePerches: Map<Tree, List<TreePerch>>,
        trees: List<Tree>,
        cover: GroundCover,
    ): Animal? {
        val random = randomiserFor(strip, RandomStream.ANIMAL)
        val kind = onlyAnimal ?: chooseAnimalKindFor(strip, random.nextFraction()) ?: return null
        return createAnimal(kind, strip, detail, treePerches, trees, cover, random)
    }

    private fun reliefAt(distance: Double): Double {
        val blend = biomesAt(distance)
        return lerp(blend.biomeBehind.relief, blend.biomeAhead.relief, blend.progress)
    }
}
