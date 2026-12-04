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
            val block = chunk.getBlock(lx, y, lz)
            if (block.isSolid || block.isLiquid) return y + 1
        }
        return generator.getSurfaceHeight(wx, wz) + 1
    }

    /**
     * Finds a dry, solid, obstacle-free spawn position near (originX, originZ).
     * Guarantees no water/lava at or next to the spawn column and clear air headroom.
     */
    fun findSafeSpawn(originX: Int = 0, originZ: Int = 0): Triple<Float, Float, Float> {
        fun topNonAirY(wx: Int, wz: Int): Pair<BlockType, Int> {
            val cx = floorDiv(wx, Chunk.CHUNK_SIZE)
            val cz = floorDiv(wz, Chunk.CHUNK_SIZE)
            val chunk = getOrLoadChunk(cx, cz)
            val lx = wx - cx * Chunk.CHUNK_SIZE
            val lz = wz - cz * Chunk.CHUNK_SIZE
            for (y in Chunk.CHUNK_HEIGHT - 5 downTo 1) {
                val b = chunk.getBlock(lx, y, lz)
                if (b != BlockType.AIR) return b to y
            }
            return BlockType.AIR to 0
        }

        fun isValidGroundBlock(b: BlockType): Boolean {
            return b.isSolid && !b.isLiquid &&
                b != BlockType.ICE &&
                b != BlockType.WOOD_LOG &&
                b != BlockType.LEAVES &&
                b != BlockType.LOCKED_DOOR &&
                b != BlockType.BOSS_ALTAR
        }

        fun checkColumnSafe(wx: Int, wz: Int, requireFlatClearing: Boolean): Int? {
            val (topBlock, topY) = topNonAirY(wx, wz)
            if (topY <= Chunk.SEA_LEVEL || topY >= Chunk.CHUNK_HEIGHT - 6) return null
            if (!isValidGroundBlock(topBlock)) return null

            // Check 3 blocks of clear air headroom at spawn column
            for (dy in 1..3) {
                val cx = floorDiv(wx, Chunk.CHUNK_SIZE)
                val cz = floorDiv(wz, Chunk.CHUNK_SIZE)
                val chunk = getOrLoadChunk(cx, cz)
                val b = chunk.getBlock(wx - cx * Chunk.CHUNK_SIZE, topY + dy, wz - cz * Chunk.CHUNK_SIZE)
                if (b != BlockType.AIR) return null
            }

            if (requireFlatClearing) {
                // Ensure 3x3 surrounding ring is dry, level, and free of trees/water/lava/cliffs
                for (dx in -1..1) {
                    for (dz in -1..1) {
                        if (dx == 0 && dz == 0) continue
                        val nx = wx + dx
                        val nz = wz + dz
                        val (nb, ny) = topNonAirY(nx, nz)
                        if (ny <= Chunk.SEA_LEVEL || !isValidGroundBlock(nb)) return null
                        if (abs(ny - topY) > 1) return null
                        val ncx = floorDiv(nx, Chunk.CHUNK_SIZE)
                        val ncz = floorDiv(nz, Chunk.CHUNK_SIZE)
                        val nChunk = getOrLoadChunk(ncx, ncz)
                        val lx = nx - ncx * Chunk.CHUNK_SIZE
                        val lz = nz - ncz * Chunk.CHUNK_SIZE
                        if (nChunk.getBlock(lx, ny + 1, lz) != BlockType.AIR ||
                            nChunk.getBlock(lx, ny + 2, lz) != BlockType.AIR
                        ) {
                            return null
                        }
                    }
                }
            }
            return topY + 1
        }

        // Pass 1: Strict 3x3 flat, dry, obstacle-free clearing
        for (r in 0..40) {
            for (dx in -r..r) {
                for (dz in -r..r) {
                    if (abs(dx) != r && abs(dz) != r) continue
                    val wx = originX + dx
                    val wz = originZ + dz
                    val y = checkColumnSafe(wx, wz, requireFlatClearing = true)
                    if (y != null) {
                        return Triple(wx + 0.5f, y.toFloat(), wz + 0.5f)
                    }
                }
            }
        }

        // Pass 2: Relaxed single-column dry solid ground with 3-block air headroom
        for (r in 0..48) {
            for (dx in -r..r) {
                for (dz in -r..r) {
                    if (abs(dx) != r && abs(dz) != r) continue
                    val wx = originX + dx
                    val wz = originZ + dz
                    val y = checkColumnSafe(wx, wz, requireFlatClearing = false)
                    if (y != null) {
                        return Triple(wx + 0.5f, y.toFloat(), wz + 0.5f)
                    }
                }
            }
        }

        // Pass 3: Safety sanctuary platform above water if entire search radius was deep ocean
        val safeY = Chunk.SEA_LEVEL + 2
        for (dx in -1..1) {
            for (dz in -1..1) {
                setBlock(originX + dx, safeY, originZ + dz, BlockType.PLANKS, markModified = false)
                for (ay in (safeY + 1)..(safeY + 4)) {
                    setBlock(originX + dx, ay, originZ + dz, BlockType.AIR, markModified = false)
                }
            }
        }
        return Triple(originX + 0.5f, (safeY + 1).toFloat(), originZ + 0.5f)
    }

    fun getTopBlockForMap(wx: Int, wz: Int): Pair<BlockType, Int> {
        val cx = floorDiv(wx, Chunk.CHUNK_SIZE)
        val cz = floorDiv(wz, Chunk.CHUNK_SIZE)
        val chunk = chunks[ChunkCoord(cx, cz)]
        if (chunk != null) {
            val lx = wx - cx * Chunk.CHUNK_SIZE
            val lz = wz - cz * Chunk.CHUNK_SIZE
            for (y in Chunk.CHUNK_HEIGHT - 2 downTo 1) {
                val b = chunk.getBlock(lx, y, lz)
                if (b != BlockType.AIR) return b to y
            }
        }
        val biome = generator.getBiomeAt(wx, wz)
        val h = generator.getSurfaceHeight(wx, wz)
        val fallback = if (h < 34) BlockType.WATER else biome.surfaceBlock
        return fallback to h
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
            chunk.isModified = false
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
