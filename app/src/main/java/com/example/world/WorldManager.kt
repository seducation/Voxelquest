package com.example.world

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor

data class RaycastHit(
    val blockX: Int,
    val blockY: Int,
    val blockZ: Int,
    val placeX: Int,
    val placeY: Int,
    val placeZ: Int,
    val blockType: BlockType
)

class WorldManager(
    val worldId: String,
    val seed: Long,
    private val chunkDir: File? = null,
    var renderRadius: Int = 3
) {
    private val generator = WorldGenerator(seed)
    val chunks = ConcurrentHashMap<ChunkCoord, Chunk>()

    init {
        chunkDir?.mkdirs()
    }

    fun getOrLoadChunk(cx: Int, cz: Int): Chunk {
        val coord = ChunkCoord(cx, cz)
        chunks[coord]?.let { return it }

        val chunk = Chunk(cx, cz)
        val file = chunkFile(cx, cz)
        if (file != null && file.exists()) {
            try {
                chunk.loadCompressedBytes(file.readBytes())
                chunks[coord] = chunk
                return chunk
            } catch (_: Exception) {
                // Fall back to deterministic regeneration if file is corrupt
            }
        }
        val generated = generator.generateChunk(cx, cz)
        chunks[coord] = generated
        return generated
    }

    fun getBlock(wx: Int, y: Int, wz: Int): BlockType {
        if (y !in 0 until Chunk.CHUNK_HEIGHT) return BlockType.AIR
        val cx = floorDiv(wx, Chunk.CHUNK_SIZE)
        val cz = floorDiv(wz, Chunk.CHUNK_SIZE)
        val chunk = chunks[ChunkCoord(cx, cz)] ?: return BlockType.AIR
        val lx = wx - cx * Chunk.CHUNK_SIZE
        val lz = wz - cz * Chunk.CHUNK_SIZE
        return chunk.getBlock(lx, y, lz)
    }

    fun setBlock(wx: Int, y: Int, wz: Int, type: BlockType, markModified: Boolean = true) {
        if (y !in 1 until Chunk.CHUNK_HEIGHT) return
        val cx = floorDiv(wx, Chunk.CHUNK_SIZE)
        val cz = floorDiv(wz, Chunk.CHUNK_SIZE)
        val chunk = getOrLoadChunk(cx, cz)
        val lx = wx - cx * Chunk.CHUNK_SIZE
        val lz = wz - cz * Chunk.CHUNK_SIZE
        chunk.setBlock(lx, y, lz, type, markModified)

        // Mark adjacent chunks dirty if on chunk border
        if (lx == 0) chunks[ChunkCoord(cx - 1, cz)]?.isDirtyMesh = true
        if (lx == Chunk.CHUNK_SIZE - 1) chunks[ChunkCoord(cx + 1, cz)]?.isDirtyMesh = true
        if (lz == 0) chunks[ChunkCoord(cx, cz - 1)]?.isDirtyMesh = true
        if (lz == Chunk.CHUNK_SIZE - 1) chunks[ChunkCoord(cx, cz + 1)]?.isDirtyMesh = true
    }

    fun getBiomeAt(wx: Int, wz: Int): BiomeType = generator.getBiomeAt(wx, wz)

    fun getSurfaceY(wx: Int, wz: Int): Int {
        val cx = floorDiv(wx, Chunk.CHUNK_SIZE)
        val cz = floorDiv(wz, Chunk.CHUNK_SIZE)
        val chunk = getOrLoadChunk(cx, cz)
        val lx = wx - cx * Chunk.CHUNK_SIZE
        val lz = wz - cz * Chunk.CHUNK_SIZE
        for (y in Chunk.CHUNK_HEIGHT - 2 downTo 1) {
            if (chunk.getBlock(lx, y, lz).isSolid) return y + 1
        }
        return generator.getSurfaceHeight(wx, wz) + 1
    }

    fun updateActiveChunks(playerX: Float, playerZ: Float): List<ChunkCoord> {
        val pcx = floorDiv(floor(playerX).toInt(), Chunk.CHUNK_SIZE)
        val pcz = floorDiv(floor(playerZ).toInt(), Chunk.CHUNK_SIZE)

        // Ensure immediate spawn/player neighborhood is loaded first
        for (r in 0..renderRadius) {
            for (dx in -r..r) {
                for (dz in -r..r) {
                    if (abs(dx) == r || abs(dz) == r) {
                        getOrLoadChunk(pcx + dx, pcz + dz)
                    }
                }
            }
        }

        // Unload distant chunks (saving modified ones to disk)
        val unloadDist = renderRadius + 2
        val unloaded = mutableListOf<ChunkCoord>()
        val iterator = chunks.entries.iterator()
        while (iterator.hasNext()) {
            val (coord, chunk) = iterator.next()
            if (abs(coord.cx - pcx) > unloadDist || abs(coord.cz - pcz) > unloadDist) {
                if (chunk.isModified) {
                    saveChunkToDisk(chunk)
                }
                iterator.remove()
                unloaded.add(coord)
            }
        }
        return unloaded
    }

    fun saveAllModifiedChunks() {
        chunks.values.forEach { chunk ->
            if (chunk.isModified) {
                saveChunkToDisk(chunk)
            }
        }
    }

    private fun saveChunkToDisk(chunk: Chunk) {
        val file = chunkFile(chunk.cx, chunk.cz) ?: return
        try {
            file.writeBytes(chunk.toCompressedBytes())
        } catch (_: Exception) {
        }
    }

    private fun chunkFile(cx: Int, cz: Int): File? =
        chunkDir?.let { File(it, "c_${cx}_${cz}.vqc") }

    fun raycastBlock(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDistance: Float = 6.0f
    ): RaycastHit? {
        var prevX = floor(ox).toInt()
        var prevY = floor(oy).toInt()
        var prevZ = floor(oz).toInt()
        var dist = 0f
        val step = 0.08f
        while (dist <= maxDistance) {
            val px = ox + dx * dist
            val py = oy + dy * dist
            val pz = oz + dz * dist
            val bx = floor(px).toInt()
            val by = floor(py).toInt()
            val bz = floor(pz).toInt()
            if (by in 0 until Chunk.CHUNK_HEIGHT) {
                val b = getBlock(bx, by, bz)
                if (b != BlockType.AIR && !b.isLiquid) {
                    return RaycastHit(bx, by, bz, prevX, prevY, prevZ, b)
                }
            }
            prevX = bx
            prevY = by
            prevZ = bz
            dist += step
        }
        return null
    }

    companion object {
        fun floorDiv(a: Int, b: Int): Int {
            var r = a / b
            if ((a xor b) < 0 && r * b != a) r--
            return r
        }
    }
}
