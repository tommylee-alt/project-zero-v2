package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.data.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Unreal-inspired native OpenGL ES 2.0 real-time renderer:
 * - Multi-pass offscreen FBO pipeline: HDR scene -> bright-pass -> separable Gaussian
 *   bloom (dual-pass on Ultra) -> ACES filmic composite + vignette + chromatic aberration.
 * - Paired Sobel normal maps + 3-zone procedural IBL + wet-floor clearcoat + contact AO.
 * - Soft directional ground shadows stretched away from the sun vector.
 * - Animated FBM volumetric sky clouds, crescent planet, god-ray light shafts,
 *   horizon mega-architecture, and drifting 3D biome weather motes.
 * - Additive multi-layer glowing combat VFX, camera-facing billboard halos, and
 *   high-detail compound weapon viewmodel with holographic optic & starburst muzzle flash.
 */
class GameRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {
    private lateinit var litProg: ShaderLibrary.LitProgram
    private lateinit var skyProg: ShaderLibrary.SkyProgram
    private lateinit var unlitProg: ShaderLibrary.UnlitProgram
    private lateinit var radialProg: ShaderLibrary.RadialProgram
    private lateinit var brightProg: ShaderLibrary.BrightProgram
    private lateinit var blurProg: ShaderLibrary.BlurProgram
    private lateinit var compositeProg: ShaderLibrary.CompositeProgram
    private val textures = ProceduralTextures()

    private lateinit var boxMesh: Mesh
    private lateinit var wedgeMesh: Mesh
    private lateinit var planeMesh: Mesh
    private lateinit var cylinderMesh: Mesh
    private lateinit var sphereMesh: Mesh
    private lateinit var torusMesh: Mesh
    private lateinit var flatQuad: Mesh
    private lateinit var billboardQuad: Mesh
    private lateinit var fsQuadBuf: FloatBuffer

