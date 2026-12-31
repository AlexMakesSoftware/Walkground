package io.github.alexmakessoftware.walkground.world

/** Small variations in the surface need a number, but no test should depend on which. */
private const val ANY_SEED = 0

val NO_GROUND_COVER =
    GroundCover(tufts = emptyList(), flowers = emptyList(), rocks = emptyList(), shrubs = emptyList(), log = null)

/**
 * A world that holds only what it's given. The rest is plain: a path straight ahead, level ground, one biome and
 * nothing on it. Each of the [trees] is in the strip its position puts it in. They're there at every level of detail,
 * unless [treesOnlyAt] names one. The ground is as high as the path, unless [groundHeights] says otherwise.
 * It's all one [biome], unless [biomes] says otherwise. Every strip has the same [mushrooms] and [animal], because their
 * positions are measured from the start of their strip.
 */
class ScriptedWorld(
    private val pathCentres: (distance: Double) -> Double = { 0.0 },
    private val pathHeights: (distance: Double) -> Double = { 0.0 },
    private val groundHeights: (offset: Double, distance: Double) -> Double = { _, distance -> pathHeights(distance) },
    private val biome: Biome = Biome.MEADOW,
    private val biomes: (distance: Double) -> BiomeBlend = {
        BiomeBlend(biomeBehind = biome, biomeAhead = biome, progress = 0.0)
    },
    private val sidePaths: (strip: Int) -> SidePath? = { null },
    private val trees: List<Tree> = emptyList(),
    private val treesOnlyAt: Detail? = null,
    private val mushrooms: List<Mushroom> = emptyList(),
    private val animal: Animal? = null,
) : World {
    override val seed = ANY_SEED

    override val season = Season.EARLY_SUMMER

    override fun pathCentre(distance: Double): Double = pathCentres(distance)

    override fun pathHeight(distance: Double): Double = pathHeights(distance)

    override fun groundHeight(offset: Double, distance: Double): Double = groundHeights(offset, distance)

    override fun biomesAt(distance: Double): BiomeBlend = biomes(distance)

    override fun sidePathIn(strip: Int): SidePath? = sidePaths(strip)

    override fun treesIn(strip: Int, detail: Detail): List<Tree> {
        if (treesOnlyAt != null && treesOnlyAt != detail) return emptyList()
        return trees.filter { stripAt(it.position.z) == strip }
    }

    override fun groundCoverIn(strip: Int, detail: Detail): GroundCover = NO_GROUND_COVER

    override fun mushroomsIn(strip: Int): List<Mushroom> = mushrooms

    override fun spawnAnimal(
        strip: Int,
        detail: Detail,
        treePerches: Map<Tree, List<TreePerch>>,
        trees: List<Tree>,
        cover: GroundCover,
    ): Animal? = animal
}
