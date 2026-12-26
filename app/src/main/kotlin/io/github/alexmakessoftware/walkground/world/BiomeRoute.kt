package io.github.alexmakessoftware.walkground.world

/** Keeps the route's random numbers apart from the world's, which come from the same seed. */
private const val ROUTE_SEED_OFFSET = 900

/**
 * The order biomes come in, one for each 170 m section of the walk. It never turns straight back unless it has reached
 * a dead end. Safe to ask from several threads at once.
 */
class BiomeRoute(seed: Int, first: Biome) {
    private val random = SeededRandom(seed + ROUTE_SEED_OFFSET)
    private val route = mutableListOf(first)

    @Synchronized
    fun biomeAt(section: Int): Biome {
        while (route.size <= section) extend()
        return route[section]
    }

    private fun extend() {
        val neighbours = route.last().neighbours
        val previous = route.getOrNull(route.size - 2)
        val choices = neighbours.filter { it != previous }.ifEmpty { neighbours }
        route.add(choices[(random.nextFraction() * choices.size).toInt()])
    }
}
