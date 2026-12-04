package com.example.render

import com.example.world.BlockType
import com.example.world.Chunk
import com.example.world.ChunkCoord
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max

class ChunkMeshData(
    val cx: Int,
    val cz: Int,
    val opaqueBuffer: FloatBuffer?,
    val opaqueVertexCount: Int,
    val transparentBuffer: FloatBuffer?,
    val transparentVertexCount: Int
)

object ChunkMeshBuilder {
    const val FLOATS_PER_VERTEX = 8 // x, y, z, u, v, shade, emissive, skyExpose
    private const val TILE_UV = 1f / TextureAtlasGenerator.GRID_SIZE
    private const val UV_PAD = 0.0015f

    fun buildMesh(
        chunk: Chunk,
        blockLookup: (wx: Int, y: Int, wz: Int) -> BlockType
    ): ChunkMeshData {
        val opaqueFloats = FloatArrayList(8192)
        val transFloats = FloatArrayList(2048)

        val baseX = chunk.cx * Chunk.CHUNK_SIZE
        val baseZ = chunk.cz * Chunk.CHUNK_SIZE

        // Precompute column max solid height for fast sky exposure check
        val columnTop = IntArray(Chunk.CHUNK_SIZE * Chunk.CHUNK_SIZE)
        for (lx in 0 until Chunk.CHUNK_SIZE) {
            for (lz in 0 until Chunk.CHUNK_SIZE) {
                var top = 0
                for (y in Chunk.CHUNK_HEIGHT - 1 downTo 0) {
                    val b = chunk.getBlock(lx, y, lz)
                    if (b.isSolid && !b.isTransparent) {
                        top = y
                        break
                    }
                }
                columnTop[lz * Chunk.CHUNK_SIZE + lx] = top
            }
        }

        for (y in 0 until Chunk.CHUNK_HEIGHT) {
            for (lz in 0 until Chunk.CHUNK_SIZE) {
                val wz = baseZ + lz
                for (lx in 0 until Chunk.CHUNK_SIZE) {
                    val block = chunk.getBlock(lx, y, lz)
                    if (block == BlockType.AIR) continue

                    val wx = baseX + lx
                    val fx = wx.toFloat()
                    val fy = y.toFloat()
                    val fz = wz.toFloat()
                    val colTop = columnTop[lz * Chunk.CHUNK_SIZE + lx]
                    val skyBase = if (y >= colTop - 1) 1.0f else if (y >= colTop - 4) 0.65f else 0.25f

                    if (block == BlockType.TORCH_BLOCK) {
                        // Slim 3D torch post + glowing head so placed torches look like real 3D torches
                        emitSubBox(
                            transFloats, BlockType.WOOD_LOG.sideTile, BlockType.WOOD_LOG.topTile,
                            fx + 0.40f, fy, fz + 0.40f,
                            fx + 0.60f, fy + 0.56f, fz + 0.60f,
                            emissive = 0.65f, skyExpose = 1.0f
                        )
                        emitSubBox(
                            transFloats, BlockType.TORCH_BLOCK.sideTile, BlockType.TORCH_BLOCK.topTile,
                            fx + 0.35f, fy + 0.56f, fz + 0.35f,
                            fx + 0.65f, fy + 0.80f, fz + 0.65f,
                            emissive = 1.0f, skyExpose = 1.0f
                        )
                        continue
                    }

                    val isTrans = block.isTransparent && !block.isLiquid
                    val isWaterOrTrans = block == BlockType.WATER || isTrans
                    val target = if (isWaterOrTrans) transFloats else opaqueFloats

                    val topYOffset = if (block.isLiquid) 0.86f else 1f

                    // +Y Top face
                    val up = if (y + 1 < Chunk.CHUNK_HEIGHT) chunk.getBlock(lx, y + 1, lz) else BlockType.AIR
                    if (shouldRenderFace(block, up)) {
                        val em = max(block.lightEmission, up.lightEmission * 0.85f)
                        val sky = if (y + 1 >= colTop) 1.0f else skyBase
                        emitQuad(
                            target, block.topTile,
                            fx, fy + topYOffset, fz,
                            fx, fy + topYOffset, fz + 1f,
                            fx + 1f, fy + topYOffset, fz + 1f,
                            fx + 1f, fy + topYOffset, fz,
                            shade = 1.0f, emissive = em, skyExpose = sky
                        )
                    }

                    // -Y Bottom face
                    val down = if (y > 0) chunk.getBlock(lx, y - 1, lz) else BlockType.BEDROCK
                    if (shouldRenderFace(block, down)) {
                        val em = max(block.lightEmission, down.lightEmission * 0.8f)
                        emitQuad(
                            target, block.bottomTile,
                            fx, fy, fz,
                            fx + 1f, fy, fz,
                            fx + 1f, fy, fz + 1f,
                            fx, fy, fz + 1f,
                            shade = 0.56f, emissive = em, skyExpose = skyBase * 0.85f
                        )
                    }

                    // +Z South face
                    val south = if (lz + 1 < Chunk.CHUNK_SIZE) chunk.getBlock(lx, y, lz + 1) else blockLookup(wx, y, wz + 1)
                    if (shouldRenderFace(block, south)) {
                        val em = max(block.lightEmission, south.lightEmission * 0.85f)
                        emitQuad(
                            target, block.sideTile,
                            fx, fy, fz + 1f,
                            fx + 1f, fy, fz + 1f,
                            fx + 1f, fy + topYOffset, fz + 1f,
                            fx, fy + topYOffset, fz + 1f,
                            shade = 0.82f, emissive = em, skyExpose = skyBase
                        )
                    }

                    // -Z North face
                    val north = if (lz - 1 >= 0) chunk.getBlock(lx, y, lz - 1) else blockLookup(wx, y, wz - 1)
                    if (shouldRenderFace(block, north)) {
                        val em = max(block.lightEmission, north.lightEmission * 0.85f)
                        emitQuad(
                            target, block.sideTile,
                            fx + 1f, fy, fz,
                            fx, fy, fz,
                            fx, fy + topYOffset, fz,
                            fx + 1f, fy + topYOffset, fz,
                            shade = 0.82f, emissive = em, skyExpose = skyBase
                        )
                    }

                    // +X East face
                    val east = if (lx + 1 < Chunk.CHUNK_SIZE) chunk.getBlock(lx + 1, y, lz) else blockLookup(wx + 1, y, wz)
                    if (shouldRenderFace(block, east)) {
                        val em = max(block.lightEmission, east.lightEmission * 0.85f)
                        emitQuad(
                            target, block.sideTile,
                            fx + 1f, fy, fz + 1f,
                            fx + 1f, fy, fz,
                            fx + 1f, fy + topYOffset, fz,
                            fx + 1f, fy + topYOffset, fz + 1f,
                            shade = 0.72f, emissive = em, skyExpose = skyBase
                        )
                    }

                    // -X West face
                    val west = if (lx - 1 >= 0) chunk.getBlock(lx - 1, y, lz) else blockLookup(wx - 1, y, wz)
                    if (shouldRenderFace(block, west)) {
                        val em = max(block.lightEmission, west.lightEmission * 0.85f)
                        emitQuad(
                            target, block.sideTile,
                            fx, fy, fz,
                            fx, fy, fz + 1f,
                            fx, fy + topYOffset, fz + 1f,
                            fx, fy + topYOffset, fz,
                            shade = 0.72f, emissive = em, skyExpose = skyBase
                        )
                    }
                }
            }
        }

        val opaqueCount = opaqueFloats.size / FLOATS_PER_VERTEX
        val transCount = transFloats.size / FLOATS_PER_VERTEX
        return ChunkMeshData(
            cx = chunk.cx,
            cz = chunk.cz,
            opaqueBuffer = if (opaqueCount > 0) opaqueFloats.toFloatBuffer() else null,
            opaqueVertexCount = opaqueCount,
            transparentBuffer = if (transCount > 0) transFloats.toFloatBuffer() else null,
            transparentVertexCount = transCount
        )
    }

