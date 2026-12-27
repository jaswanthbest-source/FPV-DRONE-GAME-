package com.example.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.game.ControlInput
import com.example.game.DronePhysics
import com.example.game.GamePhase
import com.example.game.GeometryBuilders
import com.example.game.HudState
import com.example.game.InstanceBufferData
import com.example.game.JungleWorld
import com.example.game.LightingMood
import com.example.game.MeshData
import com.example.game.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

private class GpuMesh(val vao: Int, val vbo: Int, val ibo: Int, val indexCount: Int)
private class GpuInstancedMesh(val vao: Int, val vbo: Int, val ibo: Int, val instanceVbo: Int, val indexCount: Int, val instanceCount: Int)

data class KeySnapshot(
    val w: Boolean = false,
    val s: Boolean = false,
    val a: Boolean = false,
    val d: Boolean = false,
    val up: Boolean = false,
    val down: Boolean = false,
    val left: Boolean = false,
    val right: Boolean = false,
    val turbo: Boolean = false
)

class JungleRenderer(
    val world: JungleWorld,
    val physics: DronePhysics,
    private val inputProvider: () -> ControlInput,
    private val keySnapshotProvider: () -> KeySnapshot,
    private val bestTimeProvider: () -> Long?,
    private val onHudUpdate: (HudState) -> Unit,
    private val onMotorTelemetry: (throttle: Float, speedMps: Float, active: Boolean, stormRain: Float) -> Unit,
    private val onCourseFinished: (elapsedMs: Long) -> Boolean
) : GLSurfaceView.Renderer {

    private val tag = "JungleRenderer"

    @Volatile var lightingMood: LightingMood = LightingMood.MIST

    // Smoothly interpolated atmosphere state (Morning | Mist | Storm)
    private var fogR = 0.22f; private var fogG = 0.35f; private var fogB = 0.34f
    private var sunFogR = 0.84f; private var sunFogG = 0.94f; private var sunFogB = 0.85f
    private var fogDensity = 0.0118f
    private var sunR = 0.95f; private var sunG = 0.98f; private var sunB = 0.90f
    private var ambR = 0.14f; private var ambG = 0.23f; private var ambB = 0.20f
    private var skyZenR = 0.56f; private var skyZenG = 0.72f; private var skyZenB = 0.72f
    private var skyHorR = 0.30f; private var skyHorG = 0.44f; private var skyHorB = 0.42f
    private var wetnessBoost = 0.28f
    private var rayR = 0.86f; private var rayG = 0.96f; private var rayB = 0.88f
    private var rayIntensity = 1.0f
    private var windMult = 1.0f
    private var rainAlpha = 0f
    private var lightningTimer = 4.5f
    private var lightningPulse = 0f

    // Programs
    private var progSky = 0; private var progTerrain = 0; private var progWater = 0
    private var progInstanced = 0; private var progRing = 0; private var progRay = 0
    private var progPollen = 0; private var progRain = 0; private var progPost = 0

    // Uniform locations
    private var uSkyViewProj = 0; private var uSkyCamPos = 0; private var uSkySunDir = 0
    private var uSkyZenith = 0; private var uSkyHorizon = 0; private var uSkySunColor = 0; private var uSkyLightning = 0

    private var uTerViewProj = 0; private var uTerCamPos = 0; private var uTerSunDir = 0; private var uTerTime = 0
    private var uTerFogCol = 0; private var uTerSunFogCol = 0; private var uTerFogDens = 0
    private var uTerSunCol = 0; private var uTerAmbTint = 0; private var uTerWetness = 0

    private var uWatViewProj = 0; private var uWatCamPos = 0; private var uWatSunDir = 0; private var uWatTime = 0
    private var uWatFogCol = 0; private var uWatSunFogCol = 0; private var uWatFogDens = 0
    private var uWatSunCol = 0; private var uWatSkyZen = 0

    private var uInstViewProj = 0; private var uInstCamPos = 0; private var uInstSunDir = 0; private var uInstTime = 0
    private var uInstSwayAmount = 0; private var uInstSwayMode = 0; private var uInstMatMode = 0
    private var uInstFogCol = 0; private var uInstSunFogCol = 0; private var uInstFogDens = 0
    private var uInstSunCol = 0; private var uInstAmbTint = 0; private var uInstWetness = 0; private var uInstFoliageTex = 0

    private var uRingModel = 0; private var uRingViewProj = 0; private var uRingCamPos = 0
    private var uRingColor = 0; private var uRingTime = 0; private var uRingActive = 0

    private var uRayViewProj = 0; private var uRayCamPos = 0; private var uRayTime = 0
    private var uRayTint = 0; private var uRayIntensity = 0

    private var uPollenViewProj = 0; private var uPollenTime = 0

    private var uRainViewProj = 0; private var uRainCamPos = 0; private var uRainTime = 0; private var uRainAlpha = 0

    private var uPostSceneTex = 0; private var uPostBlur = 0; private var uPostCrash = 0
    private var uPostBrush = 0; private var uPostRing = 0

    // GPU Meshes & Textures
    private var pineNeedleTexId = 0
    private lateinit var skyMesh: GpuMesh
    private lateinit var terrainMesh: GpuMesh
    private lateinit var waterMesh: GpuMesh
    private lateinit var ringMesh: GpuMesh
    private lateinit var cedarTrunksMesh: GpuInstancedMesh
    private lateinit var buttressRootsMesh: GpuInstancedMesh
    private lateinit var bareLimbsMesh: GpuInstancedMesh
    private lateinit var pineBoughsMesh: GpuInstancedMesh
    private lateinit var fallenLogsMesh: GpuInstancedMesh
    private lateinit var fernsMesh: GpuInstancedMesh
    private lateinit var rocksMesh: GpuInstancedMesh
    private lateinit var vinesMesh: GpuInstancedMesh
    private lateinit var sunRayMesh: GpuInstancedMesh
    private lateinit var pollenMesh: GpuInstancedMesh
    private lateinit var rainMesh: GpuInstancedMesh

    private var fboId = 0; private var fboColorTex = 0; private var fboDepthRbo = 0
    private var quadVao = 0; private var quadVbo = 0
    private var viewportW = 1; private var viewportH = 1
    private var useFbo = false

    private val viewMat = FloatArray(16)
    private val projMat = FloatArray(16)
    private val viewProjMat = FloatArray(16)
    private val ringModels = Array(world.rings.size) { FloatArray(16) }

    private var lastFrameNanos = 0L
    private var physicsAccum = 0f
    private var hudAccum = 0f
    private var crashFlash = 0f
    private var ringFlash = 0f
    private var isNewBestRun = false
    private var finishedRecorded = false
    private var wasKeyboardUsed = false

    @Volatile var pendingStartRace = false
    @Volatile var pendingRestartRing = false
    @Volatile var pendingTogglePause = false
    @Volatile var pendingGoToMenu = false
    @Volatile var keyboardActivityFlag = false

    init {
        val worldUp = Vec3(0f, 1f, 0f)
        world.rings.forEachIndexed { i, ring ->
            val fwd = ring.normal.normalized()
            val right = worldUp.cross(fwd).let { if (it.lengthSq() < 1e-4f) Vec3(1f, 0f, 0f) else it.normalized() }
            val up = fwd.cross(right).normalized()
            val m = ringModels[i]
            m[0] = right.x; m[1] = right.y; m[2] = right.z; m[3] = 0f
            m[4] = up.x;    m[5] = up.y;    m[6] = up.z;    m[7] = 0f
            m[8] = fwd.x;   m[9] = fwd.y;   m[10] = fwd.z;  m[11] = 0f
            m[12] = ring.center.x; m[13] = ring.center.y; m[14] = ring.center.z; m[15] = 1f
        }

        physics.onRingCleared = { _, elapsedMs, isFinish ->
            ringFlash = if (isFinish) 1.0f else 0.72f
            if (isFinish && !finishedRecorded) {
                finishedRecorded = true
                isNewBestRun = onCourseFinished(elapsedMs)
            }
        }
        physics.onCrash = { _, _ -> crashFlash = 1.0f }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.22f, 0.35f, 0.33f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)

        pineNeedleTexId = ProceduralTextures.createPineNeedleSprayTexture()
        compilePrograms()
        buildGpuMeshes()
        buildFullscreenQuad()

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportW, viewportH)
        recreateFbo(viewportW, viewportH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1e9).toFloat()
        lastFrameNanos = now
        val frameDt = rawDt.coerceIn(0f, 0.05f)

        if (pendingStartRace) {
            pendingStartRace = false
            isNewBestRun = false
            finishedRecorded = false
            crashFlash = 0f; ringFlash = 0f
            physics.startNewRace()
        }
        if (pendingRestartRing) {
            pendingRestartRing = false
            crashFlash = 0f
            physics.respawnAtLastRing()
        }
        if (pendingTogglePause) {
            pendingTogglePause = false
            physics.togglePause()
        }
        if (pendingGoToMenu) {
            pendingGoToMenu = false
            physics.goToMenu()
        }
        if (keyboardActivityFlag) {
            wasKeyboardUsed = true
            keyboardActivityFlag = false
        }

        // Smoothly interpolate active Lighting Mood (Morning | Mist | Storm)
        updateMoodBlend(frameDt)

        val input = inputProvider()
        val fixedStep = 1f / 120f
        physicsAccum = (physicsAccum + frameDt).coerceAtMost(0.08f)
        while (physicsAccum >= fixedStep) {
            physics.step(fixedStep, input)
            physicsAccum -= fixedStep
        }

        crashFlash = (crashFlash - frameDt * 1.65f).coerceAtLeast(0f)
        ringFlash = (ringFlash - frameDt * 2.2f).coerceAtLeast(0f)

        onMotorTelemetry(physics.getSmoothedThrottle(), physics.getSpeedMps(), physics.phase == GamePhase.RACING, rainAlpha)

        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val t = physics.worldTimeSec

        val camPos: Vec3
        val camFwd: Vec3
        val camUp: Vec3
        val hFovDeg: Float

        if (physics.phase == GamePhase.MENU) {
            val loopZ = 42f - ((t * 4.8f) % 145f)
            val streamX = world.streamCenterX(loopZ)
            val swayX = sin(t * 0.42f) * 5.2f
            val cy = maxOf(world.waterLevel + 4.4f, world.terrainHeight(streamX + swayX, loopZ) + 4.8f) + sin(t * 0.65f) * 1.1f
            camPos = Vec3(streamX + swayX, cy, loopZ)
            val lookZ = loopZ - 22f
            val lookX = world.streamCenterX(lookZ) + sin(t * 0.42f + 0.6f) * 4.5f
            val lookY = maxOf(world.waterLevel + 3.2f, world.terrainHeight(lookX, lookZ) + 3.6f)
            camFwd = (Vec3(lookX, lookY, lookZ) - camPos).normalized()
            camUp = Vec3(sin(t * 0.42f) * -0.05f, 1f, 0f).normalized()
            hFovDeg = 96f
        } else {
            val shakeAmt = physics.cameraShake * 0.045f
            val sx = (sin(t * 67f) + cos(t * 113f)) * 0.5f * shakeAmt
            val sy = (cos(t * 83f) - sin(t * 127f)) * 0.5f * shakeAmt
            val sz = sin(t * 97f) * 0.5f * shakeAmt
            camPos = physics.position + Vec3(sx, sy, sz)

            val camQuat = physics.getCameraOrientation()
            camFwd = camQuat.rotate(Vec3(0f, 0f, -1f))
            camUp = camQuat.rotate(Vec3(0f, 1f, 0f))
            hFovDeg = physics.getEffectiveHorizontalFovDeg()
        }

        val halfH = tan(Math.toRadians((hFovDeg * 0.5).toDouble()))
        val vFovDeg = Math.toDegrees(2.0 * atan(halfH / aspect.coerceAtLeast(0.5f))).toFloat().coerceIn(48f, 118f)
        Matrix.perspectiveM(projMat, 0, vFovDeg, aspect, 0.25f, 360f)
        Matrix.setLookAtM(
            viewMat, 0,
            camPos.x, camPos.y, camPos.z,
            camPos.x + camFwd.x, camPos.y + camFwd.y, camPos.z + camFwd.z,
            camUp.x, camUp.y, camUp.z
        )
        Matrix.multiplyMM(viewProjMat, 0, projMat, 0, viewMat, 0)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, if (useFbo) fboId else 0)
        GLES30.glViewport(0, 0, viewportW, viewportH)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        renderScene(camPos, t)

        if (useFbo) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, viewportW, viewportH)
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glUseProgram(progPost)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTex)
            GLES30.glUniform1i(uPostSceneTex, 0)

            val speedMps = if (physics.phase == GamePhase.RACING) physics.getSpeedMps() else 0f
            val blurAmt = ((speedMps - 13f) / 22f).coerceIn(0f, 1f) + (if (physics.phase == GamePhase.CRASHED) 0.45f else 0f)
            GLES30.glUniform1f(uPostBlur, blurAmt.coerceIn(0f, 1.0f))
            GLES30.glUniform1f(uPostCrash, crashFlash)
            GLES30.glUniform1f(uPostBrush, (physics.brushFlashTimerSec / 0.28f).coerceIn(0f, 1f))
            GLES30.glUniform1f(uPostRing, ringFlash)

            GLES30.glBindVertexArray(quadVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
            GLES30.glBindVertexArray(0)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        }

        hudAccum += frameDt
        if (hudAccum >= 0.016f) {
            hudAccum = 0f
            emitHudState(camPos, input)
        }
    }

    private fun updateMoodBlend(dt: Float) {
        val k = 1f - exp(-2.6f * dt)
        val tFogR: Float; val tFogG: Float; val tFogB: Float
        val tSFogR: Float; val tSFogG: Float; val tSFogB: Float
        val tDens: Float
        val tSunR: Float; val tSunG: Float; val tSunB: Float
        val tAmbR: Float; val tAmbG: Float; val tAmbB: Float
        val tZenR: Float; val tZenG: Float; val tZenB: Float
        val tHorR: Float; val tHorG: Float; val tHorB: Float
        val tWet: Float; val tRayR: Float; val tRayG: Float; val tRayB: Float; val tRayI: Float
        val tWind: Float; val tRain: Float

        when (lightingMood) {
            LightingMood.MORNING -> {
                tFogR = 0.30f; tFogG = 0.41f; tFogB = 0.31f
                tSFogR = 0.96f; tSFogG = 0.88f; tSFogB = 0.60f
                tDens = 0.0086f
                tSunR = 1.0f; tSunG = 0.90f; tSunB = 0.62f
                tAmbR = 0.16f; tAmbG = 0.24f; tAmbB = 0.16f
                tZenR = 0.40f; tZenG = 0.64f; tZenB = 0.66f
                tHorR = 0.72f; tHorG = 0.78f; tHorB = 0.56f
                tWet = 0.16f; tRayR = 1.0f; tRayG = 0.90f; tRayB = 0.62f; tRayI = 1.05f
                tWind = 0.85f; tRain = 0f
            }
            LightingMood.MIST -> {
                tFogR = 0.22f; tFogG = 0.35f; tFogB = 0.34f
                tSFogR = 0.84f; tSFogG = 0.94f; tSFogB = 0.86f
                tDens = 0.0124f
                tSunR = 0.94f; tSunG = 0.98f; tSunB = 0.88f
                tAmbR = 0.13f; tAmbG = 0.22f; tAmbB = 0.20f
                tZenR = 0.56f; tZenG = 0.73f; tZenB = 0.72f
                tHorR = 0.30f; tHorG = 0.45f; tHorB = 0.43f
                tWet = 0.34f; tRayR = 0.86f; tRayG = 0.98f; tRayB = 0.90f; tRayI = 1.32f
                tWind = 1.15f; tRain = 0f
            }
            LightingMood.STORM -> {
                tFogR = 0.10f; tFogG = 0.16f; tFogB = 0.20f
                tSFogR = 0.30f; tSFogG = 0.40f; tSFogB = 0.46f
                tDens = 0.0138f
                tSunR = 0.54f; tSunG = 0.66f; tSunB = 0.78f
                tAmbR = 0.08f; tAmbG = 0.14f; tAmbB = 0.17f
                tZenR = 0.14f; tZenG = 0.22f; tZenB = 0.29f
                tHorR = 0.12f; tHorG = 0.19f; tHorB = 0.24f
                tWet = 0.95f; tRayR = 0.56f; tRayG = 0.72f; tRayB = 0.86f; tRayI = 0.45f
                tWind = 2.45f; tRain = 1.0f
            }
        }

        fogR += (tFogR - fogR) * k; fogG += (tFogG - fogG) * k; fogB += (tFogB - fogB) * k
        sunFogR += (tSFogR - sunFogR) * k; sunFogG += (tSFogG - sunFogG) * k; sunFogB += (tSFogB - sunFogB) * k
        fogDensity += (tDens - fogDensity) * k
        sunR += (tSunR - sunR) * k; sunG += (tSunG - sunG) * k; sunB += (tSunB - sunB) * k
        ambR += (tAmbR - ambR) * k; ambG += (tAmbG - ambG) * k; ambB += (tAmbB - ambB) * k
        skyZenR += (tZenR - skyZenR) * k; skyZenG += (tZenG - skyZenG) * k; skyZenB += (tZenB - skyZenB) * k
        skyHorR += (tHorR - skyHorR) * k; skyHorG += (tHorG - skyHorG) * k; skyHorB += (tHorB - skyHorB) * k
        wetnessBoost += (tWet - wetnessBoost) * k
        rayR += (tRayR - rayR) * k; rayG += (tRayG - rayG) * k; rayB += (tRayB - rayB) * k
        rayIntensity += (tRayI - rayIntensity) * k
        windMult += (tWind - windMult) * k
        rainAlpha += (tRain - rainAlpha) * k

        // Subtle distant lightning flicker in Storm mood
        if (lightingMood == LightingMood.STORM) {
            lightningTimer -= dt
            if (lightningTimer <= 0f) {
                lightningPulse = 0.55f
                lightningTimer = 4.5f + (kotlin.math.abs(sin(physics.worldTimeSec * 3.1f)) * 6.0f)
            }
        }
        lightningPulse = (lightningPulse - dt * 2.4f).coerceAtLeast(0f)
    }

    private fun renderScene(camPos: Vec3, t: Float) {
        val sun = world.sunDirection

        // 1. Sky Dome
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(progSky)
        GLES30.glUniformMatrix4fv(uSkyViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniform3f(uSkyCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(uSkySunDir, sun.x, sun.y, sun.z)
        GLES30.glUniform3f(uSkyZenith, skyZenR, skyZenG, skyZenB)
        GLES30.glUniform3f(uSkyHorizon, skyHorR, skyHorG, skyHorB)
        GLES30.glUniform3f(uSkySunColor, sunR, sunG, sunB)
        GLES30.glUniform1f(uSkyLightning, lightningPulse)
        drawMesh(skyMesh)
        GLES30.glDepthMask(true)

        // 2. Terrain
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUseProgram(progTerrain)
        GLES30.glUniformMatrix4fv(uTerViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniform3f(uTerCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(uTerSunDir, sun.x, sun.y, sun.z)
        GLES30.glUniform3f(uTerFogCol, fogR, fogG, fogB)
        GLES30.glUniform3f(uTerSunFogCol, sunFogR, sunFogG, sunFogB)
        GLES30.glUniform1f(uTerFogDens, fogDensity)
        GLES30.glUniform3f(uTerSunCol, sunR + lightningPulse * 0.4f, sunG + lightningPulse * 0.4f, sunB + lightningPulse * 0.5f)
        GLES30.glUniform3f(uTerAmbTint, ambR, ambG, ambB)
        GLES30.glUniform1f(uTerWetness, wetnessBoost)
        GLES30.glUniform1f(uTerTime, t)
        drawMesh(terrainMesh)

        // 3. Instanced Old-Growth Cedar Trunks, Buttresses, Bare Limbs, Logs, Boulders & Feathery Pine Boughs
        GLES30.glUseProgram(progInstanced)
        GLES30.glUniformMatrix4fv(uInstViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniform3f(uInstCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(uInstSunDir, sun.x, sun.y, sun.z)
        GLES30.glUniform3f(uInstFogCol, fogR, fogG, fogB)
        GLES30.glUniform3f(uInstSunFogCol, sunFogR, sunFogG, sunFogB)
        GLES30.glUniform1f(uInstFogDens, fogDensity)
        GLES30.glUniform3f(uInstSunCol, sunR + lightningPulse * 0.45f, sunG + lightningPulse * 0.45f, sunB + lightningPulse * 0.55f)
        GLES30.glUniform3f(uInstAmbTint, ambR, ambG, ambB)
        GLES30.glUniform1f(uInstWetness, wetnessBoost)
        GLES30.glUniform1f(uInstTime, t)

        // Bind pine needle spray texture on unit 0
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pineNeedleTexId)
        GLES30.glUniform1i(uInstFoliageTex, 0)

        // Bark trunks, buttress roots, crooked bare dead lower limbs, and fallen mossy logs
        GLES30.glUniform1i(uInstSwayMode, 0)
        GLES30.glUniform1f(uInstSwayAmount, 0f)
        GLES30.glUniform1i(uInstMatMode, 0)
        drawInstanced(cedarTrunksMesh)
        drawInstanced(buttressRootsMesh)
        drawInstanced(bareLimbsMesh)
        drawInstanced(fallenLogsMesh)

        // Velvety mossy boulders
        GLES30.glUniform1i(uInstMatMode, 3)
        drawInstanced(rocksMesh)

        // Alpha-cutout feathery layered PINE/CEDAR NEEDLE BOUGHS (double-sided!)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUniform1i(uInstSwayMode, 1)
        GLES30.glUniform1f(uInstSwayAmount, 0.14f * windMult)
        GLES30.glUniform1i(uInstMatMode, 2)
        drawInstanced(pineBoughsMesh)

        // Dense undergrowth ferns & hanging moss vines
        GLES30.glUniform1i(uInstMatMode, 1)
        GLES30.glUniform1f(uInstSwayAmount, 0.22f * windMult)
        drawInstanced(fernsMesh)

        GLES30.glUniform1i(uInstSwayMode, 2)
        GLES30.glUniform1f(uInstSwayAmount, 0.36f * windMult)
        drawInstanced(vinesMesh)

        // 4. Checkpoint Rings
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(progRing)
        GLES30.glUniformMatrix4fv(uRingViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniform3f(uRingCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform1f(uRingTime, t)

        val currentIdx = physics.currentRingIndex
        for (i in world.rings.indices) {
            GLES30.glUniformMatrix4fv(uRingModel, 1, false, ringModels[i], 0)
            when {
                i < currentIdx -> { GLES30.glUniform3f(uRingColor, 0.18f, 0.92f, 0.54f); GLES30.glUniform1f(uRingActive, 0.30f) }
                i == currentIdx -> { GLES30.glUniform3f(uRingColor, 1.0f, 0.72f, 0.14f); GLES30.glUniform1f(uRingActive, 1.0f) }
                i == currentIdx + 1 -> { GLES30.glUniform3f(uRingColor, 0.92f, 0.85f, 0.48f); GLES30.glUniform1f(uRingActive, 0.52f) }
                else -> { GLES30.glUniform3f(uRingColor, 0.38f, 0.76f, 0.80f); GLES30.glUniform1f(uRingActive, 0.28f) }
            }
            drawMesh(ringMesh)
        }

        // 5. Shallow Stream Water
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(progWater)
        GLES30.glUniformMatrix4fv(uWatViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniform3f(uWatCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(uWatSunDir, sun.x, sun.y, sun.z)
        GLES30.glUniform3f(uWatFogCol, fogR, fogG, fogB)
        GLES30.glUniform3f(uWatSunFogCol, sunFogR, sunFogG, sunFogB)
        GLES30.glUniform1f(uWatFogDens, fogDensity)
        GLES30.glUniform3f(uWatSunCol, sunR, sunG, sunB)
        GLES30.glUniform3f(uWatSkyZen, skyZenR, skyZenG, skyZenB)
        GLES30.glUniform1f(uWatTime, t)
        drawMesh(waterMesh)

        // 6. Falling Rain Streaks (Storm mood!)
        if (rainAlpha > 0.02f) {
            GLES30.glUseProgram(progRain)
            GLES30.glUniformMatrix4fv(uRainViewProj, 1, false, viewProjMat, 0)
            GLES30.glUniform3f(uRainCamPos, camPos.x, camPos.y, camPos.z)
            GLES30.glUniform1f(uRainTime, t)
            GLES30.glUniform1f(uRainAlpha, rainAlpha)
            drawInstanced(rainMesh)
        }

        // 7. Additive Crepuscular Sun Rays & Mist Motes
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        GLES30.glUseProgram(progRay)
        GLES30.glUniformMatrix4fv(uRayViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniform3f(uRayCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(uRayTint, rayR, rayG, rayB)
        GLES30.glUniform1f(uRayIntensity, rayIntensity)
        GLES30.glUniform1f(uRayTime, t)
        drawInstanced(sunRayMesh)

        GLES30.glUseProgram(progPollen)
        GLES30.glUniformMatrix4fv(uPollenViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniform1f(uPollenTime, t)
        drawInstanced(pollenMesh)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun emitHudState(camPos: Vec3, input: ControlInput) {
        val targetRingIdx = physics.currentRingIndex.coerceIn(0, world.rings.lastIndex)
        val ring = world.rings[targetRingIdx]
        val dist = (ring.center - camPos).length()

        val p = floatArrayOf(ring.center.x, ring.center.y, ring.center.z, 1f)
        val clip = FloatArray(4)
        Matrix.multiplyMV(clip, 0, viewProjMat, 0, p, 0)

        val isBehind = clip[3] <= 0.05f
        val ndcX = if (isBehind) -clip[0] / maxOf(0.05f, kotlin.math.abs(clip[3])) else clip[0] / clip[3]
        val ndcY = if (isBehind) -clip[1] / maxOf(0.05f, kotlin.math.abs(clip[3])) else clip[1] / clip[3]

        val inView = !isBehind && ndcX in -0.88f..0.88f && ndcY in -0.80f..0.80f
        val screenX = (ndcX * 0.5f + 0.5f).coerceIn(0.08f, 0.92f)
        val screenY = (0.5f - ndcY * 0.5f).coerceIn(0.14f, 0.72f)
        val arrowAngle = Math.toDegrees(atan2((screenY - 0.5f).toDouble(), (screenX - 0.5f).toDouble())).toFloat() + 90f

        val snap = keySnapshotProvider()
        onHudUpdate(
            HudState(
                phase = physics.phase,
                speedKmh = physics.getSpeedKmh(),
                heightMeters = physics.getHeightAboveGround(),
                throttlePct = (physics.getSmoothedThrottle() * 100f).coerceIn(0f, 100f),
                elapsedMs = physics.elapsedMs,
                bestTimeMs = bestTimeProvider(),
                isNewBest = isNewBestRun,
                currentRingIndex = physics.currentRingIndex,
                totalRings = world.rings.size,
                nextRingDistance = dist,
                arrowScreenX = screenX,
                arrowScreenY = screenY,
                arrowAngleDeg = arrowAngle,
                isRingInView = inView,
                horizonRollDeg = physics.getHorizonRollDeg(),
                horizonPitchOffset = physics.getHorizonPitchNorm(),
                crashReason = physics.crashReason,
                crashRespawnProgress = (physics.crashTimerSec / physics.autoRespawnDelaySec).coerceIn(0f, 1f),
                lastRingSplitFlash = physics.lastSplitFlash,
                splitFlashSeq = physics.splitFlashSeq,
                ringSplitMs = physics.ringSplits.toList(),
                crashesCount = physics.crashesCount,
                throttleStick = input.throttle,
                yawStick = input.yaw,
                pitchStick = input.pitch,
                rollStick = input.roll,
                usingKeyboard = wasKeyboardUsed,
                rateProfile = physics.rateProfileName,
                cameraTiltDeg = physics.cameraTiltDeg,
                turboActive = snap.turbo,
                keyW = snap.w, keyS = snap.s, keyA = snap.a, keyD = snap.d,
                keyUp = snap.up, keyDown = snap.down, keyLeft = snap.left, keyRight = snap.right,
                flightMode = physics.flightMode,
                hoverAssist = physics.hoverAssist,
                lightingMood = lightingMood,
                brushActive = physics.brushFlashTimerSec > 0.01f
            )
        )
    }

    private fun compilePrograms() {
        progSky = linkProgram(Shaders.SKY_VERT, Shaders.SKY_FRAG)
        uSkyViewProj = GLES30.glGetUniformLocation(progSky, "uViewProj")
        uSkyCamPos = GLES30.glGetUniformLocation(progSky, "uCamPos")
        uSkySunDir = GLES30.glGetUniformLocation(progSky, "uSunDir")
        uSkyZenith = GLES30.glGetUniformLocation(progSky, "uSkyZenith")
        uSkyHorizon = GLES30.glGetUniformLocation(progSky, "uSkyHorizon")
        uSkySunColor = GLES30.glGetUniformLocation(progSky, "uSunColor")
        uSkyLightning = GLES30.glGetUniformLocation(progSky, "uLightning")

        progTerrain = linkProgram(Shaders.TERRAIN_VERT, Shaders.TERRAIN_FRAG)
        uTerViewProj = GLES30.glGetUniformLocation(progTerrain, "uViewProj")
        uTerCamPos = GLES30.glGetUniformLocation(progTerrain, "uCamPos")
        uTerSunDir = GLES30.glGetUniformLocation(progTerrain, "uSunDir")
        uTerTime = GLES30.glGetUniformLocation(progTerrain, "uTime")
        uTerFogCol = GLES30.glGetUniformLocation(progTerrain, "uFogColor")
        uTerSunFogCol = GLES30.glGetUniformLocation(progTerrain, "uSunFogColor")
        uTerFogDens = GLES30.glGetUniformLocation(progTerrain, "uFogDensity")
        uTerSunCol = GLES30.glGetUniformLocation(progTerrain, "uSunColor")
        uTerAmbTint = GLES30.glGetUniformLocation(progTerrain, "uAmbientTint")
        uTerWetness = GLES30.glGetUniformLocation(progTerrain, "uWetnessBoost")

        progWater = linkProgram(Shaders.WATER_VERT, Shaders.WATER_FRAG)
        uWatViewProj = GLES30.glGetUniformLocation(progWater, "uViewProj")
        uWatCamPos = GLES30.glGetUniformLocation(progWater, "uCamPos")
        uWatSunDir = GLES30.glGetUniformLocation(progWater, "uSunDir")
        uWatTime = GLES30.glGetUniformLocation(progWater, "uTime")
        uWatFogCol = GLES30.glGetUniformLocation(progWater, "uFogColor")
        uWatSunFogCol = GLES30.glGetUniformLocation(progWater, "uSunFogColor")
        uWatFogDens = GLES30.glGetUniformLocation(progWater, "uFogDensity")
        uWatSunCol = GLES30.glGetUniformLocation(progWater, "uSunColor")
        uWatSkyZen = GLES30.glGetUniformLocation(progWater, "uSkyZenith")

        progInstanced = linkProgram(Shaders.INSTANCED_VERT, Shaders.INSTANCED_FRAG)
        uInstViewProj = GLES30.glGetUniformLocation(progInstanced, "uViewProj")
        uInstCamPos = GLES30.glGetUniformLocation(progInstanced, "uCamPos")
        uInstSunDir = GLES30.glGetUniformLocation(progInstanced, "uSunDir")
        uInstTime = GLES30.glGetUniformLocation(progInstanced, "uTime")
        uInstSwayAmount = GLES30.glGetUniformLocation(progInstanced, "uSwayAmount")
        uInstSwayMode = GLES30.glGetUniformLocation(progInstanced, "uSwayMode")
        uInstMatMode = GLES30.glGetUniformLocation(progInstanced, "uMaterialMode")
        uInstFogCol = GLES30.glGetUniformLocation(progInstanced, "uFogColor")
        uInstSunFogCol = GLES30.glGetUniformLocation(progInstanced, "uSunFogColor")
        uInstFogDens = GLES30.glGetUniformLocation(progInstanced, "uFogDensity")
        uInstSunCol = GLES30.glGetUniformLocation(progInstanced, "uSunColor")
        uInstAmbTint = GLES30.glGetUniformLocation(progInstanced, "uAmbientTint")
        uInstWetness = GLES30.glGetUniformLocation(progInstanced, "uWetnessBoost")
        uInstFoliageTex = GLES30.glGetUniformLocation(progInstanced, "uFoliageTex")

        progRing = linkProgram(Shaders.RING_VERT, Shaders.RING_FRAG)
        uRingModel = GLES30.glGetUniformLocation(progRing, "uModel")
        uRingViewProj = GLES30.glGetUniformLocation(progRing, "uViewProj")
        uRingCamPos = GLES30.glGetUniformLocation(progRing, "uCamPos")
        uRingColor = GLES30.glGetUniformLocation(progRing, "uRingColor")
        uRingTime = GLES30.glGetUniformLocation(progRing, "uTime")
        uRingActive = GLES30.glGetUniformLocation(progRing, "uActive")

        progRay = linkProgram(Shaders.RAY_VERT, Shaders.RAY_FRAG)
        uRayViewProj = GLES30.glGetUniformLocation(progRay, "uViewProj")
        uRayCamPos = GLES30.glGetUniformLocation(progRay, "uCamPos")
        uRayTint = GLES30.glGetUniformLocation(progRay, "uRayTint")
        uRayIntensity = GLES30.glGetUniformLocation(progRay, "uRayIntensity")
        uRayTime = GLES30.glGetUniformLocation(progRay, "uTime")

        progPollen = linkProgram(Shaders.POLLEN_VERT, Shaders.POLLEN_FRAG)
        uPollenViewProj = GLES30.glGetUniformLocation(progPollen, "uViewProj")
        uPollenTime = GLES30.glGetUniformLocation(progPollen, "uTime")

        progRain = linkProgram(Shaders.RAIN_VERT, Shaders.RAIN_FRAG)
        uRainViewProj = GLES30.glGetUniformLocation(progRain, "uViewProj")
        uRainCamPos = GLES30.glGetUniformLocation(progRain, "uCamPos")
        uRainTime = GLES30.glGetUniformLocation(progRain, "uTime")
        uRainAlpha = GLES30.glGetUniformLocation(progRain, "uRainAlpha")

        progPost = linkProgram(Shaders.POST_VERT, Shaders.POST_FRAG)
        uPostSceneTex = GLES30.glGetUniformLocation(progPost, "uSceneTex")
        uPostBlur = GLES30.glGetUniformLocation(progPost, "uBlurAmount")
        uPostCrash = GLES30.glGetUniformLocation(progPost, "uCrashFlash")
        uPostBrush = GLES30.glGetUniformLocation(progPost, "uBrushFlash")
        uPostRing = GLES30.glGetUniformLocation(progPost, "uRingFlash")
    }

    private fun buildGpuMeshes() {
        skyMesh = uploadMesh(GeometryBuilders.buildSkyDome())
        terrainMesh = uploadMesh(GeometryBuilders.buildTerrain(world))
        waterMesh = uploadMesh(GeometryBuilders.buildStreamRibbon(world))
        ringMesh = uploadMesh(GeometryBuilders.buildTorus(majorR = 4.9f, minorR = 0.36f))

        val cedarTrunkGeo = GeometryBuilders.buildTaperedTrunk(topRadius = 0.36f, bottomRadius = 1.0f, flareAmount = 0.72f, fluteFrequency = 6f, fluteDepth = 0.12f)
        val buttressGeo = GeometryBuilders.buildFallenLog(radialSegs = 6, lengthSegs = 4)
        val bareLimbGeo = GeometryBuilders.buildBranchBough(radialSegs = 6, lengthSegs = 6)
        val pineBoughGeo = GeometryBuilders.buildPineBoughTier(fronds = 7)
        val fallenLogGeo = GeometryBuilders.buildFallenLog()
        val fernGeo = GeometryBuilders.buildFernRosette()
        val rockGeo = GeometryBuilders.buildRock()
        val vineGeo = GeometryBuilders.buildHangingVine()
        val rayGeo = GeometryBuilders.buildSunRayShaft()
        val pollenGeo = GeometryBuilders.buildOctahedron()
        val rainGeo = GeometryBuilders.buildRainStreak()

        cedarTrunksMesh = uploadInstancedMesh(cedarTrunkGeo, world.cedarTrunks)
        buttressRootsMesh = uploadInstancedMesh(buttressGeo, world.heroButtressRoots)
        bareLimbsMesh = uploadInstancedMesh(bareLimbGeo, world.bareLimbs)
        pineBoughsMesh = uploadInstancedMesh(pineBoughGeo, world.pineBoughs)
        fallenLogsMesh = uploadInstancedMesh(fallenLogGeo, world.fallenLogs)
        fernsMesh = uploadInstancedMesh(fernGeo, world.ferns)
        rocksMesh = uploadInstancedMesh(rockGeo, world.rocks)
        vinesMesh = uploadInstancedMesh(vineGeo, world.vines)
        sunRayMesh = uploadInstancedMesh(rayGeo, world.sunRays)
        pollenMesh = uploadInstancedMesh(pollenGeo, world.pollenMotes)
        rainMesh = uploadInstancedMesh(rainGeo, world.rainStreaks)
    }

    private fun buildFullscreenQuad() {
        val verts = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val vaos = IntArray(1); GLES30.glGenVertexArrays(1, vaos, 0)
        val vbos = IntArray(1); GLES30.glGenBuffers(1, vbos, 0)
        quadVao = vaos[0]; quadVbo = vbos[0]
        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, createFloatBuffer(verts), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun recreateFbo(w: Int, h: Int) {
        if (fboId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
            GLES30.glDeleteTextures(1, intArrayOf(fboColorTex), 0)
            GLES30.glDeleteRenderbuffers(1, intArrayOf(fboDepthRbo), 0)
        }
        val fbos = IntArray(1); GLES30.glGenFramebuffers(1, fbos, 0); fboId = fbos[0]
        val texs = IntArray(1); GLES30.glGenTextures(1, texs, 0); fboColorTex = texs[0]
        val rbos = IntArray(1); GLES30.glGenRenderbuffers(1, rbos, 0); fboDepthRbo = rbos[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, fboDepthRbo)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, w, h)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, fboColorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, fboDepthRbo)

        useFbo = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        if (!useFbo) Log.w(tag, "FBO incomplete, direct rendering enabled")
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun uploadMesh(mesh: MeshData): GpuMesh {
        val vaos = IntArray(1); GLES30.glGenVertexArrays(1, vaos, 0)
        val bufs = IntArray(2); GLES30.glGenBuffers(2, bufs, 0)
        val vao = vaos[0]; val vbo = bufs[0]; val ibo = bufs[1]
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.vertices.size * 4, createFloatBuffer(mesh.vertices), GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.indices.size * 2, createShortBuffer(mesh.indices), GLES30.GL_STATIC_DRAW)
        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glBindVertexArray(0)
        return GpuMesh(vao, vbo, ibo, mesh.indices.size)
    }

    private fun uploadInstancedMesh(mesh: MeshData, instances: InstanceBufferData): GpuInstancedMesh {
        val vaos = IntArray(1); GLES30.glGenVertexArrays(1, vaos, 0)
        val bufs = IntArray(3); GLES30.glGenBuffers(3, bufs, 0)
        val vao = vaos[0]; val vbo = bufs[0]; val ibo = bufs[1]; val instVbo = bufs[2]
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.vertices.size * 4, createFloatBuffer(mesh.vertices), GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.indices.size * 2, createShortBuffer(mesh.indices), GLES30.GL_STATIC_DRAW)
        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, instances.floats.size * 4, createFloatBuffer(instances.floats), GLES30.GL_STATIC_DRAW)
        val instStride = 20 * 4
        for (col in 0..3) {
            val loc = 3 + col
            GLES30.glEnableVertexAttribArray(loc)
            GLES30.glVertexAttribPointer(loc, 4, GLES30.GL_FLOAT, false, instStride, col * 16)
            GLES30.glVertexAttribDivisor(loc, 1)
        }
        GLES30.glEnableVertexAttribArray(7)
        GLES30.glVertexAttribPointer(7, 4, GLES30.GL_FLOAT, false, instStride, 64)
        GLES30.glVertexAttribDivisor(7, 1)
        GLES30.glBindVertexArray(0)
        return GpuInstancedMesh(vao, vbo, ibo, instVbo, mesh.indices.size, instances.count)
    }

    private fun drawMesh(m: GpuMesh) {
        GLES30.glBindVertexArray(m.vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, m.indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    private fun drawInstanced(m: GpuInstancedMesh) {
        if (m.instanceCount <= 0) return
        GLES30.glBindVertexArray(m.vao)
        GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES, m.indexCount, GLES30.GL_UNSIGNED_SHORT, 0, m.instanceCount)
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES30.glCreateShader(type)
        GLES30.glShaderSource(id, src)
        GLES30.glCompileShader(id)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(id, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(tag, "Shader compile error: ${GLES30.glGetShaderInfoLog(id)}")
        return id
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(tag, "Program link error: ${GLES30.glGetProgramInfoLog(prog)}")
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun createFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data); position(0) }

    private fun createShortBuffer(data: ShortArray): ShortBuffer =
        ByteBuffer.allocateDirect(data.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(data); position(0) }
}
