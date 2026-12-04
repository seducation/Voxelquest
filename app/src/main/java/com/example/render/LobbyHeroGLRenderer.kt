package com.example.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class LobbyHeroGLRenderer : GLSurfaceView.Renderer {

    @Volatile var userYawDeg: Float = 14f
    @Volatile var armorColorHex: Long = 0xFF334155L
    @Volatile var accentColorHex: Long = 0xFF38BDF8L
    @Volatile var weaponColorHex: Long = 0xFF22D3EEL

    private val entityRenderer = EntityRenderer()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var startTimeNs = System.nanoTime()

    private data class SnowMote(
        val x: Float,
        val yOffset: Float,
        val z: Float,
        val speed: Float,
        val size: Float
    )

    private val snowMotes = List(28) { i ->
        val angle = i * 2.39996f
        val rad = 1.6f + (i % 7) * 0.65f
        SnowMote(
            x = cos(angle) * rad,
            yOffset = (i % 9) * 0.45f,
            z = sin(angle) * rad - 1.5f,
            speed = 0.28f + (i % 5) * 0.08f,
            size = 0.045f + (i % 3) * 0.02f
        )
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        entityRenderer.initGl()
        startTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 44f, ratio, 0.2f, 90f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val elapsed = (System.nanoTime() - startTimeNs) / 1_000_000_000f

        // Crisp winter twilight sky matching the tactical icy valley
        GLES20.glClearColor(0.06f, 0.11f, 0.19f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val camBob = sin(elapsed * 0.9f) * 0.04f
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 1.32f + camBob, 4.15f,
            0f, 1.02f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        entityRenderer.beginPass(0.06f, 0.11f, 0.19f, 42f)

        // 1. 3D Voxel Pedestal & Snowy Valley Floor
        entityRenderer.drawSolidCube(vpMatrix, 0f, -0.35f, 0f, 2.2f, 0.70f, 2.2f, 0xFF1E293BL, 0.95f)
        entityRenderer.drawSolidCube(vpMatrix, 0f, -0.02f, 0f, 2.3f, 0.10f, 2.3f, 0xFFE2E8F0L, 0.95f)
        entityRenderer.drawSolidCube(vpMatrix, 0f, 0.03f, 0f, 1.45f, 0.04f, 1.45f, accentColorHex, 1.0f)

        // Surrounding snowy valley terrain & frozen lake
        entityRenderer.drawSolidCube(vpMatrix, 0f, -1.0f, -8f, 36f, 0.8f, 24f, 0xFF334155L, 0.75f)
        entityRenderer.drawSolidCube(vpMatrix, -5.5f, -0.58f, -5.5f, 7f, 0.25f, 6f, 0xFF38BDF8L, 0.65f)
        entityRenderer.drawSolidCube(vpMatrix, 5.5f, -0.55f, -6.5f, 8f, 0.35f, 7f, 0xFFE2E8F0L, 0.85f)

        // Distant voxel mountain peaks & pine trees
        drawMountainPeak(vpMatrix, -8.5f, -0.5f, -13f, 5.5f, 7.5f)
        drawMountainPeak(vpMatrix, -2.5f, -0.5f, -16f, 7.0f, 9.5f)
        drawMountainPeak(vpMatrix, 4.5f, -0.5f, -15f, 6.5f, 8.8f)
        drawMountainPeak(vpMatrix, 9.8f, -0.5f, -12f, 5.2f, 6.8f)

        drawVoxelPine(vpMatrix, -3.4f, -0.5f, -4.8f, 1.0f)
        drawVoxelPine(vpMatrix, 3.6f, -0.5f, -5.2f, 1.15f)
        drawVoxelPine(vpMatrix, 2.3f, -0.5f, -7.8f, 0.9f)

        // 2. Centered Interactive 3D Voxel Knight
        val swayYaw = userYawDeg + sin(elapsed * 0.7f) * 8f
        entityRenderer.drawVoxelHero(
            vp = vpMatrix,
            x = 0f,
            y = 0.05f,
            z = 0f,
            yawDeg = swayYaw,
            animTime = elapsed,
            walkAmount = 0.08f,
            swingProgress = 0f,
            armorColor = armorColorHex,
            accentColor = accentColorHex,
            weaponColor = weaponColorHex,
            lightLevel = 1.0f
        )

        // 3. Drifting ambient snow & Aether embers
        for (m in snowMotes) {
            val cy = 3.6f - ((m.yOffset + elapsed * m.speed) % 4.0f)
            val cx = m.x + sin(elapsed * 0.9f + m.yOffset * 2f) * 0.25f
            entityRenderer.drawSolidCube(
                vp = vpMatrix,
                x = cx, y = cy, z = m.z,
                sx = m.size, sy = m.size, sz = m.size,
                colorHex = if (m.size > 0.07f) accentColorHex else 0xFFE2E8F0L,
                lightLevel = 1.0f,
                yawDeg = elapsed * 45f
            )
        }

        entityRenderer.endPass()
    }

    private fun drawMountainPeak(vp: FloatArray, x: Float, baseY: Float, z: Float, width: Float, height: Float) {
        entityRenderer.drawSolidCube(vp, x, baseY + height * 0.35f, z, width, height * 0.7f, width * 0.85f, 0xFF334155L, 0.8f)
        entityRenderer.drawSolidCube(vp, x, baseY + height * 0.78f, z, width * 0.62f, height * 0.32f, width * 0.58f, 0xFFCBD5E1L, 0.95f)
        entityRenderer.drawSolidCube(vp, x, baseY + height * 0.97f, z, width * 0.30f, height * 0.18f, width * 0.30f, 0xFFF8FAFC, 1.0f)
    }

    private fun drawVoxelPine(vp: FloatArray, x: Float, baseY: Float, z: Float, scale: Float) {
        entityRenderer.drawSolidCube(vp, x, baseY + 0.6f * scale, z, 0.3f * scale, 1.2f * scale, 0.3f * scale, 0xFF5C4033L, 0.9f)
        entityRenderer.drawSolidCube(vp, x, baseY + 1.4f * scale, z, 1.35f * scale, 0.7f * scale, 1.35f * scale, 0xFF1E5631L, 0.9f)
        entityRenderer.drawSolidCube(vp, x, baseY + 2.0f * scale, z, 0.95f * scale, 0.65f * scale, 0.95f * scale, 0xFF2E6F40L, 0.95f)
        entityRenderer.drawSolidCube(vp, x, baseY + 2.48f * scale, z, 0.55f * scale, 0.4f * scale, 0.55f * scale, 0xFFE2E8F0L, 1.0f)
    }
}
