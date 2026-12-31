package io.github.alexmakessoftware.walkground.world

/** Where the walker is and what they see. */
internal class Walker(private val world: World) {
    var metresFromStart = 0.0
        private set

    private val walkingPace = WalkingPace(world)
    private val headMovement = HeadMovement()
    private var headShift = HeadShift(across = 0.0, up = 0.0)

    val camera: Camera
        get() = world.cameraAt(metresFromStart).shiftedBy(headShift)

    /** [levelSpeed] is in metres a second, on level ground. */
    fun stepForward(seconds: Double, levelSpeed: Double, speedChangesOnHills: Boolean, realisticMovement: Boolean) {
        val speed = walkingPace.nextSpeed(seconds, metresFromStart, levelSpeed, changesOnHills = speedChangesOnHills)
        val metresWalked = seconds * speed
        metresFromStart += metresWalked
        headShift = headMovement.nextShift(seconds, metresWalked, on = realisticMovement)
    }
}