    private fun shouldRenderFace(self: BlockType, neighbor: BlockType): Boolean {
        if (neighbor == BlockType.AIR) return true
        if (self.isLiquid && neighbor.isLiquid) return false
        if (self == BlockType.GLASS && neighbor == BlockType.GLASS) return false
        if (self == BlockType.LADDER && neighbor == BlockType.LADDER) return false
        return neighbor.isTransparent
    }

    private fun emitSubBox(
        out: FloatArrayList,
        sideTile: Int,
        topTile: Int,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        emissive: Float,
        skyExpose: Float
    ) {
        emitQuad(out, topTile, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 1.0f, emissive, skyExpose)
        emitQuad(out, sideTile, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0.60f, emissive, skyExpose)
        emitQuad(out, sideTile, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0.85f, emissive, skyExpose)
        emitQuad(out, sideTile, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.85f, emissive, skyExpose)
        emitQuad(out, sideTile, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0.76f, emissive, skyExpose)
        emitQuad(out, sideTile, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0.76f, emissive, skyExpose)
    }

    private fun emitQuad(
        out: FloatArrayList,
        tileIndex: Int,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        shade: Float,
        emissive: Float,
        skyExpose: Float
    ) {
        val tx = tileIndex % TextureAtlasGenerator.GRID_SIZE
        val ty = tileIndex / TextureAtlasGenerator.GRID_SIZE
        val u0 = tx * TILE_UV + UV_PAD
        val v0 = ty * TILE_UV + UV_PAD
        val u1 = (tx + 1) * TILE_UV - UV_PAD
        val v1 = (ty + 1) * TILE_UV - UV_PAD

        // Triangle 1: 0, 1, 2
        out.addVertex(x0, y0, z0, u0, v1, shade, emissive, skyExpose)
        out.addVertex(x1, y1, z1, u1, v1, shade, emissive, skyExpose)
        out.addVertex(x2, y2, z2, u1, v0, shade, emissive, skyExpose)
        // Triangle 2: 0, 2, 3
        out.addVertex(x0, y0, z0, u0, v1, shade, emissive, skyExpose)
        out.addVertex(x2, y2, z2, u1, v0, shade, emissive, skyExpose)
        out.addVertex(x3, y3, z3, u0, v0, shade, emissive, skyExpose)
    }

    private class FloatArrayList(initialCapacity: Int) {
        private var data = FloatArray(initialCapacity)
        var size = 0
            private set

        private fun ensure(extra: Int) {
            if (size + extra > data.size) {
                data = data.copyOf(max(data.size * 2, size + extra))
            }
        }

        fun addVertex(
            x: Float, y: Float, z: Float,
            u: Float, v: Float,
            shade: Float, emissive: Float, skyExpose: Float
        ) {
            ensure(8)
            val i = size
            data[i] = x
            data[i + 1] = y
            data[i + 2] = z
            data[i + 3] = u
            data[i + 4] = v
            data[i + 5] = shade
            data[i + 6] = emissive
            data[i + 7] = skyExpose
            size += 8
        }

        fun toFloatBuffer(): FloatBuffer {
            val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
            val fb = bb.asFloatBuffer()
            fb.put(data, 0, size)
            fb.position(0)
            return fb
        }
    }
}
