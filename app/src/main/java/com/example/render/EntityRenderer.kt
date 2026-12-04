package com.example.render

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.CreatureEntity
import com.example.game.CreatureKind
import com.example.game.DroppedItemEntity
import com.example.game.ItemCategory
import com.example.game.ProjectileEntity
import com.example.game.RemotePlayerAvatar
import com.example.world.BlockType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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
        val burning = e.burnTimer > 0f
        val chilled = e.chillTimer > 0f
        val bodyColor = when {
            hitFlash -> 0xFFFF5555L
            burning && ((e.animPhase * 3f).toInt() % 2 == 0) -> 0xFFF97316L
            chilled -> 0xFF7DD3FCL
            else -> e.kind.bodyColorHex
        }
        val accentColor = when {
            hitFlash -> 0xFFFFFFFFL
            burning -> 0xFFFDE047L
            chilled -> 0xFFE0F2FEL
            else -> e.kind.accentColorHex
        }
        val moving = (e.vx * e.vx + e.vz * e.vz) > 0.04f
        val walkSwing = if (moving) sin(e.animPhase) * 28f else sin(e.animPhase * 0.45f) * 3f
        val hopOffset = if (moving) kotlin.math.abs(sin(e.animPhase)) * 0.07f * e.kind.scale else 0f
        val breathOffset = sin(e.animPhase * 0.5f) * 0.02f * e.kind.scale
        val attackLunge = if (e.attackCooldown > 1.15f) sin((e.attackCooldown - 1.15f) * 6f) * 0.16f else 0f

        when (e.kind) {
            CreatureKind.COW, CreatureKind.SHEEP, CreatureKind.PIG -> {
                val s = e.kind.scale
                val cy = e.y + hopOffset + breathOffset
                // Body
                drawPart(vpMatrix, e.x, cy + 0.55f * s, e.z, e.yaw, 0f, 0f, 0.55f * s, 0.5f * s, 0.85f * s, bodyColor, lightLevel)
                // Head (gentle grazing nod when idle)
                val headBob = if (!moving) sin(e.animPhase * 0.35f) * 0.04f * s else 0f
                drawPart(vpMatrix, e.x, cy + 0.72f * s + headBob, e.z, e.yaw, 0f, 0.52f * s, 0.42f * s, 0.4f * s, 0.42f * s, accentColor, lightLevel)
                // 4 animated legs
                drawLeg(vpMatrix, e.x, e.y + hopOffset * 0.5f, e.z, e.yaw, -0.18f * s, 0.28f * s, 0.42f * s, 0.16f * s, walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y + hopOffset * 0.5f, e.z, e.yaw, 0.18f * s, 0.28f * s, 0.42f * s, 0.16f * s, -walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y + hopOffset * 0.5f, e.z, e.yaw, -0.18f * s, -0.28f * s, 0.42f * s, 0.16f * s, -walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y + hopOffset * 0.5f, e.z, e.yaw, 0.18f * s, -0.28f * s, 0.42f * s, 0.16f * s, walkSwing, bodyColor, lightLevel)
            }
            CreatureKind.CHICKEN -> {
                val cy = e.y + hopOffset * 1.4f
                val wingFlap = if (moving) sin(e.animPhase * 2.5f) * 0.08f else 0f
                drawPart(vpMatrix, e.x, cy + 0.35f, e.z, e.yaw, 0f, 0f, 0.32f, 0.3f, 0.38f, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, cy + 0.56f + wingFlap * 0.3f, e.z, e.yaw, 0f, 0.18f, 0.2f, 0.22f, 0.2f, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, cy + 0.54f, e.z, e.yaw, 0f, 0.32f, 0.1f, 0.08f, 0.1f, accentColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, -0.09f, 0f, 0.22f, 0.06f, walkSwing * 1.2f, 0xFFF59E0BL, lightLevel)
                drawLeg(vpMatrix, e.x, e.y, e.z, e.yaw, 0.09f, 0f, 0.22f, 0.06f, -walkSwing * 1.2f, 0xFFF59E0BL, lightLevel)
            }
            CreatureKind.SPIDER -> {
                val cy = e.y + hopOffset * 0.8f
                drawPart(vpMatrix, e.x, cy + 0.35f, e.z, e.yaw, 0f, 0f, 0.55f, 0.35f, 0.65f, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, cy + 0.42f, e.z, e.yaw, 0f, 0.38f, 0.34f, 0.28f, 0.28f, accentColor, lightLevel)
                for (i in 0..3) {
                    val zOff = -0.22f + i * 0.15f
                    val ang = if (i % 2 == 0) walkSwing * 1.25f else -walkSwing * 1.25f
                    drawLeg(vpMatrix, e.x, cy + 0.15f, e.z, e.yaw, -0.45f, zOff, 0.34f, 0.08f, ang, bodyColor, lightLevel)
                    drawLeg(vpMatrix, e.x, cy + 0.15f, e.z, e.yaw, 0.45f, zOff, 0.34f, 0.08f, -ang, bodyColor, lightLevel)
                }
            }
            CreatureKind.ZOMBIE, CreatureKind.ZOMBIE_RUNNER, CreatureKind.ZOMBIE_BRUTE,
            CreatureKind.SKELETON, CreatureKind.MAGMA_IMP,
            CreatureKind.FROST_WRAITH, CreatureKind.DROWNED_WARRIOR -> {
                val s = e.kind.scale
                val cy = e.y + hopOffset + breathOffset
                drawPart(vpMatrix, e.x, cy + 1.05f * s, e.z, e.yaw, 0f, attackLunge, 0.52f * s, 0.72f * s, 0.3f * s, bodyColor, lightLevel)
                drawPart(vpMatrix, e.x, cy + 1.62f * s, e.z, e.yaw, 0f, attackLunge, 0.42f * s, 0.42f * s, 0.42f * s, accentColor, lightLevel)
                if (e.kind == CreatureKind.ZOMBIE_BRUTE) {
                    drawPart(vpMatrix, e.x, cy + 1.35f * s, e.z, e.yaw, -0.36f * s, 0f, 0.28f * s, 0.24f * s, 0.34f * s, accentColor, lightLevel)
                    drawPart(vpMatrix, e.x, cy + 1.35f * s, e.z, e.yaw, 0.36f * s, 0f, 0.28f * s, 0.24f * s, 0.34f * s, accentColor, lightLevel)
                }
                drawLeg(vpMatrix, e.x, e.y + hopOffset * 0.4f, e.z, e.yaw, -0.14f * s, 0f, 0.7f * s, 0.2f * s, walkSwing, bodyColor, lightLevel)
                drawLeg(vpMatrix, e.x, e.y + hopOffset * 0.4f, e.z, e.yaw, 0.14f * s, 0f, 0.7f * s, 0.2f * s, -walkSwing, bodyColor, lightLevel)
                val armSway = sin(e.animPhase * 0.8f) * 0.08f * s
                drawPart(vpMatrix, e.x, cy + 1.25f * s + armSway, e.z, e.yaw, -0.38f * s, 0.25f * s + attackLunge, 0.18f * s, 0.18f * s, 0.6f * s, accentColor, lightLevel)
                drawPart(vpMatrix, e.x, cy + 1.25f * s - armSway, e.z, e.yaw, 0.38f * s, 0.25f * s + attackLunge, 0.18f * s, 0.18f * s, 0.6f * s, accentColor, lightLevel)
            }
            CreatureKind.BOSS_ZOMBIE_BUTCHER -> drawZombieButcher(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_PLAGUE_TYRANT -> drawPlagueTyrant(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_ANCIENT_GUARDIAN -> drawAncientGuardian(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_INFERNO_DRAGON -> drawInfernoDragon(vpMatrix, e, bodyColor, accentColor, lightLevel)
            CreatureKind.BOSS_FROST_KING -> drawFrostKing(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_NECROMANCER_LORD -> drawNecromancerLord(vpMatrix, e, bodyColor, accentColor, lightLevel)
            CreatureKind.BOSS_KRAKEN -> drawKraken(vpMatrix, e, bodyColor, accentColor, lightLevel)
            CreatureKind.BOSS_JUNGLE_TITAN -> drawJungleTitan(vpMatrix, e, bodyColor, accentColor, walkSwing, lightLevel)
            CreatureKind.BOSS_VOID_OVERLORD -> drawVoidOverlord(vpMatrix, e, bodyColor, accentColor, lightLevel)
        }
    }

    private fun drawZombieButcher(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, swing: Float, light: Float) {
        val cy = e.y + sin(e.animPhase * 0.6f) * 0.04f
        drawPart(vp, e.x, cy + 1.55f, e.z, e.yaw, 0f, 0f, 1.15f, 1.35f, 0.72f, body, light)
        drawPart(vp, e.x, cy + 1.50f, e.z, e.yaw, 0f, 0.38f, 0.80f, 0.95f, 0.10f, accent, light)
        drawPart(vp, e.x, cy + 2.55f, e.z, e.yaw, 0f, 0.05f, 0.72f, 0.72f, 0.72f, 0xFF4ADE80L, light)
        drawPart(vp, e.x, cy + 2.62f, e.z, e.yaw, -0.18f, 0.42f, 0.14f, 0.12f, 0.08f, accent, 1.0f)
        drawPart(vp, e.x, cy + 2.62f, e.z, e.yaw, 0.18f, 0.42f, 0.14f, 0.12f, 0.08f, accent, 1.0f)
        // Heavy cleaver blade
        drawPart(vp, e.x, cy + 1.55f, e.z, e.yaw, 0.80f, 0.45f, 0.16f, 0.20f, 0.85f, 0xFFE2E8F0L, 1.0f)
        drawPart(vp, e.x, cy + 1.55f, e.z, e.yaw, 0.80f, 0.92f, 0.10f, 0.48f, 0.52f, 0xFFCBD5E1L, 1.0f)
        drawPart(vp, e.x, cy + 1.55f, e.z, e.yaw, -0.78f, 0.32f, 0.34f, 0.34f, 0.78f, body, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, -0.32f, 0f, 0.95f, 0.36f, swing * 0.6f, 0xFF1E293BL, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, 0.32f, 0f, 0.95f, 0.36f, -swing * 0.6f, 0xFF1E293BL, light)
    }

    private fun drawPlagueTyrant(vp: FloatArray, e: CreatureEntity, body: Long, accent: Long, swing: Float, light: Float) {
        val hover = sin(e.animPhase * 1.3f) * 0.12f
        drawPart(vp, e.x, e.y + 1.75f + hover, e.z, e.yaw, 0f, 0f, 1.25f, 1.55f, 0.85f, body, light)
        drawPart(vp, e.x, e.y + 2.90f + hover, e.z, e.yaw, 0f, 0f, 0.78f, 0.78f, 0.78f, 0xFF22C55EL, light)
        // Crown & Glowing Plague Eyes
        drawPart(vp, e.x, e.y + 3.42f + hover, e.z, e.yaw, -0.26f, 0f, 0.16f, 0.42f, 0.16f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 3.55f + hover, e.z, e.yaw, 0f, 0f, 0.18f, 0.56f, 0.18f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 3.42f + hover, e.z, e.yaw, 0.26f, 0f, 0.16f, 0.42f, 0.16f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 2.95f + hover, e.z, e.yaw, -0.18f, 0.41f, 0.16f, 0.12f, 0.08f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 2.95f + hover, e.z, e.yaw, 0.18f, 0.41f, 0.16f, 0.12f, 0.08f, accent, 1.0f)
        // Shoulder spikes & claws
        drawPart(vp, e.x, e.y + 2.30f + hover, e.z, e.yaw, -0.88f, 0f, 0.52f, 0.45f, 0.52f, accent, 1.0f)
        drawPart(vp, e.x, e.y + 2.30f + hover, e.z, e.yaw, 0.88f, 0f, 0.52f, 0.45f, 0.52f, accent, 1.0f)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, -0.36f, 0f, 1.05f, 0.40f, swing * 0.55f, body, light)
        drawLeg(vp, e.x, e.y, e.z, e.yaw, 0.36f, 0f, 1.05f, 0.40f, -swing * 0.55f, body, light)
        for (i in 0..2) {
            val a = e.animPhase * 1.9f + i * 2.094f
            drawPart(vp, e.x + cos(a) * 1.55f, e.y + 1.9f + hover, e.z + sin(a) * 1.55f, e.animPhase * 70f, 0f, 0f, 0.28f, 0.28f, 0.28f, accent, 1.0f)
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

    fun drawProjectile(vp: FloatArray, p: ProjectileEntity) {
        val yaw = -Math.toDegrees(atan2(p.vx.toDouble(), p.vz.toDouble())).toFloat()
        val horiz = sqrt(p.vx * p.vx + p.vz * p.vz).coerceAtLeast(0.01f)
        val pitch = Math.toDegrees(atan2(p.vy.toDouble(), horiz.toDouble())).toFloat()

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, p.x, p.y, p.z)
        Matrix.rotateM(tempMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.rotateM(tempMatrix, 0, -pitch, 1f, 0f, 0f)
        val projMtx = tempMatrix.clone()

        when (p.itemId) {
            "shadow_staff" -> {
                drawMatrixBox(vp, projMtx, 0f, 0f, 0f, 0.28f, 0.28f, 0.28f, p.age * 160f, p.age * 110f, p.colorHex, 1.0f)
                drawMatrixBox(vp, projMtx, 0f, 0f, 0f, 0.14f, 0.14f, 0.14f, 0f, 0f, 0xFFFFFFFFL, 1.0f)
                drawMatrixBox(vp, projMtx, 0f, 0f, -0.26f, 0.12f, 0.12f, 0.30f, 0f, 0f, 0xFFA855F7L, 1.0f)
            }
            "trident_deep" -> {
                drawMatrixBox(vp, projMtx, 0f, 0f, 0f, 0.14f, 0.14f, 0.72f, 0f, 0f, 0xFF2DD4BFL, 1.0f)
                drawMatrixBox(vp, projMtx, 0f, 0f, 0.34f, 0.34f, 0.08f, 0.18f, 0f, 0f, 0xFFE0F2FEL, 1.0f)
            }
            else -> {
                // Nature Bow Arrow
                drawMatrixBox(vp, projMtx, 0f, 0f, 0f, 0.06f, 0.06f, 0.56f, 0f, 0f, 0xFFB6834CL, 1.0f)
                drawMatrixBox(vp, projMtx, 0f, 0f, 0.30f, 0.12f, 0.12f, 0.16f, 0f, 0f, p.colorHex, 1.0f)
                drawMatrixBox(vp, projMtx, 0f, 0f, -0.26f, 0.16f, 0.05f, 0.14f, 0f, 0f, 0xFFF8FAFC, 1.0f)
            }
        }
    }

    fun drawDroppedItem(vp: FloatArray, drop: DroppedItemEntity, lightLevel: Float) {
        val bob = sin(drop.age * 3.2f) * 0.08f
        val lit = lightLevel.coerceIn(0.65f, 1.0f)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, drop.x, drop.y + 0.30f + bob, drop.z)
        Matrix.rotateM(tempMatrix, 0, drop.spin, 0f, 1f, 0f)
        val dropMtx = tempMatrix.clone()
        drawDetailedItem3D(
            vp = vp,
            anchorMtx = dropMtx,
            itemId = drop.item.id,
            category = drop.item.category,
            placeBlock = drop.item.placeBlock,
            itemColor = drop.item.tintHex,
            lightLevel = lit,
            scale = 0.50f
        )
    }

    fun drawRemotePlayer(vp: FloatArray, player: RemotePlayerAvatar, lightLevel: Float) {
        val walkAmt = if (player.isMoving) (if (player.isSprinting) 1.35f else 1f) else 0f
        val phase = System.currentTimeMillis() * 0.008f
        val remoteHero = com.example.game.HeroAnimState(
            stance = player.stance,
            isSprinting = player.isSprinting,
            isClimbing = player.isClimbing,
            isSwimming = player.isSwimming,
            isFlying = player.isFlying,
            isAirborne = player.isAirborne,
            verticalVelocity = player.vy,
            climbAmount = if (player.isClimbing && player.isMoving) 1f else 0f,
            climbPhase = phase * 5f,
            crouchBlend = if (player.stance == com.example.game.PlayerStance.CROUCHING) 1f else 0f,
            proneBlend = if (player.stance == com.example.game.PlayerStance.LYING) 1f else 0f,
            climbBlend = if (player.isClimbing) 1f else 0f,
            swimBlend = if (player.isSwimming) 1f else 0f,
            airBlend = if (player.isAirborne) 1f else 0f,
            flyBlend = if (player.isFlying) 1f else 0f
        )
        drawVoxelHero(
            vp = vp,
            x = player.x,
            y = player.y,
            z = player.z,
            yawDeg = player.yaw,
            animTime = phase,
            walkAmount = walkAmt,
            swingProgress = player.swingProgress,
            armorColor = player.colorHex,
            accentColor = 0xFF38BDF8L,
            weaponColor = 0xFF22D3EEL,
            lightLevel = lightLevel,
            hero = remoteHero
        )
    }

    private val pelvisMatrix = FloatArray(16)
    private val torsoMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    fun drawVoxelHero(
        vp: FloatArray,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        animTime: Float,
        walkAmount: Float,
        swingProgress: Float,
        armorColor: Long = 0xFF475569L,
        accentColor: Long = 0xFF38BDF8L,
        weaponColor: Long = 0xFF22D3EEL,
        lightLevel: Float = 1.0f,
        hero: com.example.game.HeroAnimState = com.example.game.HeroAnimState(),
        heldCategory: ItemCategory = ItemCategory.SWORD,
        heldItemId: String? = null,
        heldBlock: BlockType? = null,
        equippedArmorId: String? = null,
        trimColor: Long = 0xFFF59E0BL,
        capeStyleId: String = "knight"
    ) {
        val lit = lightLevel.coerceIn(0.56f, 1.0f)
        val sprintWeight = if (hero.isSprinting) (walkAmount - 0.6f).coerceIn(0f, 1f) else 0f
        val walkFreq = if (hero.isSprinting) 9.4f else 6.6f
        val walkAmp = if (hero.isSprinting) 42f else 28f

        val cBlend = hero.crouchBlend
        val pBlend = hero.proneBlend
        val clBlend = hero.climbBlend
        val swBlend = hero.swimBlend
        val airBlend = hero.airBlend
        val flyBlend = hero.flyBlend
        val landSquash = hero.landSquash
        val hurt = hero.hurtRecoil

        val uprightWeight = (1f - pBlend).coerceIn(0f, 1f) * (1f - swBlend * 0.7f)
        val idleBreath = sin(animTime * 2.2f) * 0.022f
        val walkBob = kotlin.math.abs(sin(animTime * walkFreq)) * 0.055f * walkAmount.coerceAtMost(1f) * uprightWeight * (1f - clBlend)
        val swimBob = sin(animTime * 4.2f) * 0.08f * swBlend

        val hitFlash = hurt > 0.35f
        val effArmor = if (hitFlash) 0xFFEF4444L else armorColor
        val darkSteel = if (hitFlash) 0xFF991B1BL else 0xFF334155L
        val trimGold = trimColor
        val bootColor = 0xFF1E293BL
        val lightLevel = lit

        // Pelvis world height & tilt
        val pelvisY = 0.72f - 0.25f * cBlend - 0.50f * pBlend - 0.16f * landSquash + swimBob + walkBob
        val torsoPitchDeg =
            16f * sprintWeight +
            26f * cBlend +
            84f * pBlend +
            68f * swBlend +
            8f * clBlend +
            24f * flyBlend * walkAmount.coerceIn(0.2f, 1f) +
            (-hero.verticalVelocity * 1.4f).coerceIn(-12f, 15f) * airBlend -
            18f * hurt
        val crawlRoll = sin(animTime * 6.0f) * 10f * walkAmount.coerceAtMost(1f) * pBlend
        val swimRoll = sin(animTime * 6.5f) * 14f * swBlend
        val emoteWave = sin(hero.emoteProgress * Math.PI.toFloat())
        val swingWave = sin(swingProgress * Math.PI.toFloat())
        val useWave = sin(hero.useProgress * Math.PI.toFloat())
        val torsoYawTwist = -22f * swingWave + 10f * crawlRoll * 0.1f

        // Build pelvis root matrix (ground position + yaw + pelvis height)
        Matrix.setIdentityM(pelvisMatrix, 0)
        Matrix.translateM(pelvisMatrix, 0, x, y + pelvisY, z)
        Matrix.rotateM(pelvisMatrix, 0, yawDeg, 0f, 1f, 0f)

        // Build upper torso matrix pivoting at pelvis
        Matrix.setIdentityM(torsoMatrix, 0)
        Matrix.translateM(torsoMatrix, 0, 0f, idleBreath * 0.5f, 0f)
        Matrix.rotateM(torsoMatrix, 0, torsoYawTwist, 0f, 1f, 0f)
        Matrix.rotateM(torsoMatrix, 0, torsoPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(torsoMatrix, 0, crawlRoll + swimRoll, 0f, 0f, 1f)
        Matrix.multiplyMM(torsoMatrix, 0, pelvisMatrix, 0, torsoMatrix.clone(), 0)

        // 1. Articulated Legs (Thigh + Knee/Shin + Boot)
        val walkLeg = sin(animTime * walkFreq) * walkAmp * walkAmount.coerceAtMost(1.25f) * (1f - pBlend) * (1f - clBlend) * (1f - swBlend)
        val climbWave = sin(hero.climbPhase)
        val climbLeftThigh = (-52f + climbWave * 36f * hero.climbAmount.coerceAtLeast(0.25f)) * clBlend
        val climbRightThigh = (-52f - climbWave * 36f * hero.climbAmount.coerceAtLeast(0.25f)) * clBlend
        val climbLeftKnee = (72f - climbWave * 28f * hero.climbAmount.coerceAtLeast(0.25f)) * clBlend
        val climbRightKnee = (72f + climbWave * 28f * hero.climbAmount.coerceAtLeast(0.25f)) * clBlend

        val crawlWave = sin(animTime * 6.0f) * walkAmount.coerceAtMost(1f)
        val proneBaseLegPitch = 88f * pBlend
        val swimKickLeft = (68f + sin(animTime * 11f) * 26f) * swBlend
        val swimKickRight = (68f - sin(animTime * 11f) * 26f) * swBlend

        val airRise = (hero.verticalVelocity / 8.2f).coerceIn(-1f, 1f)
        val airLeftThigh = (if (airRise > 0f) -36f * airRise else 16f * -airRise) * airBlend
        val airRightThigh = (if (airRise > 0f) 18f * airRise else -24f * -airRise) * airBlend
        val airLeftKnee = (if (airRise > 0f) 56f * airRise else 22f * -airRise) * airBlend
        val airRightKnee = (if (airRise > 0f) 24f * airRise else 38f * -airRise) * airBlend

        val crouchThigh = -48f * cBlend - 34f * landSquash
        val crouchKnee = 78f * cBlend + 62f * landSquash

        val leftThighPitch = walkLeg + crouchThigh + climbLeftThigh + proneBaseLegPitch - crawlWave * 24f * pBlend + swimKickLeft + airLeftThigh + 24f * flyBlend
        val rightThighPitch = -walkLeg + crouchThigh + climbRightThigh + proneBaseLegPitch + crawlWave * 24f * pBlend + swimKickRight + airRightThigh + 16f * flyBlend
        val leftKneePitch = crouchKnee + climbLeftKnee + (if (walkLeg > 0f) walkLeg * 0.45f else 0f) + (crawlWave.coerceAtLeast(0f) * 45f * pBlend) + airLeftKnee + 18f * flyBlend
        val rightKneePitch = crouchKnee + climbRightKnee + (if (-walkLeg > 0f) -walkLeg * 0.45f else 0f) + ((-crawlWave).coerceAtLeast(0f) * 45f * pBlend) + airRightKnee + 18f * flyBlend

        val legSpreadRoll = (12f * pBlend) + (4f * cBlend)
        drawArticulatedLeg(vp, pelvisMatrix, -0.13f, leftThighPitch, -legSpreadRoll, leftKneePitch, effArmor, bootColor, lightLevel)
        drawArticulatedLeg(vp, pelvisMatrix, 0.13f, rightThighPitch, legSpreadRoll, rightKneePitch, effArmor, bootColor, lightLevel)

        // 2. Armored Torso + Chest Core + Belt (in torso space, pelvis at y=0, shoulders at y=0.66)
        drawMatrixBox(vp, torsoMatrix, 0f, 0.36f, 0f, 0.54f, 0.72f, 0.30f, 0f, 0f, effArmor, lightLevel)
        drawMatrixBox(vp, torsoMatrix, 0f, 0.40f, 0.145f, 0.24f, 0.24f, 0.05f, 0f, 0f, accentColor, 1.0f)
        drawMatrixBox(vp, torsoMatrix, 0f, 0.05f, 0f, 0.57f, 0.10f, 0.33f, 0f, 0f, trimGold, lightLevel)

        // 3. Shoulder Pauldrons
        drawMatrixBox(vp, torsoMatrix, -0.35f, 0.66f, 0f, 0.24f, 0.18f, 0.32f, 0f, -8f, darkSteel, lightLevel)
        drawMatrixBox(vp, torsoMatrix, 0.35f, 0.66f, 0f, 0.24f, 0.18f, 0.32f, 0f, 8f, darkSteel, lightLevel)
        drawMatrixBox(vp, torsoMatrix, -0.37f, 0.71f, 0.02f, 0.18f, 0.05f, 0.24f, 0f, -8f, accentColor, 1.0f)
        drawMatrixBox(vp, torsoMatrix, 0.37f, 0.71f, 0.02f, 0.18f, 0.05f, 0.24f, 0f, 8f, accentColor, 1.0f)
        if (equippedArmorId == "void_armor" || equippedArmorId == "flame_armor" || equippedArmorId == "guardian_armor") {
            drawMatrixBox(vp, torsoMatrix, -0.46f, 0.76f, 0f, 0.09f, 0.18f, 0.22f, 0f, -24f, accentColor, 1.0f)
            drawMatrixBox(vp, torsoMatrix, 0.46f, 0.76f, 0f, 0.09f, 0.18f, 0.22f, 0f, 24f, accentColor, 1.0f)
        }

        // 4. Customizable Flowing Cape / Winged Mantle on Back
        val capeWave = 10f + sin(animTime * 2.8f) * 6f + walkAmount * 18f + airBlend * 32f + flyBlend * 38f - pBlend * 6f
        when (capeStyleId) {
            "none" -> {}
            "winged" -> {
                val wingFlap = 12f + sin(animTime * 3.8f) * 8f + airBlend * 18f + flyBlend * 22f
                drawMatrixBox(vp, torsoMatrix, -0.36f, 0.44f, -0.24f, 0.56f, 0.70f, 0.05f, capeWave * 0.6f, -wingFlap, darkSteel, lightLevel)
                drawMatrixBox(vp, torsoMatrix, 0.36f, 0.44f, -0.24f, 0.56f, 0.70f, 0.05f, capeWave * 0.6f, wingFlap, darkSteel, lightLevel)
                drawMatrixBox(vp, torsoMatrix, -0.44f, 0.50f, -0.27f, 0.44f, 0.16f, 0.06f, capeWave * 0.6f, -wingFlap, accentColor, 1.0f)
                drawMatrixBox(vp, torsoMatrix, 0.44f, 0.50f, -0.27f, 0.44f, 0.16f, 0.06f, capeWave * 0.6f, wingFlap, accentColor, 1.0f)
            }
            "royal" -> {
                drawMatrixBox(vp, torsoMatrix, 0f, 0.33f, -0.22f, 0.54f, 0.84f, 0.05f, capeWave, 0f, effArmor, lightLevel)
                drawMatrixBox(vp, torsoMatrix, 0f, -0.02f, -0.29f, 0.50f, 0.14f, 0.06f, capeWave, 0f, trimGold, 1.0f)
                drawMatrixBox(vp, torsoMatrix, 0f, 0.58f, -0.21f, 0.62f, 0.14f, 0.10f, 4f, 0f, trimGold, 1.0f)
            }
            "shadow" -> {
                drawMatrixBox(vp, torsoMatrix, 0f, 0.35f, -0.22f, 0.36f, 0.74f, 0.045f, capeWave * 1.1f, 0f, 0xFF1E1B2EL, lightLevel)
                drawMatrixBox(vp, torsoMatrix, 0f, 0.04f, -0.27f, 0.24f, 0.16f, 0.05f, capeWave * 1.1f, 0f, accentColor, 1.0f)
            }
            else -> {
                drawMatrixBox(vp, torsoMatrix, 0f, 0.33f, -0.22f, 0.44f, 0.78f, 0.05f, capeWave, 0f, darkSteel, lightLevel)
                drawMatrixBox(vp, torsoMatrix, 0f, 0.02f, -0.28f, 0.40f, 0.12f, 0.055f, capeWave, 0f, accentColor, 0.95f)
            }
        }

        // 5. Head + Helmet + Glowing Visor + Crest / Frozen Crown
        val headCounterPitch = -(18f * cBlend + 62f * pBlend + 46f * swBlend)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, 0f, 0.74f, 0f)
        Matrix.rotateM(tempMatrix, 0, headCounterPitch, 1f, 0f, 0f)
        val headMatrix = FloatArray(16)
        Matrix.multiplyMM(headMatrix, 0, torsoMatrix, 0, tempMatrix, 0)

        drawMatrixBox(vp, headMatrix, 0f, 0.20f, 0f, 0.44f, 0.44f, 0.44f, 0f, 0f, darkSteel, lightLevel)
        drawMatrixBox(vp, headMatrix, 0f, 0.21f, 0.21f, 0.34f, 0.11f, 0.05f, 0f, 0f, accentColor, 1.0f)
        if (equippedArmorId == "frozen_crown") {
            drawMatrixBox(vp, headMatrix, 0f, 0.42f, 0f, 0.48f, 0.08f, 0.48f, 0f, 0f, 0xFF38BDF8L, 1.0f)
            drawMatrixBox(vp, headMatrix, -0.15f, 0.52f, 0.08f, 0.09f, 0.18f, 0.09f, 0f, 0f, 0xFFE0F2FEL, 1.0f)
            drawMatrixBox(vp, headMatrix, 0f, 0.56f, 0.10f, 0.11f, 0.25f, 0.11f, 0f, 0f, 0xFFFFFFFFL, 1.0f)
            drawMatrixBox(vp, headMatrix, 0.15f, 0.52f, 0.08f, 0.09f, 0.18f, 0.09f, 0f, 0f, 0xFFE0F2FEL, 1.0f)
        } else {
            drawMatrixBox(vp, headMatrix, 0f, 0.41f, 0.02f, 0.48f, 0.09f, 0.48f, 0f, 0f, effArmor, lightLevel)
            drawMatrixBox(vp, headMatrix, 0f, 0.48f, -0.02f, 0.10f, 0.14f, 0.36f, 0f, 0f, accentColor, 1.0f)
        }

        // 6. Left & Right Arms + Weapon
        val armWalk = sin(animTime * walkFreq) * (if (hero.isSprinting) 36f else 24f) * walkAmount.coerceAtMost(1.2f) * (1f - pBlend) * (1f - clBlend) * (1f - swBlend)
        val climbLeftArm = (-132f + climbWave * 36f * hero.climbAmount.coerceAtLeast(0.25f)) * clBlend
        val climbRightArm = (-132f - climbWave * 36f * hero.climbAmount.coerceAtLeast(0.25f)) * clBlend
        val proneLeftArm = (-118f + crawlWave * 32f) * pBlend
        val proneRightArm = (-118f - crawlWave * 32f) * pBlend
        val swimLeftArm = (-115f + sin(animTime * 7f) * 48f) * swBlend
        val swimRightArm = (-115f - sin(animTime * 7f) * 48f) * swBlend
        val airLeftArm = (if (airRise > 0f) -56f else -38f) * airBlend
        val airRightArm = (if (airRise > 0f) -44f else -34f) * airBlend
        val flyArm = 26f * flyBlend

        val emoteLeftPitch = if (hero.emoteType == 0) -155f * emoteWave else -30f * emoteWave
        val emoteLeftRoll = if (hero.emoteType == 0) (-28f + sin(hero.emoteProgress * Math.PI.toFloat() * 4f) * 26f) * emoteWave else -16f * emoteWave
        val emoteRightPitch = if (hero.emoteType == 1) -162f * emoteWave else 0f

        val leftArmPitch = -armWalk - 12f * cBlend + climbLeftArm + proneLeftArm + swimLeftArm + airLeftArm + flyArm + emoteLeftPitch
        val leftArmRoll = -10f * clBlend - 20f * pBlend - 36f * airBlend - (24f + cos(animTime * 7f) * 16f) * swBlend - 12f * flyBlend + emoteLeftRoll

        val rightArmPitch = armWalk - 22f - 14f * cBlend + climbRightArm + proneRightArm + swimRightArm + airRightArm + flyArm -
            96f * swingWave - 64f * useWave + emoteRightPitch
        val rightArmRoll = 10f * clBlend + 20f * pBlend + 36f * airBlend + (24f - cos(animTime * 7f) * 16f) * swBlend + 12f * flyBlend +
            26f * swingWave

        drawArticulatedArm(vp, torsoMatrix, -0.36f, 0.64f, leftArmPitch, leftArmRoll, effArmor, darkSteel, lightLevel)
        val rightArmMtx = drawArticulatedArm(vp, torsoMatrix, 0.36f, 0.64f, rightArmPitch, rightArmRoll, effArmor, darkSteel, lightLevel)

        // Hide or tuck weapon gently while climbing so hands grab rungs cleanly, show full held item otherwise
        if (clBlend < 0.65f) {
            drawHeldItemOnArmMatrix(vp, rightArmMtx, heldItemId, heldCategory, heldBlock, weaponColor, lightLevel)
        }
    }

    private fun drawArticulatedLeg(
        vp: FloatArray,
        pelvisMtx: FloatArray,
        localX: Float,
        thighPitchDeg: Float,
        thighRollDeg: Float,
        kneePitchDeg: Float,
        armorColor: Long,
        bootColor: Long,
        lightLevel: Float
    ) {
        val thighMtx = FloatArray(16)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, localX, 0f, 0f)
        Matrix.rotateM(tempMatrix, 0, thighPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(tempMatrix, 0, thighRollDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(thighMtx, 0, pelvisMtx, 0, tempMatrix, 0)

        // Upper Thigh (0.37f long)
        drawMatrixBox(vp, thighMtx, 0f, -0.185f, 0f, 0.21f, 0.37f, 0.22f, 0f, 0f, armorColor, lightLevel)

        // Knee Pivot at y = -0.36f
        val shinMtx = FloatArray(16)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, 0f, -0.36f, 0f)
        Matrix.rotateM(tempMatrix, 0, kneePitchDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(shinMtx, 0, thighMtx, 0, tempMatrix, 0)

        // Lower Shin + Boot
        drawMatrixBox(vp, shinMtx, 0f, -0.12f, 0f, 0.20f, 0.24f, 0.21f, 0f, 0f, armorColor, lightLevel)
        drawMatrixBox(vp, shinMtx, 0f, -0.25f, 0.02f, 0.23f, 0.22f, 0.26f, 0f, 0f, bootColor, lightLevel)
    }

    private fun drawArticulatedArm(
        vp: FloatArray,
        torsoMtx: FloatArray,
        localX: Float,
        localY: Float,
        pitchDeg: Float,
        rollDeg: Float,
        armorColor: Long,
        gloveColor: Long,
        lightLevel: Float
    ): FloatArray {
        val armMtx = FloatArray(16)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, localX, localY, 0f)
        Matrix.rotateM(tempMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(tempMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(armMtx, 0, torsoMtx, 0, tempMatrix, 0)

        drawMatrixBox(vp, armMtx, 0f, -0.22f, 0f, 0.19f, 0.44f, 0.19f, 0f, 0f, armorColor, lightLevel)
        drawMatrixBox(vp, armMtx, 0f, -0.50f, 0f, 0.18f, 0.18f, 0.18f, 0f, 0f, gloveColor, lightLevel)
        return armMtx
    }

    private fun drawHeldItemOnArmMatrix(
        vp: FloatArray,
        armMtx: FloatArray,
        itemId: String?,
        category: ItemCategory,
        placeBlock: BlockType?,
        itemColor: Long,
        lightLevel: Float
    ) {
        val base = FloatArray(16)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, 0f, -0.54f, 0.14f)
        Matrix.rotateM(tempMatrix, 0, 52f, 1f, 0f, 0f)
        Matrix.multiplyMM(base, 0, armMtx, 0, tempMatrix, 0)

        drawDetailedItem3D(
            vp = vp,
            anchorMtx = base,
            itemId = itemId,
            category = category,
            placeBlock = placeBlock,
            itemColor = itemColor,
            lightLevel = lightLevel,
            scale = 1.0f
        )
    }

    private fun drawDetailedItem3D(
        vp: FloatArray,
        anchorMtx: FloatArray,
        itemId: String?,
        category: ItemCategory,
        placeBlock: BlockType?,
        itemColor: Long,
        lightLevel: Float,
        scale: Float
    ) {
        val base = FloatArray(16)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.scaleM(tempMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(base, 0, anchorMtx, 0, tempMatrix, 0)

        when (category) {
            ItemCategory.SWORD -> {
                if (itemId == "trident_deep") {
                    drawMatrixBox(vp, base, 0f, 0.15f, 0f, 0.065f, 0.92f, 0.065f, 0f, 0f, 0xFF0F766EL, lightLevel)
                    drawMatrixBox(vp, base, 0f, 0.56f, 0f, 0.36f, 0.07f, 0.08f, 0f, 0f, 0xFFFACC15L, 1.0f)
                    drawMatrixBox(vp, base, -0.14f, 0.72f, 0f, 0.055f, 0.28f, 0.055f, 0f, 0f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.78f, 0f, 0.065f, 0.38f, 0.065f, 0f, 0f, 0xFFE0F2FEL, 1.0f)
                    drawMatrixBox(vp, base, 0.14f, 0.72f, 0f, 0.055f, 0.28f, 0.055f, 0f, 0f, itemColor, 1.0f)
                } else {
                    drawMatrixBox(vp, base, 0f, -0.14f, 0f, 0.06f, 0.26f, 0.06f, 0f, 0f, 0xFF5C4033L, lightLevel)
                    drawMatrixBox(vp, base, 0f, -0.27f, 0f, 0.09f, 0.08f, 0.09f, 0f, 0f, 0xFFF59E0BL, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.02f, 0f, 0.30f, 0.07f, 0.09f, 0f, 0f, 0xFFF59E0BL, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.50f, 0f, 0.12f, 0.90f, 0.05f, 0f, 0f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.52f, 0f, 0.05f, 0.84f, 0.068f, 0f, 0f, 0xFFFFFFFFL, 1.0f)
                }
            }
            ItemCategory.PICKAXE -> {
                drawMatrixBox(vp, base, 0f, 0.18f, 0f, 0.07f, 0.78f, 0.07f, 0f, 0f, 0xFF8A5A36L, lightLevel)
                drawMatrixBox(vp, base, 0f, 0.54f, 0f, 0.54f, 0.11f, 0.11f, 0f, 0f, itemColor, 1.0f)
                drawMatrixBox(vp, base, -0.24f, 0.48f, 0f, 0.12f, 0.14f, 0.09f, 0f, 24f, itemColor, 1.0f)
                drawMatrixBox(vp, base, 0.24f, 0.48f, 0f, 0.12f, 0.14f, 0.09f, 0f, -24f, itemColor, 1.0f)
            }
            ItemCategory.RANGED -> {
                if (itemId == "nature_bow") {
                    // Curved 3D Bow + String + Nocked Arrow
                    drawMatrixBox(vp, base, 0f, 0.16f, 0.08f, 0.08f, 0.42f, 0.08f, 0f, 0f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.44f, 0.02f, 0.07f, 0.26f, 0.07f, 28f, 0f, 0xFF6E4A2DL, lightLevel)
                    drawMatrixBox(vp, base, 0f, -0.12f, 0.02f, 0.07f, 0.26f, 0.07f, -28f, 0f, 0xFF6E4A2DL, lightLevel)
                    drawMatrixBox(vp, base, 0f, 0.16f, -0.06f, 0.02f, 0.72f, 0.02f, 0f, 0f, 0xFFE2E8F0L, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.16f, 0.14f, 0.05f, 0.05f, 0.48f, 0f, 0f, 0xFFFDE047L, 1.0f)
                } else {
                    // Shadow Staff
                    drawMatrixBox(vp, base, 0f, 0.18f, 0f, 0.075f, 0.94f, 0.075f, 0f, 0f, 0xFF312E81L, lightLevel)
                    drawMatrixBox(vp, base, -0.09f, 0.68f, 0f, 0.06f, 0.22f, 0.06f, 0f, -18f, 0xFF6366F1L, 1.0f)
                    drawMatrixBox(vp, base, 0.09f, 0.68f, 0f, 0.06f, 0.22f, 0.06f, 0f, 18f, 0xFF6366F1L, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.74f, 0f, 0.22f, 0.22f, 0.22f, 22f, 22f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.74f, 0f, 0.12f, 0.12f, 0.12f, 0f, 0f, 0xFFFFFFFFL, 1.0f)
                }
            }
            ItemCategory.ARMOR -> {
                if (itemId == "frozen_crown") {
                    drawMatrixBox(vp, base, 0f, 0.04f, 0f, 0.36f, 0.11f, 0.36f, 0f, 0f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, -0.12f, 0.17f, 0.10f, 0.08f, 0.18f, 0.08f, 0f, 0f, 0xFFE0F2FEL, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.21f, 0.10f, 0.10f, 0.24f, 0.10f, 0f, 0f, 0xFFFFFFFFL, 1.0f)
                    drawMatrixBox(vp, base, 0.12f, 0.17f, 0.10f, 0.08f, 0.18f, 0.08f, 0f, 0f, 0xFFE0F2FEL, 1.0f)
                } else {
                    // Miniature 3D Armored Chestplate
                    drawMatrixBox(vp, base, 0f, 0.10f, 0f, 0.34f, 0.42f, 0.22f, 0f, 0f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, -0.22f, 0.26f, 0f, 0.16f, 0.14f, 0.22f, 0f, -12f, itemColor, 0.9f)
                    drawMatrixBox(vp, base, 0.22f, 0.26f, 0f, 0.16f, 0.14f, 0.22f, 0f, 12f, itemColor, 0.9f)
                    drawMatrixBox(vp, base, 0f, 0.12f, 0.11f, 0.14f, 0.14f, 0.05f, 0f, 0f, 0xFFFFFFFFL, 1.0f)
                    drawMatrixBox(vp, base, 0f, -0.05f, 0f, 0.36f, 0.07f, 0.24f, 0f, 0f, 0xFFF59E0BL, 1.0f)
                }
            }
            ItemCategory.FOOD -> {
                if (itemId?.contains("apple") == true) {
                    drawMatrixBox(vp, base, 0f, 0.06f, 0f, 0.28f, 0.26f, 0.28f, 0f, 0f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, 0f, 0.24f, 0f, 0.06f, 0.12f, 0.06f, 0f, 10f, 0xFF78350FL, lightLevel)
                    drawMatrixBox(vp, base, 0.08f, 0.24f, 0f, 0.12f, 0.05f, 0.08f, 0f, -15f, 0xFF4ADE80L, 1.0f)
                } else {
                    drawMatrixBox(vp, base, 0f, 0.06f, 0f, 0.34f, 0.14f, 0.24f, 10f, 12f, itemColor, 1.0f)
                    drawMatrixBox(vp, base, 0.06f, 0.11f, 0.02f, 0.10f, 0.06f, 0.10f, 10f, 12f, 0xFFF8FAFC, 1.0f)
                }
            }
            ItemCategory.KEY -> {
                drawMatrixBox(vp, base, 0f, -0.04f, 0f, 0.22f, 0.22f, 0.07f, 0f, 0f, itemColor, 1.0f)
                drawMatrixBox(vp, base, 0f, -0.04f, 0f, 0.10f, 0.10f, 0.09f, 0f, 0f, 0xFF0F172AL, 1.0f)
                drawMatrixBox(vp, base, 0f, 0.28f, 0f, 0.07f, 0.44f, 0.07f, 0f, 0f, itemColor, 1.0f)
                drawMatrixBox(vp, base, 0.10f, 0.42f, 0f, 0.14f, 0.07f, 0.07f, 0f, 0f, itemColor, 1.0f)
                drawMatrixBox(vp, base, 0.09f, 0.29f, 0f, 0.12f, 0.06f, 0.07f, 0f, 0f, itemColor, 1.0f)
            }
            ItemCategory.MATERIAL -> {
                when (itemId) {
                    "stick" -> {
                        drawMatrixBox(vp, base, 0f, 0.16f, 0f, 0.07f, 0.62f, 0.07f, 0f, 14f, itemColor, lightLevel)
                    }
                    "bone" -> {
                        drawMatrixBox(vp, base, 0f, 0.12f, 0f, 0.08f, 0.48f, 0.08f, 0f, 15f, 0xFFF8FAFC, 1.0f)
                        drawMatrixBox(vp, base, 0f, 0.36f, 0f, 0.20f, 0.10f, 0.12f, 0f, 15f, 0xFFF8FAFC, 1.0f)
                        drawMatrixBox(vp, base, 0f, -0.12f, 0f, 0.20f, 0.10f, 0.12f, 0f, 15f, 0xFFF8FAFC, 1.0f)
                    }
                    "iron_ingot", "gold_ingot" -> {
                        drawMatrixBox(vp, base, 0f, 0.05f, 0f, 0.34f, 0.12f, 0.20f, 12f, 10f, itemColor, 1.0f)
                        drawMatrixBox(vp, base, 0f, 0.12f, 0f, 0.26f, 0.07f, 0.14f, 12f, 10f, 0xFFFFFFFFL, 1.0f)
                    }
                    "diamond", "aether_crystal" -> {
                        drawMatrixBox(vp, base, 0f, 0.12f, 0f, 0.20f, 0.38f, 0.20f, 12f, 20f, itemColor, 1.0f)
                        drawMatrixBox(vp, base, 0.08f, 0.04f, 0.08f, 0.12f, 0.22f, 0.12f, -10f, -15f, 0xFFFFFFFFL, 1.0f)
                    }
                    else -> {
                        drawMatrixBox(vp, base, 0f, 0.08f, 0f, 0.24f, 0.22f, 0.24f, 10f, 14f, itemColor, 1.0f)
                        drawMatrixBox(vp, base, 0.09f, 0.14f, 0.07f, 0.12f, 0.12f, 0.12f, 10f, 14f, 0xFFE2E8F0L, 1.0f)
                    }
                }
            }
            ItemCategory.BLOCK -> {
                when (placeBlock) {
                    BlockType.TORCH_BLOCK -> {
                        drawMatrixBox(vp, base, 0f, 0.10f, 0f, 0.09f, 0.44f, 0.09f, 0f, 0f, 0xFF8A5A36L, lightLevel)
                        drawMatrixBox(vp, base, 0f, 0.36f, 0f, 0.14f, 0.16f, 0.14f, 0f, 0f, 0xFFF97316L, 1.0f)
                        drawMatrixBox(vp, base, 0f, 0.44f, 0f, 0.10f, 0.12f, 0.10f, 0f, 0f, 0xFFFEF08AL, 1.0f)
                    }
                    BlockType.LADDER -> {
                        drawMatrixBox(vp, base, -0.14f, 0.14f, 0f, 0.06f, 0.56f, 0.06f, 0f, 0f, 0xFF7C4E26L, lightLevel)
                        drawMatrixBox(vp, base, 0.14f, 0.14f, 0f, 0.06f, 0.56f, 0.06f, 0f, 0f, 0xFF7C4E26L, lightLevel)
                        drawMatrixBox(vp, base, 0f, -0.02f, 0f, 0.30f, 0.06f, 0.06f, 0f, 0f, itemColor, 1.0f)
                        drawMatrixBox(vp, base, 0f, 0.14f, 0f, 0.30f, 0.06f, 0.06f, 0f, 0f, itemColor, 1.0f)
                        drawMatrixBox(vp, base, 0f, 0.30f, 0f, 0.30f, 0.06f, 0.06f, 0f, 0f, itemColor, 1.0f)
                    }
                    BlockType.CRAFTING_TABLE -> {
                        drawMatrixBox(vp, base, 0f, 0.08f, 0f, 0.32f, 0.28f, 0.32f, 12f, 14f, itemColor, 1.0f)
                        drawMatrixBox(vp, base, 0f, 0.22f, 0f, 0.34f, 0.06f, 0.34f, 12f, 14f, 0xFF5C3A1EL, lightLevel)
                        drawMatrixBox(vp, base, 0f, 0.08f, 0.165f, 0.14f, 0.16f, 0.03f, 12f, 14f, 0xFF94A3B8L, 1.0f)
                    }
                    BlockType.FURNACE -> {
                        drawMatrixBox(vp, base, 0f, 0.08f, 0f, 0.32f, 0.32f, 0.32f, 12f, 14f, itemColor, lightLevel)
                        drawMatrixBox(vp, base, 0f, 0.02f, 0.165f, 0.18f, 0.13f, 0.03f, 12f, 14f, 0xFFF97316L, 1.0f)
                    }
                    BlockType.CHEST -> {
                        drawMatrixBox(vp, base, 0f, 0.08f, 0f, 0.32f, 0.28f, 0.28f, 12f, 14f, itemColor, lightLevel)
                        drawMatrixBox(vp, base, 0f, 0.16f, 0f, 0.33f, 0.04f, 0.29f, 12f, 14f, 0xFF4A2E14L, lightLevel)
                        drawMatrixBox(vp, base, 0f, 0.12f, 0.15f, 0.08f, 0.10f, 0.04f, 12f, 14f, 0xFFFACC15L, 1.0f)
                    }
                    BlockType.GRASS, BlockType.SNOW_GRASS -> {
                        drawMatrixBox(vp, base, 0f, 0.04f, 0f, 0.30f, 0.22f, 0.30f, 12f, 14f, 0xFF7D5536L, lightLevel)
                        drawMatrixBox(vp, base, 0f, 0.19f, 0f, 0.31f, 0.10f, 0.31f, 12f, 14f, itemColor, 1.0f)
                    }
                    BlockType.WOOD_LOG -> {
                        drawMatrixBox(vp, base, 0f, 0.08f, 0f, 0.30f, 0.32f, 0.30f, 12f, 14f, itemColor, lightLevel)
                        drawMatrixBox(vp, base, 0f, 0.24f, 0f, 0.22f, 0.04f, 0.22f, 12f, 14f, 0xFFB88D5AL, 1.0f)
                    }
                    else -> {
                        drawMatrixBox(vp, base, 0f, 0.08f, 0f, 0.30f, 0.30f, 0.30f, 12f, 14f, itemColor, 1.0f)
                    }
                }
            }
        }
    }

    private fun drawMatrixBox(
        vp: FloatArray,
        parentMtx: FloatArray,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        pitchDeg: Float, rollDeg: Float,
        colorHex: Long,
        lightLevel: Float
    ) {
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, lx, ly, lz)
        if (pitchDeg != 0f) Matrix.rotateM(tempMatrix, 0, pitchDeg, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(tempMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.scaleM(tempMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(modelMatrix, 0, parentMtx, 0, tempMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vp, 0, modelMatrix, 0)
        uploadColorAndDraw(colorHex, lightLevel)
    }

    fun drawFirstPersonHeld(
        projMatrix: FloatArray,
        itemColor: Long,
        isWeaponOrTool: Boolean,
        swingProgress: Float,
        bobPhase: Float,
        lightLevel: Float,
        hero: com.example.game.HeroAnimState = com.example.game.HeroAnimState(),
        heldCategory: ItemCategory = if (isWeaponOrTool) ItemCategory.SWORD else ItemCategory.BLOCK,
        heldItemId: String? = null,
        heldBlock: BlockType? = null,
        armorColor: Long = 0xFF475569L
    ) {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        val effLight = lightLevel.coerceIn(0.62f, 1.0f)
        val swingRad = sin(swingProgress * Math.PI.toFloat())
        val useRad = sin(hero.useProgress * Math.PI.toFloat())
        val emoteRad = sin(hero.emoteProgress * Math.PI.toFloat())
        val crouchDrop = hero.crouchBlend * 0.06f + hero.proneBlend * 0.10f + hero.landSquash * 0.09f
        val swimTilt = hero.swimBlend * 16f
        val bobX = cos(bobPhase * 0.5f) * (0.025f + hero.proneBlend * 0.02f)
        val bobY = sin(bobPhase) * 0.025f - crouchDrop

        // Climbing animation: show both hands reaching & pulling up rungs!
        if (hero.climbBlend > 0.25f) {
            val climbLeft = sin(hero.climbPhase) * 0.18f * hero.climbBlend
            val climbRight = -sin(hero.climbPhase) * 0.18f * hero.climbBlend
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, -0.42f, -0.22f + climbLeft, -0.78f)
            Matrix.rotateM(modelMatrix, 0, -58f + climbLeft * 90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.15f, 0.15f, 0.52f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
            uploadColorAndDraw(armorColor, effLight)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0.42f, -0.22f + climbRight, -0.78f)
            Matrix.rotateM(modelMatrix, 0, -58f + climbRight * 90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.15f, 0.15f, 0.52f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
            uploadColorAndDraw(armorColor, effLight)
            return
        }

        // Left wave hand during emote
        if (emoteRad > 0.05f) {
            val wave = sin(hero.emoteProgress * Math.PI.toFloat() * 4f) * 22f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, -0.45f, -0.18f + emoteRad * 0.28f, -0.82f)
            Matrix.rotateM(modelMatrix, 0, -45f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, wave, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.15f, 0.15f, 0.52f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
            uploadColorAndDraw(0xFF38BDF8L, effLight)
        }

        // Right armored forearm in bottom-right corner
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(
            modelMatrix, 0,
            0.52f + bobX - swingRad * 0.22f - useRad * 0.18f,
            -0.44f + bobY - swingRad * 0.14f + useRad * 0.16f + emoteRad * 0.18f,
            -0.82f
        )
        Matrix.rotateM(modelMatrix, 0, -24f - swingRad * 48f - swimTilt + emoteRad * 20f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, -18f + swingRad * 26f + hero.proneBlend * 14f, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.16f, 0.16f, 0.56f)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        uploadColorAndDraw(armorColor, effLight)

        // Held voxel weapon, pickaxe, bow/staff, armor, key, food, material, or detailed block in 1st person
        val heldAnchor = FloatArray(16)
        Matrix.setIdentityM(heldAnchor, 0)
        Matrix.translateM(
            heldAnchor, 0,
            0.44f + bobX - swingRad * 0.30f - useRad * 0.20f,
            -0.25f + bobY - swingRad * 0.12f + useRad * 0.18f + emoteRad * 0.24f,
            -0.96f
        )
        Matrix.rotateM(heldAnchor, 0, -16f - swingRad * 64f - swimTilt, 1f, 0f, 0f)
        Matrix.rotateM(heldAnchor, 0, 12f + swingRad * 25f + emoteRad * 18f, 0f, 0f, 1f)

        drawDetailedItem3D(
            vp = projMatrix,
            anchorMtx = heldAnchor,
            itemId = heldItemId,
            category = heldCategory,
            placeBlock = heldBlock,
            itemColor = itemColor,
            lightLevel = effLight,
            scale = 0.65f
        )
    }

    fun drawSolidCube(
        vp: FloatArray,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        colorHex: Long,
        lightLevel: Float = 1f,
        yawDeg: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vp, 0, modelMatrix, 0)
        uploadColorAndDraw(colorHex, lightLevel)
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
        quad(-h, h, -h, -h, h, h, h, h, h, h, h, -h, 1.04f) // +Y
        quad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0.68f) // -Y
        quad(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0.92f) // +Z
        quad(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0.86f) // -Z
        quad(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 0.80f) // +X
        quad(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, 0.84f) // -X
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
