package com.example.world

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class ChunkCoord(val cx: Int, val cz: Int)

class Chunk(val cx: Int, val cz: Int) {
    val blocks = ByteArray(CHUNK_SIZE * CHUNK_HEIGHT * CHUNK_SIZE)

    @Volatile
    var isDirtyMesh: Boolean = true

    @Volatile
    var isModified: Boolean = false

    fun getBlock(lx: Int, y: Int, lz: Int): BlockType {
        if (lx !in 0 until CHUNK_SIZE || y !in 0 until CHUNK_HEIGHT || lz !in 0 until CHUNK_SIZE) {
            return BlockType.AIR
        }
        return BlockType.fromId(blocks[index(lx, y, lz)])
    }

    fun setBlock(lx: Int, y: Int, lz: Int, type: BlockType, markModified: Boolean = false) {
        if (lx !in 0 until CHUNK_SIZE || y !in 0 until CHUNK_HEIGHT || lz !in 0 until CHUNK_SIZE) return
        val idx = index(lx, y, lz)
        if (blocks[idx] != type.id) {
            blocks[idx] = type.id
            isDirtyMesh = true
            if (markModified) isModified = true
        }
    }

    fun toCompressedBytes(): ByteArray {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(blocks) }
        return baos.toByteArray()
    }

    fun loadCompressedBytes(compressed: ByteArray) {
        GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
            var offset = 0
            while (offset < blocks.size) {
                val read = gzip.read(blocks, offset, blocks.size - offset)
                if (read <= 0) break
                offset += read
            }
        }
        isDirtyMesh = true
        isModified = true
    }

    companion object {
        const val CHUNK_SIZE = 16
        const val CHUNK_HEIGHT = 96
        const val SEA_LEVEL = 30

        fun index(lx: Int, y: Int, lz: Int): Int =
            (y * CHUNK_SIZE * CHUNK_SIZE) + (lz * CHUNK_SIZE) + lx
    }
}
