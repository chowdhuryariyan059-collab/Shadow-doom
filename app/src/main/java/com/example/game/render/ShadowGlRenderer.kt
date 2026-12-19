package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.engine.BattleRoyaleEngine
import com.example.game.engine.BuildingKind
import com.example.game.model.HudSnapshot
import com.example.game.model.LootKind
import com.example.game.model.MatchPhase
import com.example.game.model.WeaponType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-accelerated OpenGL ES 2.0 3D renderer for Shadow arhan MAX.
 * Features directional golden-hour lighting, exponential dusk atmospheric fog,
 * sculpted island terrain, ocean, buildings, foliage, articulated 3D soldier rigs,
 * 3D parachute canopy, supply plane, first-person weapon viewmodel, glowing safe zone dome,
 * loot beacons, shield walls, tracers, and particle sparks.
 */
class ShadowGlRenderer(
    private val engine: BattleRoyaleEngine,
    private val onSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private var litProgram = 0
    private var unlitProgram = 0

    // Lit shader handles
    private var uLitMvp = 0
    private var uLitModel = 0
    private var uLitColor = 0
    private var uLitFogColor = 0
    private var uLitFogDensity = 0
    private var uLitLightDir = 0
    private var uLitUseVertexColor = 0
    private var aLitPos = 0
    private var aLitNormal = 0
    private var aLitColor = 0

    // Unlit/Emissive shader handles
    private var uUnlitMvp = 0
    private var uUnlitColor = 0
    private var aUnlitPos = 0

    // Static batched world buffers
    private var terrainBuf: FloatBuffer? = null
    private var terrainVertCount = 0
    private var staticWorldBuf: FloatBuffer? = null
    private var staticWorldVertCount = 0
    private var oceanBuf: FloatBuffer? = null
    private var unitCubeBuf: FloatBuffer? = null
    private var zoneRingBuf: FloatBuffer? = null
    private var zoneVertCount = 0
    private var dynamicLineBuf: FloatBuffer? = null

    // Matrices & timing
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16)

    private var aspectRatio = 0.56f
    private var lastFrameNs = 0L
    private var lastHudEmitNs = 0L
    private var animTime = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.11f, 0.14f, 0.24f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        Matrix.setIdentityM(identityMatrix, 0)
        compileShaders()
        buildUnitCube()
        buildOceanPlane()
        buildTerrainMesh()
        buildStaticWorldMesh()
        buildZoneCylinder()
        dynamicLineBuf = ByteBuffer.allocateDirect(4096 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        lastFrameNs = System.nanoTime()
        lastHudEmitNs = lastFrameNs
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        animTime += dt

        engine.step(dt)

        if (now - lastHudEmitNs >= 48_000_000L) {
            lastHudEmitNs = now
            onSnapshot(engine.buildSnapshot())
        }

        // Dynamic camera FOV for AWM/AR ADS scope zoom
        val targetFov = when {
            engine.phase == MatchPhase.PLANE -> 70f
            engine.phase == MatchPhase.PARACHUTE -> 74f
            engine.isScoped -> engine.activeSlot.type.scopeFov
            else -> 64f
        }
        Matrix.perspectiveM(projMatrix, 0, targetFov, aspectRatio, 0.15f, 760f)

        // Update camera view
        val p = engine.player
        val eyeY: Float
        val camX: Float
        val camZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        val shake = engine.screenShake
        val shakeX = sin(animTime * 57f) * shake * 0.25f
        val shakeY = cos(animTime * 63f) * shake * 0.22f

        when (engine.phase) {
            MatchPhase.PLANE -> {
                val fx = -sin(engine.planeYawRad)
                val fz = -cos(engine.planeYawRad)
                camX = engine.planeX - fx * 26f
                eyeY = engine.planeY + 12f
                camZ = engine.planeZ - fz * 26f
                lookX = engine.planeX + fx * 18f
                lookY = engine.planeY - 4f
                lookZ = engine.planeZ + fz * 18f
            }
            MatchPhase.PARACHUTE -> {
                val fx = -sin(engine.playerYawRad)
                val fz = -cos(engine.playerYawRad)
                camX = p.x - fx * 12f + shakeX
                eyeY = p.y + 5.8f + shakeY
                camZ = p.z - fz * 12f
                lookX = p.x + fx * 24f
                lookY = p.y - 10f
                lookZ = p.z + fz * 24f
            }
            else -> {
                val bob = if (engine.isScoped) 0f else sin(engine.gunBob) * 0.05f
                val crouchDrop = if (engine.isCrouching) -0.62f else 0f
                camX = p.x + shakeX
                eyeY = p.y + 1.98f + crouchDrop + bob + shakeY
                camZ = p.z
                val dx = -sin(engine.playerYawRad) * cos(engine.playerPitchRad)
                val dy = sin(engine.playerPitchRad)
                val dz = -cos(engine.playerYawRad) * cos(engine.playerPitchRad)
                lookX = camX + dx * 20f
                lookY = eyeY + dy * 20f
                lookZ = camZ + dz * 20f
            }
        }
        Matrix.setLookAtM(viewMatrix, 0, camX, eyeY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Golden-hour dusk horizon clear color
        val skyFogR = 0.24f
        val skyFogG = 0.27f
        val skyFogB = 0.40f
        GLES20.glClearColor(skyFogR, skyFogG, skyFogB, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // --- LIT PASS ---
        GLES20.glUseProgram(litProgram)
        GLES20.glUniform3f(uLitFogColor, skyFogR, skyFogG, skyFogB)
        GLES20.glUniform1f(uLitFogDensity, if (engine.settings.ultraGraphics) 0.0046f else 0.0062f)
        GLES20.glUniform3f(uLitLightDir, 0.56f, 0.72f, 0.40f)

        // Draw sky sunset backdrop dome as tinted giant cube or sun glow
        drawTerrainAndStaticWorld()
        drawOcean()
        drawAirdrops()
        drawLootItems()
        drawFighters()

        if (engine.phase == MatchPhase.PLANE) {
            drawSupplyPlane()
        }
        if (engine.phase == MatchPhase.PARACHUTE && engine.parachuteOpen) {
            drawParachuteCanopy(p.x, p.y + 4.2f, p.z, p.yawRad)
        }

        // --- TRANSPARENT / EMISSIVE PASS ---
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        drawSunGlow(camX, eyeY, camZ)
        drawShieldWalls()
        drawSafeZoneCylinder()
        drawTracers()
        drawParticles()
        drawAirdropBeacons()

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        // --- FIRST-PERSON 3D WEAPON VIEWMODEL ---
        if (engine.phase == MatchPhase.COMBAT && engine.player.alive && !engine.isScoped) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            drawWeaponViewmodel(engine.activeSlot.type)
        }
    }

    private fun drawTerrainAndStaticWorld() {
        GLES20.glUniformMatrix4fv(uLitModel, 1, false, identityMatrix, 0)
        GLES20.glUniformMatrix4fv(uLitMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(uLitUseVertexColor, 1.0f)
        GLES20.glUniform4f(uLitColor, 1f, 1f, 1f, 1f)

        terrainBuf?.let { bindAndDrawInterleaved(it, terrainVertCount) }
        staticWorldBuf?.let { bindAndDrawInterleaved(it, staticWorldVertCount) }
    }

    private fun drawOcean() {
        oceanBuf?.let {
            GLES20.glUniformMatrix4fv(uLitModel, 1, false, identityMatrix, 0)
            GLES20.glUniformMatrix4fv(uLitMvp, 1, false, vpMatrix, 0)
            GLES20.glUniform1f(uLitUseVertexColor, 0.0f)
            val shimmer = 0.04f * sin(animTime * 1.4f)
            GLES20.glUniform4f(uLitColor, 0.06f, 0.25f + shimmer * 0.4f, 0.42f + shimmer, 1f)
            bindAndDrawInterleaved(it, 6)
        }
    }

    private fun drawFighters() {
        val cube = unitCubeBuf ?: return
        GLES20.glUniform1f(uLitUseVertexColor, 0.0f)
        cube.position(0)
        GLES20.glVertexAttribPointer(aLitPos, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aLitPos)
        cube.position(3)
        GLES20.glVertexAttribPointer(aLitNormal, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aLitNormal)
        GLES20.glDisableVertexAttribArray(aLitColor)

        val fighters = engine.fighters
        val px = engine.player.x
        val pz = engine.player.z
        val yawDegBase = 57.29578f

        for (i in 1 until fighters.size) {
            val f = fighters[i]
            if (!f.alive) continue
            val dx = f.x - px
            val dz = f.z - pz
            if (dx * dx + dz * dz > 265f * 265f) continue

            val yawDeg = f.yawRad * yawDegBase
            val stride = sin(f.movePhase) * 0.42f
            val flash = f.hitFlash

            val bodyR = if (flash > 0.2f) 1f else f.skin.bodyRgb[0]
            val bodyG = if (flash > 0.2f) 0.85f else f.skin.bodyRgb[1]
            val bodyB = if (flash > 0.2f) 0.85f else f.skin.bodyRgb[2]
            val trimR = f.skin.trimRgb[0]
            val trimG = f.skin.trimRgb[1]
            val trimB = f.skin.trimRgb[2]

            // Legs
            drawBoxPart(f.x, f.y + 0.48f, f.z, yawDeg, -0.18f, 0f, stride * 0.35f, 0.24f, 0.92f, 0.26f, bodyR, bodyG, bodyB)
            drawBoxPart(f.x, f.y + 0.48f, f.z, yawDeg, 0.18f, 0f, -stride * 0.35f, 0.24f, 0.92f, 0.26f, bodyR, bodyG, bodyB)

            // Torso armor
            drawBoxPart(f.x, f.y + 1.32f, f.z, yawDeg, 0f, 0f, 0f, 0.68f, 0.82f, 0.40f, bodyR, bodyG, bodyB)
            // Glowing armor trim / chest crest (ally gets green-cyan highlight)
            if (f.teamId == 0) {
                drawBoxPart(f.x, f.y + 1.38f, f.z, yawDeg, 0f, 0f, -0.22f, 0.48f, 0.24f, 0.08f, 0.12f, 0.95f, 0.55f)
            } else {
                drawBoxPart(f.x, f.y + 1.38f, f.z, yawDeg, 0f, 0f, -0.22f, 0.48f, 0.20f, 0.08f, trimR, trimG, trimB)
            }

            // Head + glowing visor
            drawBoxPart(f.x, f.y + 2.02f, f.z, yawDeg, 0f, 0f, 0f, 0.44f, 0.46f, 0.44f, bodyR * 0.9f, bodyG * 0.9f, bodyB * 0.9f)
            drawBoxPart(f.x, f.y + 2.04f, f.z, yawDeg, 0f, 0f, -0.23f, 0.38f, 0.13f, 0.08f, f.skin.visorRgb[0], f.skin.visorRgb[1], f.skin.visorRgb[2])

            // Weapon held forward
            drawBoxPart(f.x, f.y + 1.36f, f.z, yawDeg, 0.34f, 0f, -0.52f, 0.14f, 0.18f, 0.95f, 0.18f, 0.20f, 0.23f)

            // Ally diamond marker above head
            if (f.teamId == 0) {
                drawBoxPart(f.x, f.y + 2.85f + sin(animTime * 4f) * 0.1f, f.z, animTime * 90f, 0f, 0f, 0f, 0.26f, 0.26f, 0.26f, 0.1f, 1f, 0.65f)
            }
        }
    }

    private fun drawAirdrops() {
        val cube = unitCubeBuf ?: return
        GLES20.glUniform1f(uLitUseVertexColor, 0.0f)
        bindLitCube(cube)
        engine.world.airdrops.forEach { drop ->
            if (drop.opened) return@forEach
            drawBoxPart(drop.x, drop.y + 1.0f, drop.z, 0f, 0f, 0f, 0f, 2.2f, 1.9f, 2.2f, 0.85f, 0.18f, 0.15f)
            drawBoxPart(drop.x, drop.y + 2.0f, drop.z, 0f, 0f, 0f, 0f, 2.3f, 0.32f, 2.3f, 0.12f, 0.56f, 0.92f)
        }
    }

    private fun drawLootItems() {
        val cube = unitCubeBuf ?: return
        GLES20.glUniform1f(uLitUseVertexColor, 0.0f)
        bindLitCube(cube)
        val px = engine.player.x
        val pz = engine.player.z
        val spin = animTime * 80f
        val bob = sin(animTime * 3.5f) * 0.18f
        for (i in engine.lootItems.indices) {
            val item = engine.lootItems[i]
            if (item.picked) continue
            val dx = item.x - px
            val dz = item.z - pz
            if (dx * dx + dz * dz > 85f * 85f) continue
            val (r, g, b) = when (item.kind) {
                LootKind.WEAPON -> Triple(1.0f, 0.72f, 0.15f)
                LootKind.MEDKIT -> Triple(0.14f, 0.92f, 0.55f)
                LootKind.ARMOR_PLATE -> Triple(0.10f, 0.75f, 1.0f)
                LootKind.UPGRADE_CHIP -> Triple(0.86f, 0.35f, 1.0f)
                LootKind.SHIELD_WALL -> Triple(0.0f, 0.92f, 0.98f)
                LootKind.AMMO -> Triple(0.85f, 0.78f, 0.45f)
            }
            val sx = if (item.kind == LootKind.WEAPON) 1.0f else 0.65f
            val sy = if (item.kind == LootKind.WEAPON) 0.32f else 0.55f
            drawBoxPart(item.x, item.y + 0.35f + bob, item.z, spin + i * 25f, 0f, 0f, 0f, sx, sy, 0.48f, r, g, b)
        }
    }

    private fun drawSupplyPlane() {
        val cube = unitCubeBuf ?: return
        GLES20.glUniform1f(uLitUseVertexColor, 0.0f)
        bindLitCube(cube)
        val yawDeg = engine.planeYawRad * 57.29578f
        // Fuselage
        drawBoxPart(engine.planeX, engine.planeY, engine.planeZ, yawDeg, 0f, 0f, 0f, 3.6f, 3.2f, 18f, 0.28f, 0.33f, 0.38f)
        // Main wings
        drawBoxPart(engine.planeX, engine.planeY + 1.4f, engine.planeZ, yawDeg, 0f, 0f, 0.5f, 24f, 0.5f, 4.2f, 0.35f, 0.39f, 0.44f)
        // Tail fin
        drawBoxPart(engine.planeX, engine.planeY + 3.2f, engine.planeZ, yawDeg, 0f, 0f, 8.2f, 0.6f, 4.6f, 3.2f, 0.85f, 0.42f, 0.12f)
        // Accent stripe
        drawBoxPart(engine.planeX, engine.planeY + 0.2f, engine.planeZ, yawDeg, 0f, 0f, 0f, 3.7f, 0.45f, 17f, 1.0f, 0.66f, 0.12f)
    }

    private fun drawParachuteCanopy(x: Float, y: Float, z: Float, yawRad: Float) {
        val cube = unitCubeBuf ?: return
        GLES20.glUniform1f(uLitUseVertexColor, 0.0f)
        bindLitCube(cube)
        val yawDeg = yawRad * 57.29578f
        val trim = engine.playerSkin.trimRgb
        drawBoxPart(x, y, z, yawDeg, 0f, 0f, 0f, 5.2f, 0.85f, 3.4f, trim[0], trim[1], trim[2])
        drawBoxPart(x, y - 0.15f, z, yawDeg, 0f, 0f, 0f, 5.4f, 0.35f, 1.4f, 0.12f, 0.14f, 0.18f)
    }

    private fun drawWeaponViewmodel(weapon: WeaponType) {
        val cube = unitCubeBuf ?: return
        GLES20.glUseProgram(litProgram)
        GLES20.glUniform1f(uLitFogDensity, 0.0f)
        GLES20.glUniform1f(uLitUseVertexColor, 0.0f)
        GLES20.glUniform3f(uLitLightDir, 0.4f, 0.8f, 0.6f)
        bindLitCube(cube)

        // Independent viewmodel projection matrix (fixed camera at origin)
        val vmProj = FloatArray(16)
        Matrix.perspectiveM(vmProj, 0, 56f, aspectRatio, 0.05f, 20f)

        val bobX = cos(engine.gunBob * 0.5f) * 0.015f
        val bobY = sin(engine.gunBob) * 0.018f
        val recoilZ = engine.gunRecoil * 0.11f
        val recoilPitch = engine.gunRecoil * 9.5f
        val baseColor = weapon.glColorRgb
        val trim = engine.playerSkin.trimRgb

        fun drawVmPart(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0.30f + bobX, -0.28f + bobY, -0.62f + recoilZ)
            Matrix.rotateM(modelMatrix, 0, recoilPitch, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, -5f, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, ox, oy, oz)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vmProj, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uLitModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uLitMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(uLitColor, r, g, b, 1f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }

        // Receiver body
        drawVmPart(0f, 0f, 0f, 0.085f, 0.10f, 0.42f, 0.14f, 0.16f, 0.20f)
        // Barrel length & accent by weapon type
        val barrelLen = when (weapon) {
            WeaponType.AWM -> 0.56f
            WeaponType.AK47 -> 0.34f
            WeaponType.M4A1 -> 0.32f
            WeaponType.M1887 -> 0.38f
            WeaponType.MP40 -> 0.18f
        }
        drawVmPart(0f, 0.025f, -0.20f - barrelLen * 0.4f, 0.036f, 0.036f, barrelLen, 0.22f, 0.24f, 0.28f)
        // Handguard / wood or tactical color
        drawVmPart(0f, 0.005f, -0.18f, 0.092f, 0.07f, 0.22f, baseColor[0], baseColor[1], baseColor[2])
        // Glowing legendary skin trim rail
        drawVmPart(0f, 0.056f, -0.05f, 0.05f, 0.016f, 0.32f, trim[0], trim[1], trim[2])
        // Magazine
        drawVmPart(0f, -0.11f, -0.06f, 0.055f, 0.15f, 0.09f, baseColor[0] * 0.9f, baseColor[1] * 0.9f, baseColor[2] * 0.9f)
        // Sniper scope tube for AWM / holo sight for rifles
        if (weapon == WeaponType.AWM) {
            drawVmPart(0f, 0.10f, -0.04f, 0.062f, 0.062f, 0.26f, 0.11f, 0.13f, 0.16f)
        } else {
            drawVmPart(0f, 0.082f, 0.02f, 0.046f, 0.036f, 0.06f, trim[0], trim[1], trim[2])
        }

        // Muzzle flash star burst!
        if (engine.muzzleFlash > 0.1f) {
            GLES20.glUseProgram(unlitProgram)
            val s = 0.16f * engine.muzzleFlash
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0.30f + bobX, -0.25f + bobY, -0.82f - barrelLen * 0.85f + recoilZ)
            Matrix.rotateM(modelMatrix, 0, animTime * 420f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, s * 1.4f, s * 1.4f, s * 0.6f)
            Matrix.multiplyMM(mvpMatrix, 0, vmProj, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(uUnlitColor, 1f, 0.84f, 0.28f, engine.muzzleFlash)
            cube.position(0)
            GLES20.glVertexAttribPointer(aUnlitPos, 3, GLES20.GL_FLOAT, false, 36, cube)
            GLES20.glEnableVertexAttribArray(aUnlitPos)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }
    }

    private fun drawSafeZoneCylinder() {
        val buf = zoneRingBuf ?: return
        GLES20.glUseProgram(unlitProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, engine.zoneCenterX, -2f, engine.zoneCenterZ)
        Matrix.scaleM(modelMatrix, 0, engine.zoneRadius, 1f, engine.zoneRadius)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
        val pulse = 0.30f + 0.09f * sin(animTime * 3.8f)
        GLES20.glUniform4f(uUnlitColor, 0.06f, 0.68f, 1.0f, pulse)
        buf.position(0)
        GLES20.glVertexAttribPointer(aUnlitPos, 3, GLES20.GL_FLOAT, false, 0, buf)
        GLES20.glEnableVertexAttribArray(aUnlitPos)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, zoneVertCount)
    }

    private fun drawShieldWalls() {
        val cube = unitCubeBuf ?: return
        GLES20.glUseProgram(unlitProgram)
        cube.position(0)
        GLES20.glVertexAttribPointer(aUnlitPos, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aUnlitPos)
        for (i in engine.world.shieldWalls.indices) {
            val sw = engine.world.shieldWalls[i]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sw.x, sw.y + 1.45f, sw.z)
            Matrix.rotateM(modelMatrix, 0, sw.yawRad * 57.29578f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 5.2f, 2.9f, 0.45f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(uUnlitColor, 0.0f, 0.85f, 1.0f, 0.52f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }
    }

    private fun drawAirdropBeacons() {
        val cube = unitCubeBuf ?: return
        GLES20.glUseProgram(unlitProgram)
        cube.position(0)
        GLES20.glVertexAttribPointer(aUnlitPos, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aUnlitPos)
        engine.world.airdrops.forEach { drop ->
            if (drop.opened) return@forEach
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, drop.x, drop.y + 28f, drop.z)
            Matrix.scaleM(modelMatrix, 0, 0.8f, 54f, 0.8f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(uUnlitColor, 1.0f, 0.45f, 0.12f, 0.28f + 0.1f * sin(animTime * 4f))
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }
    }

    private fun drawSunGlow(camX: Float, camY: Float, camZ: Float) {
        val cube = unitCubeBuf ?: return
        GLES20.glUseProgram(unlitProgram)
        cube.position(0)
        GLES20.glVertexAttribPointer(aUnlitPos, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aUnlitPos)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX + 260f, camY + 125f, camZ + 185f)
        Matrix.scaleM(modelMatrix, 0, 38f, 38f, 38f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(uUnlitColor, 1.0f, 0.78f, 0.40f, 0.88f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun drawTracers() {
        val tracers = engine.tracers
        val buf = dynamicLineBuf ?: return
        if (tracers.isEmpty()) return
        GLES20.glUseProgram(unlitProgram)
        GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, vpMatrix, 0)
        GLES20.glLineWidth(4.5f)
        for (i in tracers.indices) {
            val t = tracers[i]
            buf.clear()
            buf.put(t.sx).put(t.sy).put(t.sz)
            buf.put(t.ex).put(t.ey).put(t.ez)
            buf.position(0)
            GLES20.glUniform4f(uUnlitColor, t.r, t.g, t.b, (t.ttl / t.maxTtl).coerceIn(0f, 1f))
            GLES20.glVertexAttribPointer(aUnlitPos, 3, GLES20.GL_FLOAT, false, 0, buf)
            GLES20.glEnableVertexAttribArray(aUnlitPos)
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, 2)
        }
    }

    private fun drawParticles() {
        val cube = unitCubeBuf ?: return
        val particles = engine.particles
        if (particles.isEmpty()) return
        GLES20.glUseProgram(unlitProgram)
        cube.position(0)
        GLES20.glVertexAttribPointer(aUnlitPos, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aUnlitPos)
        for (i in particles.indices) {
            val p = particles[i]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.scaleM(modelMatrix, 0, p.size, p.size, p.size)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(uUnlitColor, p.r, p.g, p.b, (p.ttl * 2.2f).coerceIn(0f, 1f))
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }
    }

    private fun drawBoxPart(
        baseX: Float, baseY: Float, baseZ: Float, yawDeg: Float,
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, baseX, baseY, baseZ)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, ox, oy, oz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uLitModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uLitMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(uLitColor, r, g, b, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun bindLitCube(cube: FloatBuffer) {
        cube.position(0)
        GLES20.glVertexAttribPointer(aLitPos, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aLitPos)
        cube.position(3)
        GLES20.glVertexAttribPointer(aLitNormal, 3, GLES20.GL_FLOAT, false, 36, cube)
        GLES20.glEnableVertexAttribArray(aLitNormal)
        GLES20.glDisableVertexAttribArray(aLitColor)
    }

    private fun bindAndDrawInterleaved(buf: FloatBuffer, count: Int) {
        buf.position(0)
        GLES20.glVertexAttribPointer(aLitPos, 3, GLES20.GL_FLOAT, false, 36, buf)
        GLES20.glEnableVertexAttribArray(aLitPos)
        buf.position(3)
        GLES20.glVertexAttribPointer(aLitNormal, 3, GLES20.GL_FLOAT, false, 36, buf)
        GLES20.glEnableVertexAttribArray(aLitNormal)
        buf.position(6)
        GLES20.glVertexAttribPointer(aLitColor, 3, GLES20.GL_FLOAT, false, 36, buf)
        GLES20.glEnableVertexAttribArray(aLitColor)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
    }

    private fun buildTerrainMesh() {
        val grid = 48
        val extent = 300f
        val step = (extent * 2f) / grid
        val floats = ArrayList<Float>(grid * grid * 6 * 9)

        fun pushVert(x: Float, z: Float) {
            val y = engine.world.terrainHeight(x, z)
            val eps = 2.0f
            val hL = engine.world.terrainHeight(x - eps, z)
            val hR = engine.world.terrainHeight(x + eps, z)
            val hD = engine.world.terrainHeight(x, z - eps)
            val hU = engine.world.terrainHeight(x, z + eps)
            var nx = hL - hR
            var ny = eps * 2f
            var nz = hD - hU
            val inv = 1f / kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
            nx *= inv; ny *= inv; nz *= inv

            // Color biome: beach sand, lush tropical grass, dusty ridge rock
            val r: Float
            val g: Float
            val b: Float
            when {
                y < 0.7f -> { r = 0.68f; g = 0.60f; b = 0.42f } // warm sand
                y > 7.8f -> { r = 0.40f; g = 0.42f; b = 0.36f } // highland rock
                else -> {
                    val patch = (sin(x * 0.08f) * cos(z * 0.08f)) * 0.05f
                    r = 0.25f + patch
                    g = 0.44f + patch * 1.1f
                    b = 0.22f
                }
            }
            floats.add(x); floats.add(y); floats.add(z)
            floats.add(nx); floats.add(ny); floats.add(nz)
            floats.add(r); floats.add(g); floats.add(b)
        }

        for (gx in 0 until grid) {
            for (gz in 0 until grid) {
                val x0 = -extent + gx * step
                val z0 = -extent + gz * step
                val x1 = x0 + step
                val z1 = z0 + step
                pushVert(x0, z0); pushVert(x1, z0); pushVert(x1, z1)
                pushVert(x0, z0); pushVert(x1, z1); pushVert(x0, z1)
            }
        }
        terrainVertCount = floats.size / 9
        terrainBuf = toFloatBuffer(floats)
    }

    private fun buildStaticWorldMesh() {
        val verts = ArrayList<Float>()
        engine.world.boxes.forEach { b ->
            appendCube(verts, b.x, b.y + b.height * 0.5f, b.z, b.halfW * 2f, b.height, b.halfD * 2f, b.colorR, b.colorG, b.colorB)
            // Roof overhang lip for houses/watchtowers
            if (b.kind == BuildingKind.CONCRETE_HOUSE || b.kind == BuildingKind.WATCHTOWER) {
                appendCube(
                    verts,
                    b.x, b.y + b.height + 0.25f, b.z,
                    b.halfW * 2.15f, 0.5f, b.halfD * 2.15f,
                    b.colorR * 0.65f, b.colorG * 0.60f, b.colorB * 0.56f
                )
            }
        }
        engine.world.trees.forEach { t ->
            // Trunk
            appendCube(verts, t.x, t.y + 2.4f * t.scale, t.z, 0.72f * t.scale, 4.8f * t.scale, 0.72f * t.scale, 0.34f, 0.24f, 0.14f)
            // Layered canopies
            if (t.isPine) {
                appendCube(verts, t.x, t.y + 4.8f * t.scale, t.z, 4.2f * t.scale, 1.8f * t.scale, 4.2f * t.scale, 0.11f, 0.34f, 0.18f)
                appendCube(verts, t.x, t.y + 6.5f * t.scale, t.z, 3.0f * t.scale, 1.8f * t.scale, 3.0f * t.scale, 0.14f, 0.42f, 0.22f)
                appendCube(verts, t.x, t.y + 8.0f * t.scale, t.z, 1.7f * t.scale, 1.6f * t.scale, 1.7f * t.scale, 0.18f, 0.48f, 0.24f)
            } else {
                appendCube(verts, t.x, t.y + 5.2f * t.scale, t.z, 5.2f * t.scale, 0.85f * t.scale, 1.5f * t.scale, 0.18f, 0.48f, 0.20f)
                appendCube(verts, t.x, t.y + 5.2f * t.scale, t.z, 1.5f * t.scale, 0.85f * t.scale, 5.2f * t.scale, 0.16f, 0.44f, 0.18f)
            }
        }
        engine.world.rocks.forEach { r ->
            appendCube(verts, r.x, r.y + r.height * 0.45f, r.z, r.radius * 1.8f, r.height, r.radius * 1.6f, 0.36f, 0.36f, 0.39f)
        }
        staticWorldVertCount = verts.size / 9
        staticWorldBuf = toFloatBuffer(verts)
    }

    private fun buildOceanPlane() {
        val e = 560f
        val y = 0.0f
        val data = floatArrayOf(
            -e, y, -e, 0f, 1f, 0f, 0.06f, 0.24f, 0.42f,
             e, y, -e, 0f, 1f, 0f, 0.06f, 0.24f, 0.42f,
             e, y,  e, 0f, 1f, 0f, 0.06f, 0.24f, 0.42f,
            -e, y, -e, 0f, 1f, 0f, 0.06f, 0.24f, 0.42f,
             e, y,  e, 0f, 1f, 0f, 0.06f, 0.24f, 0.42f,
            -e, y,  e, 0f, 1f, 0f, 0.06f, 0.24f, 0.42f
        )
        oceanBuf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data); position(0)
        }
    }

    private fun buildZoneCylinder() {
        val segs = 48
        val verts = ArrayList<Float>(segs * 6 * 3)
        val topY = 140f
        for (i in 0 until segs) {
            val a0 = i * (2f * Math.PI.toFloat() / segs)
            val a1 = (i + 1) * (2f * Math.PI.toFloat() / segs)
            val x0 = cos(a0); val z0 = sin(a0)
            val x1 = cos(a1); val z1 = sin(a1)
            verts.add(x0); verts.add(0f); verts.add(z0)
            verts.add(x1); verts.add(0f); verts.add(z1)
            verts.add(x1); verts.add(topY); verts.add(z1)
            verts.add(x0); verts.add(0f); verts.add(z0)
            verts.add(x1); verts.add(topY); verts.add(z1)
            verts.add(x0); verts.add(topY); verts.add(z0)
        }
        zoneVertCount = verts.size / 3
        zoneRingBuf = toFloatBuffer(verts)
    }

    private fun buildUnitCube() {
        val verts = ArrayList<Float>(36 * 9)
        appendCube(verts, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f)
        unitCubeBuf = toFloatBuffer(verts)
    }

    private fun appendCube(
        out: ArrayList<Float>,
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float
    ) {
        val hx = w * 0.5f
        val hy = h * 0.5f
        val hz = d * 0.5f
        fun v(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
            out.add(cx + x); out.add(cy + y); out.add(cz + z)
            out.add(nx); out.add(ny); out.add(nz)
            out.add(r); out.add(g); out.add(b)
        }
        // Front (+Z)
        v(-hx, -hy, hz, 0f, 0f, 1f); v(hx, -hy, hz, 0f, 0f, 1f); v(hx, hy, hz, 0f, 0f, 1f)
        v(-hx, -hy, hz, 0f, 0f, 1f); v(hx, hy, hz, 0f, 0f, 1f); v(-hx, hy, hz, 0f, 0f, 1f)
        // Back (-Z)
        v(hx, -hy, -hz, 0f, 0f, -1f); v(-hx, -hy, -hz, 0f, 0f, -1f); v(-hx, hy, -hz, 0f, 0f, -1f)
        v(hx, -hy, -hz, 0f, 0f, -1f); v(-hx, hy, -hz, 0f, 0f, -1f); v(hx, hy, -hz, 0f, 0f, -1f)
        // Left (-X)
        v(-hx, -hy, -hz, -1f, 0f, 0f); v(-hx, -hy, hz, -1f, 0f, 0f); v(-hx, hy, hz, -1f, 0f, 0f)
        v(-hx, -hy, -hz, -1f, 0f, 0f); v(-hx, hy, hz, -1f, 0f, 0f); v(-hx, hy, -hz, -1f, 0f, 0f)
        // Right (+X)
        v(hx, -hy, hz, 1f, 0f, 0f); v(hx, -hy, -hz, 1f, 0f, 0f); v(hx, hy, -hz, 1f, 0f, 0f)
        v(hx, -hy, hz, 1f, 0f, 0f); v(hx, hy, -hz, 1f, 0f, 0f); v(hx, hy, hz, 1f, 0f, 0f)
        // Top (+Y)
        v(-hx, hy, hz, 0f, 1f, 0f); v(hx, hy, hz, 0f, 1f, 0f); v(hx, hy, -hz, 0f, 1f, 0f)
        v(-hx, hy, hz, 0f, 1f, 0f); v(hx, hy, -hz, 0f, 1f, 0f); v(-hx, hy, -hz, 0f, 1f, 0f)
        // Bottom (-Y)
        v(-hx, -hy, -hz, 0f, -1f, 0f); v(hx, -hy, -hz, 0f, -1f, 0f); v(hx, -hy, hz, 0f, -1f, 0f)
        v(-hx, -hy, -hz, 0f, -1f, 0f); v(hx, -hy, hz, 0f, -1f, 0f); v(-hx, -hy, hz, 0f, -1f, 0f)
    }

    private fun toFloatBuffer(list: ArrayList<Float>): FloatBuffer {
        val arr = FloatArray(list.size)
        for (i in list.indices) arr[i] = list[i]
        return ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr); position(0)
        }
    }

    private fun compileShaders() {
        val litVs = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec3 uLightDir;
            uniform vec4 uColor;
            uniform float uUseVertexColor;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vec3 n = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                float ndl = max(dot(n, normalize(uLightDir)), 0.0);
                float hemi = n.y * 0.5 + 0.5;
                vec3 skyAmbient = mix(vec3(0.26, 0.22, 0.24), vec3(0.56, 0.62, 0.78), hemi);
                vec3 sunColor = vec3(1.05, 0.88, 0.66);
                vec3 baseCol = mix(uColor.rgb, aColor, uUseVertexColor);
                vColor = baseCol * (skyAmbient * 0.68 + sunColor * ndl * 0.86);
                vec4 clipPos = uMvp * vec4(aPos, 1.0);
                vDist = clipPos.z;
                gl_Position = clipPos;
            }
        """.trimIndent()

        val litFs = """
            precision mediump float;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                float fogAmt = 1.0 - exp(-pow(max(vDist, 0.0) * uFogDensity, 1.65));
                vec3 col = mix(vColor, uFogColor, clamp(fogAmt, 0.0, 0.92));
                gl_FragColor = vec4(col, 1.0);
            }
        """.trimIndent()

        litProgram = linkProgram(litVs, litFs)
        uLitMvp = GLES20.glGetUniformLocation(litProgram, "uMvp")
        uLitModel = GLES20.glGetUniformLocation(litProgram, "uModel")
        uLitColor = GLES20.glGetUniformLocation(litProgram, "uColor")
        uLitFogColor = GLES20.glGetUniformLocation(litProgram, "uFogColor")
        uLitFogDensity = GLES20.glGetUniformLocation(litProgram, "uFogDensity")
        uLitLightDir = GLES20.glGetUniformLocation(litProgram, "uLightDir")
        uLitUseVertexColor = GLES20.glGetUniformLocation(litProgram, "uUseVertexColor")
        aLitPos = GLES20.glGetAttribLocation(litProgram, "aPos")
        aLitNormal = GLES20.glGetAttribLocation(litProgram, "aNormal")
        aLitColor = GLES20.glGetAttribLocation(litProgram, "aColor")

        val unlitVs = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()

        val unlitFs = """
            precision mediump float;
            uniform vec4 uColor;
            void main() {
                gl_FragColor = uColor;
            }
        """.trimIndent()

        unlitProgram = linkProgram(unlitVs, unlitFs)
        uUnlitMvp = GLES20.glGetUniformLocation(unlitProgram, "uMvp")
        uUnlitColor = GLES20.glGetUniformLocation(unlitProgram, "uColor")
        aUnlitPos = GLES20.glGetAttribLocation(unlitProgram, "aPos")
    }

    private fun linkProgram(vsSource: String, fsSource: String): Int {
        val vs = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER).also {
            GLES20.glShaderSource(it, vsSource)
            GLES20.glCompileShader(it)
        }
        val fs = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER).also {
            GLES20.glShaderSource(it, fsSource)
            GLES20.glCompileShader(it)
        }
        return GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }
    }
}
