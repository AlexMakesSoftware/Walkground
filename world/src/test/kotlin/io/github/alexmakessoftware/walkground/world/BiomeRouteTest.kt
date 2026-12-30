package io.github.alexmakessoftware.walkground.world

import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SEEDS = 200
private const val SECTIONS = 500
private const val THREADS = 8

/** Where only one way is open, the route is the same whatever the seed. */
private const val ANY_SEED = 3
private const val SECTIONS_AHEAD = 6

class BiomeRouteTest {
    private val deadEnds = setOf(Biome.SNOWY_PINES, Biome.DESERT)

    @Test
    fun `being neighbours works both ways`() {
        for (biome in Biome.entries) {
            for (neighbour in biome.neighbours) assertTrue("$neighbour and $biome", biome in neighbour.neighbours)
        }
    }

    @Test
    fun `only snowy pines and desert are dead ends`() {
        assertEquals(deadEnds, Biome.entries.filter { it.neighbours.size == 1 }.toSet())
    }

    @Test
    fun `starts at the first biome`() {
        for (first in Biome.entries) assertEquals(first, BiomeRoute(seed = 3, first = first).biomeAt(0))
    }

    @Test
    fun `keeps to the biomes it's given`() {
        val route = BiomeRoute(ANY_SEED, first = Biome.MEADOW, biomes = setOf(Biome.MEADOW, Biome.SAVANNA))
        val inTurn = List(SECTIONS_AHEAD) { if (it % 2 == 0) Biome.MEADOW else Biome.SAVANNA }
        assertEquals(inTurn, List(SECTIONS_AHEAD) { route.biomeAt(it) })
    }

    @Test
    fun `follows a biome with itself when none of its neighbours is given`() {
        val route = BiomeRoute(ANY_SEED, first = Biome.DESERT, biomes = setOf(Biome.DESERT, Biome.MEADOW))
        assertEquals(List(SECTIONS_AHEAD) { Biome.DESERT }, List(SECTIONS_AHEAD) { route.biomeAt(it) })
    }

    @Test
    fun `only neighbouring biomes meet`() {
        for (route in manyRoutes()) {
            for ((here, next) in route.zipWithNext()) assertTrue("$here then $next", next in here.neighbours)
        }
    }

    @Test
    fun `doubles back only at dead ends`() {
        for (route in manyRoutes()) {
            for ((before, here, after) in route.windowed(3)) {
                if (before == after) assertTrue("doubled back at $here", here in deadEnds)
            }
        }
    }

    @Test
    fun `gives the same answers to several threads at once as to one`() {
        val expected = sectionsOf(BiomeRoute(seed = 11, first = Biome.MEADOW))
        val executor = Executors.newFixedThreadPool(THREADS)
        try {
            repeat(SEEDS) {
                val shared = BiomeRoute(seed = 11, first = Biome.MEADOW)
                val start = CountDownLatch(1)
                val askers = List(THREADS) {
                    executor.submit(
                        Callable {
                            start.await()
                            sectionsOf(shared)
                        },
                    )
                }
                start.countDown()
                for (asker in askers) assertEquals(expected, asker.get())
            }
        } finally {
            executor.shutdown()
        }
    }

    private fun sectionsOf(route: BiomeRoute): List<Biome> = List(SECTIONS) { route.biomeAt(it) }

    private fun manyRoutes(): List<List<Biome>> =
        List(SEEDS) { seed -> sectionsOf(BiomeRoute(seed, Biome.entries[seed % Biome.entries.size])) }
}
