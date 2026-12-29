package io.github.alexmakessoftware.walkground.world

private const val FRAME_SECONDS = 1.0 / 30
private const val STARTS_BEFORE_LEAVING_METRES = 3.0
private val UPRIGHT_SCREEN = fieldOfView(1080, 2400)

class FoundSquirrel(val world: World, val strip: Int, val detail: Detail, val squirrel: Squirrel) {
    val name = "seed ${world.seed}, strip $strip, $detail"

    /** What [PathAnimals] says of it, frame by frame, to someone walking past. */
    fun momentsAt(pace: Double): List<AnimalMoment> {
        val animals = PathAnimals().also { it.put(strip, squirrel) }
        val from = strip * STRIP_METRES + squirrel.waitsAt.z - squirrel.leavesWithin - STARTS_BEFORE_LEAVING_METRES
        return generateSequence(0) { it + 1 }.map { frame ->
            val seconds = frame * FRAME_SECONDS
            animals.animalsAt(seconds, world.cameraAt(from + seconds * pace), UPRIGHT_SCREEN).singleOrNull()?.moment
        }.takeWhile { it != null }.filterNotNull().toList()
    }
}

fun squirrelOf(world: GeneratedWorld, strip: Int, detail: Detail): Squirrel? =
    world.spawnSquirrel(strip, world.treesIn(strip, detail), world.groundCoverIn(strip, detail))

/** Looks no further than it's asked to. */
fun squirrelsIn(seeds: IntRange): Sequence<FoundSquirrel> = seeds.asSequence().flatMap { seed ->
    val world = GeneratedWorld(seed)
    val detail = Detail.entries[seed % Detail.entries.size]
    (0 until 100).asSequence().mapNotNull { strip ->
        squirrelOf(world, strip, detail)?.let { FoundSquirrel(world, strip, detail, it) }
    }
}
