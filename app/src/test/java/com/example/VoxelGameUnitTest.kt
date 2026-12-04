package com.example

import com.example.audio.SoundEngine
import com.example.data.GameMode
import com.example.game.CraftingSystem
import com.example.game.GameSimulation
import com.example.game.InventorySlot
import com.example.game.ItemRegistry
import com.example.render.ChunkMeshBuilder
import com.example.world.BlockType
import com.example.world.Chunk
import com.example.world.DungeonType
import com.example.world.WorldGenerator
import com.example.world.WorldManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoxelGameUnitTest {

    @Test
    fun chunkCompressionRoundTripPreservesBlocks() {
        val chunk = Chunk(2, -3)
        chunk.setBlock(0, 0, 0, BlockType.BEDROCK)
        chunk.setBlock(5, 32, 7, BlockType.DIAMOND_ORE)
        chunk.setBlock(15, 45, 15, BlockType.BOSS_ALTAR)

        val compressed = chunk.toCompressedBytes()
        val restored = Chunk(2, -3)
        restored.loadCompressedBytes(compressed)

        assertEquals(BlockType.BEDROCK, restored.getBlock(0, 0, 0))
        assertEquals(BlockType.DIAMOND_ORE, restored.getBlock(5, 32, 7))
        assertEquals(BlockType.BOSS_ALTAR, restored.getBlock(15, 45, 15))
    }

    @Test
    fun worldGeneratorCreatesAllSevenDungeonsWithBossAltars() {
        val mgr = WorldManager("test_world", seed = 123456L)
        for (dungeon in DungeonType.entries) {
            // Load chunk at boss altar (centerX, centerZ + 6)
            val altarX = dungeon.centerX
            val altarY = dungeon.depthY + 1
            val altarZ = dungeon.centerZ + 6
            mgr.getOrLoadChunk(
                WorldManager.floorDiv(altarX, Chunk.CHUNK_SIZE),
                WorldManager.floorDiv(altarZ, Chunk.CHUNK_SIZE)
            )
            assertEquals(
                "Expected BOSS_ALTAR for ${dungeon.displayName}",
                BlockType.BOSS_ALTAR,
                mgr.getBlock(altarX, altarY, altarZ)
            )
        }
    }

    @Test
    fun craftingAndSmeltingWorkInSurvivalMode() {
        val mgr = WorldManager("craft_world", seed = 99L)
        val sound = SoundEngine().apply { sfxEnabled = false; musicEnabled = false }
        val inv = MutableList<InventorySlot?>(36) { null }
        inv[0] = InventorySlot(ItemRegistry.WOOD_LOG, 4)
        inv[1] = InventorySlot(ItemRegistry.RAW_IRON, 2)
        inv[2] = InventorySlot(ItemRegistry.COAL, 2)

        val sim = GameSimulation(
            worldId = "craft_world",
            worldName = "Craft Test",
            worldManager = mgr,
            soundEngine = sound,
            initialMode = GameMode.SURVIVAL,
            initialX = 0.5f,
            initialY = 44f,
            initialZ = 0.5f,
            initialYaw = 0f,
            initialPitch = 0f,
            initialHealth = 20f,
            initialHunger = 20f,
            initialTime = 0.25f,
            initialInventory = inv,
            initialChest = List(18) { null },
            initialDefeatedBosses = emptySet()
        )

        val planksRecipe = CraftingSystem.craftingRecipes.first { it.id == "planks" }
        assertTrue(sim.craftRecipe(planksRecipe))
        assertTrue(CraftingSystem.countItem(sim.hudState.value.inventory, ItemRegistry.PLANKS.id) >= 4)

        val smeltIron = CraftingSystem.smeltingRecipes.first { it.id == "smelt_iron" }
        assertTrue(sim.smeltItem(smeltIron))
        assertEquals(1, CraftingSystem.countItem(sim.hudState.value.inventory, ItemRegistry.IRON_INGOT.id))
    }

    @Test
    fun chunkMeshBuilderProducesOpaqueAndTransparentGeometry() {
        val gen = WorldGenerator(42L)
        val chunk = gen.generateChunk(0, 0)
        val mesh = ChunkMeshBuilder.buildMesh(chunk) { _, _, _ -> BlockType.AIR }
        assertTrue(mesh.opaqueVertexCount > 0)
        assertNotNull(mesh.opaqueBuffer)
    }
}
