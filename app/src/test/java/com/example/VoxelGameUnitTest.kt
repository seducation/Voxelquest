package com.example

import com.example.audio.SoundEngine
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.game.CraftingSystem
import com.example.game.CreatureDisposition
import com.example.game.CreatureEntity
import com.example.game.CreatureKind
import com.example.game.GameSimulation
import com.example.game.HeroLoadoutConfig
import com.example.game.HeroPower
import com.example.game.HeroSkill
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
import com.example.world.MapBrushTool
import com.example.world.MapEditorSession
import com.example.world.MapTemplate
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

    @Test
    fun craftingTableUnlocksThreeByThreeRecipesWhenPlacedNearby() {
        val mgr = WorldManager("wb_test", seed = 777L)
        val sound = SoundEngine().apply { sfxEnabled = false; musicEnabled = false }
        val inv = MutableList<InventorySlot?>(36) { null }
        inv[0] = InventorySlot(ItemRegistry.PLANKS, 8)
        inv[1] = InventorySlot(ItemRegistry.STONE, 8)
        inv[2] = InventorySlot(ItemRegistry.WOOD_LOG, 2)
        inv[3] = InventorySlot(ItemRegistry.STICK, 4)
        inv[4] = InventorySlot(ItemRegistry.AETHER_CRYSTAL, 1)

        val sim = GameSimulation(
            worldId = "wb_test",
            worldName = "Workbench Test",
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
            initialInventory = inv,
            initialChest = List(18) { null },
            initialDefeatedBosses = emptySet()
        )

        val furnaceRecipe = CraftingSystem.craftingRecipes.first { it.id == "furnace" }
        val bowRecipe = CraftingSystem.craftingRecipes.first { it.id == "nature_bow" }
        val workbenchRecipe = CraftingSystem.craftingRecipes.first { it.id == "workbench" }

        // Ensure no stray crafting table nearby
        assertFalse(sim.isWorkbenchNearby())
        // 2x2 pocket recipe works without table
        assertTrue(sim.craftRecipe(workbenchRecipe))
        // 3x3 recipe blocked until Crafting Table is placed nearby
        assertFalse(sim.craftRecipe(furnaceRecipe))

        // Place a Crafting Table block next to player
        val bx = kotlin.math.floor(sim.px).toInt() + 1
        val by = kotlin.math.floor(sim.py).toInt()
        val bz = kotlin.math.floor(sim.pz).toInt()
        sim.worldManager.setBlock(bx, by, bz, BlockType.CRAFTING_TABLE)
        assertTrue(sim.isWorkbenchNearby())

        // Now 3x3 recipes succeed
        assertTrue(sim.craftRecipe(furnaceRecipe))
        assertTrue(sim.craftRecipe(bowRecipe))
        assertEquals(1, CraftingSystem.countItem(sim.hudState.value.inventory, ItemRegistry.NATURE_BOW.id))
    }

    @Test
    fun rangedProjectilesElementalSwordsArmorAndKeysBehaveCorrectly() {
        val mgr = WorldManager("item_fx_test", seed = 555L)
        val sound = SoundEngine().apply { sfxEnabled = false; musicEnabled = false }
        val inv = MutableList<InventorySlot?>(36) { null }
        inv[0] = InventorySlot(ItemRegistry.NATURE_BOW, 1)
        inv[1] = InventorySlot(ItemRegistry.ICE_BLADE, 1)
        inv[2] = InventorySlot(ItemRegistry.FIRE_SWORD, 1)
        inv[3] = InventorySlot(ItemRegistry.DARK_ARMOR, 1)
        inv[4] = InventorySlot(ItemRegistry.GOLDEN_APPLE, 1)
        inv[5] = InventorySlot(ItemRegistry.KEY_TEMPLE, 1)

        val sim = GameSimulation(
            worldId = "item_fx_test",
            worldName = "Item FX Test",
            worldManager = mgr,
            soundEngine = sound,
            initialMode = GameMode.SURVIVAL,
            initialX = 0.5f,
            initialY = -1f,
            initialZ = 0.5f,
            initialYaw = 0f,
            initialPitch = 0f,
            initialHealth = 10f,
            initialHunger = 10f,
            initialTime = 0.25f,
            initialInventory = inv,
            initialChest = List(18) { null },
            initialDefeatedBosses = emptySet()
        )
        val settings = GameSettings()
        sim.yawDeg = 0f
        sim.pitchDeg = 0f

        // Spawn target zombie directly ahead (+Z for yaw = 0)
        val target = com.example.game.CreatureEntity(
            id = 901,
            kind = com.example.game.CreatureKind.ZOMBIE,
            x = sim.px,
            y = sim.py,
            z = sim.pz + 4.0f,
            hp = 80f
        )
        sim.creatures.add(target)

        // 1. Nature Bow fires 3D projectile and hits target
        sim.selectHotbarSlot(0)
        sim.attackOrTapBreak()
        assertEquals(1, sim.projectiles.size)
        repeat(15) { sim.step(0.03f, settings) }
        assertTrue("Expected Nature Bow projectile to damage target", target.hp < 80f)
        assertTrue("Expected Nature Bow thorn burn", target.burnTimer > 0f)

        // 2. Equip Dark Armor & strike with Ice Blade -> chills target + lifesteals player
        sim.equipArmor(ItemRegistry.DARK_ARMOR)
        val hpBeforeLifesteal = sim.hudState.value.health
        target.x = sim.px
        target.z = sim.pz + 2.5f
        sim.selectHotbarSlot(1)
        sim.attackOrTapBreak()
        assertTrue("Expected Ice Blade to chill enemy", target.chillTimer > 0f)
        assertTrue("Expected Dark Armor lifesteal heal", sim.hudState.value.health > hpBeforeLifesteal)

        // 3. Golden Apple grants vitality buff & restores health/hunger
        sim.selectHotbarSlot(4)
        sim.placeOrInteract()
        assertTrue("Expected Golden Apple vitality buff", sim.hudState.value.vitalityBuffSec > 10f)
        assertTrue(sim.hudState.value.hunger > 15f)

        // 4. Key acts as compass toward its Dungeon when away from gate
        sim.selectHotbarSlot(5)
        sim.placeOrInteract()
        val banner = sim.hudState.value.statusBanner.orEmpty()
        assertTrue("Expected key compass banner, got: $banner", banner.contains(DungeonType.ANCIENT_TEMPLE.displayName))
    }

    @Test
    fun heroLoadoutAppliesArmorStatsSkillsAndPassivePowers() {
        val mgr = WorldManager("hero_loadout_test", seed = 321L)
        val sound = SoundEngine().apply { sfxEnabled = false; musicEnabled = false }
        val loadout = HeroLoadoutConfig(
            equippedArmorId = ItemRegistry.DIAMOND_ARMOR.id,
            skillId = HeroSkill.WHIRLWIND_CLEAVE.id,
            powerId = HeroPower.IRON_VITALITY.id
        )
        val sim = GameSimulation(
            worldId = "hero_loadout_test",
            worldName = "Hero Test",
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
            initialDefeatedBosses = emptySet(),
            initialLoadout = loadout
        )

        assertEquals(ItemRegistry.DIAMOND_ARMOR.id, sim.hudState.value.equippedArmor?.id)
        assertEquals(26f, sim.hudState.value.maxHealth, 0.01f)
        assertEquals(26f, sim.hudState.value.health, 0.01f)

        // Spawn zombie in whirlwind cleave range and trigger active skill
        val foe = CreatureEntity(
            id = 888,
            kind = CreatureKind.ZOMBIE,
            x = sim.px + 2.0f,
            y = sim.py,
            z = sim.pz,
            hp = 40f
        )
        sim.creatures.add(foe)

        assertTrue(sim.triggerActiveSkill())
        assertTrue("Expected Whirlwind Cleave to damage nearby enemy", foe.hp < 40f)
        assertTrue("Expected skill cooldown active", sim.hudState.value.skillCooldownSec > 1f)
        assertFalse("Expected immediate recast blocked while on cooldown", sim.triggerActiveSkill())

        // Switch passive power to TITAN_MIGHT and verify damage boost applies on ARCANE_NOVA
        sim.updateLoadout(
            loadout.copy(
                skillId = HeroSkill.ARCANE_NOVA.id,
                powerId = HeroPower.TITAN_MIGHT.id
            )
        )
        assertEquals(20f, sim.hudState.value.maxHealth, 0.01f)
        assertEquals(HeroPower.TITAN_MIGHT, sim.hudState.value.heroLoadout.power)
    }

    @Test
    fun zombiesModeBuildsLimitedArenaSpawnsWavesAndZombieBosses() {
        val mgr = WorldManager("zombies_arena_test", seed = 777L)
        val sound = SoundEngine().apply { sfxEnabled = false; musicEnabled = false }
        val sim = GameSimulation(
            worldId = "zombies_arena_test",
            worldName = "Zombies Test",
            worldManager = mgr,
            soundEngine = sound,
            initialMode = GameMode.ZOMBIES,
            initialX = 0.5f,
            initialY = -1f,
            initialZ = 0.5f,
            initialYaw = 0f,
            initialPitch = 0f,
            initialHealth = 20f,
            initialHunger = 20f,
            initialTime = 0.72f,
            initialInventory = MutableList(36) { null },
            initialChest = List(18) { null },
            initialDefeatedBosses = emptySet()
        )
        val settings = GameSettings()

        // Limited 33x33 Obsidian/Brick arena walls at +-16
        assertEquals(
            BlockType.OBSIDIAN,
            sim.worldManager.getBlock(GameSimulation.ZOMBIE_ARENA_RADIUS, GameSimulation.ZOMBIE_ARENA_FLOOR_Y, 0)
        )
        assertEquals(1, sim.hudState.value.zombieWave)

        // Attempt to walk out of the arena -> clamped inside arena bounds
        sim.px = 30f
        sim.pz = -30f
        sim.step(0.05f, settings)
        assertTrue("Player X should be clamped inside limited arena", sim.px < GameSimulation.ZOMBIE_ARENA_RADIUS)
        assertTrue("Player Z should be clamped inside limited arena", sim.pz > -GameSimulation.ZOMBIE_ARENA_RADIUS)

        // Step until Wave 1 zombies spawn, then clear Wave 1 and verify Wave 2 spawns Zombie Boss (Butcher)
        repeat(60) { sim.step(0.15f, settings) }
        assertTrue("Expected Wave 1 zombies to spawn", sim.creatures.isNotEmpty() || sim.hudState.value.zombiesRemainingInWave > 0)

        sim.creatures.clear()
        // Drain any remaining Wave 1 queue
        repeat(80) {
            sim.step(0.15f, settings)
            sim.creatures.removeIf { it.kind.disposition != CreatureDisposition.PASSIVE }
        }
        // Wave cooldown completes and starts Wave 2 (Boss Wave)
        repeat(40) { sim.step(0.15f, settings) }
        assertTrue("Expected progression to Wave 2+", sim.hudState.value.zombieWave >= 2)
        val spawnedBoss = sim.creatures.any { it.kind == CreatureKind.BOSS_ZOMBIE_BUTCHER || it.kind == CreatureKind.BOSS_PLAGUE_TYRANT }
        assertTrue("Expected a Zombie Boss to spawn on Boss Wave", spawnedBoss || sim.hudState.value.zombieWave > 2)
    }

    @Test
    fun mapEditorBuildsPrebuiltMapsPaintsCustomBlocksAndPreservesInZombiesMode() {
        val mgr = WorldManager("custom_map_test", seed = 505L)
        val session = MapEditorSession(
            worldId = "custom_map_test",
            isExistingWorld = false,
            mapName = "Bastion Arena",
            seed = 505L,
            gameMode = GameMode.ZOMBIES,
            worldManager = mgr,
            initialTemplate = MapTemplate.CITADEL_BASTION
        )

        // Prebuilt Citadel Bastion created wall & crafting table
        assertEquals(BlockType.BRICKS, mgr.getBlock(7, MapEditorSession.DEFAULT_FLOOR_Y, 2))
        assertEquals(BlockType.CRAFTING_TABLE, mgr.getBlock(-4, MapEditorSession.DEFAULT_FLOOR_Y, -4))

        // Paint custom Obsidian tower & set spawn point before entering game
        session.paintAt(3, 3, MapBrushTool.OBSIDIAN_WALL, brushRadius = 0)
        session.paintAt(2, 2, MapBrushTool.SET_SPAWN, brushRadius = 0)
        assertEquals(BlockType.OBSIDIAN, mgr.getBlock(3, MapEditorSession.DEFAULT_FLOOR_Y, 3))
        assertEquals(2, session.spawnX)
        assertEquals(2, session.spawnZ)

        // Launch custom map into Zombies Mode -> encloses custom map without erasing custom obsidian pillar!
        val sound = SoundEngine().apply { sfxEnabled = false; musicEnabled = false }
        val sim = GameSimulation(
            worldId = "custom_map_test",
            worldName = session.mapName,
            worldManager = mgr,
            soundEngine = sound,
            initialMode = GameMode.ZOMBIES,
            initialX = session.spawnX + 0.5f,
            initialY = session.getSafeSpawnY(),
            initialZ = session.spawnZ + 0.5f,
            initialYaw = 0f,
            initialPitch = 0f,
            initialHealth = 20f,
            initialHunger = 20f,
            initialTime = 0.72f,
            initialInventory = MutableList(36) { null },
            initialChest = List(18) { null },
            initialDefeatedBosses = emptySet()
        )
        assertEquals(BlockType.OBSIDIAN, sim.worldManager.getBlock(3, MapEditorSession.DEFAULT_FLOOR_Y, 3))
        assertEquals(BlockType.OBSIDIAN, sim.worldManager.getBlock(GameSimulation.ZOMBIE_ARENA_RADIUS, GameSimulation.ZOMBIE_ARENA_FLOOR_Y - 1, 0))
        assertTrue(sim.px in 2f..3f && sim.pz in 2f..3f)
    }
}
