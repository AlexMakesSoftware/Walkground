package io.github.alexmakessoftware.walkground

import android.opengl.GLES30
import io.github.alexmakessoftware.walkground.world.Camera
import io.github.alexmakessoftware.walkground.world.Cloud
import io.github.alexmakessoftware.walkground.world.Mesh
import io.github.alexmakessoftware.walkground.world.Point
import io.github.alexmakessoftware.walkground.world.STRIP_METRES
import io.github.alexmakessoftware.walkground.world.Scene
import io.github.alexmakessoftware.walkground.world.Theme
import io.github.alexmakessoftware.walkground.world.World
import io.github.alexmakessoftware.walkground.world.addAnimalToMesh
import io.github.alexmakessoftware.walkground.world.buildBackgroundBirds
import io.github.alexmakessoftware.walkground.world.buildFoothills
import io.github.alexmakessoftware.walkground.world.buildMountains
import io.github.alexmakessoftware.walkground.world.clouds
import io.github.alexmakessoftware.walkground.world.fieldOfView
import io.github.alexmakessoftware.walkground.world.minus
import io.github.alexmakessoftware.walkground.world.positionAt
import io.github.alexmakessoftware.walkground.world.stripsAround
import io.github.alexmakessoftware.walkground.world.themeAt
import io.github.alexmakessoftware.walkground.world.writeViewMatrix
import kotlin.math.PI

/** How fast plants sway, in radians a second. */
private const val SWAY_RATE = 1.1
private const val WHOLE_TURN_RADIANS = 2 * PI

private const val NEAR_SCENERY_FROM_METRES = 0.15
private const val NEAR_SCENERY_TO_METRES = 400.0
private const val FAR_SCENERY_FROM_METRES = 200.0
private const val FAR_SCENERY_TO_METRES = 2400.0

/** Each kind of scenery has its own part of the depth range, so that nearer kinds always hide further ones. */
private const val NEAR_SCENERY_DEPTH = 0f
private const val FOOTHILLS_DEPTH = 0.97f
private const val MOUNTAINS_DEPTH = 0.98f
private const val CLOUDS_DEPTH = 0.99f
private const val DEEPEST = 1f

private const val MATRIX_SIZE = 16
private const val NO_VERTEX_ARRAY = 0
private val AT_THE_CAMERA = Point(0.0, 0.0, 0.0)

/**
 * Draws the walk through [world], building strips as it goes. It opens on plain sky, as it does again if the graphics
 * are lost or the detail changes, and walks on once every strip is ready.
 */
