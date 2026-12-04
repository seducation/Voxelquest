package com.example.render

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.CreatureEntity
import com.example.game.CreatureKind
import com.example.game.DroppedItemEntity
import com.example.game.RemotePlayerAvatar
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

class EntityRenderer {
    private var program = 0
    private var aPosLoc = 0
    private var aShadeLoc = 0
    private var uMvpLoc = 0
    private var uColorLoc = 0
    private var uFogColorLoc = 0
    private var uFogDistLoc = 0

    private val cubeBuffer: FloatBuffer
    private val lineBuffer: FloatBuffer

    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    init {
        val cubeVerts = buildUnitCube()
        cubeBuffer = ByteBuffer.allocateDirect(cubeVerts.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(cubeVerts)
                position(0)
            }

        val lineVerts = buildWireCube()
        lineBuffer = ByteBuffer.allocateDirect(lineVerts.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(lineVerts)
                position(0)
            }
    }

    fun initGl() {
        val vs = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute float aShade;
            varying float vShade;
            varying float vDepth;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vShade = aShade;
                vDepth = gl_Position.w;
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uFogColor;
            uniform float uFogDist;
            varying float vShade;
            varying float vDepth;
            void main() {
                vec3 lit = uColor.rgb * vShade;
                float fog = clamp((vDepth - (uFogDist * 0.45)) / (uFogDist * 0.55), 0.0, 1.0);
                vec3 finalRgb = mix(lit, uFogColor, fog);
                gl_FragColor = vec4(finalRgb, uColor.a);
            }
        """.trimIndent()

        program = VoxelGLRenderer.linkProgram(vs, fs)
        aPosLoc = GLES20.glGetAttribLocation(program, "aPos")
        aShadeLoc = GLES20.glGetAttribLocation(program, "aShade")
        uMvpLoc = GLES20.glGetUniformLocation(program, "uMvp")
        uColorLoc = GLES20.glGetUniformLocation(program, "uColor")
        uFogColorLoc = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDistLoc = GLES20.glGetUniformLocation(program, "uFogDist")
    }

    fun beginPass(fogR: Float, fogG: Float, fogB: Float, fogDist: Float) {
        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uFogColorLoc, fogR, fogG, fogB)
        GLES20.glUniform1f(uFogDistLoc, fogDist)

        cubeBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 16, cubeBuffer)

        cubeBuffer.position(3)
        GLES20.glEnableVertexAttribArray(aShadeLoc)
        GLES20.glVertexAttribPointer(aShadeLoc, 1, GLES20.GL_FLOAT, false, 16, cubeBuffer)
    }

    fun endPass() {
        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aShadeLoc)
    }

    fun drawCreature(vpMatrix: FloatArray, e: CreatureEntity, lightLevel: Float) {
        val hitFlash = e.hitFlash > 0f
        val bodyColor = if (hitFlash) 0xFFFF5555L else e.kind.bodyColorHex
        val accentColor = if (hitFlash) 0xFFFFFFFFL else e.kind.accentColorHex
        val walkSwing = sin(e.animPhase) * 28f

        when (e.kind) {
            CreatureKind.COW, CreatureKind.SHEEP, CreatureKind.PIG -> {
                val s = e.kind.scale
                // Body
                drawPart(vpMatrix, e.x, e.y + 0.55f * s, e.z, e.yaw, 0f, 0f, 0.55f * s, 0.5f * s, 0.85f * s, bodyColor, lightLevel)
                // Head
                drawPart(vpMatrix, e.x, e.y + 0.72f * s, e.z, e.yaw, 0f, 0.52f * s, 0.42f * s, 0.4f * s, 0.42f * s, accentColor, lightLevel)
                // 4 animated legs
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, -0.18f * s, 0.28f * s, 0.42f * s, 0.16f * s, walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, 0.18f * s, 0.28f * s, 0.42f * s, 0.16f * s, -walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, -0.18f * s, -0.28f * s, 0.42f * s, 0.16f * s, -walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, 0.18f * s, -0.28f * s, 0.42f * s, 0.16f * s, walkSwing, bodyColor, lightLevel)
            }
            CreatureKind.CHICKEN -> {
                drawPart(vpMatrix, e.x, e.y + 0.35f, e.z, e.yaw, 0f, 0f, 0.32f, 0.3f, 0.38f, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, e.y + 0.56f, e.z, e.yaw, 0f, 0.18f, 0.2f, 0.22f, 0.2f, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, e.y + 0.54f, e.z, e.yaw, 0f, 0.32f, 0.1f, 0.08f, 0.1f, accentColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, -0.09f, 0f, 0.22f, 0.06f, walkSwing, 0xFFF59E0BL, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, 0.09f, 0f, 0.22f, 0.06f, -walkSwing, 0xFFF59E0BL, lightLevel)
            }
            CreatureKind.SPIDER -> {
                drawPart(vpMatrix, e.x, e.y + 0.35f, e.z, e.yaw, 0f, 0f, 0.55f, 0.35f, 0.65f, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, e.y + 0.42f, e.z, e.yaw, 0f, 0.38f, 0.34f, 0.28f, 0.28f, accentColor, lightLevel)
                for (i in 0..3) {
                    val zOff = -0.22f + i * 0.15f
                    val ang = if (i % 2 == 0) walkSwing else -walkSwing
                    drawLeg(vpMatrix, e.x, e.y + 0.15f, e.z, e.yaw, -0.45f, zOff, 0.34f, 0.08f, ang, bodyColor, lightLevel)
                    drawLeg(vpMatrix, e.x, e.y + 0.15f, e.z, e.yaw, 0.45f, zOff, 0.34f, 0.08f, -ang, bodyColor, lightLevel)
                }
            }
            CreatureKind.ZOMBIE, CreatureKind.SKELETON, CreatureKind.MAGMA_IMP,
            CreatureKind.FROST_WRAITH, CreatureKind.DROWNED_WARRIOR -> {
                val s = e.kind.scale
                drawPart(vpMatrix, e.x, e.y + 1.05f * s, e.z, e.yaw, 0f, 0f, 0.52f * s, 0.72f * s, 0.3f * s, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, e.y + 1.62f * s, e.z, e.yaw, 0f, 0f, 0.42f * s, 0.42f * s, 0.42f * s, accentColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, -0.14f * s, 0f, 0.7f * s, 0.2f * s, walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, 0.14f * s, 0f, 0.7f * s, 0.2f * s, -walkSwing, bodyColor, lightLevel)
                // Arms outstretched for zombies/monsters
                drawPart(vpMatrix, e.x, e.y + 1.25f * s, e.z, e.yaw, -0.38f * s, 0.25f * s, 0.18f * s, 0.18f * s, 0.6f * s, accentColor, lightLevel)
                drawPart(vpMatrix, e.x, e.y + 1.25f * s, e.z, e.yaw, 0.38f * s, 0.25f * s, 0.18f * s, 0.18f * s, 0.6f * s, accentColor, lightLevel)
            }
            CreatureKind.BOSS_ANCIENT_GUARDIAN -> drawAncientGuardian(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_INFERNO_DRAGON -> drawInfernoDragon(vpMatrix, e, bodyColor, accentColor, lightLevel)
            CreatureKind.BOSS_FROST_KING -> drawFrostKing(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_NECROMANCER_LORD -> drawNecromancerLord(vpMatrix, e, bodyColor, accentColor, lightLevel)
            CreatureKind.BOSS_KRAKEN -> drawKraken(vpMatrix, e, bodyColor, accentColor, lightLevel)
            CreatureKind.BOSS_JUNGLE_TITAN -> drawJungleTitan(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_VOID_OVERLORD -> drawVoidOverlord(vpMatrix, e, bodyColor, accentColor, lightLevel)
        }
    }

    private fun drawAncientGuardian(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, swing: Float, light: Float) {
        drawPart(vp, e.x, e.y + 1.8f, e.z, e.yaw, 0f, 0f, 1.5f, 1.5f, 1.0f, body, light)
        drawPart(vp, e.x, e.y + 1.9f, e.z, e.yaw, 0f, 0.52f, 0.45f, 0.45f, 0.15f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 2.9f, e.z, e.yaw, 0f, 0.1f, 0.75f, 0.7f, 0.7f, body, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, -0.45f, 0f, 1.1f, 0.45f, swing * 0.5f, body, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, 0.45f, 0f, 1.1f, 0.45f, -swing * 0.5f, body, light)
        // Orbiting rune shields
        val orbit = e.animPhase * 1.4f
        for (i in 0..1) {
            val a = orbit + i * Math.PI.toFloat()
            drawPart(vp, e.x + cos(a) * 1.6f, e.y + 1.8f + sin(e.animPhase * 2f) * 0.25f, e.z + sin(a) * 1.6f, e.animPhase * 60f, 0f, 0f, 0.45f, 0.9f, 0.18f, accent, 1.0f)
        }
    }

    private fun drawInfernoDragon(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, light: Float) {
        val hover = sin(e.animPhase * 1.5f) * 0.35f
        val wingFlap = sin(e.animPhase * 2.2f) * 0.7f
        // Dragon torso & neck & horned head
        drawPart(vp, e.x, e.y + 1.8f + hover, e.z, e.yaw, 0f, 0f, 1.1f, 0.95f, 2.1f, body, light)
        drawPart(vp, e.x, e.y + 2.5f + hover, e.z, e.yaw, 0f, 1.25f, 0.75f, 0.75f, 1.0f, body, light)
        drawPart(vp, e.x, e.y + 2.95f + hover, e.z, e.yaw, -0.25f, 1.1f, 0.15f, 0.45f, 0.15f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 2.95f + hover, e.z, e.yaw, 0.25f, 1.1f, 0.15f, 0.45f, 0.15f, accent, 1.0f)
        // Tail
        drawPart(vp, e.x, e.y + 1.65f + hover, e.z, e.yaw, 0f, -1.55f, 0.4f, 0.4f, 1.2f, accent, 0.95f)
        // Flapping wings
        drawPart(vp, e.x, e.y + 2.2f + hover + wingFlap * 0.5f, e.z, e.yaw, -1.55f, 0f, 1.9f, 0.16f, 1.1f, accent, 0.95f)
        drawPart(vp, e.x, e.y + 2.2f + hover + wingFlap * 0.5f, e.z, e.yaw, 1.55f, 0f, 1.9f, 0.16f, 1.1f, accent, 0.95f)
    }

    private fun drawFrostKing(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, swing: Float, light: Float) {
        drawPart(vp, e.x, e.y + 1.65f, e.z, e.yaw, 0f, 0f, 1.05f, 1.4f, 0.75f, body, light)
        drawPart(vp, e.x, e.y + 2.7f, e.z, e.yaw, 0f, 0f, 0.65f, 0.65f, 0.65f, accent, 1.0f)
        // 3-prong ice crown
        drawPart(vp, e.x, e.y + 3.2f, e.z, e.yaw, -0.22f, 0f, 0.15f, 0.45f, 0.15f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 3.35f, e.z, e.yaw, 0f, 0f, 0.18f, 0.65f, 0.18f, 0xFFFFFFFFL, 1.0f)
        drawPart(vp, e.x, e.y + 3.2f, e.z, e.yaw, 0.22f, 0f, 0.15f, 0.45f, 0.15f, accent, 1.0f)
        // Ice scepter
        drawPart(vp, e.x, e.y + 1.8f, e.z, e.yaw, 0.85f, 0.4f, 0.18f, 2.0f, 0.18f, accent, 1.0f)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, -0.32f, 0f, 1.0f, 0.35f, swing * 0.6f, body, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, 0.32f, 0f, 1.0f, 0.35f, -swing * 0.6f, body, light)
    }

    private fun drawNecromancerLord(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, light: Float) {
        val floatY = sin(e.animPhase * 1.4f) * 0.25f + 0.4f
        drawPart(vp, e.x, e.y + 1.2f + floatY, e.z, e.yaw, 0f, 0f, 0.95f, 1.8f, 0.7f, body, light)
        drawPart(vp, e.x, e.y + 2.4f + floatY, e.z, e.yaw, 0f, 0f, 0.65f, 0.65f, 0.65f, 0xFFE2E8F0L, light)
        drawPart(vp, e.x, e.y + 1.7f + floatY, e.z, e.yaw, 0.78f, 0.35f, 0.14f, 2.2f, 0.14f, accent, 1.0f)
        // 3 orbiting dark magic orbs
        for (i in 0..2) {
            val a = e.animPhase * 1.8f + i * 2.094f
            drawPart(vp, e.x + cos(a) * 1.35f, e.y + 1.9f + floatY, e.z + sin(a) * 1.35f, 0f, 0f, 0f, 0.32f, 0.32f, 0.32f, accent, 1.0f)
        }
    }

    private fun drawKraken(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, light: Float) {
        val pulse = sin(e.animPhase * 1.6f) * 0.18f
        // Giant bulbous head/mantle
        drawPart(vp, e.x, e.y + 1.85f + pulse, e.z, e.yaw, 0f, 0f, 1.55f, 1.85f, 1.55f, body, light)
        drawPart(vp, e.x, e.y + 1.65f + pulse, e.z, e.yaw, -0.45f, 0.78f, 0.28f, 0.28f, 0.12f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 1.65f + pulse, e.z, e.yaw, 0.45f, 0.78f, 0.28f, 0.28f, 0.12f, accent, 1.0f)
        // 6 swaying tentacles
        for (i in 0 until 6) {
            val angle = i * 60f + e.yaw
            val wave = sin(e.animPhase * 2f + i) * 0.25f
            drawPart(vp, e.x, e.y + 0.55f + wave, e.z, angle, 0f, 1.35f, 0.35f, 0.45f, 1.4f, accent, light)
        }
    }

    private fun drawJungleTitan(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, swing: Float, light: Float) {
        drawPart(vp, e.x, e.y + 1.8f, e.z, e.yaw, 0f, 0f, 1.4f, 1.5f, 0.9f, body, light)
        drawPart(vp, e.x, e.y + 2.85f, e.z, e.yaw, 0f, 0f, 0.85f, 0.65f, 0.85f, accent, light)
        // Heavy vine fists
        drawPart(vp, e.x, e.y + 1.4f, e.z, e.yaw, -1.05f, 0.35f, 0.55f, 1.35f, 0.55f, body, light)
        drawPart(vp, e.x, e.y + 1.4f, e.z, e.yaw, 1.05f, 0.35f, 0.55f, 1.35f, 0.55f, body, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, -0.45f, 0f, 1.1f, 0.48f, swing * 0.5f, body, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, 0.45f, 0f, 1.1f, 0.48f, -swing * 0.5f, body, light)
    }

    private fun drawVoidOverlord(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, light: Float) {
        val hover = sin(e.animPhase * 1.8f) * 0.35f + 0.6f
        drawPart(vp, e.x, e.y + 1.6f + hover, e.z, e.yaw, 0f, 0f, 1.2f, 1.8f, 0.9f, body, light)
        drawPart(vp, e.x, e.y + 2.85f + hover, e.z, e.yaw, 0f, 0f, 0.7f, 0.7f, 0.7f, accent, 1.0f)
        // Twin void wings
        drawPart(vp, e.x, e.y + 2.0f + hover, e.z, e.yaw, -1.5f, -0.3f, 1.6f, 1.4f, 0.15f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 2.0f + hover, e.z, e.yaw, 1.5f, -0.3f, 1.6f, 1.4f, 0.15f, accent, 1.0f)
        // 4 orbiting cosmic shards
        for (i in 0..3) {
            val a = e.animPhase * 2.2f + i * 1.57f
            drawPart(vp, e.x + cos(a) * 1.9f, e.y + 1.8f + hover, e.z + sin(a) * 1.9f, e.animPhase * 90f, 0f, 0f, 0.28f, 0.65f, 0.28f, 0xFFD946EFL, 1.0f)
        }
    }

    fun drawDroppedItem(vp: FloatArray, drop: DroppedItemEntity, lightLevel: Float) {
        val bob = sin(drop.age * 3.2f) * 0.08f
        drawPart(
            vp, drop.x, drop.y + 0.22f + bob, drop.z,
            drop.spin, 0f, 0f,
            0.28f, 0.28f, 0.28f,
            drop.item.tintHex, lightLevel
        )
    }

    fun drawRemotePlayer(vp: FloatArray, player: RemotePlayerAvatar, lightLevel: Float) {
        val swing = if (player.isMoving) sin(System.currentTimeMillis() * 0.008f) * 24f else 0f
        drawPart(vp, player.x, player.y + 1.05f, player.z, player.yaw, 0f, 0f, 0.52f, 0.72f, 0.3f, player.colorHex, lightLevel)
        drawPart(vp, player.x, player.y + 1.62f, player.z, player.yaw, 0f, 0f, 0.42f, 0.42f, 0.42f, 0xFFFDE68AL, lightLevel)
        drawLeg(vp, player.x, player.y, player.z, player.yaw, -0.14f, 0f, 0.7f, 0.2f, swing, 0xFF1E293BL, lightLevel)
        drawLeg(vp, player.x, player.y, player.z, player.yaw, 0.14f, 0f, 0.7f, 0.2f, -swing, 0xFF1E293BL, lightLevel)
    }

    fun drawBlockHighlight(vp: FloatArray, bx: Int, by: Int, bz: Int) {
        GLES20.glUseProgram(program)
        lineBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 12, lineBuffer)
        GLES20.glDisableVertexAttribArray(aShadeLoc)
        GLES20.glVertexAttrib1f(aShadeLoc, 1.0f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, bx + 0.5f, by + 0.5f, bz + 0.5f)
        Matrix.scaleM(modelMatrix, 0, 1.01f, 1.01f, 1.01f)
        Matrix.multiplyMM(mvpMatrix, 0, vp, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(uColorLoc, 1f, 1f, 1f, 0.9f)
        GLES20.glUniform1f(uFogDistLoc, 999f)
        GLES20.glLineWidth(3.0f)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, 24)
        GLES20.glDisableVertexAttribArray(aPosLoc)
    }

    private fun drawLeg(
        vp: FloatArray,
        x: Float, y: Float, z: Float, yaw: Float,
        localX: Float, localZ: Float, height: Float, width: Float,
        swingDeg: Float, colorHex: Long, lightLevel: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + height, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, localX, 0f, localZ)
        Matrix.rotateM(modelMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, 0f, -height * 0.5f, 0f)
        Matrix.scaleM(modelMatrix, 0, width, height, width)
        Matrix.multiplyMM(mvpMatrix, 0, vp, 0, modelMatrix, 0)
        uploadColorAndDraw(colorHex, lightLevel)
    }

    private fun drawPart(
        vp: FloatArray,
        x: Float, y: Float, z: Float, yaw: Float,
        localX: Float, localZ: Float,
        sx: Float, sy: Float, sz: Float,
        colorHex: Long, lightLevel: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, localX, 0f, localZ)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vp, 0, modelMatrix, 0)
        uploadColorAndDraw(colorHex, lightLevel)
    }

    private fun uploadColorAndDraw(colorHex: Long, lightLevel: Float) {
        val r = ((colorHex ushr 16) and 0xFF) / 255f * lightLevel
        val g = ((colorHex ushr 8) and 0xFF) / 255f * lightLevel
        val b = (colorHex and 0xFF) / 255f * lightLevel
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(uColorLoc, r, g, b, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun buildUnitCube(): FloatArray {
        val h = 0.5f
        val list = mutableListOf<Float>()
        fun quad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            shade: Float
        ) {
            fun v(x: Float, y: Float, z: Float) { list.add(x); list.add(y); list.add(z); list.add(shade) }
            v(x0, y0, z0); v(x1, y1, z1); v(x2, y2, z2)
            v(x0, y0, z0); v(x2, y2, z2); v(x3, y3, z3)
        }
        quad(-h, h, -h, -h, h, h, h, h, h, h, h, -h, 1.0f) // +Y
        quad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0.58f) // -Y
        quad(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0.85f) // +Z
        quad(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0.85f) // -Z
        quad(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 0.72f) // +X
        quad(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, 0.72f) // -X
        return list.toFloatArray()
    }

    private fun buildWireCube(): FloatArray {
        val h = 0.5f
        return floatArrayOf(
            -h, -h, -h, h, -h, -h,  h, -h, -h, h, -h, h,  h, -h, h, -h, -h, h,  -h, -h, h, -h, -h, -h,
            -h, h, -h, h, h, -h,    h, h, -h, h, h, h,    h, h, h, -h, h, h,    -h, h, h, -h, h, -h,
            -h, -h, -h, -h, h, -h,  h, -h, -h, h, h, -h,  h, -h, h, h, h, h,    -h, -h, h, -h, h, h
        )
    }
}
