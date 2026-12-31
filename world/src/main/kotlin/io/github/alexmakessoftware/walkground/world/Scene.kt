package io.github.alexmakessoftware.walkground.world

/** A tick after a long gap moves the walk on by no more than this, so that it never jumps. */
private const val LONGEST_TICK_SECONDS = 0.1

/**
 * Everything there is to draw at this moment. Only sky shows until every strip is ready, at the start and again after
 * the strips are dropped.
 */
class Scene(
    world: World,
    levelOfDetail: Detail,
    animalsIgnoreWalker: Boolean = false,
    private val longestTickSeconds: Double = LONGEST_TICK_SECONDS,
) {
    private val walker = Walker(world)
    private val stripQueue = StripQueue()
    private val fadeIn = FadeIn()
    private val animals = Animals(animalsIgnoreWalker)

    var secondsWalked = 0.0
        private set

    /** False while only sky shows. */
    var isWalking = false
        private set

    /** Of the strips held. */
    var levelOfDetail = levelOfDetail
        private set

    val metresFromStart: Double
        get() = walker.metresFromStart

    val camera: Camera
        get() = walker.camera

    /** A fraction: 1 hides everything, 0 is clear. */
    val hazeLeft: Double
        get() = fadeIn.hazeLeft

    val strips: Set<Int>
        get() = stripQueue.strips

    val nearestMissingStrip: Int?
        get() = stripQueue.nearestMissing(metresFromStart)

    /** True when any strip that should exist isn't held. */
    val isMissingStrips: Boolean
        get() = nearestMissingStrip != null

    /** No strip is missing, and the haze has cleared. */
    val canHoldStill: Boolean
        get() = !isMissingStrips && hazeLeft == 0.0

    fun tick(elapsedSeconds: Double, levelSpeed: Double, speedChangesOnHills: Boolean, realisticMovement: Boolean) {
        if (!isWalking) return
        val seconds = elapsedSeconds.coerceAtMost(longestTickSeconds)
        secondsWalked += seconds
        walker.stepForward(seconds, levelSpeed, speedChangesOnHills, realisticMovement)
        fadeIn.advance(seconds)
        stripQueue.dropPassed(metresFromStart)
        animals.keepOnly(stripsAround(metresFromStart))
    }

    /** Does nothing if it's the same. */
    fun changeLevelOfDetail(levelOfDetail: Detail) {
        if (levelOfDetail == this.levelOfDetail) return
        this.levelOfDetail = levelOfDetail
        hideUntilRebuilt()
    }

    fun isWaitingForStrip(strip: Int, levelOfDetail: Detail): Boolean =
        levelOfDetail == this.levelOfDetail && stripQueue.isWaitingFor(strip, metresFromStart)

    /** Adding the last missing strip starts the walking. */
    fun addFinishedStrip(strip: Int, animal: Animal?) {
        stripQueue.add(strip)
        animal?.let { animals.put(strip, it) }
        if (!isMissingStrips) isWalking = true
    }

    /** Drops every strip and animal. The walker stays put, with only sky showing until all the strips are ready. */
    fun hideUntilRebuilt() {
        stripQueue.clear()
        animals.clear()
        fadeIn.restart()
        isWalking = false
    }

    fun letAnimalsLeave(view: FieldOfView) = animals.letAnimalsLeave(secondsWalked, camera, view)

    fun animalsInView(): List<AnimalInView> = animals.animalsInView(secondsWalked, camera)
}
