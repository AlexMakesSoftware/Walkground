package io.github.alexmakessoftware.walkground.world

private val STRIPS = 0 until 200

class Found(val world: World, val strip: Int, val animal: PathAnimal)

/** Looks no further than it's asked to. */
private fun found(seeds: IntRange, find: GeneratedWorld.(Int) -> PathAnimal?): Sequence<Found> =
    seeds.asSequence().flatMap { seed ->
        val world = GeneratedWorld(seed)
        STRIPS.asSequence().mapNotNull { strip -> world.find(strip)?.let { Found(world, strip, it) } }
    }

fun rabbitsIn(seeds: IntRange): Sequence<Found> =
    found(seeds) { spawnRabbit(it, Detail.LOW, treesIn(it, Detail.LOW)) }

fun lizardsIn(seeds: IntRange): Sequence<Found> =
    found(seeds) { spawnLizard(it, Detail.LOW, treesIn(it, Detail.LOW)) }
