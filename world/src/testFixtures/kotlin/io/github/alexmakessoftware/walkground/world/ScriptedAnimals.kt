package io.github.alexmakessoftware.walkground.world

private const val STRIP = 0
private const val MIDDLE_ROLL = 0.5

private const val TREE_METRES_FROM_PATH = 4.0
private const val TREE_METRES_INTO_STRIP = 8.0
private const val USUAL_TREE_SIZE = 1.0

/** Each of these waits in the first strip of its [world]. */
fun scriptedRabbit(world: World = ScriptedWorld()): Rabbit =
    world.createRabbit(STRIP, Detail.HIGH, emptyList(), FixedRandomiser(MIDDLE_ROLL))

fun scriptedLizard(world: World = ScriptedWorld()): Lizard =
    world.createLizard(STRIP, Detail.HIGH, emptyList(), FixedRandomiser(MIDDLE_ROLL))

/** It has one tree to hide behind. */
fun scriptedSquirrel(world: World = ScriptedWorld()): Squirrel {
    val position = Point(TREE_METRES_FROM_PATH, 0.0, TREE_METRES_INTO_STRIP)
    val tree = Tree(TreeKind.BROADLEAF, Biome.WOODLAND, position, USUAL_TREE_SIZE, seed = 0)
    return world.createSquirrel(STRIP, Detail.HIGH, listOf(tree), NO_GROUND_COVER, FixedRandomiser(MIDDLE_ROLL))
}
