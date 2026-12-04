package com.example.data

import android.content.Context
import com.example.game.InventorySlot
import com.example.game.ItemRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class WorldRepository(
    private val context: Context,
    private val worldDao: WorldDao
) {
    val worlds: Flow<List<WorldEntity>> = worldDao.observeWorlds()

    fun getChunkDirectory(worldId: String): File {
        return File(context.filesDir, "worlds/$worldId/chunks").apply { mkdirs() }
    }

    fun newWorldId(): String = UUID.randomUUID().toString().take(10)

    fun starterInventoryFor(mode: GameMode): List<InventorySlot> = when (mode) {
        GameMode.SURVIVAL -> listOf(
            InventorySlot(ItemRegistry.WOOD_PICKAXE, 1),
            InventorySlot(ItemRegistry.WOOD_SWORD, 1),
            InventorySlot(ItemRegistry.TORCH, 12),
            InventorySlot(ItemRegistry.LADDER, 12),
            InventorySlot(ItemRegistry.APPLE, 4),
            InventorySlot(ItemRegistry.PLANKS, 16),
            InventorySlot(ItemRegistry.CRAFTING_TABLE, 1)
        )
        GameMode.ZOMBIES -> listOf(
            InventorySlot(ItemRegistry.IRON_SWORD, 1),
            InventorySlot(ItemRegistry.COOKED_STEAK, 8),
            InventorySlot(ItemRegistry.GOLDEN_APPLE, 2),
            InventorySlot(ItemRegistry.TORCH, 4)
        )
        GameMode.CREATIVE -> listOf(
            InventorySlot(ItemRegistry.DIAMOND_SWORD, 1),
            InventorySlot(ItemRegistry.DIAMOND_PICKAXE, 1),
            InventorySlot(ItemRegistry.GRASS, 64),
            InventorySlot(ItemRegistry.STONE, 64),
            InventorySlot(ItemRegistry.PLANKS, 64),
            InventorySlot(ItemRegistry.GLASS, 64),
            InventorySlot(ItemRegistry.LADDER, 64),
            InventorySlot(ItemRegistry.TORCH, 64),
            InventorySlot(ItemRegistry.CRAFTING_TABLE, 16)
        )
    }

    suspend fun createNewWorld(name: String, seed: Long, mode: GameMode): WorldEntity =
        createNewWorldWithId(newWorldId(), name, seed, mode)

    suspend fun createNewWorldWithId(
        worldId: String,
        name: String,
        seed: Long,
        mode: GameMode,
        spawnX: Float? = null,
        spawnY: Float = -1f,
        spawnZ: Float? = null
    ): WorldEntity = withContext(Dispatchers.IO) {
        val starterInventory = starterInventoryFor(mode)
        val offsetX = ((seed xor (seed ushr 16)) % 17L).toInt()
        val offsetZ = (((seed * 31L) xor (seed ushr 11)) % 17L).toInt()
        val entity = WorldEntity(
            worldId = worldId,
            name = name.ifBlank { "New Frontier" },
            seed = seed,
            gameMode = mode.name,
            playerX = spawnX ?: (offsetX + 0.5f),
            playerY = spawnY,
            playerZ = spawnZ ?: (offsetZ + 0.5f),
            yawDeg = 0f,
            pitchDeg = -8f,
            health = 20f,
            hunger = 20f,
            timeOfDay = 0.22f,
            defeatedBossesCsv = "",
            inventoryJson = encodeSlots(starterInventory, 36),
            chestJson = encodeSlots(emptyList(), 18),
            lastPlayedMs = System.currentTimeMillis()
        )
        worldDao.upsertWorld(entity)
        entity
    }

    suspend fun saveEditedWorld(
        existing: WorldEntity?,
        worldId: String,
        name: String,
        seed: Long,
        mode: GameMode,
        spawnX: Float,
        spawnY: Float,
        spawnZ: Float
    ): WorldEntity = withContext(Dispatchers.IO) {
        if (existing == null) {
            createNewWorldWithId(
                worldId = worldId,
                name = name,
                seed = seed,
                mode = mode,
                spawnX = spawnX,
                spawnY = spawnY,
                spawnZ = spawnZ
            )
        } else {
            val updated = existing.copy(
                name = name.ifBlank { existing.name },
                gameMode = mode.name,
                playerX = spawnX,
                playerY = spawnY,
                playerZ = spawnZ,
                lastPlayedMs = System.currentTimeMillis()
            )
            worldDao.upsertWorld(updated)
            updated
        }
    }

    suspend fun saveWorld(entity: WorldEntity) = withContext(Dispatchers.IO) {
        worldDao.upsertWorld(entity.copy(lastPlayedMs = System.currentTimeMillis()))
    }

    suspend fun deleteWorld(worldId: String) = withContext(Dispatchers.IO) {
        worldDao.deleteWorldById(worldId)
        File(context.filesDir, "worlds/$worldId").deleteRecursively()
    }

    fun deleteWorldDirectoryOnly(worldId: String) {
        File(context.filesDir, "worlds/$worldId").deleteRecursively()
    }

    fun encodeSlots(slots: List<InventorySlot?>, size: Int): String {
        val arr = JSONArray()
        for (i in 0 until size) {
            val s = slots.getOrNull(i)
            if (s != null && s.count > 0) {
                arr.put(JSONObject().apply {
                    put("slot", i)
                    put("id", s.item.id)
                    put("count", s.count)
                })
            }
        }
        return arr.toString()
    }

    fun decodeSlots(json: String, size: Int): MutableList<InventorySlot?> {
        val result = MutableList<InventorySlot?>(size) { null }
        if (json.isBlank()) return result
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val idx = obj.getInt("slot")
                val id = obj.getString("id")
                val count = obj.getInt("count")
                val item = ItemRegistry.findById(id)
                if (idx in 0 until size && item != null && count > 0) {
                    result[idx] = InventorySlot(item, count)
                }
            }
        } catch (_: Exception) {
        }
        return result
    }
}
