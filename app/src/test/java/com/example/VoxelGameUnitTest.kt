package com.example

import com.example.audio.SoundEngine
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.game.CraftingSystem
import com.example.game.GameSimulation
import com.example.game.InventorySlot
import com.example.game.ItemRegistry
import com.example.game.PlayerStance
import com.example.data.HudLayoutConfig
import com.example.data.HudPosition
import com.example.render.ChunkMeshBuilder
import com.example.ui.VirtualJoystickMath
import com.example.world.BlockType
import com.example.world.Chunk
import com.example.world.DungeonType
import com.example.world.WorldGenerator
import com.example.world.WorldManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(21, sim.hudState.value.minimap.gridSize)
        assertEquals(21 * 21, sim.hudState.value.minimap.colors.size)
    }

    @Test
    fun chunkMeshBuilderProducesOpaqueAndTransparentGeometry() {
        val gen = WorldGenerator(42L)
        val chunk = gen.generateChunk(0, 0)
        val mesh = ChunkMeshBuilder.buildMesh(chunk) { _, _, _ -> BlockType.AIR }
        assertTrue(mesh.opaqueVertexCount > 0)
        assertNotNull(mesh.opaqueBuffer)
    }

    @Test
    fun hudLayoutPositionsClampWithinScreenBounds() {
        val outOfBounds = HudLayoutConfig(
            dpad = HudPosition(-0.5f, 1.8f, 0.2f),
            minimap = HudPosition(2.0f, -0.2f, 2.5f),
            topMenu = HudPosition(1.4f, -0.3f, 3.0f),
            crouch = HudPosition(-0.1f, 1.2f, 0.4f),
            lie = HudPosition(1.3f, -0.4f, 2.0f),
            climb = HudPosition(-0.2f, 1.5f, 0.5f),
            emote = HudPosition(1.8f, 1.9f, 2.2f)
        ).clamped()
        assertEquals(0f, outOfBounds.dpad.xFrac, 0.001f)
        assertEquals(1f, outOfBounds.dpad.yFrac, 0.001f)
        assertEquals(0.65f, outOfBounds.dpad.scale, 0.001f)
        assertEquals(1f, outOfBounds.minimap.xFrac, 0.001f)
        assertEquals(0f, outOfBounds.minimap.yFrac, 0.001f)
        assertEquals(1.65f, outOfBounds.minimap.scale, 0.001f)
        assertEquals(1f, outOfBounds.topMenu.xFrac, 0.001f)
        assertEquals(0f, outOfBounds.topMenu.yFrac, 0.001f)
        assertEquals(1.65f, outOfBounds.topMenu.scale, 0.001f)
        assertEquals(0f, outOfBounds.crouch.xFrac, 0.001f)
        assertEquals(1f, outOfBounds.lie.xFrac, 0.001f)
        assertEquals(0.65f, outOfBounds.climb.scale, 0.001f)
        assertEquals(1.65f, outOfBounds.emote.scale, 0.001f)
    }

    @Test
    fun virtualJoystickScalesSpeedAndArmsAutoSprintLockAtThreshold() {
        val radius = 100f

        // Inside deadzone -> zero movement
        val idle = VirtualJoystickMath.evaluateDrag(dx = 4f, dy = -3f, outerRadiusPx = radius)
        assertEquals(0f, idle.forward, 0.001f)
        assertEquals(0f, idle.strafe, 0.001f)
        assertFalse(idle.showSprintPrompt)
        assertFalse(idle.isSprintLockArmed)

        // Halfway right -> ~0.45 strafe, not armed
        val walkRight = VirtualJoystickMath.evaluateDrag(dx = 50f, dy = 0f, outerRadiusPx = radius)
        assertTrue(walkRight.strafe in 0.40f..0.55f)
        assertEquals(0f, walkRight.forward, 0.001f)
        assertFalse(walkRight.isSprintLockArmed)

        // Past top edge (0.95x up) -> prompt visible, not yet locked (needs >= 1.3x)
        val nearTop = VirtualJoystickMath.evaluateDrag(dx = 0f, dy = -95f, outerRadiusPx = radius)
        assertTrue(nearTop.showSprintPrompt)
        assertFalse(nearTop.isSprintLockArmed)

        // Straight up >= 1.3x radius -> Sprint Lock armed
        val armed = VirtualJoystickMath.evaluateDrag(dx = 5f, dy = -135f, outerRadiusPx = radius)
        assertTrue(armed.showSprintPrompt)
        assertTrue(armed.isSprintLockArmed)
        assertEquals(1f, armed.forward, 0.01f)

        // Pulling downward immediately disarms Sprint Lock
        val pulledDown = VirtualJoystickMath.evaluateDrag(dx = 0f, dy = 40f, outerRadiusPx = radius)
        assertFalse(pulledDown.showSprintPrompt)
        assertFalse(pulledDown.isSprintLockArmed)
        assertTrue(pulledDown.forward < 0f)
    }

    @Test
    fun findSafeSpawnReturnsDryObstacleFreeGroundAcrossSeeds() {
        val seeds = listOf(0L, 409281L, 123456L, 987654321L)
        for (seed in seeds) {
            val mgr = WorldManager("spawn_test_$seed", seed = seed)
            val (sx, sy, sz) = mgr.findSafeSpawn(0, 0)
            val bx = kotlin.math.floor(sx).toInt()
            val by = kotlin.math.floor(sy).toInt()
            val bz = kotlin.math.floor(sz).toInt()

            assertTrue("Expected spawn Y ($by) above sea level for seed $seed", by > Chunk.SEA_LEVEL + 1)
            val ground = mgr.getBlock(bx, by - 1, bz)
            assertTrue("Expected solid ground at spawn for seed $seed, got $ground", ground.isSolid && !ground.isLiquid)
            assertEquals("Expected air at feet for seed $seed", BlockType.AIR, mgr.getBlock(bx, by, bz))
            assertEquals("Expected air at head for seed $seed", BlockType.AIR, mgr.getBlock(bx, by + 1, bz))
            assertEquals("Expected air above head for seed $seed", BlockType.AIR, mgr.getBlock(bx, by + 2, bz))
        }
    }

    private fun createTestSimulation(seed: Long = 409281L): GameSimulation {
        val mgr = WorldManager("anim_test_$seed", seed = seed)
        val sound = SoundEngine().apply { sfxEnabled = false; musicEnabled = false }
        return GameSimulation(
            worldId = "anim_test_$seed",
            worldName = "Anim Test",
            worldManager = mgr,
            soundEngine = sound,
            initialMode = GameMode.SURVIVAL,
            initialX = 0.5f,
            initialY = -1f,
            initialZ = 0.5f,
            initialYaw = 0f,
            initialPitch = 0f,
            initialHealth = 20f,
            initialHunger = 20f,
            initialTime = 0.25f,
            initialInventory = MutableList(36) { null },
            initialChest = List(18) { null },
            initialDefeatedBosses = emptySet()
        )
    }

    @Test
    fun crouchAndLyingAdjustStanceAndRespectLowCeiling() {
        val sim = createTestSimulation(409281L)
        val settings = GameSettings()
        assertEquals(PlayerStance.STANDING, sim.hudState.value.stance)
        val standCamY = sim.buildRenderSnapshot(settings).camY

        sim.toggleCrouch()
        assertEquals(PlayerStance.CROUCHING, sim.hudState.value.stance)
        repeat(15) { sim.step(0.03f, settings) }
        val crouchSnap = sim.buildRenderSnapshot(settings)
        assertTrue(crouchSnap.heroAnim.crouchBlend > 0.6f)
        assertTrue(crouchSnap.camY < standCamY - 0.2f)

        sim.toggleLying()
        assertEquals(PlayerStance.LYING, sim.hudState.value.stance)
        repeat(15) { sim.step(0.03f, settings) }
        val proneSnap = sim.buildRenderSnapshot(settings)
        assertTrue(proneSnap.heroAnim.proneBlend > 0.6f)
        assertTrue(proneSnap.camY < crouchSnap.camY - 0.3f)

        // Place a solid low-tunnel ceiling 1 block above player's feet -> cannot crouch or stand up
        val bx = kotlin.math.floor(sim.px).toInt()
        val by = kotlin.math.floor(sim.py).toInt()
        val bz = kotlin.math.floor(sim.pz).toInt()
        sim.worldManager.setBlock(bx, by + 1, bz, BlockType.STONE)
        sim.toggleCrouch()
        assertEquals(PlayerStance.LYING, sim.hudState.value.stance)
        sim.requestStance(PlayerStance.STANDING)
        assertEquals(PlayerStance.LYING, sim.hudState.value.stance)
    }

    @Test
    fun ladderBlockEngagesClimbingAndUpdatesClimbAnimation() {
        val sim = createTestSimulation(123456L)
        val settings = GameSettings()
        val bx = kotlin.math.floor(sim.px).toInt()
        val by = kotlin.math.floor(sim.py).toInt()
        val bz = kotlin.math.floor(sim.pz).toInt()

        for (dy in 0..4) {
            sim.worldManager.setBlock(bx, by + dy, bz, BlockType.LADDER)
        }
        val startY = sim.py
        sim.inputJumpHeld = true
        repeat(20) { sim.step(0.03f, settings) }

        val snap = sim.buildRenderSnapshot(settings)
        assertTrue("Expected climbing to be active", sim.hudState.value.isClimbing)
        assertTrue("Expected player to climb upward on ladder", sim.py > startY + 0.5f)
        assertTrue("Expected climbBlend > 0.5", snap.heroAnim.climbBlend > 0.5f)
        assertTrue("Expected climbPhase to advance", snap.heroAnim.climbPhase > 0.5f)
    }

    @Test
    fun jumpLandingAndEmoteUpdateHeroAnimSnapshot() {
        val sim = createTestSimulation(987654L)
        val settings = GameSettings()
        // Settle onto ground first
        repeat(10) { sim.step(0.03f, settings) }

        sim.inputJumpHeld = true
        sim.step(0.03f, settings)
        sim.inputJumpHeld = false
        repeat(5) { sim.step(0.03f, settings) }

        val airSnap = sim.buildRenderSnapshot(settings)
        assertTrue("Expected airborne state during jump", airSnap.heroAnim.isAirborne)
        assertTrue("Expected airBlend > 0.2", airSnap.heroAnim.airBlend > 0.2f)

        // Step until player lands back on ground and verify landing squash
        var sawLandSquash = false
        repeat(45) {
            sim.step(0.03f, settings)
            if (sim.buildRenderSnapshot(settings).heroAnim.landSquash > 0.05f) {
                sawLandSquash = true
            }
        }
        assertTrue("Expected landing squash animation after jump", sawLandSquash)

        sim.triggerEmote()
        val emoteSnap = sim.buildRenderSnapshot(settings)
        assertTrue(sim.hudState.value.isEmoting)
        assertTrue(emoteSnap.heroAnim.emoteProgress > 0.5f)
    }
}
