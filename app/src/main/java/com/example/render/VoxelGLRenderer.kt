package com.example.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.game.CreatureEntity
import com.example.game.DroppedItemEntity
import com.example.game.HeroAnimState
import com.example.game.ItemCategory
import com.example.game.ProjectileEntity
import com.example.game.RemotePlayerAvatar
import com.example.world.BlockType
import com.example.world.ChunkCoord
import com.example.world.RaycastHit
import com.example.world.WorldManager
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class VoxelGLRenderer(
    private val worldProvider: () -> WorldManager?,
    private val snapshotProvider: () -> RenderSnapshot
) : GLSurfaceView.Renderer {

    data class RenderSnapshot(
        val camX: Float = 0f,
        val camY: Float = 42f,
        val camZ: Float = 0f,
        val playerX: Float = 0f,
        val playerY: Float = 40f,
        val playerZ: Float = 0f,
        val yawDeg: Float = 0f,
        val pitchDeg: Float = 0f,
        val timeOfDay: Float = 0.25f, // 0..1 (0.25 = noon, 0.75 = midnight)
        val inWater: Boolean = false,
        val inLava: Boolean = false,
        val isThirdPerson: Boolean = false,
        val animTime: Float = 0f,
        val walkAmount: Float = 0f,
        val swingProgress: Float = 0f,
        val heldItemColorHex: Long = 0xFF22D3EEL,
        val heldIsWeaponOrTool: Boolean = true,
        val heldItemCategory: ItemCategory = ItemCategory.SWORD,
        val heldItemId: String? = null,
        val heldBlock: BlockType? = null,
        val armorColorHex: Long = 0xFF475569L,
        val armorAccentHex: Long = 0xFF38BDF8L,
        val armorTrimHex: Long = 0xFFF59E0BL,
        val equippedArmorId: String? = null,
        val capeStyleId: String = "knight",
        val heldLightBoost: Float = 0f,
        val heroAnim: HeroAnimState = HeroAnimState(),
        val targetHit: RaycastHit? = null,
        val creatures: List<CreatureEntity> = emptyList(),
        val projectiles: List<ProjectileEntity> = emptyList(),
        val drops: List<DroppedItemEntity> = emptyList(),
        val remotePlayers: List<RemotePlayerAvatar> = emptyList(),
        val fogDistance: Float = 56f
    )

    private var chunkProgram = 0
    private var textureId = 0
    private var aPosLoc = 0
    private var aUvLoc = 0
    private var aShadeLoc = 0
    private var aEmissiveLoc = 0
    private var aSkyLoc = 0
    private var uMvpLoc = 0
    private var uTexLoc = 0
    private var uSunLevelLoc = 0
    private var uFogColorLoc = 0
    private var uFogDistLoc = 0
    private var uCamPosLoc = 0
    private var uWaterTintLoc = 0

    private val entityRenderer = EntityRenderer()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private val meshCache = ConcurrentHashMap<ChunkCoord, ChunkMeshData>()
    private val pendingMeshes = ConcurrentHashMap.newKeySet<ChunkCoord>()
    private val meshExecutor = Executors.newFixedThreadPool(2)

    fun clearMeshCache() {
        meshCache.clear()
        pendingMeshes.clear()
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val vs = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec2 aUv;
            attribute float aShade;
            attribute float aEmissive;
            attribute float aSky;
            varying vec2 vUv;
            varying float vShade;
            varying float vEmissive;
            varying float vSky;
            varying vec3 vWorldPos;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vUv = aUv;
                vShade = aShade;
                vEmissive = aEmissive;
                vSky = aSky;
                vWorldPos = aPos;
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uSunLevel;
            uniform vec3 uFogColor;
            uniform float uFogDist;
            uniform vec3 uCamPos;
            uniform float uWaterTint;
            varying vec2 vUv;
            varying float vShade;
            varying float vEmissive;
            varying float vSky;
            varying vec3 vWorldPos;
            void main() {
                vec4 tex = texture2D(uTex, vUv);
                if (tex.a < 0.1) discard;
                float skyLight = max(0.18, uSunLevel * vSky);
                float light = max(skyLight * vShade, vEmissive);
                vec3 lit = tex.rgb * light;
                if (uWaterTint > 0.5) {
                    lit = mix(lit, vec3(0.08, 0.35, 0.65), 0.38);
                }
                float dist = distance(vWorldPos, uCamPos);
                float fog = clamp((dist - (uFogDist * 0.45)) / (uFogDist * 0.55), 0.0, 1.0);
                vec3 finalRgb = mix(lit, uFogColor, fog);
                gl_FragColor = vec4(finalRgb, tex.a);
            }
        """.trimIndent()

        chunkProgram = linkProgram(vs, fs)
        aPosLoc = GLES20.glGetAttribLocation(chunkProgram, "aPos")
        aUvLoc = GLES20.glGetAttribLocation(chunkProgram, "aUv")
        aShadeLoc = GLES20.glGetAttribLocation(chunkProgram, "aShade")
        aEmissiveLoc = GLES20.glGetAttribLocation(chunkProgram, "aEmissive")
        aSkyLoc = GLES20.glGetAttribLocation(chunkProgram, "aSky")
        uMvpLoc = GLES20.glGetUniformLocation(chunkProgram, "uMvp")
        uTexLoc = GLES20.glGetUniformLocation(chunkProgram, "uTex")
        uSunLevelLoc = GLES20.glGetUniformLocation(chunkProgram, "uSunLevel")
        uFogColorLoc = GLES20.glGetUniformLocation(chunkProgram, "uFogColor")
        uFogDistLoc = GLES20.glGetUniformLocation(chunkProgram, "uFogDist")
        uCamPosLoc = GLES20.glGetUniformLocation(chunkProgram, "uCamPos")
        uWaterTintLoc = GLES20.glGetUniformLocation(chunkProgram, "uWaterTint")

        textureId = uploadAtlasTexture()
        entityRenderer.initGl()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 68f, ratio, 0.12f, 180f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val snap = snapshotProvider()
        val world = worldProvider()

        // Dynamic sky color & sunlight from timeOfDay (0..1)
        val sunAngle = snap.timeOfDay * Math.PI.toFloat() * 2f
        val sunHeight = sin(sunAngle).coerceIn(-1f, 1f)
        val sunLevel = (((sunHeight + 0.35f) / 1.35f) + snap.heldLightBoost).coerceIn(0.22f, 1.0f)

        var skyR = 0.05f + 0.42f * sunLevel
        var skyG = 0.08f + 0.62f * sunLevel
        var skyB = 0.16f + 0.78f * sunLevel
        if (snap.inWater) {
            skyR = 0.06f; skyG = 0.25f; skyB = 0.48f
        } else if (snap.inLava) {
            skyR = 0.75f; skyG = 0.20f; skyB = 0.05f
        }

        GLES20.glClearColor(skyR, skyG, skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val yawRad = Math.toRadians(snap.yawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(snap.pitchDeg.toDouble()).toFloat()
        val dirX = -sin(yawRad) * cos(pitchRad)
        val dirY = sin(pitchRad)
        val dirZ = cos(yawRad) * cos(pitchRad)

        var eyeX = snap.camX
        var eyeY = snap.camY
        var eyeZ = snap.camZ
        if (snap.isThirdPerson) {
            var dist = 0.4f
            val maxCamDist = 2.9f
            val stanceLift = 0.28f - 0.08f * snap.heroAnim.crouchBlend - 0.14f * snap.heroAnim.proneBlend
            while (dist <= maxCamDist) {
                val tx = snap.camX - dirX * dist
                val ty = snap.camY - dirY * dist + stanceLift
                val tz = snap.camZ - dirZ * dist
                val hitSolid = world?.getBlock(
                    kotlin.math.floor(tx).toInt(),
                    kotlin.math.floor(ty).toInt(),
                    kotlin.math.floor(tz).toInt()
                )?.isSolid == true
                if (hitSolid) break
                eyeX = tx
                eyeY = ty
                eyeZ = tz
                dist += 0.25f
            }
        }

        Matrix.setLookAtM(
            viewMatrix, 0,
            eyeX, eyeY, eyeZ,
            snap.camX + dirX * 2f, snap.camY + dirY * 2f, snap.camZ + dirZ * 2f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        if (world != null) {
            scheduleDirtyChunks(world)
            drawWorldChunks(world, snap, sunLevel, skyR, skyG, skyB)
        }

        // Draw creatures, bosses, projectiles, drops, remote players, and player 3D character / held arm
        entityRenderer.beginPass(skyR, skyG, skyB, snap.fogDistance)
        snap.creatures.forEach { entityRenderer.drawCreature(vpMatrix, it, sunLevel) }
        snap.projectiles.forEach { entityRenderer.drawProjectile(vpMatrix, it) }
        snap.drops.forEach { entityRenderer.drawDroppedItem(vpMatrix, it, sunLevel) }
        snap.remotePlayers.forEach { entityRenderer.drawRemotePlayer(vpMatrix, it, sunLevel) }
        if (snap.isThirdPerson) {
            entityRenderer.drawVoxelHero(
                vp = vpMatrix,
                x = snap.playerX,
                y = snap.playerY,
                z = snap.playerZ,
                yawDeg = -snap.yawDeg,
                animTime = snap.animTime,
                walkAmount = snap.walkAmount,
                swingProgress = snap.swingProgress,
                armorColor = snap.armorColorHex,
                accentColor = snap.armorAccentHex,
                weaponColor = snap.heldItemColorHex,
                lightLevel = sunLevel,
                hero = snap.heroAnim,
                heldCategory = snap.heldItemCategory,
                heldItemId = snap.heldItemId,
                heldBlock = snap.heldBlock,
                equippedArmorId = snap.equippedArmorId,
                trimColor = snap.armorTrimHex,
                capeStyleId = snap.capeStyleId
            )
        } else {
            entityRenderer.drawFirstPersonHeld(
                projMatrix = projMatrix,
                itemColor = snap.heldItemColorHex,
                isWeaponOrTool = snap.heldIsWeaponOrTool,
                swingProgress = snap.swingProgress,
                bobPhase = snap.animTime * 7.5f * snap.walkAmount,
                lightLevel = sunLevel,
                hero = snap.heroAnim,
                heldCategory = snap.heldItemCategory,
                heldItemId = snap.heldItemId,
                heldBlock = snap.heldBlock,
                armorColor = snap.armorColorHex
            )
        }
        entityRenderer.endPass()

        // Draw targeted block highlight wireframe
        snap.targetHit?.let { hit ->
            entityRenderer.drawBlockHighlight(vpMatrix, hit.blockX, hit.blockY, hit.blockZ)
        }
    }

    private fun scheduleDirtyChunks(world: WorldManager) {
        // Remove stale mesh entries for unloaded chunks
        val keys = meshCache.keys.toList()
        for (k in keys) {
            if (!world.chunks.containsKey(k)) {
                meshCache.remove(k)
            }
        }

        var scheduled = 0
        for ((coord, chunk) in world.chunks) {
            if (chunk.isDirtyMesh && !pendingMeshes.contains(coord)) {
                chunk.isDirtyMesh = false
                pendingMeshes.add(coord)
                meshExecutor.execute {
                    try {
                        val mesh = ChunkMeshBuilder.buildMesh(chunk) { wx, y, wz ->
                            world.getBlock(wx, y, wz)
                        }
                        meshCache[coord] = mesh
                    } finally {
                        pendingMeshes.remove(coord)
                    }
                }
                scheduled++
                if (scheduled >= 4) break
            }
        }
    }

    private fun drawWorldChunks(
        world: WorldManager,
        snap: RenderSnapshot,
        sunLevel: Float,
        fogR: Float,
        fogG: Float,
        fogB: Float
    ) {
        GLES20.glUseProgram(chunkProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(uTexLoc, 0)
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(uSunLevelLoc, sunLevel)
        GLES20.glUniform3f(uFogColorLoc, fogR, fogG, fogB)
        GLES20.glUniform1f(uFogDistLoc, snap.fogDistance)
        GLES20.glUniform3f(uCamPosLoc, snap.camX, snap.camY, snap.camZ)
        GLES20.glUniform1f(uWaterTintLoc, if (snap.inWater) 1f else 0f)

        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glEnableVertexAttribArray(aUvLoc)
        GLES20.glEnableVertexAttribArray(aShadeLoc)
        GLES20.glEnableVertexAttribArray(aEmissiveLoc)
        GLES20.glEnableVertexAttribArray(aSkyLoc)

        val meshes = meshCache.values.toList()
        // Pass 1: Opaque geometry
        for (m in meshes) {
            val buf = m.opaqueBuffer ?: continue
            if (m.opaqueVertexCount <= 0) continue
            bindVertexBuffer(buf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, m.opaqueVertexCount)
        }

        // Pass 2: Transparent water / glass / leaves
        GLES20.glDepthMask(false)
        for (m in meshes) {
            val buf = m.transparentBuffer ?: continue
            if (m.transparentVertexCount <= 0) continue
            bindVertexBuffer(buf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, m.transparentVertexCount)
        }
        GLES20.glDepthMask(true)

        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aUvLoc)
        GLES20.glDisableVertexAttribArray(aShadeLoc)
        GLES20.glDisableVertexAttribArray(aEmissiveLoc)
        GLES20.glDisableVertexAttribArray(aSkyLoc)
    }

    private fun bindVertexBuffer(buf: java.nio.FloatBuffer) {
        val stride = ChunkMeshBuilder.FLOATS_PER_VERTEX * 4
        buf.position(0)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, stride, buf)
        buf.position(3)
        GLES20.glVertexAttribPointer(aUvLoc, 2, GLES20.GL_FLOAT, false, stride, buf)
        buf.position(5)
        GLES20.glVertexAttribPointer(aShadeLoc, 1, GLES20.GL_FLOAT, false, stride, buf)
        buf.position(6)
        GLES20.glVertexAttribPointer(aEmissiveLoc, 1, GLES20.GL_FLOAT, false, stride, buf)
        buf.position(7)
        GLES20.glVertexAttribPointer(aSkyLoc, 1, GLES20.GL_FLOAT, false, stride, buf)
    }

    private fun uploadAtlasTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val bmp = TextureAtlasGenerator.generateAtlasBitmap()
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        return ids[0]
    }

    companion object {
        fun linkProgram(vsSource: String, fsSource: String): Int {
            val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
            val prog = GLES20.glCreateProgram()
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
            return prog
        }

        private fun compileShader(type: Int, src: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, src)
            GLES20.glCompileShader(shader)
            return shader
        }
    }
}