class WalkRenderer(
    private val world: World,
    settings: WalkSettings,
    levelSpeed: Double,
    animalsIgnoreWalker: Boolean = false,
) : SceneRenderer {
    /** May be set from any thread. Its speed isn't used: see [levelSpeed]. */
    @Volatile
    var settings: WalkSettings = settings

    /** In metres a second, on level ground. May be set from any thread. */
    @Volatile
    var levelSpeed: Double = levelSpeed

    private val stripBuilder = StripBuilder(world)

    private lateinit var stripProgram: ShaderProgram
    private lateinit var farHillProgram: ShaderProgram
    private lateinit var cloudProgram: ShaderProgram
    private lateinit var skyProgram: ShaderProgram

    private val scene = Scene(world, settings.detail, animalsIgnoreWalker)

    private val strips = mutableMapOf<Int, MeshBuffer>()
    private val spareBuffers = ArrayDeque<MeshBuffer>()
    private lateinit var backgroundBirds: MeshBuffer
    private lateinit var animalBuffer: MeshBuffer
    private lateinit var foothills: MeshBuffer
    private lateinit var mountains: MeshBuffer
    private lateinit var clouds: Map<Cloud, MeshBuffer>

    private val backgroundBirdMesh = Mesh()
    private val animalMesh = Mesh()
    private val viewMatrix = FloatArray(MATRIX_SIZE)
    private var view = fieldOfView(width = 1, height = 1)

    override val canHoldStill: Boolean
        get() = scene.canHoldStill

    override fun onGraphicsReady() {
        stripProgram = ShaderProgram(STRIP_VERTEX_SHADER, STRIP_FRAGMENT_SHADER)
        farHillProgram = ShaderProgram(FAR_VERTEX_SHADER, FAR_HILL_FRAGMENT_SHADER)
        cloudProgram = ShaderProgram(FAR_VERTEX_SHADER, CLOUD_FRAGMENT_SHADER)
        skyProgram = ShaderProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)

        // Any older buffers went with the graphics they belonged to.
        strips.clear()
        spareBuffers.clear()
        backgroundBirds = MeshBuffer()
        animalBuffer = MeshBuffer()
        foothills = createBuffer(Mesh().also(world::buildFoothills))
        mountains = createBuffer(Mesh().also(world::buildMountains))
        clouds = world.clouds().associateWith { createBuffer(it.mesh) }

        scene.hideUntilRebuilt()
    }

    private fun createBuffer(mesh: Mesh) = MeshBuffer().apply { upload(mesh) }

    override fun onResized(width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        view = fieldOfView(width, height)
    }

    override fun draw(elapsedSeconds: Float) {
        val chosen = settings
        scene.changeLevelOfDetail(chosen.detail)
        scene.tick(
            elapsedSeconds.toDouble(),
            levelSpeed = levelSpeed,
            speedChangesOnHills = chosen.speedChangesOnHills,
            realisticMovement = chosen.realisticMovement,
        )
        if (scene.isMissingStrips) {
            freeUnusedBuffers()
            collectFinishedStrip()
            requestNextStrip()
        }
        drawScene()
    }

    override fun finish() = stripBuilder.finish()

    private fun freeUnusedBuffers() {
        for (strip in strips.keys - scene.strips) strips.remove(strip)?.let(spareBuffers::add)
    }

    private fun collectFinishedStrip() {
        val built = stripBuilder.takeStrip() ?: return
        if (scene.isWaitingForStrip(built.strip, built.detail)) {
            val buffer = spareBuffers.removeFirstOrNull() ?: MeshBuffer()
            buffer.upload(built.mesh)
            strips[built.strip] = buffer
            scene.addFinishedStrip(built.strip, built.animal)
        }
        stripBuilder.release()
    }

    private fun requestNextStrip() {
        scene.nearestMissingStrip?.let { stripBuilder.buildIfFree(it, scene.levelOfDetail) }
    }

    /** Goes from near to far, so that hidden parts aren't coloured only to be covered up. */
    private fun drawScene() {
        val camera = scene.camera
        val theme = world.themeAt(scene.metresFromStart)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (scene.isWalking) {
            // After any strip has been added, so that its animal is checked before it is drawn.
            scene.letAnimalsLeave(view)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glDepthFunc(GLES30.GL_LESS)
            camera.writeViewMatrix(view, NEAR_SCENERY_FROM_METRES, NEAR_SCENERY_TO_METRES, viewMatrix)
            drawNearScenery(camera, theme)
            camera.writeViewMatrix(view, FAR_SCENERY_FROM_METRES, FAR_SCENERY_TO_METRES, viewMatrix)
            drawFarHills(theme)
            drawClouds(theme)
        }
        drawSky(camera, theme)
    }

    private fun drawNearScenery(camera: Camera, theme: Theme) {
        stripProgram.start(theme)
        stripProgram.set("swayAngle", (scene.secondsWalked * SWAY_RATE % WHOLE_TURN_RADIANS).toFloat())
        GLES30.glDepthRangef(NEAR_SCENERY_DEPTH, FOOTHILLS_DEPTH)
        for (strip in stripsAround(scene.metresFromStart)) {
            val buffer = strips[strip] ?: continue
            buffer.drawAt(stripStart(strip) - camera.position, stripProgram)
        }
        drawAnimals(camera)
        backgroundBirdMesh.clear()
        buildBackgroundBirds(scene.secondsWalked, backgroundBirdMesh)
        backgroundBirds.upload(backgroundBirdMesh)
        backgroundBirds.drawAt(AT_THE_CAMERA, stripProgram)
    }

    private fun drawAnimals(camera: Camera) {
        for (inView in scene.animalsInView()) {
            animalMesh.clear()
            animalMesh.addAnimalToMesh(inView.animal, inView.moment)
            animalBuffer.upload(animalMesh)
            animalBuffer.drawAt(stripStart(inView.strip) - camera.position, stripProgram)
        }
    }

    private fun stripStart(strip: Int): Point = Point(0.0, 0.0, strip * STRIP_METRES)

    private fun drawFarHills(theme: Theme) {
        farHillProgram.start(theme)
        farHillProgram.set("snowline", theme.snowline.toFloat())
        GLES30.glDepthRangef(FOOTHILLS_DEPTH, MOUNTAINS_DEPTH)
        farHillProgram.set("rock", theme.hill)
        foothills.drawAt(AT_THE_CAMERA, farHillProgram)
        GLES30.glDepthRangef(MOUNTAINS_DEPTH, CLOUDS_DEPTH)
        farHillProgram.set("rock", theme.mount)
        mountains.drawAt(AT_THE_CAMERA, farHillProgram)
    }

    private fun drawClouds(theme: Theme) {
        cloudProgram.start(theme)
        GLES30.glDepthRangef(CLOUDS_DEPTH, DEEPEST)
        for ((cloud, buffer) in clouds) buffer.drawAt(cloud.positionAt(scene.secondsWalked), cloudProgram)
    }

    /** At the very back of the depth range, so it fills in only what nothing else has covered. */
    private fun drawSky(camera: Camera, theme: Theme) {
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDepthRangef(CLOUDS_DEPTH, DEEPEST)
        skyProgram.use()
        skyProgram.setSkyColours(theme)
        skyProgram.set("forward", camera.forward)
        skyProgram.set("right", camera.right)
        skyProgram.set("up", camera.up)
        skyProgram.set("fieldOfView", view.tanAcross.toFloat(), view.tanUp.toFloat())
        GLES30.glBindVertexArray(NO_VERTEX_ARRAY)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, SKY_VERTEX_COUNT)
    }

    private fun ShaderProgram.start(theme: Theme) {
        use()
        setMatrix("view", viewMatrix)
        setSkyColours(theme)
        set("openingHaze", scene.hazeLeft.toFloat())
    }

    private fun ShaderProgram.setSkyColours(theme: Theme) {
        set("zenith", theme.zenith)
        set("horizon", theme.horizon)
    }

    /** [offset] is measured from the camera, so the numbers stay small however far the walk has gone. */
    private fun MeshBuffer.drawAt(offset: Point, program: ShaderProgram) {
        program.set("offset", offset)
        draw()
    }
}