    // Offscreen HDR + Bloom FBOs
    private var sceneFbo = 0
    private var sceneTex = 0
    private var sceneDepthRb = 0
    private var bloomFboA = 0
    private var bloomTexA = 0
    private var bloomFboB = 0
    private var bloomTexB = 0
    private var fboW = 0
    private var fboH = 0
    private var bloomW = 0
    private var bloomH = 0
    private var fboReady = false
    private var fboDisabled = false
    private var lastBloomScale = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val lineBuf: FloatBuffer = ByteBuffer.allocateDirect(6 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    // Pre-seeded deterministic 3D ambient weather particles (zero GC allocations per frame)
    private val weatherCount = 64
    private val weatherX = FloatArray(weatherCount)
    private val weatherY = FloatArray(weatherCount)
    private val weatherZ = FloatArray(weatherCount)
    private val weatherSpd = FloatArray(weatherCount)
    private val weatherPhase = FloatArray(weatherCount)

    // Pre-seeded horizon vista mega-towers for sprawling cinematic scale
    private data class VistaTower(val x: Float, val z: Float, val w: Float, val h: Float, val d: Float, val hasBeacon: Boolean)
    private val vistaTowers = listOf(
        VistaTower(-62f, -74f, 18f, 44f, 18f, true),
        VistaTower(-36f, -84f, 14f, 58f, 14f, true),
        VistaTower(0f, -94f, 28f, 68f, 22f, true),
        VistaTower(38f, -82f, 16f, 52f, 16f, true),
        VistaTower(66f, -72f, 22f, 38f, 18f, false),
        VistaTower(-80f, -24f, 18f, 46f, 22f, false),
        VistaTower(82f, -20f, 18f, 50f, 20f, true),
        VistaTower(-74f, 48f, 20f, 36f, 18f, false),
        VistaTower(76f, 52f, 20f, 42f, 20f, true),
        VistaTower(0f, 88f, 30f, 34f, 16f, false),
    )

    private var width = 1280
    private var height = 720
    private var lastFrameNs = System.nanoTime()

    private var camX = 0f; private var camY = 1.72f; private var camZ = 0f
    private var camFwdX = 0f; private var camFwdZ = -1f
    private var culledThisFrame = 0
    private var usePostProcess = false

    init {
        val r = Random(2077)
        for (i in 0 until weatherCount) {
            weatherX[i] = (r.nextFloat() - 0.5f) * 64f
            weatherY[i] = r.nextFloat() * 14f + 0.5f
            weatherZ[i] = (r.nextFloat() - 0.5f) * 64f
            weatherSpd[i] = 0.6f + r.nextFloat() * 1.8f
            weatherPhase[i] = r.nextFloat() * 6.283f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        litProg = ShaderLibrary.createLitProgram()
        skyProg = ShaderLibrary.createSkyProgram()
        unlitProg = ShaderLibrary.createUnlitProgram()
        radialProg = ShaderLibrary.createRadialProgram()
        brightProg = ShaderLibrary.createBrightProgram()
        blurProg = ShaderLibrary.createBlurProgram()
        compositeProg = ShaderLibrary.createCompositeProgram()

        textures.ensureQuality(engine.settings.textureQuality)

        // Higher-tessellation smooth geometry for clean silhouette highlights
        boxMesh = MeshBuilder.createUnitBox()
        wedgeMesh = MeshBuilder.createWedge()
        planeMesh = MeshBuilder.createGroundPlane(2f)
        cylinderMesh = MeshBuilder.createCylinder(20)
        sphereMesh = MeshBuilder.createSphere(12, 18)
        torusMesh = MeshBuilder.createTorusRing(36, 0.088f)
        flatQuad = MeshBuilder.createFlatQuad()
        billboardQuad = MeshBuilder.createBillboardQuad()
        fsQuadBuf = MeshBuilder.createFullscreenQuadBuffer()

        releaseFbos()
        fboDisabled = false
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        this.width = width.coerceAtLeast(1)
        this.height = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, this.width, this.height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val cap = engine.settings.fpsCap.targetFps
        if (cap > 0) {
            val targetNs = 1_000_000_000L / cap
            val elapsed = System.nanoTime() - lastFrameNs
            if (elapsed < targetNs) {
                val sleepMs = (targetNs - elapsed) / 1_000_000L
                if (sleepMs > 1L) runCatching { Thread.sleep(sleepMs) }
            }
        }
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        textures.ensureQuality(engine.settings.textureQuality)
        engine.step(dt)
        culledThisFrame = 0

        val preset = engine.settings.graphicsPreset
        val adaptive = if (engine.settings.adaptiveResolution) engine.adaptiveScaleFactor else 1.0f
        val resScale = (engine.settings.resolutionScale * adaptive).coerceIn(0.50f, 1.0f)
        val wantPost = !fboDisabled && preset != GraphicsPreset.LOW
        if (wantPost) {
            val div = if (preset == GraphicsPreset.MEDIUM) 4 else 2
            val quantW = if (resScale >= 0.99f) width else ((width * resScale).toInt() / 16 * 16).coerceAtLeast(1).coerceAtMost(width)
            val quantH = if (resScale >= 0.99f) height else ((height * resScale).toInt() / 16 * 16).coerceAtLeast(1).coerceAtMost(height)
            ensureFbos(quantW, quantH, div)
            usePostProcess = fboReady
        } else {
            usePostProcess = false
        }

        val renderW: Int
        val renderH: Int
        if (usePostProcess) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneFbo)
            renderW = fboW
            renderH = fboH
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            renderW = width
            renderH = height
        }

        GLES20.glViewport(0, 0, renderW, renderH)
        val map = engine.currentMap.mapId
        GLES20.glClearColor(map.fogColorRgb.first, map.fogColorRgb.second, map.fogColorRgb.third, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = width.toFloat() / height.toFloat()
        when (engine.renderMode) {
            RenderMode.MENU_CINEMATIC -> renderMenuCinematic(aspect)
            RenderMode.HERO_PREVIEW -> renderHeroPreview(aspect)
            RenderMode.WEAPON_PREVIEW -> renderWeaponPreview(aspect)
            RenderMode.GAMEPLAY -> renderGameplay(aspect)
        }
        engine.lastCulledCount = culledThisFrame

        if (usePostProcess) {
            runPostProcessPass(preset)
        }
    }

    private fun runPostProcessPass(preset: GraphicsPreset) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        // 1. Bright-pass extract into Bloom FBO A
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboA)
        GLES20.glViewport(0, 0, bloomW, bloomH)
        GLES20.glUseProgram(brightProg.id)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneTex)
        GLES20.glUniform1i(brightProg.uTex, 0)
        val threshold = when (preset) {
            GraphicsPreset.ULTRA -> 0.72f
            GraphicsPreset.HIGH -> 0.80f
            else -> 0.88f
        }
        GLES20.glUniform1f(brightProg.uThreshold, threshold)
        drawFullscreenQuad(brightProg.aPos)

        // 2. Separable Gaussian blur (2 passes on Ultra for soft Unreal glow)
        val iterations = if (preset == GraphicsPreset.ULTRA) 2 else 1
        GLES20.glUseProgram(blurProg.id)
        GLES20.glUniform1i(blurProg.uTex, 0)
        for (i in 0 until iterations) {
            val spread = 1.0f + i * 0.85f
            // Horizontal: A -> B
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboB)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexA)
            GLES20.glUniform2f(blurProg.uDir, spread / bloomW.toFloat(), 0f)
            drawFullscreenQuad(blurProg.aPos)
            // Vertical: B -> A
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboA)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexB)
            GLES20.glUniform2f(blurProg.uDir, 0f, spread / bloomH.toFloat())
            drawFullscreenQuad(blurProg.aPos)
        }

        // 3. Final ACES filmic composite to screen
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glUseProgram(compositeProg.id)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneTex)
        GLES20.glUniform1i(compositeProg.uScene, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexA)
        GLES20.glUniform1i(compositeProg.uBloom, 1)

        val bloomStrength = when (preset) {
            GraphicsPreset.ULTRA -> 0.82f
            GraphicsPreset.HIGH -> 0.66f
            else -> 0.48f
        }
        val impactAbr = (engine.damageFlashAlpha * 0.011f + engine.weaponMuzzleFlash * 0.0045f + engine.screenShakeAmount * 0.003f).coerceAtMost(0.016f)
        val vigStrength = if (engine.renderMode == RenderMode.MENU_CINEMATIC) 0.48f else 0.34f
        GLES20.glUniform1f(compositeProg.uBloomStrength, bloomStrength)
        GLES20.glUniform1f(compositeProg.uAberration, impactAbr)
        GLES20.glUniform1f(compositeProg.uVignette, vigStrength)
        GLES20.glUniform1f(compositeProg.uExposure, 1.12f)
        GLES20.glUniform1f(compositeProg.uContrast, 1.07f)
        GLES20.glUniform1f(compositeProg.uSaturation, 1.12f)
        drawFullscreenQuad(compositeProg.aPos)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawFullscreenQuad(aPosLoc: Int) {
        fsQuadBuf.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 0, fsQuadBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(aPosLoc)
    }

    private fun ensureFbos(w: Int, h: Int, bloomDiv: Int) {
        if (fboReady && w == fboW && h == fboH && bloomDiv == lastBloomScale) return
        releaseFbos()
        fboW = w; fboH = h; lastBloomScale = bloomDiv
        bloomW = (w / bloomDiv).coerceAtLeast(160)
        bloomH = (h / bloomDiv).coerceAtLeast(90)

        val fbos = IntArray(3)
        val texs = IntArray(3)
        val rbs = IntArray(1)
        GLES20.glGenFramebuffers(3, fbos, 0)
        GLES20.glGenTextures(3, texs, 0)
        GLES20.glGenRenderbuffers(1, rbs, 0)

        sceneFbo = fbos[0]; bloomFboA = fbos[1]; bloomFboB = fbos[2]
        sceneTex = texs[0]; bloomTexA = texs[1]; bloomTexB = texs[2]
        sceneDepthRb = rbs[0]

        // Scene color target + depth renderbuffer
        setupColorTex(sceneTex, fboW, fboH)
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, sceneDepthRb)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, fboW, fboH)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneFbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, sceneTex, 0)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, sceneDepthRb)
        val okScene = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE

        // Bloom ping-pong targets
        setupColorTex(bloomTexA, bloomW, bloomH)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboA)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, bloomTexA, 0)
        val okA = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE

        setupColorTex(bloomTexB, bloomW, bloomH)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboB)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, bloomTexB, 0)
        val okB = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (okScene && okA && okB) {
            fboReady = true
        } else {
            releaseFbos()
            fboDisabled = true
        }
    }

    private fun setupColorTex(texId: Int, w: Int, h: Int) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    private fun releaseFbos() {
        if (sceneFbo != 0 || bloomFboA != 0 || bloomFboB != 0) {
            GLES20.glDeleteFramebuffers(3, intArrayOf(sceneFbo, bloomFboA, bloomFboB), 0)
            GLES20.glDeleteTextures(3, intArrayOf(sceneTex, bloomTexA, bloomTexB), 0)
            GLES20.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRb), 0)
            sceneFbo = 0; bloomFboA = 0; bloomFboB = 0
            sceneTex = 0; bloomTexA = 0; bloomTexB = 0
            sceneDepthRb = 0
        }
        fboReady = false
    }

    private fun renderMenuCinematic(aspect: Float) {
        val t = engine.worldTime
        val menuMap = GameMaps.buildLayout(MapId.SECTOR_07)
        val mapId = MapId.SECTOR_07

        // Framed cleanly in landscape so the armored hero stands bold on the left clear of the right menu grid
        camX = -1.1f + sin(t * 0.25f) * 0.35f
        camY = 2.05f + cos(t * 0.21f) * 0.10f
        camZ = 22.9f + sin(t * 0.18f) * 0.45f
        val lookX = 1.6f + sin(t * 0.19f) * 0.55f
        val lookY = 3.9f; val lookZ = -18f
        camFwdX = 0.06f; camFwdZ = -0.99f

        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.2f, 220f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyDome(mapId, glow = 1.25f, time = t)
        val flicker = 0.85f + 0.15f * sin(t * 17f) * cos(t * 7f)
        bindLitUniforms(
            mapId,
            p1Pos = Triple(0f, 11f, -32f),
            p1Col = Triple(0.18f, 0.78f, 1.0f),
            p1Int = 11.5f,
            p2Pos = Triple(-5.8f, 3.0f, 20.6f),
            p2Col = Triple(1.0f, 0.46f, 0.12f),
            p2Int = 4.6f * flicker,
            groundAo = 1f,
        )
        drawHorizonVista(mapId, t)
        drawWorldEnvironment(menuMap, t)
        drawAircraft()
        drawArmoredSoldier(
            hero = engine.progress.selectedHero,
            accentHex = engine.progress.heroArmorColors[engine.progress.selectedHero] ?: engine.progress.selectedHero.armorAccentHex,
            weapon = engine.progress.selectedLoadout.firstOrNull() ?: WeaponId.ASSAULT_RIFLE,
            x = -2.8f, y = 0f, z = 18.8f,
            yaw = 0.46f + sin(t * 0.48f) * 0.04f,
            scale = 1.26f, t = t,
        )
        drawVolumetricShafts(mapId, t)
        drawAtmosphereParticles(mapId, t)
    }

    private fun renderHeroPreview(aspect: Float) {
        val t = engine.worldTime
        val mapId = MapId.SECTOR_07
        camX = 0f; camY = 1.62f; camZ = 4.85f
        camFwdX = 0f; camFwdZ = -1f
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.2f, 120f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 1.15f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyDome(mapId, glow = 0.95f, time = t)
        bindLitUniforms(
            mapId,
            p1Pos = Triple(2.0f, 2.8f, 3.0f),
            p1Col = Triple(1.0f, 0.54f, 0.20f),
            p1Int = 6.2f,
            p2Pos = Triple(-2.6f, 2.0f, 1.2f),
            p2Col = Triple(0.20f, 0.80f, 1.0f),
            p2Int = 4.4f,
            groundAo = 1f,
        )

        drawMesh(cylinderMesh, 0f, -0.15f, 0f, 2.9f, 0.3f, 2.9f, 0f, 0.14f, 0.18f, 0.25f, 0.86f, 0.28f, TextureKind.METAL_PANEL, 2f, 2f, 0f, 0f, 0f)
        drawMesh(torusMesh, 0f, 0.04f, 0f, 2.75f, 2.75f, 1.0f, 0f, 0.15f, 0.72f, 1.0f, 0.3f, 0.3f, null, 1f, 1f, 0.25f, 0.95f, 1.25f, rotX = 90f)
        drawMesh(torusMesh, 0f, 0.04f, 0f, 2.1f, 2.1f, 1.0f, t * 25f, 1.0f, 0.45f, 0.08f, 0.3f, 0.3f, null, 1f, 1f, 1.35f, 0.58f, 0.10f, rotX = 90f)
        drawSoftShadow(0f, 0f, 2.1f, 2.1f, mapId.sunDir.first, mapId.sunDir.third, 0.5f)
        drawArmoredSoldier(
            hero = engine.previewHero,
            accentHex = engine.previewAccentHex,
            weapon = engine.previewWeapon,
            x = 0f, y = 0f, z = 0f,
            yaw = engine.previewYaw * 57.2958f,
            scale = 1.15f, t = t,
        )
        drawAdditiveGlow(0f, 0.08f, 0f, 3.6f, 0.2f, 0.75f, 1.0f, 0.22f, power = 2.2f)
    }

    private fun renderWeaponPreview(aspect: Float) {
        val t = engine.worldTime
        val mapId = MapId.SECTOR_07
        val w = engine.previewWeapon
        val cfg = engine.progress.getWeaponConfig(w)
        val skin = engine.progress.weaponSkins[w] ?: WeaponSkin.FACTORY
        val dist = (1.65f / engine.previewZoom.coerceIn(0.75f, 1.85f)).coerceIn(0.85f, 2.3f)

        camX = 0f; camY = 0.24f; camZ = dist
        camFwdX = 0f; camFwdZ = -1f
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.08f, 80f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 0.02f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyDome(mapId, glow = 0.85f, time = t)
        bindLitUniforms(
            mapId,
            p1Pos = Triple(1.6f, 1.4f, 1.8f),
            p1Col = Triple(1.0f, 0.62f, 0.28f),
            p1Int = 6.8f,
            p2Pos = Triple(-1.8f, 0.8f, 1.4f),
            p2Col = Triple(0.24f, 0.84f, 1.0f),
            p2Int = 5.2f,
            groundAo = 0f,
        )

        // Glowing tactical display turntable
        drawMesh(cylinderMesh, 0f, -0.42f, 0f, 1.25f, 0.08f, 1.25f, 0f, 0.16f, 0.20f, 0.28f, 0.82f, 0.30f, TextureKind.METAL_PANEL, 2f, 2f, 0f, 0f, 0f)
        drawMesh(torusMesh, 0f, -0.37f, 0f, 1.18f, 1.18f, 0.35f, t * 28f, 0.2f, 0.78f, 1.0f, 0.3f, 0.25f, null, 1f, 1f, 0.22f, 0.85f, 1.15f, rotX = 90f)
        drawMesh(torusMesh, 0f, -0.37f, 0f, 0.82f, 0.82f, 0.35f, -t * 36f, 1.0f, 0.48f, 0.1f, 0.3f, 0.25f, null, 1f, 1f, 1.15f, 0.55f, 0.12f, rotX = 90f)
        drawAdditiveGlow(0f, -0.34f, 0f, 1.8f, 0.22f, 0.75f, 1.0f, 0.20f, 2.2f)

        val yawDeg = 90f + engine.previewYaw * 57.2958f
        val pitchDeg = engine.previewPitch * 57.2958f
        val floatY = sin(t * 2.2f) * 0.025f
        drawWeaponAssembly(
            w = w,
            skin = skin,
            cfg = cfg,
            tx = 0f, ty = floatY, tz = 0f,
            rotX = pitchDeg, rotY = yawDeg, rotZ = 0f,
            scale = 1.25f,
            t = t,
            magDrop = 0f,
            boltPull = 0f,
            muzzleFlash = 0f,
            showLaserBeam = cfg.accessory == AccessoryAttachment.LASER_SIGHT,
        )
    }

    private fun renderGameplay(aspect: Float) {
        val t = engine.worldTime
        val layout = engine.currentMap
        val mapId = layout.mapId

        if (engine.introTimer > 0f) {
            camX = engine.introCamX; camY = engine.introCamY; camZ = engine.introCamZ
            val lx = engine.introLookX; val ly = engine.introLookY; val lz = engine.introLookZ
            val dl = hypot(lx - camX, lz - camZ).coerceAtLeast(0.01f)
            camFwdX = (lx - camX) / dl; camFwdZ = (lz - camZ) / dl
            Matrix.perspectiveM(projMatrix, 0, 62f, aspect, 0.1f, 220f)
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lx, ly, lz, 0f, 1f, 0f)
        } else {
            val shake = engine.screenShakeAmount * engine.settings.screenShake * 0.13f
            val bobY = if (engine.isGrounded && (kotlin.math.abs(engine.moveInputX) + kotlin.math.abs(engine.moveInputY) > 0.1f)) {
                sin(engine.walkBobTime) * 0.052f
            } else 0f
            camX = engine.playerX + sin(t * 53f) * shake
            camY = engine.getEyeY() + bobY + cos(t * 61f) * shake * 0.65f
            camZ = engine.playerZ
            val dir = engine.lookDir()
            val hLen = hypot(dir.first, dir.third).coerceAtLeast(0.001f)
            camFwdX = dir.first / hLen; camFwdZ = dir.third / hLen
            Matrix.perspectiveM(projMatrix, 0, engine.currentFov, aspect, 0.1f, 220f)
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, camX + dir.first, camY + dir.second, camZ + dir.third, 0f, 1f, 0f)
            Matrix.rotateM(viewMatrix, 0, engine.strafeTilt, 0f, 0f, 1f)
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyDome(mapId, glow = 1.15f, time = t)

        val p1Int = if (engine.muzzleLightIntensity > 0.05f) engine.muzzleLightIntensity * 1.35f else 2.8f
        val p1Pos = if (engine.muzzleLightIntensity > 0.05f) Triple(engine.muzzleLightX, engine.muzzleLightY, engine.muzzleLightZ) else Triple(0f, 10f, -30f)
        val p1Col = if (engine.muzzleLightIntensity > 0.05f) Triple(engine.muzzleLightR, engine.muzzleLightG, engine.muzzleLightB) else mapId.sunColorRgb
        val flicker = 0.78f + 0.22f * sin(t * 13f) * cos(t * 6f)
        bindLitUniforms(mapId, p1Pos, p1Col, p1Int, Triple(0f, 11f, -32f), mapId.sunColorRgb, 6.4f * flicker, groundAo = 1f)

        drawHorizonVista(mapId, t)
        drawWorldEnvironment(layout, t)
        drawAircraft()

        synchronized(engine.entityLock) {
            // Soft decals & shadows first
            for (d in engine.decalPool) {
                if (!d.active || !isVisible(d.x, d.z, d.size)) continue
                drawSoftDecal(d.x, d.y + 0.01f, d.z, d.size * 1.3f, 0.04f, 0.04f, 0.05f, d.alpha * 0.72f)
            }

            // Pickups (lit + glowing floor ring)
            for (pk in engine.pickups) {
                if (!pk.active || !isVisible(pk.x, pk.z, 2.5f)) continue
                val py = 0.85f + sin(t * 3.5f + pk.id) * 0.2f
                val r = if (pk.isHealth) 0.14f else 1.0f
                val g = if (pk.isHealth) 0.96f else 0.74f
                val b = if (pk.isHealth) 0.45f else 0.12f
                drawMesh(boxMesh, pk.x, py, pk.z, 0.62f, 0.62f, 0.62f, t * 70f, r, g, b, 0.45f, 0.25f, null, 1f, 1f, r * 0.9f, g * 0.9f, b * 0.9f)
                drawMesh(torusMesh, pk.x, 0.08f, pk.z, 1.35f, 1.35f, 0.6f, t * 40f, r, g, b, 0.2f, 0.25f, null, 1f, 1f, r * 1.1f, g * 1.1f, b * 1.1f, rotX = 90f)
            }

            // Enemies
            for (e in engine.enemies) {
                if (isVisible(e.x, e.z, e.type.radius + 3.5f)) drawEnemyRobot(e, mapId, t)
            }

            // Spinning metallic ejecting shell casings
            for (c in engine.casingPool) {
                if (!c.active) continue
                drawMesh(cylinderMesh, c.x, c.y, c.z, 0.048f, 0.115f, 0.048f, c.rotZ, c.r, c.g, c.b, 0.96f, 0.18f, null, 1f, 1f, c.r * 0.28f, c.g * 0.28f, c.b * 0.28f, rotX = c.rotX)
            }

            // Projectiles (bright HDR cores)
            for (p in engine.projectiles) {
                val sz = if (p.isGrenade) 0.34f else if (p.isExplosive) 0.48f else 0.26f
                drawMesh(sphereMesh, p.x, p.y, p.z, sz, sz, sz, 0f, p.r, p.g, p.b, 0.2f, 0.2f, null, 1f, 1f, p.r * 1.6f, p.g * 1.6f, p.b * 1.6f)
            }

            // Additive glowing combat VFX pass (depth-write disabled for silky blending)
            GLES20.glDepthMask(false)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

            // Expanding shockwaves
            for (s in engine.shockwavePool) {
                if (!s.active) continue
                val fade = (1f - s.radius / s.maxRadius).coerceIn(0f, 1f)
                drawRadialDisc(s.x, s.y + 0.04f, s.z, s.radius * 2.2f, s.radius * 2.2f, s.r, s.g, s.b, fade * 0.65f, power = 1.6f)
                drawMesh(torusMesh, s.x, s.y, s.z, s.radius * 2f, s.radius * 2f, 0.65f, 0f, s.r, s.g, s.b, 0.1f, 0.25f, null, 1f, 1f, s.r * fade * 1.8f, s.g * fade * 1.8f, s.b * fade * 1.8f, rotX = 90f)
            }

            // Pickup & projectile billboard halos
            for (pk in engine.pickups) {
                if (!pk.active || !isVisible(pk.x, pk.z, 2.5f)) continue
                val py = 0.85f + sin(t * 3.5f + pk.id) * 0.2f
                if (pk.isHealth) drawAdditiveGlowRaw(pk.x, py, pk.z, 1.8f, 0.12f, 1f, 0.45f, 0.34f, 2.2f)
                else drawAdditiveGlowRaw(pk.x, py, pk.z, 1.8f, 1f, 0.72f, 0.12f, 0.36f, 2.2f)
            }
            for (p in engine.projectiles) {
                val sz = if (p.isGrenade) 0.9f else if (p.isExplosive) 2.2f else 1.4f
                drawAdditiveGlowRaw(p.x, p.y, p.z, sz, p.r, p.g, p.b, 0.75f, 2.0f)
            }
            // Enemy red optic glow flares & muzzle starbursts
            for (e in engine.enemies) {
                if (e.state == EnemyAiState.DEAD || !isVisible(e.x, e.z, 4f)) continue
                val fX = sin(e.yaw); val fZ = -cos(e.yaw)
                val optY = if (e.type == EnemyType.SCOUT_DRONE) e.y else e.y + e.type.height * 0.90f
                drawAdditiveGlowRaw(e.x + fX * 0.42f, optY, e.z + fZ * 0.42f, if (e.type.isBoss) 1.7f else 0.72f, 1f, 0.14f, 0.10f, 0.58f, 2.5f)
                if (e.type.isBoss && e.bossOverheatTimer > 0f) {
                    drawAdditiveGlowRaw(e.x + fX * 1.15f, e.y + 3.1f, e.z + fZ * 1.15f, 3.2f, 1f, 0.58f, 0.10f, 0.65f, 2.1f)
                }
                if (e.muzzleFlash > 0.1f) {
                    drawAdditiveGlowRaw(e.x + fX * 1.25f, e.y + e.type.height * 0.65f, e.z + fZ * 1.25f, 1.8f * e.muzzleFlash, 1f, 0.32f, 0.10f, 0.85f * e.muzzleFlash, 2.0f)
                }
            }

            // Pooled soft glowing combat particles (sparks, fire, debris, plasma)
            for (pt in engine.particlePool) {
                if (!pt.active || !isVisible(pt.x, pt.z, 2f)) continue
                val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                drawAdditiveGlowRaw(pt.x, pt.y, pt.z, pt.size * 3.1f, pt.r, pt.g, pt.b, alpha * 0.92f, 1.9f)
            }

            // Pooled HDR laser bullet tracers (double core + outer glow)
            GLES20.glUseProgram(unlitProg.id)
            GLES20.glUniformMatrix4fv(unlitProg.uMVP, 1, false, vpMatrix, 0)
            for (tr in engine.tracerPool) {
                if (!tr.active) continue
                val a = (tr.life / tr.maxLife).coerceIn(0f, 1f)
                lineBuf.clear()
                lineBuf.put(floatArrayOf(tr.x0, tr.y0, tr.z0, tr.x1, tr.y1, tr.z1))
                lineBuf.position(0)
                GLES20.glEnableVertexAttribArray(unlitProg.aPos)
                GLES20.glVertexAttribPointer(unlitProg.aPos, 3, GLES20.GL_FLOAT, false, 0, lineBuf)
                // Wide outer glow streak
                GLES20.glLineWidth(8.5f)
                GLES20.glUniform4f(unlitProg.uColor, tr.r, tr.g, tr.b, a * 0.48f)
                GLES20.glDrawArrays(GLES20.GL_LINES, 0, 2)
                // Crisp hot white core
                GLES20.glLineWidth(2.8f)
                GLES20.glUniform4f(unlitProg.uColor, 1f, 0.96f, 0.88f, a * 0.95f)
                GLES20.glDrawArrays(GLES20.GL_LINES, 0, 2)
                GLES20.glDisableVertexAttribArray(unlitProg.aPos)
            }

            // Sniper bot laser telegraph beams
            for (e in engine.enemies) {
                if (e.state == EnemyAiState.TELEGRAPH && e.telegraphProgress > 0.05f) {
                    lineBuf.clear()
                    lineBuf.put(floatArrayOf(e.x, e.y + e.type.height * 0.78f, e.z, engine.playerX, engine.getEyeY() - 0.12f, engine.playerZ))
                    lineBuf.position(0)
                    GLES20.glEnableVertexAttribArray(unlitProg.aPos)
                    GLES20.glVertexAttribPointer(unlitProg.aPos, 3, GLES20.GL_FLOAT, false, 0, lineBuf)
                    GLES20.glLineWidth(6.5f)
                    GLES20.glUniform4f(unlitProg.uColor, 1f, 0.08f, 0.08f, 0.35f + e.telegraphProgress * 0.4f)
                    GLES20.glDrawArrays(GLES20.GL_LINES, 0, 2)
                    GLES20.glLineWidth(2.2f)
                    GLES20.glUniform4f(unlitProg.uColor, 1f, 0.72f, 0.65f, 0.65f + e.telegraphProgress * 0.35f)
                    GLES20.glDrawArrays(GLES20.GL_LINES, 0, 2)
                    GLES20.glDisableVertexAttribArray(unlitProg.aPos)
                }
            }

            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(true)
        }

        drawVolumetricShafts(mapId, t)
        drawAtmosphereParticles(mapId, t)

        if (engine.introTimer <= 0f) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            drawFirstPersonWeapon(aspect, t)
        }
    }

    // Sprawling distant horizon mega-towers and reactor citadel framing the sky
    private fun drawHorizonVista(mapId: MapId, t: Float) {
        val wTint = mapId.fogColorRgb
        val acc = hexToRgb(mapId.accentHex)
        for (tw in vistaTowers) {
            drawMesh(
                boxMesh, tw.x, tw.h * 0.5f - 0.5f, tw.z, tw.w, tw.h, tw.d, 0f,
                wTint.first * 0.48f, wTint.second * 0.48f, wTint.third * 0.52f,
                0.78f, 0.46f, TextureKind.WALL_CONCRETE, 2f, 4f,
                0f, 0f, 0f,
            )
            // Rooftop glowing industrial spire / aviation beacon
            if (tw.hasBeacon) {
                val pulse = 0.55f + 0.45f * sin(t * 2.8f + tw.x)
                drawMesh(boxMesh, tw.x, tw.h + 1.2f, tw.z, tw.w * 0.6f, 0.5f, tw.d * 0.6f, 0f, acc.first, acc.second, acc.third, 0.3f, 0.3f, null, 1f, 1f, acc.first * pulse * 1.4f, acc.second * pulse * 1.4f, acc.third * pulse * 1.4f)
                drawMesh(cylinderMesh, tw.x, tw.h + 7f, tw.z, 0.9f, 14f, 0.9f, 0f, 0.16f, 0.18f, 0.22f, 0.85f, 0.35f, null, 1f, 1f, 0f, 0f, 0f)
                drawAdditiveGlow(tw.x, tw.h + 14.2f, tw.z, 5.5f, 1f, 0.24f, 0.12f, 0.45f * pulse, 2.2f)
            }
        }
    }

    // Soft additive diagonal god-ray light shafts pouring across the arena
    private fun drawVolumetricShafts(mapId: MapId, t: Float) {
        if (engine.settings.graphicsPreset == GraphicsPreset.LOW) return
        val sc = mapId.sunColorRgb
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUseProgram(radialProg.id)
        val shafts = arrayOf(
            Triple(-14f, 9f, -26f),
            Triple(0f, 10f, -31f),
            Triple(16f, 8f, -22f),
        )
        for (i in shafts.indices) {
            val (sx, sy, sz) = shafts[i]
            val pulse = 0.055f + 0.018f * sin(t * 0.7f + i * 2.1f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sx, sy, sz)
            val yaw = atan2(camX - sx, camZ - sz) * 57.2958f
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -24f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 9.5f, 26f, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(radialProg.uMVP, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(radialProg.uColor, sc.first, sc.second, sc.third, pulse)
            GLES20.glUniform1f(radialProg.uPower, 1.9f)
            drawRadialMesh(billboardQuad)
        }
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    // Live drifting 3D biome weather motes (sparks, embers/ash, snow, desert sand)
    private fun drawAtmosphereParticles(mapId: MapId, t: Float) {
        val (r, g, b, sz, alpha) = when (mapId.weatherType) {
            WeatherType.SPARKS -> listOf(1.0f, 0.56f, 0.16f, 0.24f, 0.55f)
            WeatherType.ASH -> listOf(0.85f, 0.74f, 0.58f, 0.26f, 0.42f)
            WeatherType.SNOW -> listOf(0.88f, 0.95f, 1.0f, 0.28f, 0.52f)
            WeatherType.SAND -> listOf(0.95f, 0.68f, 0.36f, 0.32f, 0.38f)
        }
        val count = when (engine.settings.graphicsPreset) {
            GraphicsPreset.LOW -> 20
            GraphicsPreset.MEDIUM -> 36
            else -> weatherCount
        }
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUseProgram(radialProg.id)
        for (i in 0 until count) {
            val spd = weatherSpd[i]
            val driftX = when (mapId.weatherType) {
                WeatherType.SAND -> (weatherX[i] + t * spd * 4.5f) % 64f - 32f
                else -> weatherX[i] + sin(t * 0.65f + weatherPhase[i]) * 2.2f
            }
            val driftY = ((weatherY[i] - t * spd * (if (mapId.weatherType == WeatherType.SNOW) 1.3f else 0.7f)) % 14f + 14f) % 14f + 0.4f
            val driftZ = weatherZ[i] + cos(t * 0.55f + weatherPhase[i]) * 1.8f
            val wx = camX * 0.45f + driftX
            val wz = camZ * 0.45f + driftZ
            if (!isVisible(wx, wz, 2f)) continue
            drawAdditiveGlowRaw(wx, driftY, wz, sz, r, g, b, alpha, 2.0f)
        }
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun isVisible(x: Float, z: Float, radius: Float): Boolean {
        val dx = x - camX; val dz = z - camZ
        val distSq = dx * dx + dz * dz
        if (distSq < (radius + 9f) * (radius + 9f)) return true
        val maxView = 145f
        if (distSq > maxView * maxView) {
            culledThisFrame++
            return false
        }
        val fLen = hypot(camFwdX, camFwdZ).coerceAtLeast(0.001f)
        val nfx = camFwdX / fLen; val nfz = camFwdZ / fLen
        val dot = dx * nfx + dz * nfz
        if (dot < -radius - 6f) {
            culledThisFrame++
            return false
        }
        return true
    }

    private fun drawWorldEnvironment(layout: MapLayout, t: Float) {
        val mapId = layout.mapId
        val f = layout.floorTint
        val drawShadows = engine.settings.shadowsEnabled && engine.settings.shadowQuality != QualityLevel.OFF

        // Floor with low base roughness so wet coolant puddles / arctic ice reflect sky & muzzle flashes!
        val floorRough = when (mapId) {
            MapId.FROST_STATION -> 0.28f
            MapId.SECTOR_07 -> 0.42f
            MapId.LOST_CITY -> 0.56f
            MapId.DUST_COLONY -> 0.78f
        }
        drawMesh(planeMesh, 0f, 0f, 0f, layout.halfSize * 1.75f, 1f, layout.halfSize * 1.75f, 0f, f.first, f.second, f.third, 0.28f, floorRough, layout.floorTexture, 24f, 24f, 0f, 0f, 0f)

        // Obstacles + directional soft contact shadows
        for (o in layout.obstacles) {
            if (!isVisible(o.centerX, o.centerZ, maxOf(o.sizeX, o.sizeZ) * 0.75f)) continue
            if (drawShadows && o.blocksBullets && o.sizeY >= 0.8f && o.minY < 0.5f) {
                drawSoftShadow(o.centerX, o.centerZ, o.sizeX * 1.28f, o.sizeZ * 1.28f, mapId.sunDir.first, mapId.sunDir.third, 0.42f)
            }
            val c = o.colorRgb
            drawMesh(
                boxMesh, o.centerX, o.centerY, o.centerZ, o.sizeX, o.sizeY, o.sizeZ, 0f,
                c.first, c.second, c.third, o.metallic, o.roughness, o.textureKind,
                (o.sizeX / 4f).coerceAtLeast(1f), (o.sizeY / 4f).coerceAtLeast(1f),
                0f, 0f, 0f,
            )
            o.accentRgb?.let { ac ->
                if (o.sizeY >= 1.5f && o.sizeX < 35f && o.blocksBullets) {
                    drawMesh(boxMesh, o.centerX, o.maxY - 0.14f, o.centerZ, o.sizeX + 0.08f, 0.16f, o.sizeZ + 0.08f, 0f, ac.first, ac.second, ac.third, 0.3f, 0.25f, null, 1f, 1f, ac.first * 1.15f, ac.second * 1.15f, ac.third * 1.15f)
                }
            }
        }

        // Interactive blast doors
        for (door in layout.doors) {
            val slide = door.openAmount * (door.width * 0.45f)
            val panelW = door.width * 0.5f
            if (door.isHorizontal) {
                drawMesh(boxMesh, door.x + panelW * 0.5f - slide, door.height * 0.5f, door.z, panelW - 0.1f, door.height, 0.65f, 0f, 0.22f, 0.26f, 0.32f, 0.88f, 0.30f, TextureKind.HAZARD_CRATE, 2f, 2f, 0f, 0f, 0f)
                drawMesh(boxMesh, door.x + panelW * 1.5f + slide, door.height * 0.5f, door.z, panelW - 0.1f, door.height, 0.65f, 0f, 0.22f, 0.26f, 0.32f, 0.88f, 0.30f, TextureKind.HAZARD_CRATE, 2f, 2f, 0f, 0f, 0f)
            }
        }

        // Supply caches
        for (cache in layout.supplyCaches) {
            if (!isVisible(cache.x, cache.z, 2.5f)) continue
            val ready = cache.cooldown <= 0f
            val er = if (ready) 0.14f else 0.05f
            val eg = if (ready) 1.05f else 0.14f
            val eb = if (ready) 0.52f else 0.18f
            if (drawShadows) drawSoftShadow(cache.x, cache.z, 1.9f, 1.4f, mapId.sunDir.first, mapId.sunDir.third, 0.38f)
            drawMesh(boxMesh, cache.x, 0.55f, cache.z, 1.5f, 1.1f, 1.0f, 0f, 0.22f, 0.28f, 0.34f, 0.78f, 0.35f, TextureKind.METAL_PANEL, 1f, 1f, 0f, 0f, 0f)
            drawMesh(boxMesh, cache.x, 1.12f, cache.z, 1.1f, 0.12f, 0.4f, 0f, er, eg, eb, 0.2f, 0.25f, null, 1f, 1f, er * 1.4f, eg * 1.4f, eb * 1.4f)
            if (ready) drawAdditiveGlow(cache.x, 1.35f, cache.z, 2.2f, 0.15f, 0.95f, 0.48f, 0.32f, 2.1f)
        }

        // Compound environmental storytelling props + HDR emissives + additive halos
        for (p in layout.glowProps) {
            if (!isVisible(p.x, p.z, maxOf(p.scaleX, p.scaleZ) + 4.5f)) continue
            val c = p.colorRgb
            when (p.kind) {
                PropKind.REACTOR_RING -> {
                    drawMesh(torusMesh, p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, t * 22f, 0.2f, 0.25f, 0.35f, 0.92f, 0.25f, null, 1f, 1f, c.first * 1.1f, c.second * 1.1f, c.third * 1.1f)
                    drawMesh(torusMesh, p.x, p.y, p.z + 0.4f, p.scaleX * 0.72f, p.scaleY * 0.72f, p.scaleZ, -t * 38f, c.first, c.second, c.third, 0.4f, 0.22f, null, 1f, 1f, c.first * 1.6f, c.second * 1.6f, c.third * 1.6f)
                    val pulse = 0.88f + 0.12f * sin(t * 4f)
                    drawMesh(sphereMesh, p.x, p.y, p.z, p.scaleX * 0.30f * pulse, p.scaleY * 0.30f * pulse, p.scaleX * 0.30f * pulse, 0f, 1f, 1f, 1f, 0.2f, 0.18f, null, 1f, 1f, c.first * 2.0f, c.second * 2.0f, c.third * 2.0f)
                    drawAdditiveGlow(p.x, p.y, p.z, p.scaleX * 1.85f * pulse, c.first, c.second, c.third, 0.45f, 2.2f)
                }
                PropKind.BEACON_PILLAR -> {
                    drawMesh(cylinderMesh, p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, 0f, 0.22f, 0.26f, 0.32f, 0.86f, 0.32f, TextureKind.METAL_PANEL, 1f, 3f, 0f, 0f, 0f)
                    drawMesh(boxMesh, p.x, p.y + p.scaleY * 0.45f, p.z, p.scaleX * 1.15f, 0.7f, p.scaleZ * 1.15f, 0f, c.first, c.second, c.third, 0.3f, 0.22f, null, 1f, 1f, c.first * 1.6f, c.second * 1.6f, c.third * 1.6f)
                    drawAdditiveGlow(p.x, p.y + p.scaleY * 0.45f, p.z, p.scaleX * 4.5f, c.first, c.second, c.third, 0.42f, 2.3f)
                }
                PropKind.HOLO_CONSOLE -> {
                    drawMesh(boxMesh, p.x, p.y - 0.8f, p.z, p.scaleX * 0.7f, 1.1f, 0.6f, 0f, 0.16f, 0.20f, 0.26f, 0.84f, 0.34f, TextureKind.METAL_PANEL, 1f, 1f, 0f, 0f, 0f)
                    drawMesh(boxMesh, p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ * 0.25f, 0f, c.first, c.second, c.third, 0.2f, 0.2f, null, 1f, 1f, c.first * 1.35f, c.second * 1.35f, c.third * 1.35f)
                    drawAdditiveGlow(p.x, p.y, p.z, p.scaleX * 1.8f, c.first, c.second, c.third, 0.28f, 2.2f)
                }
                PropKind.FIRE_PLUME -> {
                    val flick = 0.85f + 0.25f * sin(t * 14f + p.x)
                    drawMesh(sphereMesh, p.x, p.y + flick * 0.32f, p.z, p.scaleX * flick * 0.8f, p.scaleY * flick * 1.2f, p.scaleZ * flick * 0.8f, 0f, 1f, 0.65f, 0.15f, 0.1f, 0.9f, null, 1f, 1f, 2.0f, 0.95f, 0.12f)
                    drawAdditiveGlow(p.x, p.y + 0.7f, p.z, p.scaleX * 3.4f * flick, 1f, 0.42f, 0.08f, 0.65f, 1.9f)
                }
                PropKind.CRYSTAL_SPIRE -> {
                    drawMesh(wedgeMesh, p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, 24f, c.first, c.second, c.third, 0.82f, 0.14f, null, 1f, 1f, c.first * 0.9f, c.second * 0.9f, c.third * 0.9f)
                    drawAdditiveGlow(p.x, p.y + p.scaleY * 0.3f, p.z, p.scaleX * 3.0f, c.first, c.second, c.third, 0.28f, 2.3f)
                }
                PropKind.ROTATING_RADAR -> {
                    drawMesh(cylinderMesh, p.x, p.y - 1.0f, p.z, 0.8f, 2.2f, 0.8f, 0f, 0.22f, 0.26f, 0.32f, 0.84f, 0.36f, null, 1f, 1f, 0f, 0f, 0f)
                    drawMesh(boxMesh, p.x, p.y, p.z, p.scaleX, 0.8f, 0.6f, t * 50f, 0.35f, 0.42f, 0.5f, 0.88f, 0.26f, null, 1f, 1f, c.first * 0.65f, c.second * 0.65f, c.third * 0.65f)
                }
                PropKind.VENT_FAN -> {
                    drawMesh(torusMesh, p.x, p.y, p.z, p.scaleX, p.scaleY, 0.6f, 90f, 0.2f, 0.24f, 0.3f, 0.88f, 0.34f, null, 1f, 1f, c.first * 0.55f, c.second * 0.55f, c.third * 0.55f)
                    drawMesh(boxMesh, p.x, p.y, p.z, 0.2f, p.scaleY * 0.85f, 0.36f, 90f, 0.32f, 0.36f, 0.42f, 0.9f, 0.26f, null, 1f, 1f, 0f, 0f, 0f, rotX = t * 180f)
                    drawMesh(boxMesh, p.x, p.y, p.z, 0.2f, p.scaleY * 0.85f, 0.36f, 90f, 0.32f, 0.36f, 0.42f, 0.9f, 0.26f, null, 1f, 1f, 0f, 0f, 0f, rotX = t * 180f + 90f)
                }
                PropKind.STEAM_VENT -> {
                    drawMesh(cylinderMesh, p.x, p.y * 0.5f, p.z, p.scaleX * 0.8f, 0.6f, p.scaleZ * 0.8f, 0f, 0.26f, 0.3f, 0.36f, 0.88f, 0.36f, TextureKind.METAL_PANEL, 1f, 1f, 0f, 0f, 0f)
                    val steamY = p.y + (t * 1.4f + p.x) % 2.8f
                    val steamA = (1f - (steamY - p.y) / 2.8f) * 0.22f
                    drawAdditiveGlow(p.x, steamY, p.z, 2.2f, 0.82f, 0.90f, 1.0f, steamA, 1.6f)
                }
                PropKind.WARNING_LIGHT -> {
                    val blink = if (sin(t * 7f + p.x) > 0.15f) 1.65f else 0.15f
                    drawMesh(sphereMesh, p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, 0f, c.first, c.second, c.third, 0.2f, 0.2f, null, 1f, 1f, c.first * blink, c.second * blink, c.third * blink)
                    if (blink > 0.5f) drawAdditiveGlow(p.x, p.y, p.z, 3.2f, c.first, c.second, c.third, 0.48f, 2.3f)
                }
                PropKind.PIPE_RUN -> {
                    drawMesh(cylinderMesh, p.x, p.y, p.z, p.scaleY, p.scaleX, p.scaleZ, 0f, 0.28f, 0.32f, 0.38f, 0.92f, 0.26f, TextureKind.METAL_PANEL, 1f, 4f, c.first * 0.22f, c.second * 0.22f, c.third * 0.22f, rotX = 90f)
                }
                PropKind.WRECKED_VEHICLE -> {
                    if (drawShadows) drawSoftShadow(p.x, p.z, p.scaleX * 1.55f, p.scaleZ * 1.35f, mapId.sunDir.first, mapId.sunDir.third, 0.45f)
                    drawMesh(boxMesh, p.x, 0.85f, p.z, p.scaleX, 0.9f, p.scaleZ * 0.68f, 14f, 0.24f, 0.27f, 0.29f, 0.78f, 0.48f, TextureKind.METAL_PANEL, 2f, 1f, 0f, 0f, 0f)
                    drawMesh(wedgeMesh, p.x + 0.35f, 0.7f, p.z + p.scaleZ * 0.42f, p.scaleX * 0.9f, 0.75f, 1.3f, 14f, 0.28f, 0.25f, 0.22f, 0.72f, 0.55f, null, 1f, 1f, 0f, 0f, 0f)
                    drawMesh(boxMesh, p.x, 1.48f, p.z - 0.3f, p.scaleX * 0.82f, 0.6f, p.scaleZ * 0.38f, 14f, 0.18f, 0.20f, 0.24f, 0.82f, 0.46f, null, 1f, 1f, 0f, 0f, 0f)
                    for (ox in floatArrayOf(-0.95f, 0.95f)) for (oz in floatArrayOf(-1.2f, 1.2f)) {
                        drawMesh(cylinderMesh, p.x + ox, 0.36f, p.z + oz, 0.68f, 0.42f, 0.68f, 90f, 0.1f, 0.1f, 0.12f, 0.2f, 0.86f, null, 1f, 1f, 0f, 0f, 0f, rotX = 90f)
                    }
                    drawMesh(sphereMesh, p.x + 0.4f, 0.8f, p.z + 2.0f, 0.25f, 0.2f, 0.2f, 0f, c.first, c.second, c.third, 0.1f, 0.2f, null, 1f, 1f, c.first * 1.4f, c.second * 1.4f, c.third * 1.4f)
                    drawAdditiveGlow(p.x + 0.4f, 0.8f, p.z + 2.15f, 1.9f, c.first, c.second, c.third, 0.42f, 2.2f)
                }
                PropKind.DESTROYED_ROBOT -> {
                    drawMesh(boxMesh, p.x, 0.45f, p.z, 1.2f, 0.65f, 1.5f, 38f, 0.16f, 0.17f, 0.20f, 0.86f, 0.42f, TextureKind.METAL_PANEL, 1f, 1f, 0.28f, 0.06f, 0.03f)
                    drawMesh(sphereMesh, p.x + 0.55f, 0.3f, p.z + 0.65f, 0.42f, 0.36f, 0.42f, 0f, 0.18f, 0.19f, 0.22f, 0.9f, 0.34f, null, 1f, 1f, 0.85f, 0.12f, 0.06f)
                }
                PropKind.TERMINAL_DESK -> {
                    drawMesh(boxMesh, p.x, 0.5f, p.z, p.scaleX, 1.0f, p.scaleZ, 0f, 0.20f, 0.24f, 0.30f, 0.82f, 0.36f, TextureKind.METAL_PANEL, 1f, 1f, 0f, 0f, 0f)
                    drawMesh(wedgeMesh, p.x, 1.15f, p.z, p.scaleX * 0.85f, 0.55f, p.scaleZ * 0.7f, 0f, c.first, c.second, c.third, 0.25f, 0.18f, null, 1f, 1f, c.first * 1.4f, c.second * 1.4f, c.third * 1.4f)
                    drawAdditiveGlow(p.x, 1.25f, p.z, 1.9f, c.first, c.second, c.third, 0.28f, 2.3f)
                }
            }
        }
    }

    private fun drawAircraft() {
        synchronized(engine.entityLock) {
            for (ship in engine.aircraft) {
                val s = ship.scale
                val yaw = if (ship.dir > 0) 90f else -90f
                drawMesh(boxMesh, ship.x, ship.y, ship.z, 1.8f * s, 0.9f * s, 4.4f * s, yaw, 0.18f, 0.22f, 0.28f, 0.92f, 0.26f, null, 1f, 1f, 0f, 0f, 0f)
                drawMesh(wedgeMesh, ship.x + ship.dir * 2.4f * s, ship.y - 0.05f * s, ship.z, 1.6f * s, 0.7f * s, 1.2f * s, yaw, 0.22f, 0.26f, 0.34f, 0.92f, 0.26f, null, 1f, 1f, 0f, 0f, 0f)
                drawMesh(boxMesh, ship.x, ship.y + 0.1f * s, ship.z, 5.2f * s, 0.28f * s, 1.4f * s, yaw, 0.24f, 0.28f, 0.36f, 0.88f, 0.28f, null, 1f, 1f, 0f, 0f, 0f)
                drawMesh(sphereMesh, ship.x - ship.dir * 2.1f * s, ship.y, ship.z - 0.8f * s, 0.55f * s, 0.4f * s, 0.7f * s, 0f, 1f, 0.55f, 0.12f, 0.2f, 0.2f, null, 1f, 1f, 1.8f, 0.95f, 0.22f)
                drawMesh(sphereMesh, ship.x - ship.dir * 2.1f * s, ship.y, ship.z + 0.8f * s, 0.55f * s, 0.4f * s, 0.7f * s, 0f, 0.25f, 0.78f, 1f, 0.2f, 0.2f, null, 1f, 1f, 0.42f, 1.45f, 1.9f)
                drawAdditiveGlow(ship.x - ship.dir * 2.3f * s, ship.y, ship.z - 0.8f * s, 2.2f * s, 1f, 0.55f, 0.12f, 0.55f, 2.0f)
                drawAdditiveGlow(ship.x - ship.dir * 2.3f * s, ship.y, ship.z + 0.8f * s, 2.2f * s, 0.25f, 0.78f, 1f, 0.55f, 2.0f)
            }
        }
    }

    private fun drawEnemyRobot(e: ActiveEnemy, mapId: MapId, t: Float) {
        val flash = e.hurtFlash
        val staggerTilt = if (e.state == EnemyAiState.STAGGER) -18f else e.recoilKick * -6f
        // High-contrast tactical sci-fi armor palettes so robots ALWAYS stand out cleanly against dark industrial steel
        val pal = when (e.type) {
            EnemyType.SCOUT_DRONE -> floatArrayOf(0.58f, 0.64f, 0.72f, 0.95f, 0.35f, 0.14f, 1.0f, 0.22f, 0.14f, 0.62f)
            EnemyType.COMBAT_ANDROID -> floatArrayOf(0.62f, 0.66f, 0.74f, 0.92f, 0.28f, 0.16f, 1.0f, 0.16f, 0.12f, 0.58f)
            EnemyType.HEAVY_MECH -> floatArrayOf(0.54f, 0.50f, 0.44f, 1.0f, 0.56f, 0.10f, 1.0f, 0.36f, 0.08f, 0.64f)
            EnemyType.ASSASSIN_UNIT -> floatArrayOf(0.46f, 0.48f, 0.58f, 0.96f, 0.18f, 0.38f, 1.0f, 0.18f, 0.42f, 0.60f)
            EnemyType.SNIPER_BOT -> floatArrayOf(0.66f, 0.70f, 0.74f, 0.24f, 0.85f, 1.0f, 1.0f, 0.14f, 0.12f, 0.58f)
            EnemyType.TITAN_BOSS -> floatArrayOf(0.48f, 0.46f, 0.52f, 1.0f, 0.22f, 0.10f, 1.0f, 0.14f, 0.10f, 0.66f)
        }
        val baseR = pal[0]; val baseG = pal[1]; val baseB = pal[2]
        val trimR = pal[3]; val trimG = pal[4]; val trimB = pal[5]
        val eyeR = pal[6]; val eyeG = pal[7]; val eyeB = pal[8]
        val met = pal[9]
        val armorR = if (flash > 0.18f) 1f else baseR
        val armorG = if (flash > 0.18f) 0.90f else baseG
        val armorB = if (flash > 0.18f) 0.78f else baseB
        val yawDeg = -e.yaw * 57.2958f
        val swing = sin(e.walkCycle) * 0.24f

        if (engine.settings.shadowsEnabled && engine.settings.shadowQuality != QualityLevel.OFF) {
            drawSoftShadow(e.x, e.z, e.type.radius * 2.8f, e.type.radius * 2.8f, mapId.sunDir.first, mapId.sunDir.third, 0.52f)
        }

        if (e.state == EnemyAiState.DEAD) {
            val fall = ((0.72f - e.deathTimer) / 0.72f).coerceIn(0f, 1f)
            val sink = fall * 1.1f
            drawMesh(boxMesh, e.x, (e.y + 0.55f - sink * 0.55f).coerceAtLeast(0.18f), e.z, e.type.radius * 1.45f, 0.52f, e.type.radius * 1.65f, yawDeg + fall * 52f, armorR * 0.55f, armorG * 0.52f, armorB * 0.52f, 0.55f, 0.58f, TextureKind.METAL_PANEL, 1f, 1f, trimR * (1f - fall) * 1.2f, trimG * (1f - fall) * 0.4f, 0.08f, rotX = fall * 78f)
            return
        }

        if (!e.type.isBoss && e.health < e.maxHealth) {
            val frac = (e.health / e.maxHealth).coerceIn(0.05f, 1f)
            val barY = e.y + e.type.height + 0.45f
            drawUnlitFlatBox(e.x, barY, e.z, 1.05f, 0.11f, 0.08f, 0.08f, 0.09f, 0.12f, 0.88f)
            drawUnlitFlatBox(e.x, barY, e.z, 0.99f * frac, 0.075f, 0.10f, 1f, if (frac < 0.35f) 0.18f else 0.42f, 0.12f, 0.96f)
        }

        when (e.type) {
            EnemyType.SCOUT_DRONE -> {
                val hoverTilt = sin(t * 4.5f + e.id) * 6f
                drawMesh(sphereMesh, e.x, e.y, e.z, 1.08f, 0.68f, 1.08f, yawDeg, armorR, armorG, armorB, met, 0.34f, null, 1f, 1f, trimR * 0.20f, trimG * 0.20f, trimB * 0.20f, rotX = hoverTilt)
                drawMesh(torusMesh, e.x, e.y - 0.05f, e.z, 1.32f, 1.32f, 0.28f, t * 180f, trimR, trimG, trimB, 0.3f, 0.25f, null, 1f, 1f, trimR * 0.85f, trimG * 0.85f, trimB * 0.85f, rotX = 90f)
                drawMesh(boxMesh, e.x, e.y + 0.12f, e.z, 2.25f, 0.09f, 0.24f, t * 620f, 0.72f, 0.76f, 0.84f, 0.72f, 0.28f, null, 1f, 1f, 0f, 0f, 0f)
                drawMesh(sphereMesh, e.x + sin(e.yaw) * 0.46f, e.y, e.z - cos(e.yaw) * 0.46f, 0.38f, 0.38f, 0.38f, 0f, eyeR, eyeG, eyeB, 0.2f, 0.18f, null, 1f, 1f, eyeR * 2.1f, eyeG * 2.1f, eyeB * 2.1f)
            }
            EnemyType.TITAN_BOSS -> {
                val bob = kotlin.math.abs(sin(e.walkCycle)) * 0.18f
                val overheated = e.bossOverheatTimer > 0f
                val p2Glow = if (overheated) 2.3f else if (e.bossPhase == 2) 1.65f else 1.2f
                val coreG = if (overheated) 0.78f else 0.22f
                val rX = cos(e.yaw); val rZ = sin(e.yaw)
                val fX = sin(e.yaw); val fZ = -cos(e.yaw)
                drawMesh(boxMesh, e.x - rX * 0.92f, 1.1f + bob + swing * 0.14f, e.z - rZ * 0.92f, 0.96f, 2.2f, 1.0f, yawDeg, armorR, armorG, armorB, met, 0.36f, TextureKind.METAL_PANEL, 1f, 2f, 0f, 0f, 0f)
                drawMesh(boxMesh, e.x + rX * 0.92f, 1.1f + bob - swing * 0.14f, e.z + rZ * 0.92f, 0.96f, 2.2f, 1.0f, yawDeg, armorR, armorG, armorB, met, 0.36f, TextureKind.METAL_PANEL, 1f, 2f, 0f, 0f, 0f)
                drawMesh(boxMesh, e.x, 3.0f + bob, e.z, 3.1f, 2.25f, 2.05f, yawDeg, armorR, armorG, armorB, met, 0.34f, TextureKind.METAL_PANEL, 2f, 2f, trimR * 0.25f, trimG * 0.10f, trimB * 0.08f)
                drawMesh(wedgeMesh, e.x - rX * 1.98f, 4.15f + bob, e.z - rZ * 1.98f, 1.28f, 0.94f, 2.05f, yawDeg, armorR * 0.9f, armorG * 0.9f, armorB * 0.9f, met, 0.32f, null, 1f, 1f, trimR * 0.65f, trimG * 0.14f, trimB * 0.08f)
                drawMesh(wedgeMesh, e.x + rX * 1.98f, 4.15f + bob, e.z + rZ * 1.98f, 1.28f, 0.94f, 2.05f, yawDeg, armorR * 0.9f, armorG * 0.9f, armorB * 0.9f, met, 0.32f, null, 1f, 1f, trimR * 0.65f, trimG * 0.14f, trimB * 0.08f)
                val coreSize = if (overheated) 1.12f + sin(t * 18f) * 0.12f else 0.92f
                drawMesh(sphereMesh, e.x + fX * 1.08f, 3.1f + bob, e.z + fZ * 1.08f, coreSize, coreSize, 0.50f, 0f, 1f, coreG, 0.1f, 0.2f, 0.2f, null, 1f, 1f, 1f * p2Glow, coreG * p2Glow, 0.15f)
                drawMesh(boxMesh, e.x - rX * 1.98f, 3.45f + bob, e.z - rZ * 1.98f, 1.12f, 1.2f, 2.35f, yawDeg, 0.32f, 0.34f, 0.40f, 0.72f, 0.30f, null, 1f, 1f, eyeR * 0.45f, 0.08f, 0.06f)
                drawMesh(boxMesh, e.x + rX * 1.98f, 3.45f + bob, e.z + rZ * 1.98f, 1.12f, 1.2f, 2.35f, yawDeg, 0.32f, 0.34f, 0.40f, 0.72f, 0.30f, null, 1f, 1f, eyeR * 0.45f, 0.08f, 0.06f)
                drawMesh(boxMesh, e.x, 4.40f + bob, e.z, 1.28f, 0.74f, 1.04f, yawDeg, armorR, armorG, armorB, met, 0.32f, null, 1f, 1f, 0f, 0f, 0f)
                drawMesh(boxMesh, e.x + fX * 0.55f, 4.44f + bob, e.z + fZ * 0.55f, 0.90f, 0.24f, 0.22f, yawDeg, 1f, 0.12f, 0.12f, 0.2f, 0.2f, null, 1f, 1f, 2.1f, 0.22f, 0.18f)
                drawMesh(torusMesh, e.x, 0.2f, e.z, 4.9f, 4.9f, 0.5f, t * 50f, 1f, coreG * 0.8f, 0.1f, 0.2f, 0.2f, null, 1f, 1f, 1.5f * p2Glow, coreG * 0.9f, 0.12f, rotX = 90f)
            }
            else -> {
                val h = e.type.height
                val w = when (e.type) {
                    EnemyType.HEAVY_MECH -> 1.56f
                    EnemyType.ASSASSIN_UNIT -> 0.88f
                    EnemyType.SNIPER_BOT -> 0.84f
                    else -> 1.06f
                }
                val bob = kotlin.math.abs(swing) * 0.22f
                val rX = cos(e.yaw); val rZ = sin(e.yaw)
                val fX = sin(e.yaw); val fZ = -cos(e.yaw)
                // Grounded articulated legs
                drawMesh(boxMesh, e.x - rX * w * 0.30f, h * 0.25f + swing * 0.2f, e.z - rZ * w * 0.30f, w * 0.28f, h * 0.50f, 0.34f, yawDeg, armorR * 0.82f, armorG * 0.82f, armorB * 0.85f, met, 0.38f, null, 1f, 1f, 0f, 0f, 0f)
                drawMesh(boxMesh, e.x + rX * w * 0.30f, h * 0.25f - swing * 0.2f, e.z + rZ * w * 0.30f, w * 0.28f, h * 0.50f, 0.34f, yawDeg, armorR * 0.82f, armorG * 0.82f, armorB * 0.85f, met, 0.38f, null, 1f, 1f, 0f, 0f, 0f)
                // Armored torso with high-contrast faction shoulder markings
                drawMesh(boxMesh, e.x, h * 0.62f + bob, e.z, w, h * 0.42f, w * 0.66f, yawDeg, armorR, armorG, armorB, met, 0.34f, TextureKind.METAL_PANEL, 1f, 1f, 0f, 0f, 0f, rotX = staggerTilt)
                drawMesh(wedgeMesh, e.x - rX * w * 0.52f, h * 0.81f + bob, e.z - rZ * w * 0.52f, w * 0.38f, h * 0.16f, w * 0.58f, yawDeg, trimR, trimG, trimB, 0.38f, 0.28f, null, 1f, 1f, trimR * 0.52f, trimG * 0.52f, trimB * 0.52f)
                drawMesh(wedgeMesh, e.x + rX * w * 0.52f, h * 0.81f + bob, e.z + rZ * w * 0.52f, w * 0.38f, h * 0.16f, w * 0.58f, yawDeg, trimR, trimG, trimB, 0.38f, 0.28f, null, 1f, 1f, trimR * 0.52f, trimG * 0.52f, trimB * 0.52f)
                // Glowing chest core
                drawMesh(sphereMesh, e.x + fX * w * 0.34f, h * 0.64f + bob, e.z + fZ * w * 0.34f, 0.30f, 0.30f, 0.22f, 0f, trimR, trimG, trimB, 0.2f, 0.2f, null, 1f, 1f, trimR * 1.95f, trimG * 1.95f, trimB * 1.95f)
                // Arms & weapon barrel with recoil kick
                drawMesh(boxMesh, e.x - rX * w * 0.68f, h * 0.62f + bob, e.z - rZ * w * 0.68f, w * 0.28f, h * 0.36f, 0.48f, yawDeg, armorR * 0.78f, armorG * 0.78f, armorB * 0.82f, met, 0.36f, null, 1f, 1f, 0f, 0f, 0f)
                val barrelLen = if (e.type == EnemyType.SNIPER_BOT) 1.55f else 1.12f
                drawMesh(cylinderMesh, e.x + rX * w * 0.68f + fX * (0.28f - e.recoilKick * 0.14f), h * 0.62f + bob, e.z + rZ * w * 0.68f + fZ * (0.28f - e.recoilKick * 0.14f), w * 0.20f, barrelLen, w * 0.20f, yawDeg, 0.28f, 0.32f, 0.38f, 0.82f, 0.26f, null, 1f, 1f, 0f, 0f, 0f, rotX = 90f)
                // Head & crisp glowing optic visor
                drawMesh(boxMesh, e.x, h * 0.91f + bob, e.z, w * 0.56f, h * 0.22f, w * 0.52f, yawDeg, armorR, armorG, armorB, met, 0.32f, null, 1f, 1f, 0f, 0f, 0f)
                drawMesh(boxMesh, e.x + fX * w * 0.28f, h * 0.92f + bob, e.z + fZ * w * 0.28f, w * 0.46f, 0.13f, 0.12f, yawDeg, eyeR, eyeG, eyeB, 0.2f, 0.18f, null, 1f, 1f, eyeR * 2.1f, eyeG * 2.1f, eyeB * 2.1f)
                // Subtle training target ground ring for instant clarity
                if (e.isTrainingTarget) {
                    drawMesh(torusMesh, e.x, 0.06f, e.z, w * 1.4f, w * 1.4f, 0.3f, t * 40f, 0.2f, 0.85f, 1.0f, 0.2f, 0.2f, null, 1f, 1f, 0.2f, 0.95f, 1.2f, rotX = 90f)
                }
            }
        }
    }

    private fun drawArmoredSoldier(hero: HeroId, accentHex: Long, weapon: WeaponId, x: Float, y: Float, z: Float, yaw: Float, scale: Float, t: Float) {
        val pri = hexToRgb(hero.armorPrimaryHex)
        val acc = hexToRgb(accentHex)
        val vis = hexToRgb(hero.visorHex)
        val s = scale
        val breath = sin(t * 2.2f) * 0.025f * s
        val bulk = when (hero) {
            HeroId.TITAN -> 1.24f; HeroId.SHADOW -> 0.88f; HeroId.VALKYRIE -> 0.94f; HeroId.RANGER -> 1.0f
        }
        val rad = yaw * 0.0174533f
        val rX = cos(rad); val rZ = -sin(rad)
        val fX = sin(rad); val fZ = cos(rad)

        drawSoftShadow(x, z, 1.8f * s, 1.8f * s, 0.55f, -0.42f, 0.46f)
        drawMesh(boxMesh, x - rX * 0.22f * s * bulk, y + 0.48f * s, z - rZ * 0.22f * s * bulk, 0.28f * s * bulk, 0.92f * s, 0.32f * s, yaw, pri.first, pri.second, pri.third, 0.90f, 0.28f, TextureKind.METAL_PANEL, 1f, 2f, 0f, 0f, 0f)
        drawMesh(boxMesh, x + rX * 0.22f * s * bulk, y + 0.48f * s, z + rZ * 0.22f * s * bulk, 0.28f * s * bulk, 0.92f * s, 0.32f * s, yaw, pri.first, pri.second, pri.third, 0.90f, 0.28f, TextureKind.METAL_PANEL, 1f, 2f, 0f, 0f, 0f)
        drawMesh(boxMesh, x, y + 1.24f * s + breath, z, 0.78f * s * bulk, 0.72f * s, 0.46f * s * bulk, yaw, pri.first, pri.second, pri.third, 0.94f, 0.24f, TextureKind.METAL_PANEL, 1f, 1f, 0f, 0f, 0f)
        drawMesh(boxMesh, x - fX * 0.32f * s * bulk, y + 1.28f * s + breath, z - fZ * 0.32f * s * bulk, 0.52f * s * bulk, 0.54f * s, 0.26f * s, yaw, pri.first * 0.75f, pri.second * 0.75f, pri.third * 0.75f, 0.90f, 0.32f, null, 1f, 1f, acc.first * 0.45f, acc.second * 0.45f, acc.third * 0.45f)
        drawMesh(boxMesh, x + fX * 0.22f * s * bulk, y + 1.32f * s + breath, z + fZ * 0.22f * s * bulk, 0.46f * s * bulk, 0.14f * s, 0.08f * s, yaw, acc.first, acc.second, acc.third, 0.4f, 0.22f, null, 1f, 1f, acc.first * 1.65f, acc.second * 1.65f, acc.third * 1.65f)
        drawMesh(wedgeMesh, x - rX * 0.52f * s * bulk, y + 1.44f * s + breath, z - rZ * 0.52f * s * bulk, 0.32f * s * bulk, 0.32f * s * bulk, 0.38f * s * bulk, yaw, pri.first * 0.85f, pri.second * 0.85f, pri.third * 0.85f, 0.94f, 0.24f, null, 1f, 1f, acc.first * 0.6f, acc.second * 0.6f, acc.third * 0.6f)
        drawMesh(wedgeMesh, x + rX * 0.52f * s * bulk, y + 1.44f * s + breath, z + rZ * 0.52f * s * bulk, 0.32f * s * bulk, 0.32f * s * bulk, 0.38f * s * bulk, yaw, pri.first * 0.85f, pri.second * 0.85f, pri.third * 0.85f, 0.94f, 0.24f, null, 1f, 1f, acc.first * 0.6f, acc.second * 0.6f, acc.third * 0.6f)
        drawMesh(boxMesh, x, y + 1.78f * s + breath, z, 0.40f * s, 0.42f * s, 0.44f * s, yaw, pri.first, pri.second, pri.third, 0.95f, 0.22f, null, 1f, 1f, 0f, 0f, 0f)
        drawMesh(boxMesh, x + fX * 0.21f * s, y + 1.80f * s + breath, z + fZ * 0.21f * s, 0.32f * s, 0.12f * s, 0.08f * s, yaw, vis.first, vis.second, vis.third, 0.3f, 0.15f, null, 1f, 1f, vis.first * 1.85f, vis.second * 1.85f, vis.third * 1.85f)
        val wx = x + rX * 0.36f * s * bulk + fX * 0.38f * s
        val wz = z + rZ * 0.36f * s * bulk + fZ * 0.38f * s
        val wlen = if (weapon == WeaponId.SNIPER_RIFLE || weapon == WeaponId.ROCKET_LAUNCHER) 1.45f * s else 1.05f * s
        drawMesh(boxMesh, wx, y + 1.24f * s + breath, wz, 0.14f * s, 0.22f * s, wlen, yaw - 12f, 0.16f, 0.18f, 0.22f, 0.94f, 0.22f, null, 1f, 1f, 0f, 0f, 0f)
        drawMesh(boxMesh, wx + fX * 0.1f * s, y + 1.26f * s + breath, wz + fZ * 0.1f * s, 0.16f * s, 0.06f * s, wlen * 0.72f, yaw - 12f, acc.first, acc.second, acc.third, 0.3f, 0.18f, null, 1f, 1f, acc.first * 1.65f, acc.second * 1.65f, acc.third * 1.65f)
        drawAdditiveGlow(x + fX * 0.24f * s, y + 1.80f * s + breath, z + fZ * 0.24f * s, 0.72f * s, vis.first, vis.second, vis.third, 0.42f, 2.4f)
    }

    private fun drawFirstPersonWeapon(aspect: Float, t: Float) {
        val w = engine.activeWeapon
        val cfg = engine.progress.getWeaponConfig(w)
        val skin = engine.progress.weaponSkins[w] ?: WeaponSkin.FACTORY
        val mapId = engine.currentMap.mapId

        // Hide 3D weapon when fully zoomed inside high-magnification 4x/6x scope overlay
        if (engine.adsTransition > 0.86f && (cfg.optic == OpticAttachment.SCOPE_4X || cfg.optic == OpticAttachment.SCOPE_6X)) {
            return
        }

        Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.05f, 20f)
        Matrix.setIdentityM(viewMatrix, 0)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val moving = kotlin.math.abs(engine.moveInputX) + kotlin.math.abs(engine.moveInputY) > 0.15f
        val adsMix = engine.adsTransition
        val bobAmp = 1f - adsMix * 0.82f
        val bobX = if (moving) sin(engine.walkBobTime * 0.5f) * 0.024f * bobAmp else 0f
        val bobY = if (moving) kotlin.math.abs(cos(engine.walkBobTime * 0.5f)) * 0.021f * bobAmp else 0f

        val inspPhase = if (engine.isInspecting) 1f - (engine.inspectTimer / engine.inspectDuration).coerceIn(0f, 1f) else 0f
        val inspLift = if (engine.isInspecting) sin(inspPhase * Math.PI.toFloat()) * 0.08f else 0f
        val inspRoll = if (engine.isInspecting) sin(inspPhase * Math.PI.toFloat() * 2f) * 34f else 0f
        val inspYaw = if (engine.isInspecting) sin(inspPhase * Math.PI.toFloat()) * 32f else 0f

        // Unique mechanical reload animations per ReloadStyle
        val relP = if (engine.isReloading && engine.reloadDuration > 0f) (1f - engine.reloadTimer / engine.reloadDuration).coerceIn(0f, 1f) else 0f
        val relSin = sin(relP * Math.PI.toFloat())
        var relY = 0f; var relPitch = 0f; var relRoll = 0f; var magDrop = 0f; var boltPull = 0f
        if (engine.isReloading) {
            when (w.reloadStyle) {
                ReloadStyle.AR_MAG -> { relY = -relSin * 0.12f; relPitch = -relSin * 18f; relRoll = -relSin * 18f; magDrop = relSin * 0.22f; if (relP > 0.72f) boltPull = sin(((relP - 0.72f) / 0.28f) * Math.PI.toFloat()) }
                ReloadStyle.SMG_MAG -> { relY = -relSin * 0.09f; relPitch = -relSin * 12f; relRoll = -relSin * 28f; magDrop = relSin * 0.20f }
                ReloadStyle.SHOTGUN_SHELLS -> { relY = -0.05f; relPitch = 14f; relRoll = -22f; boltPull = sin(t * 14f).coerceAtLeast(0f) * 0.4f }
                ReloadStyle.SHOTGUN_MAG -> { relY = -relSin * 0.14f; relPitch = -relSin * 22f; relRoll = -relSin * 16f; magDrop = relSin * 0.26f }
                ReloadStyle.SNIPER_BOLT -> { relY = -relSin * 0.10f; relPitch = -relSin * 10f; relRoll = relSin * 24f; magDrop = if (relP < 0.65f) sin((relP / 0.65f) * Math.PI.toFloat()) * 0.2f else 0f; if (relP > 0.68f) boltPull = sin(((relP - 0.68f) / 0.32f) * Math.PI.toFloat()) }
                ReloadStyle.SNIPER_SEMI -> { relY = -relSin * 0.11f; relPitch = -relSin * 16f; relRoll = -relSin * 18f; magDrop = relSin * 0.20f }
                ReloadStyle.PISTOL_SLIDE -> { relY = -relSin * 0.08f; relPitch = relSin * 12f; relRoll = -relSin * 12f; magDrop = if (relP < 0.6f) sin((relP / 0.6f) * Math.PI.toFloat()) * 0.16f else 0f; if (relP > 0.65f) boltPull = sin(((relP - 0.65f) / 0.35f) * Math.PI.toFloat()) }
                ReloadStyle.MG_BOX -> { relY = -relSin * 0.16f; relPitch = -relSin * 26f; relRoll = -relSin * 12f; magDrop = relSin * 0.28f; boltPull = if (relP > 0.8f) 0.7f else 0f }
                ReloadStyle.ENERGY_CELL -> { relY = -relSin * 0.10f; relPitch = -relSin * 12f; relRoll = relSin * 36f; magDrop = relSin * 0.18f }
                ReloadStyle.ROCKET_TUBE -> { relY = -relSin * 0.14f; relPitch = relSin * 28f; relRoll = -relSin * 16f; boltPull = relSin * 0.8f }
            }
        }

        // Melee slash lunge & arc
        val meleeP = if (engine.isMeleeing) (1f - (engine.meleeTimer / 0.34f)).coerceIn(0f, 1f) else 0f
        val meleeArc = if (engine.isMeleeing) sin(meleeP * Math.PI.toFloat()) else 0f

        // Smooth hip-fire to optic-centered ADS alignment
        val opticAlignY = when (cfg.optic) {
            OpticAttachment.IRON_SIGHTS -> -0.105f
            OpticAttachment.RED_DOT -> -0.138f
            OpticAttachment.HOLO -> -0.146f
            OpticAttachment.SCOPE_2X -> -0.152f
            OpticAttachment.SCOPE_3X -> -0.158f
            OpticAttachment.SCOPE_4X, OpticAttachment.SCOPE_6X -> -0.165f
        }
        val baseX = (0.33f * (1f - adsMix)) + bobX + engine.swayX * bobAmp - meleeArc * 0.28f
        val baseY = (-0.27f + (opticAlignY + 0.27f) * adsMix) - bobY + engine.swayY * bobAmp + inspLift + relY - engine.weaponSwitchAnim * 0.24f + meleeArc * 0.08f
        val baseZ = -0.66f + adsMix * 0.14f + engine.weaponKick * 0.085f - meleeArc * 0.18f

        val pitchKick = engine.weaponKick * (if (w.categoryEnum == WeaponCategory.PISTOL) 8.5f else 6.8f) + relPitch + meleeArc * 22f
        val rollTilt = inspRoll + relRoll + (if (engine.slideTimer > 0f && adsMix < 0.3f) 14f else 0f) - meleeArc * 46f
        val yawTilt = inspYaw - meleeArc * 38f

        GLES20.glUseProgram(litProg.id)
        GLES20.glUniform3f(litProg.uLightDir, 0.45f, 0.8f, 0.35f)
        GLES20.glUniform3f(litProg.uLightColor, mapId.sunColorRgb.first, mapId.sunColorRgb.second, mapId.sunColorRgb.third)
        GLES20.glUniform3f(litProg.uAmbient, 0.44f, 0.48f, 0.58f)
        GLES20.glUniform3f(litProg.uSkyTint, mapId.skyHorizonRgb.first, mapId.skyHorizonRgb.second, mapId.skyHorizonRgb.third)
        GLES20.glUniform3f(litProg.uSkyTop, mapId.skyTopRgb.first, mapId.skyTopRgb.second, mapId.skyTopRgb.third)
        GLES20.glUniform3f(litProg.uCameraPos, 0f, 0f, 0f)
        GLES20.glUniform3f(litProg.uFogColor, 0f, 0f, 0f)
        GLES20.glUniform1f(litProg.uFogDensity, 0.0f)
        GLES20.glUniform3f(litProg.uPointPos, 0f, 0.12f, -1.2f)
        GLES20.glUniform3f(litProg.uPointColor, w.muzzleColorRgb.first, w.muzzleColorRgb.second, w.muzzleColorRgb.third)
        GLES20.glUniform1f(litProg.uPointIntensity, 1.6f + engine.weaponMuzzleFlash * 9.5f)
        GLES20.glUniform1f(litProg.uPointIntensity2, 0f)
        GLES20.glUniform1f(litProg.uAdvancedLighting, 1f)
        GLES20.glUniform1f(litProg.uGroundAo, 0f)
        GLES20.glUniform1f(litProg.uOutputLinear, if (usePostProcess) 1f else 0f)

        drawWeaponAssembly(
            w = w,
            skin = skin,
            cfg = cfg,
            tx = baseX, ty = baseY, tz = baseZ,
            rotX = pitchKick, rotY = yawTilt, rotZ = rollTilt,
            scale = 1.0f,
            t = t,
            magDrop = magDrop,
            boltPull = boltPull,
            muzzleFlash = engine.weaponMuzzleFlash,
            showLaserBeam = cfg.accessory == AccessoryAttachment.LASER_SIGHT && !engine.isReloading,
        )
    }

    private fun drawWeaponAssembly(
        w: WeaponId,
        skin: WeaponSkin,
        cfg: WeaponAttachmentLoadout,
        tx: Float, ty: Float, tz: Float,
        rotX: Float, rotY: Float, rotZ: Float,
        scale: Float,
        t: Float,
        magDrop: Float,
        boltPull: Float,
        muzzleFlash: Float,
        showLaserBeam: Boolean,
    ) {
        val bodyCol = hexToRgb(skin.primaryHex)
        val accCol = hexToRgb(skin.accentHex)
        val glowCol = w.muzzleColorRgb

        val (bw, bh, bl) = when (w.categoryEnum) {
            WeaponCategory.ASSAULT -> if (w == WeaponId.BULLPUP_RIFLE) Triple(0.11f, 0.145f, 0.58f) else Triple(0.11f, 0.14f, 0.68f)
            WeaponCategory.SMG -> Triple(0.095f, 0.125f, 0.46f)
            WeaponCategory.SHOTGUN -> Triple(0.125f, 0.145f, 0.72f)
            WeaponCategory.SNIPER -> Triple(0.095f, 0.13f, 0.94f)
            WeaponCategory.MG -> Triple(0.15f, 0.175f, 0.76f)
            WeaponCategory.PISTOL -> if (w == WeaponId.HEAVY_PISTOL) Triple(0.072f, 0.10f, 0.34f) else Triple(0.064f, 0.088f, 0.30f)
            WeaponCategory.SPECIAL -> if (w == WeaponId.ROCKET_LAUNCHER) Triple(0.20f, 0.21f, 0.88f) else Triple(0.135f, 0.165f, 0.68f)
        }
        val s = scale
        val sw = bw * s; val sh = bh * s; val sl = bl * s

        // Main receiver chassis + sloped shroud + side cooling ribs
        val mainMesh = if (w == WeaponId.ROCKET_LAUNCHER) cylinderMesh else boxMesh
        drawViewPart(mainMesh, tx, ty, tz, sw, sh, sl, if (w == WeaponId.ROCKET_LAUNCHER) rotX + 90f else rotX, rotY, rotZ, bodyCol.first, bodyCol.second, bodyCol.third, 0.78f, 0.28f, TextureKind.METAL_PANEL, 0f, 0f, 0f)
        if (w != WeaponId.ROCKET_LAUNCHER) {
            drawViewPart(wedgeMesh, tx, ty + sh * 0.56f, tz - sl * 0.16f, sw * 0.84f, sh * 0.26f, sl * 0.44f, rotX, rotY, rotZ, bodyCol.first * 0.88f, bodyCol.second * 0.88f, bodyCol.third * 0.88f, 0.82f, 0.24f, null, 0f, 0f, 0f)
            // Side rails
            drawViewPart(boxMesh, tx - sw * 0.53f, ty + 0.01f * s, tz - sl * 0.08f, 0.018f * s, sh * 0.42f, sl * 0.54f, rotX, rotY, rotZ, 0.20f, 0.23f, 0.29f, 0.85f, 0.28f, null, 0f, 0f, 0f)
            drawViewPart(boxMesh, tx + sw * 0.53f, ty + 0.01f * s, tz - sl * 0.08f, 0.018f * s, sh * 0.42f, sl * 0.54f, rotX, rotY, rotZ, 0.20f, 0.23f, 0.29f, 0.85f, 0.28f, null, 0f, 0f, 0f)
            // Moving bolt / slide piece
            drawViewPart(boxMesh, tx + sw * 0.46f, ty + sh * 0.22f, tz + boltPull * 0.10f * s, 0.025f * s, 0.032f * s, 0.10f * s, rotX, rotY, rotZ, 0.42f, 0.46f, 0.54f, 0.90f, 0.20f, null, 0f, 0f, 0f)
        }

        // Accent rail strip & rear ammo glow bar
        drawViewPart(boxMesh, tx, ty + sh * 0.50f, tz - 0.04f * s, sw * 0.50f, 0.02f * s, sl * 0.72f, rotX, rotY, rotZ, accCol.first, accCol.second, accCol.third, 0.3f, 0.22f, null, accCol.first * 1.4f, accCol.second * 1.4f, accCol.third * 1.4f)
        drawViewPart(boxMesh, tx, ty + sh * 0.20f, tz + sl * 0.44f, sw * 0.62f, 0.036f * s, 0.048f * s, rotX, rotY, rotZ, glowCol.first, glowCol.second, glowCol.third, 0.2f, 0.2f, null, glowCol.first * 1.6f, glowCol.second * 1.6f, glowCol.third * 1.6f)

        // Detachable / extended / fast magazine
        if (w.categoryEnum != WeaponCategory.SHOTGUN || w == WeaponId.AUTO_SHOTGUN) {
            val magZ = if (w == WeaponId.BULLPUP_RIFLE) tz + sl * 0.26f else if (w.categoryEnum == WeaponCategory.PISTOL) tz + sl * 0.22f else tz + 0.04f * s
            val magH = when {
                w.categoryEnum == WeaponCategory.MG -> 0.19f * s
                cfg.magazine == MagazineAttachment.EXTENDED -> 0.22f * s
                w.categoryEnum == WeaponCategory.PISTOL -> 0.14f * s
                else -> 0.165f * s
            }
            val magW = if (w.categoryEnum == WeaponCategory.MG || w == WeaponId.AUTO_SHOTGUN) sw * 0.88f else sw * 0.52f
            val magR = if (cfg.magazine == MagazineAttachment.FAST_RELOAD) 0.14f else 0.18f
            val magG = if (cfg.magazine == MagazineAttachment.FAST_RELOAD) 0.68f else 0.20f
            val magB = if (cfg.magazine == MagazineAttachment.FAST_RELOAD) 0.92f else 0.25f
            drawViewPart(boxMesh, tx, ty - sh * 0.78f - magDrop * s, magZ, magW, magH, if (w.categoryEnum == WeaponCategory.MG) 0.14f * s else 0.075f * s, rotX + 10f, rotY, rotZ, magR, magG, magB, 0.75f, 0.30f, null, 0f, 0f, 0f)
        } else {
            // Shotgun under-tube & pump forend
            drawViewPart(cylinderMesh, tx, ty - sh * 0.36f, tz - sl * 0.35f, sw * 0.34f, sl * 0.62f, sw * 0.34f, rotX + 90f, rotY, rotZ, 0.26f, 0.29f, 0.34f, 0.82f, 0.30f, null, 0f, 0f, 0f)
        }

        // Plasma / Energy cooling rings
        if (w.categoryEnum == WeaponCategory.SPECIAL && w != WeaponId.ROCKET_LAUNCHER) {
            drawViewPart(torusMesh, tx, ty + 0.01f * s, tz - sl * 0.45f, 0.16f * s, 0.16f * s, 0.12f * s, rotX, rotY, t * 90f, glowCol.first, glowCol.second, glowCol.third, 0.3f, 0.18f, null, glowCol.first * 1.9f, glowCol.second * 1.9f, glowCol.third * 1.9f)
        }

        // Barrel & visible MUZZLE attachment
        val barrelLen = sl * (if (w.categoryEnum == WeaponCategory.PISTOL) 0.42f else 0.56f)
        val barrelZ = tz - sl * 0.56f
        drawViewPart(cylinderMesh, tx, ty + 0.01f * s, barrelZ, sw * 0.36f, barrelLen, sw * 0.36f, rotX + 90f, rotY, rotZ, 0.22f, 0.25f, 0.32f, 0.88f, 0.22f, null, 0f, 0f, 0f)
        val muzzleZ = barrelZ - barrelLen * 0.52f
        val showSuppressor = w.isBuiltInSuppressed || cfg.muzzle == MuzzleAttachment.SUPPRESSOR
        when {
            showSuppressor -> drawViewPart(cylinderMesh, tx, ty + 0.01f * s, muzzleZ - 0.08f * s, sw * 0.44f, 0.22f * s, sw * 0.44f, rotX + 90f, rotY, rotZ, 0.18f, 0.20f, 0.24f, 0.72f, 0.38f, null, 0f, 0f, 0f)
            cfg.muzzle == MuzzleAttachment.FLASH_HIDER -> drawViewPart(boxMesh, tx, ty + 0.01f * s, muzzleZ - 0.03f * s, sw * 0.48f, sh * 0.32f, 0.08f * s, rotX, rotY, rotZ, 0.22f, 0.24f, 0.28f, 0.86f, 0.25f, null, 0f, 0f, 0f)
            cfg.muzzle == MuzzleAttachment.COMPENSATOR -> drawViewPart(boxMesh, tx, ty + 0.01f * s, muzzleZ - 0.035f * s, sw * 0.60f, sh * 0.44f, 0.085f * s, rotX, rotY, rotZ, 0.26f, 0.29f, 0.34f, 0.88f, 0.22f, null, 0f, 0f, 0f)
            cfg.muzzle == MuzzleAttachment.MUZZLE_BRAKE -> drawViewPart(boxMesh, tx, ty + 0.01f * s, muzzleZ - 0.04f * s, sw * 0.72f, sh * 0.40f, 0.095f * s, rotX, rotY, rotZ, 0.32f, 0.34f, 0.40f, 0.90f, 0.20f, null, 0f, 0f, 0f)
        }

        // Visible OPTIC attachment mounted on top rail
        val opticY = ty + sh * 0.78f
        val opticZ = tz - 0.04f * s
        when (cfg.optic) {
            OpticAttachment.IRON_SIGHTS -> {
                drawViewPart(boxMesh, tx, ty + sh * 0.66f, tz + sl * 0.22f, sw * 0.38f, 0.032f * s, 0.03f * s, rotX, rotY, rotZ, 0.24f, 0.28f, 0.34f, 0.86f, 0.24f, null, 0f, 0f, 0f)
                drawViewPart(boxMesh, tx, ty + sh * 0.68f, tz - sl * 0.36f, 0.012f * s, 0.044f * s, 0.02f * s, rotX, rotY, rotZ, accCol.first, accCol.second, accCol.third, 0.3f, 0.2f, null, accCol.first * 1.3f, accCol.second * 1.3f, accCol.third * 1.3f)
            }
            OpticAttachment.RED_DOT -> {
                drawViewPart(boxMesh, tx, opticY, opticZ, 0.056f * s, 0.048f * s, 0.075f * s, rotX, rotY, rotZ, 0.18f, 0.20f, 0.25f, 0.82f, 0.28f, null, 0f, 0f, 0f)
                drawViewPart(sphereMesh, tx, opticY + 0.008f * s, opticZ, 0.012f * s, 0.012f * s, 0.012f * s, rotX, rotY, rotZ, 1f, 0.18f, 0.14f, 0.2f, 0.1f, null, 2.2f, 0.22f, 0.16f)
            }
            OpticAttachment.HOLO -> {
                drawViewPart(boxMesh, tx, opticY + 0.01f * s, opticZ, 0.078f * s, 0.068f * s, 0.11f * s, rotX, rotY, rotZ, 0.18f, 0.21f, 0.26f, 0.80f, 0.28f, null, 0f, 0f, 0f)
                drawViewPart(boxMesh, tx, opticY + 0.012f * s, opticZ, 0.048f * s, 0.036f * s, 0.01f * s, rotX, rotY, rotZ, 0.22f, 0.86f, 1.0f, 0.2f, 0.1f, null, 0.24f, 1.25f, 1.75f)
            }
            OpticAttachment.SCOPE_2X, OpticAttachment.SCOPE_3X -> {
                drawViewPart(cylinderMesh, tx, opticY + 0.02f * s, opticZ, 0.054f * s, 0.18f * s, 0.054f * s, rotX + 90f, rotY, rotZ, 0.18f, 0.22f, 0.28f, 0.86f, 0.24f, null, 0f, 0f, 0f)
            }
            OpticAttachment.SCOPE_4X, OpticAttachment.SCOPE_6X -> {
                val scLen = if (cfg.optic == OpticAttachment.SCOPE_6X) 0.34f * s else 0.26f * s
                drawViewPart(cylinderMesh, tx, opticY + 0.028f * s, opticZ - 0.02f * s, 0.066f * s, scLen, 0.066f * s, rotX + 90f, rotY, rotZ, 0.16f, 0.18f, 0.24f, 0.88f, 0.22f, null, 0f, 0f, 0f)
            }
        }

        // Visible UNDERBARREL grip
        val gripZ = tz - sl * 0.28f
        when (cfg.underbarrel) {
            UnderbarrelAttachment.VERTICAL_GRIP -> drawViewPart(cylinderMesh, tx, ty - sh * 0.92f, gripZ, 0.032f * s, 0.12f * s, 0.032f * s, rotX, rotY, rotZ, 0.18f, 0.20f, 0.24f, 0.55f, 0.52f, null, 0f, 0f, 0f)
            UnderbarrelAttachment.ANGLED_GRIP -> drawViewPart(boxMesh, tx, ty - sh * 0.72f, gripZ, 0.044f * s, 0.065f * s, 0.14f * s, rotX - 28f, rotY, rotZ, 0.22f, 0.24f, 0.28f, 0.58f, 0.48f, null, 0f, 0f, 0f)
            UnderbarrelAttachment.TACTICAL_GRIP -> drawViewPart(boxMesh, tx, ty - sh * 0.82f, gripZ, 0.048f * s, 0.10f * s, 0.085f * s, rotX + 12f, rotY, rotZ, 0.20f, 0.26f, 0.34f, 0.65f, 0.40f, null, 0f, 0f, 0f)
            UnderbarrelAttachment.NONE -> {}
        }

        // Visible ACCESSORY (Laser sight + beam, Flashlight, Tactical stock)
        when (cfg.accessory) {
            AccessoryAttachment.LASER_SIGHT -> {
                drawViewPart(boxMesh, tx + sw * 0.58f, ty - 0.01f * s, tz - sl * 0.28f, 0.030f * s, 0.030f * s, 0.09f * s, rotX, rotY, rotZ, 0.18f, 0.20f, 0.24f, 0.78f, 0.28f, null, 1.4f, 0.18f, 0.18f)
                if (showLaserBeam) {
                    drawViewPart(cylinderMesh, tx + sw * 0.58f, ty - 0.01f * s, tz - sl * 0.28f - 1.2f * s, 0.006f * s, 2.4f * s, 0.006f * s, rotX + 90f, rotY, rotZ, 1f, 0.12f, 0.12f, 0.1f, 0.1f, null, 2.2f, 0.18f, 0.14f)
                }
            }
            AccessoryAttachment.FLASHLIGHT -> {
                drawViewPart(cylinderMesh, tx - sw * 0.62f, ty - 0.01f * s, tz - sl * 0.30f, 0.038f * s, 0.11f * s, 0.038f * s, rotX + 90f, rotY, rotZ, 0.22f, 0.24f, 0.30f, 0.85f, 0.24f, null, 0.85f, 0.92f, 1.0f)
            }
            AccessoryAttachment.TACTICAL_STOCK -> {
                drawViewPart(boxMesh, tx, ty - 0.02f * s, tz + sl * 0.68f, sw * 0.56f, sh * 0.72f, 0.22f * s, rotX, rotY, rotZ, bodyCol.first * 0.9f, bodyCol.second * 0.9f, bodyCol.third * 0.9f, 0.68f, 0.42f, null, 0f, 0f, 0f)
            }
            AccessoryAttachment.NONE -> {}
        }

        // Scaled additive starburst muzzle flash
        if (muzzleFlash > 0.06f) {
            val f = muzzleFlash
            val flashZ = muzzleZ - (if (showSuppressor) 0.18f else 0.08f) * s
            GLES20.glDepthMask(false)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            drawViewGlowRaw(tx, ty + 0.01f * s, flashZ, 0.54f * f * s, glowCol.first, glowCol.second, glowCol.third, 0.86f * f, 1.8f)
            drawViewGlowRaw(tx, ty + 0.01f * s, flashZ, 0.26f * f * s, 1f, 0.96f, 0.85f, 0.95f * f, 1.4f)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(true)
        }
    }

    private fun drawViewPart(
        mesh: Mesh, tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        rotX: Float, rotY: Float, rotZ: Float,
        r: Float, g: Float, b: Float, metallic: Float, roughness: Float,
        tex: TextureKind?,
        er: Float, eg: Float, eb: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        submitLitMesh(mesh, r, g, b, metallic, roughness, tex, 1.5f, 1.5f, er, eg, eb)
    }

    private fun drawSkyDome(mapId: MapId, glow: Float, time: Float) {
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProg.id)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX, camY, camZ)
        Matrix.scaleM(modelMatrix, 0, 170f, 170f, 170f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(skyProg.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(skyProg.uTopColor, mapId.skyTopRgb.first, mapId.skyTopRgb.second, mapId.skyTopRgb.third)
        GLES20.glUniform3f(skyProg.uHorizonColor, mapId.skyHorizonRgb.first, mapId.skyHorizonRgb.second, mapId.skyHorizonRgb.third)
        GLES20.glUniform3f(skyProg.uSunColor, mapId.sunColorRgb.first, mapId.sunColorRgb.second, mapId.sunColorRgb.third)
        GLES20.glUniform3f(skyProg.uSunDir, mapId.sunDir.first, mapId.sunDir.second, mapId.sunDir.third)
        GLES20.glUniform1f(skyProg.uGlow, glow)
        GLES20.glUniform1f(skyProg.uTime, time)

        GLES20.glEnableVertexAttribArray(skyProg.aPos)
        GLES20.glVertexAttribPointer(skyProg.aPos, 3, GLES20.GL_FLOAT, false, 0, sphereMesh.vertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sphereMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(skyProg.aPos)
        GLES20.glDepthMask(true)
    }

    private fun bindLitUniforms(
        mapId: MapId,
        p1Pos: Triple<Float, Float, Float>, p1Col: Triple<Float, Float, Float>, p1Int: Float,
        p2Pos: Triple<Float, Float, Float>, p2Col: Triple<Float, Float, Float>, p2Int: Float,
        groundAo: Float,
    ) {
        GLES20.glUseProgram(litProg.id)
        GLES20.glUniform3f(litProg.uLightDir, mapId.sunDir.first, mapId.sunDir.second, mapId.sunDir.third)
        GLES20.glUniform3f(litProg.uLightColor, mapId.sunColorRgb.first, mapId.sunColorRgb.second, mapId.sunColorRgb.third)
        GLES20.glUniform3f(litProg.uAmbient, mapId.ambientRgb.first, mapId.ambientRgb.second, mapId.ambientRgb.third)
        GLES20.glUniform3f(litProg.uSkyTint, mapId.skyHorizonRgb.first, mapId.skyHorizonRgb.second, mapId.skyHorizonRgb.third)
        GLES20.glUniform3f(litProg.uSkyTop, mapId.skyTopRgb.first, mapId.skyTopRgb.second, mapId.skyTopRgb.third)
        GLES20.glUniform3f(litProg.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(litProg.uFogColor, mapId.fogColorRgb.first, mapId.fogColorRgb.second, mapId.fogColorRgb.third)
        GLES20.glUniform1f(litProg.uFogDensity, mapId.fogDensity / engine.settings.graphicsPreset.fogDistanceScale)
        GLES20.glUniform3f(litProg.uPointPos, p1Pos.first, p1Pos.second, p1Pos.third)
        GLES20.glUniform3f(litProg.uPointColor, p1Col.first, p1Col.second, p1Col.third)
        GLES20.glUniform1f(litProg.uPointIntensity, p1Int)
        GLES20.glUniform3f(litProg.uPointPos2, p2Pos.first, p2Pos.second, p2Pos.third)
        GLES20.glUniform3f(litProg.uPointColor2, p2Col.first, p2Col.second, p2Col.third)
        GLES20.glUniform1f(litProg.uPointIntensity2, p2Int)
        val adv = when (engine.settings.graphicsPreset) {
            GraphicsPreset.LOW -> 0.0f
            GraphicsPreset.MEDIUM -> 0.45f
            GraphicsPreset.HIGH, GraphicsPreset.ULTRA -> 1.0f
        }
        GLES20.glUniform1f(litProg.uAdvancedLighting, adv)
        GLES20.glUniform1f(litProg.uGroundAo, groundAo)
        GLES20.glUniform1f(litProg.uOutputLinear, if (usePostProcess) 1f else 0f)
    }

    private fun drawMesh(
        mesh: Mesh, tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float, rotY: Float,
        r: Float, g: Float, b: Float, metallic: Float, roughness: Float,
        tex: TextureKind?, uvX: Float, uvY: Float,
        er: Float, eg: Float, eb: Float,
        rotX: Float = 0f,
    ) {
        GLES20.glUseProgram(litProg.id)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        submitLitMesh(mesh, r, g, b, metallic, roughness, tex, uvX, uvY, er, eg, eb)
    }

    private fun submitLitMesh(
        mesh: Mesh,
        r: Float, g: Float, b: Float, metallic: Float, roughness: Float,
        tex: TextureKind?, uvX: Float, uvY: Float,
        er: Float, eg: Float, eb: Float,
    ) {
        GLES20.glUniformMatrix4fv(litProg.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(litProg.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(litProg.uColor, r, g, b, 1f)
        GLES20.glUniform3f(litProg.uEmissive, er, eg, eb)
        GLES20.glUniform1f(litProg.uMetallic, metallic)
        GLES20.glUniform1f(litProg.uRoughness, roughness)
        GLES20.glUniform2f(litProg.uUvScale, uvX, uvY)
        if (tex != null) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.get(tex))
            GLES20.glUniform1i(litProg.uTex, 0)
            GLES20.glUniform1f(litProg.uUseTex, 1f)

            val nId = textures.getNormal(tex)
            if (nId != 0) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, nId)
                GLES20.glUniform1i(litProg.uNormalMap, 1)
                GLES20.glUniform1f(litProg.uUseNormalMap, 1f)
                GLES20.glUniform1f(litProg.uNormalStrength, if (tex == TextureKind.WALL_CONCRETE) 0.92f else 0.72f)
            } else {
                GLES20.glUniform1f(litProg.uUseNormalMap, 0f)
            }
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        } else {
            GLES20.glUniform1f(litProg.uUseTex, 0f)
            GLES20.glUniform1f(litProg.uUseNormalMap, 0f)
        }
        GLES20.glEnableVertexAttribArray(litProg.aPos)
        GLES20.glVertexAttribPointer(litProg.aPos, 3, GLES20.GL_FLOAT, false, 0, mesh.vertices)
        GLES20.glEnableVertexAttribArray(litProg.aNormal)
        GLES20.glVertexAttribPointer(litProg.aNormal, 3, GLES20.GL_FLOAT, false, 0, mesh.normals)
        GLES20.glEnableVertexAttribArray(litProg.aUv)
        GLES20.glVertexAttribPointer(litProg.aUv, 2, GLES20.GL_FLOAT, false, 0, mesh.uvs)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(litProg.aPos)
        GLES20.glDisableVertexAttribArray(litProg.aNormal)
        GLES20.glDisableVertexAttribArray(litProg.aUv)
    }

    // Soft feathered ground shadow elongated subtly opposite the sun direction
    private fun drawSoftShadow(tx: Float, tz: Float, sx: Float, sz: Float, sunX: Float, sunZ: Float, alpha: Float) {
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(radialProg.id)
        val offX = -sunX * sx * 0.14f
        val offZ = -sunZ * sz * 0.14f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx + offX, 0.028f, tz + offZ)
        Matrix.scaleM(modelMatrix, 0, sx * 1.15f, 1f, sz * 1.15f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(radialProg.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(radialProg.uColor, 0.01f, 0.02f, 0.04f, alpha)
        GLES20.glUniform1f(radialProg.uPower, 1.85f)
        drawRadialMesh(flatQuad)
        GLES20.glDepthMask(true)
    }

    private fun drawSoftDecal(tx: Float, ty: Float, tz: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float) {
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(radialProg.id)
        drawRadialDisc(tx, ty, tz, size, size, r, g, b, alpha, 1.7f)
        GLES20.glDepthMask(true)
    }

    private fun drawRadialDisc(tx: Float, ty: Float, tz: Float, sx: Float, sz: Float, r: Float, g: Float, b: Float, alpha: Float, power: Float) {
        GLES20.glUseProgram(radialProg.id)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.scaleM(modelMatrix, 0, sx, 1f, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(radialProg.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(radialProg.uColor, r, g, b, alpha)
        GLES20.glUniform1f(radialProg.uPower, power)
        drawRadialMesh(flatQuad)
    }

    private fun drawAdditiveGlow(tx: Float, ty: Float, tz: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float, power: Float) {
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        drawAdditiveGlowRaw(tx, ty, tz, size, r, g, b, alpha, power)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun drawAdditiveGlowRaw(tx: Float, ty: Float, tz: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float, power: Float) {
        GLES20.glUseProgram(radialProg.id)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        val yaw = atan2(camX - tx, camZ - tz) * 57.2958f
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, size, size, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(radialProg.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(radialProg.uColor, r, g, b, alpha)
        GLES20.glUniform1f(radialProg.uPower, power)
        drawRadialMesh(billboardQuad)
    }

    private fun drawViewGlowRaw(tx: Float, ty: Float, tz: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float, power: Float) {
        GLES20.glUseProgram(radialProg.id)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.scaleM(modelMatrix, 0, size, size, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(radialProg.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(radialProg.uColor, r, g, b, alpha)
        GLES20.glUniform1f(radialProg.uPower, power)
        drawRadialMesh(billboardQuad)
    }

    private fun drawRadialMesh(mesh: Mesh) {
        GLES20.glEnableVertexAttribArray(radialProg.aPos)
        GLES20.glVertexAttribPointer(radialProg.aPos, 3, GLES20.GL_FLOAT, false, 0, mesh.vertices)
        GLES20.glEnableVertexAttribArray(radialProg.aUv)
        GLES20.glVertexAttribPointer(radialProg.aUv, 2, GLES20.GL_FLOAT, false, 0, mesh.uvs)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(radialProg.aPos)
        GLES20.glDisableVertexAttribArray(radialProg.aUv)
    }

    private fun drawUnlitFlatBox(tx: Float, ty: Float, tz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, a: Float) {
        GLES20.glUseProgram(unlitProg.id)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(unlitProg.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(unlitProg.uColor, r, g, b, a)
        GLES20.glEnableVertexAttribArray(unlitProg.aPos)
        GLES20.glVertexAttribPointer(unlitProg.aPos, 3, GLES20.GL_FLOAT, false, 0, boxMesh.vertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, boxMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(unlitProg.aPos)
    }

    private fun hexToRgb(hex: Long): Triple<Float, Float, Float> =
        Triple(((hex shr 16) and 0xFF) / 255f, ((hex shr 8) and 0xFF) / 255f, (hex and 0xFF) / 255f)
}
