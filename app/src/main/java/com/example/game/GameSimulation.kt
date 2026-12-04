package com.example.game

import com.example.audio.SoundEngine
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.render.VoxelGLRenderer
import com.example.world.BiomeType
import com.example.world.BlockType
import com.example.world.Chunk
import com.example.world.DungeonType
import com.example.world.RaycastHit
import com.example.world.WorldManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class ActiveModal {
    NONE, INVENTORY, CRAFTING, FURNACE, CHEST, PAUSE, SETTINGS, DUNGEONS, AI_ORACLE, MULTIPLAYER
}

enum class MinimapBlipKind {
    PASSIVE, HOSTILE, BOSS, DUNGEON, ALLY
}

data class MinimapBlip(
    val relX: Float,
    val relZ: Float,
    val kind: MinimapBlipKind
)

data class MinimapSnapshot(
    val gridSize: Int = 21,
    val colors: IntArray = IntArray(21 * 21) { 0xFF1E293B.toInt() },
    val blips: List<MinimapBlip> = emptyList()
)

data class HudState(
    val worldName: String = "",
    val gameMode: GameMode = GameMode.SURVIVAL,
    val health: Float = 20f,
    val maxHealth: Float = 20f,
    val hunger: Float = 20f,
    val maxHunger: Float = 20f,
    val armorDefense: Float = 0f,
    val playerX: Float = 0f,
    val playerY: Float = 40f,
    val playerZ: Float = 0f,
    val yawDeg: Float = 0f,
    val currentBiome: BiomeType = BiomeType.PLAINS,
    val currentDungeon: DungeonType? = null,
    val timeOfDay: Float = 0.25f,
    val selectedSlot: Int = 0,
    val hotbar: List<InventorySlot?> = List(9) { null },
    val inventory: List<InventorySlot?> = List(36) { null },
    val chestSlots: List<InventorySlot?> = List(18) { null },
    val equippedArmor: GameItem? = null,
    val isFlying: Boolean = false,
    val isSprinting: Boolean = false,
    val stance: PlayerStance = PlayerStance.STANDING,
    val isClimbing: Boolean = false,
    val isWallClimbEnabled: Boolean = false,
    val isSwimming: Boolean = false,
    val isEmoting: Boolean = false,
    val isDead: Boolean = false,
    val targetBlockName: String? = null,
    val miningProgress: Float = 0f,
    val activeBossName: String? = null,
    val activeBossTitle: String? = null,
    val activeBossHp: Float = 0f,
    val activeBossMaxHp: Float = 100f,
    val activeBossPhase: Int = 1,
    val defeatedBossIds: Set<String> = emptySet(),
    val statusBanner: String? = null,
    val activeModal: ActiveModal = ActiveModal.NONE,
    val furnaceSmeltingProgress: Float = 0f,
    val furnaceFuelCount: Int = 0,
    val isThirdPerson: Boolean = false,
    val hasNearbyWorkbench: Boolean = false,
    val vitalityBuffSec: Float = 0f,
    val heroLoadout: HeroLoadoutConfig = HeroLoadoutConfig(),
    val skillCooldownSec: Float = 0f,
    val skillCooldownMaxSec: Float = 1f,
    val zombieWave: Int = 0,
    val zombieKills: Int = 0,
    val zombiesRemainingInWave: Int = 0,
    val arenaRadius: Int = GameSimulation.ZOMBIE_ARENA_RADIUS,
    val recentEvents: List<String> = emptyList(),
    val minimap: MinimapSnapshot = MinimapSnapshot()
)

class GameSimulation(
    val worldId: String,
    val worldName: String,
    val worldManager: WorldManager,
    val soundEngine: SoundEngine,
    initialMode: GameMode,
    initialX: Float,
    initialY: Float,
    initialZ: Float,
    initialYaw: Float,
    initialPitch: Float,
    initialHealth: Float,
    initialHunger: Float,
    initialTime: Float,
    initialInventory: List<InventorySlot?>,
    initialChest: List<InventorySlot?>,
    initialDefeatedBosses: Set<String>,
    initialLoadout: HeroLoadoutConfig = HeroLoadoutConfig()
) {
    private val _hudState = MutableStateFlow(
        HudState(
            worldName = worldName,
            gameMode = initialMode,
            health = initialHealth,
            hunger = initialHunger,
            playerX = initialX,
            playerY = initialY,
            playerZ = initialZ,
            yawDeg = initialYaw,
            timeOfDay = initialTime,
            inventory = initialInventory,
            hotbar = initialInventory.take(9),
            chestSlots = initialChest,
            defeatedBossIds = initialDefeatedBosses
        )
    )
    val hudState: StateFlow<HudState> = _hudState.asStateFlow()

    // Physics & Camera state
    @Volatile var px = initialX
    @Volatile var py = initialY
    @Volatile var pz = initialZ
    @Volatile var vx = 0f
    @Volatile var vy = 0f
    @Volatile var vz = 0f
    @Volatile var yawDeg = initialYaw
    @Volatile var pitchDeg = initialPitch
    @Volatile var onGround = false
    @Volatile var inWater = false
    @Volatile var inLava = false
    private var fallPeakY = initialY
    private var stepAccumulator = 0f
    private var spawnX = 0.5f
    private var spawnY = 42f
    private var spawnZ = 0.5f

    // Input state
    @Volatile var inputForward = 0f
    @Volatile var inputStrafe = 0f
    @Volatile var inputJumpHeld = false
    @Volatile var inputDescendHeld = false
    @Volatile var isSprinting = false
    @Volatile var isFlying = (initialMode == GameMode.CREATIVE)
    @Volatile var isMiningHeld = false
    @Volatile var stance = PlayerStance.STANDING
    @Volatile var isWallClimbEnabled = false
    @Volatile var isClimbing = false

    // World entities
    val creatures = CopyOnWriteArrayList<CreatureEntity>()
    val drops = CopyOnWriteArrayList<DroppedItemEntity>()
    val projectiles = CopyOnWriteArrayList<ProjectileEntity>()
    var remotePlayersProvider: () -> List<RemotePlayerAvatar> = { emptyList() }
    var onBlockChanged: (Int, Int, Int, Byte) -> Unit = { _, _, _, _ -> }

    companion object {
        const val ZOMBIE_ARENA_RADIUS = 16
        const val ZOMBIE_ARENA_FLOOR_Y = 38
    }

    private var nextEntityId = 1
    private var spawnTimer = 0f
    private var bannerTimer = 0f
    private var miningDamage = 0f
    private var lastTargetCoords: Triple<Int, Int, Int>? = null
    private var chunkUpdateTimer = 0f
    private var hungerDrainAccum = 0f
    private var lootedDungeonChests = mutableSetOf<String>()
    private var unlockedDungeonDoors = mutableSetOf<String>()
    private var targetHit: RaycastHit? = null
    private var workbenchOpenedDirectly = false
    private var nearbyWorkbenchCached = false
    private var vitalityBuffTimer = 0f
    private var frostAuraTimer = 0f
    private var heroLoadout = initialLoadout
    private var skillCooldownTimer = 0f
    private var dashBuffTimer = 0f
    private var zombieWave = 0
    private var zombieKills = 0
    private var zombiesPendingInWave = 0
    private val pendingZombieQueue = ArrayDeque<CreatureKind>()
    private var waveCooldownTimer = 0f
    private val arenaBound = ZOMBIE_ARENA_RADIUS - 1.15f
    private var minimapTimer = 0f
    private var cachedMinimap = MinimapSnapshot()
    private var animClock = 0f
    private var swingAnim = 0f
    private var useAnim = 0f
    private var emoteAnim = 0f
    private var emoteCounter = 0
    private var hurtRecoil = 0f
    private var landSquash = 0f
    private var lastHorizSpeed = 0f
    private var currentEyeHeight = 1.62f
    private var crouchBlend = 0f
    private var proneBlend = 0f
    private var climbBlend = 0f
    private var swimBlend = 0f
    private var airBlend = 0f
    private var flyBlend = 0f
    private var climbClock = 0f
    private var climbSpeedNorm = 0f
    private var climbStepAccum = 0f
    private var wasOnGround = false
    @Volatile var isThirdPerson = false

    init {
        worldManager.updateActiveChunks(px, pz)
        if (initialMode == GameMode.ZOMBIES) {
            buildZombieArena()
            val reqX = if (abs(px) < arenaBound) px else 0.5f
            val reqZ = if (abs(pz) < arenaBound) pz else 0.5f
            val surfY = max(
                ZOMBIE_ARENA_FLOOR_Y.toFloat(),
                worldManager.getSurfaceY(floor(reqX).toInt(), floor(reqZ).toInt()).toFloat()
            )
            spawnX = reqX
            spawnY = surfY
            spawnZ = reqZ
            if (initialY < 0f || abs(px) > arenaBound || abs(pz) > arenaBound || py < surfY - 0.5f) {
                px = spawnX
                py = spawnY
                pz = spawnZ
            }
        } else {
            val (safeSx, safeSy, safeSz) = worldManager.findSafeSpawn(floor(px).toInt(), floor(pz).toInt())
            spawnX = safeSx
            spawnY = safeSy
            spawnZ = safeSz
            if (initialY < 0f || !isPositionSafeForPlayer(px, py, pz)) {
                px = safeSx
                py = safeSy
                pz = safeSz
            }
        }
        fallPeakY = py
        val startArmor = heroLoadout.equippedArmor
        val startMaxHp = if (heroLoadout.power == HeroPower.IRON_VITALITY) 26f else 20f
        val startHp = if (heroLoadout.power == HeroPower.IRON_VITALITY && initialHealth >= 20f) {
            26f
        } else {
            initialHealth.coerceAtMost(startMaxHp)
        }
        val baseHud = _hudState.value
        _hudState.value = baseHud.copy(
            maxHealth = startMaxHp,
            health = startHp,
            timeOfDay = if (initialMode == GameMode.ZOMBIES && initialTime == 0.25f) 0.72f else initialTime,
            equippedArmor = startArmor ?: baseHud.equippedArmor,
            armorDefense = startArmor?.defenseBonus ?: baseHud.armorDefense,
            heroLoadout = heroLoadout,
            skillCooldownSec = 0f,
            skillCooldownMaxSec = heroLoadout.skill.cooldownSec
        )
        if (startArmor != null && initialMode != GameMode.CREATIVE &&
            CraftingSystem.countItem(_hudState.value.inventory, startArmor.id) == 0
        ) {
            addItemToInventory(startArmor, 1)
        }
        if (initialMode == GameMode.ZOMBIES) {
            if (CraftingSystem.countItem(_hudState.value.inventory, ItemRegistry.IRON_SWORD.id) == 0 &&
                _hudState.value.inventory.none { it?.item?.category == ItemCategory.SWORD }
            ) {
                addItemToInventory(ItemRegistry.IRON_SWORD, 1)
                addItemToInventory(ItemRegistry.COOKED_STEAK, 8)
                addItemToInventory(ItemRegistry.GOLDEN_APPLE, 2)
                addItemToInventory(ItemRegistry.TORCH, 4)
            }
            startNextZombieWave()
        }
        cachedMinimap = buildMinimapSnapshot()
        syncHud()
    }

    private fun isPositionSafeForPlayer(fx: Float, fy: Float, fz: Float): Boolean {
        val bx = floor(fx).toInt()
        val by = floor(fy).toInt()
        val bz = floor(fz).toInt()
        if (by !in 2 until Chunk.CHUNK_HEIGHT - 3) return false
        val below = worldManager.getBlock(bx, by - 1, bz)
        val feet = worldManager.getBlock(bx, by, bz)
        val head = worldManager.getBlock(bx, by + 1, bz)
        return below.isSolid && !below.isLiquid &&
            feet == BlockType.AIR && head == BlockType.AIR
    }

    fun step(dtRaw: Float, settings: GameSettings) {
        val dt = dtRaw.coerceIn(0.005f, 0.05f)
        val hud = _hudState.value
        if (hud.activeModal != ActiveModal.NONE || hud.isDead) {
            return
        }

        // Advance day/night cycle (~12 minutes per full cycle)
        val newTime = (hud.timeOfDay + dt / 720f) % 1f
        animClock += dt
        if (swingAnim > 0f) {
            swingAnim = (swingAnim - dt * 3.4f).coerceAtLeast(0f)
        }
        if (useAnim > 0f) {
            useAnim = (useAnim - dt * 2.6f).coerceAtLeast(0f)
        }
        if (emoteAnim > 0f) {
            emoteAnim = (emoteAnim - dt * 0.85f).coerceAtLeast(0f)
        }
        if (hurtRecoil > 0f) {
            hurtRecoil = (hurtRecoil - dt * 3.8f).coerceAtLeast(0f)
        }
        if (landSquash > 0f) {
            landSquash = (landSquash - dt * 4.2f).coerceAtLeast(0f)
        }
        if (vitalityBuffTimer > 0f) {
            vitalityBuffTimer = (vitalityBuffTimer - dt).coerceAtLeast(0f)
        }
        if (skillCooldownTimer > 0f) {
            skillCooldownTimer = (skillCooldownTimer - dt).coerceAtLeast(0f)
        }
        if (dashBuffTimer > 0f) {
            dashBuffTimer = (dashBuffTimer - dt).coerceAtLeast(0f)
        }

        // Chunk streaming around player
        chunkUpdateTimer += dt
        if (chunkUpdateTimer >= 0.4f) {
            chunkUpdateTimer = 0f
            worldManager.renderRadius = settings.renderDistance
            worldManager.updateActiveChunks(px, pz)
        }

        // Player Movement & Collision
        stepPlayerPhysics(dt)
        stepAnimationBlends(dt)

        // Raycast target block
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val dirX = -sin(yawRad) * cos(pitchRad)
        val dirY = sin(pitchRad)
        val dirZ = cos(yawRad) * cos(pitchRad)
        targetHit = worldManager.raycastBlock(px, py + currentEyeHeight, pz, dirX, dirY, dirZ, 5.5f)

        // Continuous mining if held
        if (isMiningHeld) {
            processMining(dt)
        } else {
            miningDamage = 0f
        }

        // Survival stats (hunger, regen, lava/void damage)
        stepSurvival(dt)

        // Entities: spawning, AI, Boss battles, projectiles, dropped items
        stepProjectiles(dt)
        stepCreatures(dt)
        stepDrops(dt)

        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) {
                _hudState.value = _hudState.value.copy(statusBanner = null)
            }
        }

        minimapTimer += dt
        if (minimapTimer >= 0.25f) {
            minimapTimer = 0f
            cachedMinimap = buildMinimapSnapshot()
            nearbyWorkbenchCached = isWorkbenchNearby()
        }

        syncHud(newTime)
    }

    private fun stepAnimationBlends(dt: Float) {
        val rate = min(1f, dt * 11f)
        val targetCrouch = if (stance == PlayerStance.CROUCHING && !isClimbing && !inWater && !isFlying) 1f else 0f
        val targetProne = if (stance == PlayerStance.LYING && !isClimbing && !inWater && !isFlying) 1f else 0f
        val targetClimb = if (isClimbing) 1f else 0f
        val targetSwim = if (inWater && !isClimbing && !isFlying) 1f else 0f
        val targetFly = if (isFlying) 1f else 0f
        val targetAir = if (!onGround && !isClimbing && !inWater && !isFlying) 1f else 0f

        crouchBlend += (targetCrouch - crouchBlend) * rate
        proneBlend += (targetProne - proneBlend) * rate
        climbBlend += (targetClimb - climbBlend) * rate
        swimBlend += (targetSwim - swimBlend) * rate
        flyBlend += (targetFly - flyBlend) * rate
        airBlend += (targetAir - airBlend) * rate

        val targetEye = when {
            isClimbing -> 1.48f
            stance == PlayerStance.LYING && !isFlying -> 0.46f
            stance == PlayerStance.CROUCHING && !isFlying -> 1.12f
            inWater -> 1.32f
            else -> 1.62f
        }
        currentEyeHeight += (targetEye - currentEyeHeight) * min(1f, dt * 12f)
    }

    private fun isOnLadderBlock(): Boolean {
        val bx = floor(px).toInt()
        val bz = floor(pz).toInt()
        val feetY = floor(py + 0.1f).toInt()
        val bodyY = floor(py + 0.9f).toInt()
        val headY = floor(py + 1.55f).toInt()
        return worldManager.getBlock(bx, feetY, bz).isClimbable ||
            worldManager.getBlock(bx, bodyY, bz).isClimbable ||
            worldManager.getBlock(bx, headY, bz).isClimbable
    }

    private fun isNearClimbableWall(): Boolean {
        val reach = 0.56f
        val checkYs = listOf(floor(py + 0.35f).toInt(), floor(py + 1.05f).toInt())
        val offsets = listOf(
            reach to 0f,
            -reach to 0f,
            0f to reach,
            0f to -reach
        )
        for (cy in checkYs) {
            for ((ox, oz) in offsets) {
                val b = worldManager.getBlock(floor(px + ox).toInt(), cy, floor(pz + oz).toInt())
                if (b.isSolid || b.isClimbable) return true
            }
        }
        return false
    }

    private fun currentHitboxHeight(): Float = when {
        isClimbing -> 1.72f
        stance == PlayerStance.LYING && !isFlying -> 0.78f
        stance == PlayerStance.CROUCHING && !isFlying -> 1.28f
        else -> 1.75f
    }

    private fun canOccupyHeight(targetHeight: Float): Boolean {
        return !collidesAABB(px, py, pz, 0.30f, targetHeight)
    }

    private fun stepPlayerPhysics(dt: Float) {
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val fwdX = -sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = -cos(yawRad)
        val rightZ = -sin(yawRad)

        var wishX = fwdX * inputForward + rightX * inputStrafe
        var wishZ = fwdZ * inputForward + rightZ * inputStrafe
        val len = sqrt(wishX * wishX + wishZ * wishZ)
        if (len > 1f) {
            wishX /= len
            wishZ /= len
        }

        val floorBlock = worldManager.getBlock(floor(px).toInt(), floor(py - 0.1f).toInt(), floor(pz).toInt())
        val bodyBlock = worldManager.getBlock(floor(px).toInt(), floor(py + 0.4f).toInt(), floor(pz).toInt())
        val headBlock = worldManager.getBlock(floor(px).toInt(), floor(py + 1.55f).toInt(), floor(pz).toInt())
        inWater = (bodyBlock == BlockType.WATER || headBlock == BlockType.WATER)
        inLava = (bodyBlock == BlockType.LAVA || headBlock == BlockType.LAVA)

        val onLadder = isOnLadderBlock()
        val canWallClimb = isWallClimbEnabled && isNearClimbableWall()
        isClimbing = !isFlying && (onLadder || canWallClimb)
        if (isClimbing && stance == PlayerStance.LYING && canOccupyHeight(1.72f)) {
            stance = PlayerStance.STANDING
        }

        val held = getHeldItem()
        val armorId = _hudState.value.equippedArmor?.id
        val swimMult = when {
            held?.id == ItemRegistry.TRIDENT_DEEP.id && armorId == ItemRegistry.OCEAN_ARMOR.id -> 1.85f
            armorId == ItemRegistry.OCEAN_ARMOR.id -> 1.65f
            held?.id == ItemRegistry.TRIDENT_DEEP.id -> 1.50f
            else -> 1f
        }
        val vitalityMult = if (vitalityBuffTimer > 0f) 1.25f else 1f
        val powerSpeedMult = if (heroLoadout.power == HeroPower.SWIFT_STRIDE) 1.22f else 1f
        val effectiveSprint = isSprinting && stance == PlayerStance.STANDING && !isClimbing && !inWater
        val baseSpeed = when {
            isFlying -> 11.5f * vitalityMult * powerSpeedMult
            isClimbing -> 2.7f * vitalityMult * powerSpeedMult
            inWater -> 3.6f * swimMult * vitalityMult * powerSpeedMult
            stance == PlayerStance.LYING -> 1.95f * vitalityMult * powerSpeedMult
            stance == PlayerStance.CROUCHING -> 2.75f * vitalityMult * powerSpeedMult
            effectiveSprint -> 7.6f * vitalityMult * powerSpeedMult
            else -> 4.9f * vitalityMult * powerSpeedMult
        }

        val accel = if (floorBlock == BlockType.ICE && !isFlying && !isClimbing) 0.12f else 0.45f
        vx += (wishX * baseSpeed - vx) * accel
        vz += (wishZ * baseSpeed - vz) * accel

        if (isFlying) {
            vy = when {
                inputJumpHeld -> 7.0f
                inputDescendHeld -> -7.0f
                else -> vy * 0.75f
            }
            fallPeakY = py
            climbSpeedNorm = 0f
        } else if (isClimbing) {
            val climbDir = when {
                inputJumpHeld || inputForward > 0.18f -> 1f
                inputDescendHeld || inputForward < -0.18f -> -1f
                else -> 0f
            }
            vy = climbDir * 4.2f
            climbSpeedNorm = if (climbDir != 0f) 1f else 0f
            if (climbDir != 0f) {
                climbClock += dt * 7.2f
                climbStepAccum += dt
                if (climbStepAccum >= 0.34f) {
                    climbStepAccum = 0f
                    soundEngine.playFootstep()
                }
            }
            fallPeakY = py
        } else if (inWater) {
            climbSpeedNorm = 0f
            val hasBuoyancy = held?.id == ItemRegistry.TRIDENT_DEEP.id || armorId == ItemRegistry.OCEAN_ARMOR.id
            vy -= (if (armorId == ItemRegistry.OCEAN_ARMOR.id) 3.5f else 6.5f) * dt
            if (inputJumpHeld) vy = if (hasBuoyancy) 5.8f else 4.2f
            if (inputDescendHeld) vy = -4.0f
            vy = vy.coerceIn(-4.5f, if (hasBuoyancy) 6.2f else 4.5f)
            fallPeakY = py
        } else {
            climbSpeedNorm = 0f
            vy -= 22f * dt
            if (inputJumpHeld && onGround) {
                val voidJumpBoost = if (armorId == ItemRegistry.VOID_ARMOR.id) 1.1f else 0f
                val strideJumpBoost = if (heroLoadout.power == HeroPower.SWIFT_STRIDE) 1.0f else 0f
                val totalJumpBoost = voidJumpBoost + strideJumpBoost
                if (stance == PlayerStance.LYING && canOccupyHeight(1.75f)) {
                    stance = PlayerStance.STANDING
                    vy = 6.8f + totalJumpBoost
                } else if (stance == PlayerStance.CROUCHING) {
                    vy = 6.6f + totalJumpBoost
                } else {
                    vy = 8.2f + totalJumpBoost
                }
                onGround = false
                soundEngine.playJump()
            }
        }

        wasOnGround = onGround
        val preMoveVy = vy
        moveWithCollisions(vx * dt, vy * dt, vz * dt)

        if (!wasOnGround && onGround && !inWater && !isClimbing && !isFlying) {
            val impact = (-preMoveVy / 14f).coerceIn(0.28f, 1.0f)
            landSquash = max(landSquash, impact)
            soundEngine.playFootstep()
        }

        // Footsteps & hunger drain on movement
        val horizSpeed = sqrt(vx * vx + vz * vz)
        lastHorizSpeed = horizSpeed
        if (onGround && horizSpeed > 1.2f && !isClimbing) {
            stepAccumulator += horizSpeed * dt
            val stepInterval = if (stance == PlayerStance.LYING) 1.6f else 2.2f
            if (stepAccumulator >= stepInterval) {
                stepAccumulator = 0f
                soundEngine.playFootstep()
            }
        }
        if (!isFlying && horizSpeed > 0.5f) {
            hungerDrainAccum += dt * (if (effectiveSprint) 0.25f else 0.08f)
        }

        // Dungeon Rune Pressure Plate detection
        if (bodyBlock == BlockType.PRESSURE_PLATE || floorBlock == BlockType.PRESSURE_PLATE) {
            val d = findNearestDungeon(px, pz)
            if (d != null && unlockedDungeonDoors.add("plate_${d.id}")) {
                // Open locked gate at (d.centerX, d.depthY+1..3, d.centerZ - 5)
                for (y in (d.depthY + 1)..(d.depthY + 3)) {
                    worldManager.setBlock(d.centerX, y, d.centerZ - 5, BlockType.AIR)
                }
                showBanner("Rune Trigger activated! ${d.displayName} inner gate unsealed!")
                soundEngine.playSuccess()
            }
        }
    }

    private fun hasGroundSupport(cx: Float, cy: Float, cz: Float, halfW: Float): Boolean {
        val minX = floor(cx - halfW).toInt()
        val maxX = floor(cx + halfW).toInt()
        val minZ = floor(cz - halfW).toInt()
        val maxZ = floor(cz + halfW).toInt()
        val checkY1 = floor(cy - 0.25f).toInt()
        val checkY2 = floor(cy - 1.15f).toInt()
        for (bx in minX..maxX) {
            for (bz in minZ..maxZ) {
                if (worldManager.getBlock(bx, checkY1, bz).isSolid ||
                    worldManager.getBlock(bx, checkY2, bz).isSolid
                ) {
                    return true
                }
            }
        }
        return false
    }

    private fun moveWithCollisions(dx: Float, dy: Float, dz: Float) {
        val halfW = 0.30f
        val height = currentHitboxHeight()
        val sneakLedgeGuard = (stance == PlayerStance.CROUCHING && onGround && !isClimbing && !inWater && !isFlying)

        // X axis
        px += dx
        if (collidesAABB(px, py, pz, halfW, height) || (sneakLedgeGuard && !hasGroundSupport(px, py, pz, halfW))) {
            px -= dx
            vx = 0f
        }

        // Z axis
        pz += dz
        if (collidesAABB(px, py, pz, halfW, height) || (sneakLedgeGuard && !hasGroundSupport(px, py, pz, halfW))) {
            pz -= dz
            vz = 0f
        }

        // Y axis
        val prevY = py
        py += dy
        if (collidesAABB(px, py, pz, halfW, height)) {
            py = prevY
            if (dy < 0f) {
                if (!onGround && _hudState.value.gameMode != GameMode.CREATIVE && !inWater && !isFlying && !isClimbing) {
                    val fallDist = fallPeakY - py
                    if (fallDist > 3.6f) {
                        var dmg = ((fallDist - 3.6f) * 1.8f).coerceAtMost(18f)
                        if (_hudState.value.equippedArmor?.id == ItemRegistry.VOID_ARMOR.id) {
                            dmg *= 0.4f
                        }
                        applyPlayerDamage(dmg, "Fell from a high ledge")
                    }
                }
                onGround = true
                fallPeakY = py
            }
            vy = 0f
        } else {
            onGround = false
            if (py > fallPeakY) fallPeakY = py
        }

        if (_hudState.value.gameMode == GameMode.ZOMBIES) {
            val clampedX = px.coerceIn(-arenaBound, arenaBound)
            if (clampedX != px) {
                px = clampedX
                vx = 0f
            }
            val clampedZ = pz.coerceIn(-arenaBound, arenaBound)
            if (clampedZ != pz) {
                pz = clampedZ
                vz = 0f
            }
        }

        if (py < 1f) {
            py = 2f
            vy = 0f
        }
    }

    private fun collidesAABB(cx: Float, cy: Float, cz: Float, halfW: Float, height: Float): Boolean {
        val minX = floor(cx - halfW).toInt()
        val maxX = floor(cx + halfW).toInt()
        val minY = floor(cy).toInt()
        val maxY = floor(cy + height).toInt()
        val minZ = floor(cz - halfW).toInt()
        val maxZ = floor(cz + halfW).toInt()
        for (bx in minX..maxX) {
            for (by in minY..maxY) {
                for (bz in minZ..maxZ) {
                    if (worldManager.getBlock(bx, by, bz).isSolid) return true
                }
            }
        }
        return false
    }

    private fun stepSurvival(dt: Float) {
        val hud = _hudState.value
        if (hud.gameMode == GameMode.CREATIVE) {
            _hudState.value = hud.copy(health = hud.maxHealth, hunger = 20f)
            return
        }

        var newHealth = hud.health
        var newHunger = hud.hunger

        if (inLava && hud.equippedArmor?.id != ItemRegistry.FLAME_ARMOR.id) {
            newHealth -= 5f * dt
        }

        if (hungerDrainAccum >= 1f) {
            hungerDrainAccum = 0f
            newHunger = (newHunger - 0.5f).coerceAtLeast(0f)
        }

        if (newHunger <= 0f) {
            newHealth -= 0.45f * dt
        } else if (newHunger >= 14f && newHealth < hud.maxHealth) {
            newHealth = (newHealth + 0.55f * dt).coerceAtMost(hud.maxHealth)
        }

        // Jungle Armor, Aether Vitality & Juggernaut Heart passive regeneration
        if (hud.equippedArmor?.id == ItemRegistry.JUNGLE_ARMOR.id && newHealth < hud.maxHealth) {
            newHealth = (newHealth + 0.45f * dt).coerceAtMost(hud.maxHealth)
        }
        if (vitalityBuffTimer > 0f && newHealth < hud.maxHealth) {
            newHealth = (newHealth + 0.50f * dt).coerceAtMost(hud.maxHealth)
        }
        if (heroLoadout.power == HeroPower.IRON_VITALITY && newHealth < hud.maxHealth) {
            newHealth = (newHealth + 0.35f * dt).coerceAtMost(hud.maxHealth)
        }

        if (newHealth <= 0f) {
            _hudState.value = hud.copy(health = 0f, isDead = true)
            soundEngine.playHurt()
        } else if (newHealth != hud.health || newHunger != hud.hunger) {
            _hudState.value = hud.copy(health = newHealth, hunger = newHunger)
        }
    }

    fun respawnPlayer() {
        if (_hudState.value.gameMode == GameMode.ZOMBIES) {
            px = 0.5f
            py = ZOMBIE_ARENA_FLOOR_Y.toFloat()
            pz = 0.5f
        } else {
            val (safeSx, safeSy, safeSz) = worldManager.findSafeSpawn(floor(spawnX).toInt(), floor(spawnZ).toInt())
            spawnX = safeSx
            spawnY = safeSy
            spawnZ = safeSz
            px = safeSx
            py = safeSy
            pz = safeSz
        }
        vx = 0f; vy = 0f; vz = 0f
        fallPeakY = py
        _hudState.value = _hudState.value.copy(
            health = _hudState.value.maxHealth,
            hunger = 20f,
            isDead = false,
            statusBanner = if (_hudState.value.gameMode == GameMode.ZOMBIES) {
                "Respawned in Arena — Wave $zombieWave!"
            } else {
                "Respawned at Safe Camp!"
            }
        )
        bannerTimer = 3.0f
    }

    fun lookDelta(dx: Float, dy: Float, sensitivity: Float, invertY: Boolean) {
        yawDeg = (yawDeg + dx * 0.22f * sensitivity) % 360f
        val ySign = if (invertY) 1f else -1f
        pitchDeg = (pitchDeg + dy * 0.18f * sensitivity * ySign).coerceIn(-86f, 86f)
    }

    fun selectHotbarSlot(index: Int) {
        if (index in 0..8) {
            _hudState.value = _hudState.value.copy(selectedSlot = index)
        }
    }

    fun toggleFlight() {
        if (_hudState.value.gameMode == GameMode.CREATIVE) {
            isFlying = !isFlying
            _hudState.value = _hudState.value.copy(isFlying = isFlying)
        }
    }

    fun toggleCrouch() {
        if (stance == PlayerStance.CROUCHING) {
            if (canOccupyHeight(1.75f)) {
                stance = PlayerStance.STANDING
            } else {
                showBanner("Low ceiling — stay crouched!")
                return
            }
        } else {
            if (canOccupyHeight(1.28f)) {
                stance = PlayerStance.CROUCHING
                manualSprintToggle = false
                isSprinting = false
            } else {
                showBanner("Tunnel too low to crouch!")
                return
            }
        }
        syncHud()
    }

    fun toggleLying() {
        if (stance == PlayerStance.LYING) {
            when {
                canOccupyHeight(1.75f) -> stance = PlayerStance.STANDING
                canOccupyHeight(1.28f) -> {
                    stance = PlayerStance.CROUCHING
                    showBanner("Low ceiling — crouched instead of standing")
                }
                else -> {
                    showBanner("Low tunnel — stay lying down!")
                    return
                }
            }
        } else {
            stance = PlayerStance.LYING
            manualSprintToggle = false
            isSprinting = false
        }
        syncHud()
    }

    fun requestStance(target: PlayerStance) {
        when (target) {
            PlayerStance.STANDING -> if (canOccupyHeight(1.75f)) stance = PlayerStance.STANDING
            PlayerStance.CROUCHING -> if (canOccupyHeight(1.28f)) {
                stance = PlayerStance.CROUCHING
                manualSprintToggle = false
                isSprinting = false
            }
            PlayerStance.LYING -> {
                stance = PlayerStance.LYING
                manualSprintToggle = false
                isSprinting = false
            }
        }
        syncHud()
    }

    fun toggleWallClimb() {
        isWallClimbEnabled = !isWallClimbEnabled
        _hudState.value = _hudState.value.copy(isWallClimbEnabled = isWallClimbEnabled)
        if (isWallClimbEnabled) {
            showBanner("Wall Climb Ready — approach a wall or ladder to climb!")
        }
    }

    fun triggerEmote() {
        emoteAnim = 1.0f
        emoteCounter = (emoteCounter + 1) % 2
        _hudState.value = _hudState.value.copy(isEmoting = true)
    }

    private var manualSprintToggle = false
    private var autoSprintLocked = false

    fun toggleSprint() {
        manualSprintToggle = !manualSprintToggle
        isSprinting = manualSprintToggle || autoSprintLocked
        if (isSprinting && stance != PlayerStance.STANDING && canOccupyHeight(1.75f)) {
            stance = PlayerStance.STANDING
        }
        _hudState.value = _hudState.value.copy(isSprinting = isSprinting, stance = stance)
    }

    fun setJoystickInput(strafe: Float, forward: Float, isAutoSprintLocked: Boolean) {
        inputStrafe = strafe.coerceIn(-1f, 1f)
        inputForward = forward.coerceIn(-1f, 1f)
        autoSprintLocked = isAutoSprintLocked
        val nextSprint = (manualSprintToggle || autoSprintLocked) && stance == PlayerStance.STANDING
        if (nextSprint != isSprinting) {
            isSprinting = nextSprint
            _hudState.value = _hudState.value.copy(isSprinting = isSprinting)
        }
    }

    fun toggleCameraView() {
        isThirdPerson = !isThirdPerson
        _hudState.value = _hudState.value.copy(isThirdPerson = isThirdPerson)
    }

    fun isWorkbenchNearby(): Boolean {
        val cx = floor(px).toInt()
        val cy = floor(py).toInt()
        val cz = floor(pz).toInt()
        for (dx in -6..6) {
            for (dy in -4..4) {
                for (dz in -6..6) {
                    if (worldManager.getBlock(cx + dx, cy + dy, cz + dz) == BlockType.CRAFTING_TABLE) {
                        return true
                    }
                }
            }
        }
        return false
    }

    fun setModal(modal: ActiveModal) {
        isMiningHeld = false
        if (modal != ActiveModal.CRAFTING) {
            workbenchOpenedDirectly = false
        }
        nearbyWorkbenchCached = isWorkbenchNearby()
        _hudState.value = _hudState.value.copy(
            activeModal = modal,
            hasNearbyWorkbench = _hudState.value.gameMode == GameMode.CREATIVE || workbenchOpenedDirectly || nearbyWorkbenchCached
        )
    }

    fun attackOrTapBreak() {
        swingAnim = 1.0f
        val held = getHeldItem()
        if (held != null && held.category == ItemCategory.RANGED) {
            fireHeldProjectile(held)
            return
        }
        val hitCreature = raycastCreature(maxDist = 4.8f)
        if (hitCreature != null) {
            damageCreature(hitCreature)
            return
        }
        soundEngine.playAttack()
        val hit = targetHit ?: return
        if (_hudState.value.gameMode == GameMode.CREATIVE || hit.blockType.hardness <= 0.4f) {
            breakBlockAt(hit.blockX, hit.blockY, hit.blockZ, hit.blockType)
        } else {
            // Single tap delivers an immediate mining hit
            processMining(0.28f)
        }
    }

    private fun processMining(dt: Float) {
        if (swingAnim <= 0.05f) swingAnim = 1.0f
        val hit = targetHit ?: run { miningDamage = 0f; return }
        if (hit.blockType == BlockType.BEDROCK) return
        if (_hudState.value.gameMode == GameMode.ZOMBIES && isProtectedArenaBlock(hit.blockX, hit.blockY, hit.blockZ)) {
            miningDamage = 0f
            return
        }
        if (_hudState.value.gameMode == GameMode.CREATIVE) {
            breakBlockAt(hit.blockX, hit.blockY, hit.blockZ, hit.blockType)
            miningDamage = 0f
            return
        }
        val coords = Triple(hit.blockX, hit.blockY, hit.blockZ)
        if (coords != lastTargetCoords) {
            lastTargetCoords = coords
            miningDamage = 0f
        }
        val held = getHeldItem()
        val hasteMult = if (heroLoadout.power == HeroPower.MINER_HASTE) 1.45f else 1f
        val power = (held?.miningPower ?: 1f) * hasteMult
        miningDamage += (power * dt) / hit.blockType.hardness.coerceAtLeast(0.2f)
        if (miningDamage >= 1f) {
            miningDamage = 0f
            breakBlockAt(hit.blockX, hit.blockY, hit.blockZ, hit.blockType)
        }
    }

    private fun breakBlockAt(bx: Int, by: Int, bz: Int, type: BlockType) {
        if (_hudState.value.gameMode == GameMode.ZOMBIES && isProtectedArenaBlock(bx, by, bz)) return
        worldManager.setBlock(bx, by, bz, BlockType.AIR)
        onBlockChanged(bx, by, bz, BlockType.AIR.id)
        soundEngine.playBlockBreak()
        if (_hudState.value.gameMode != GameMode.CREATIVE) {
            val dropItem = ItemRegistry.dropForBlock(type) ?: return
            drops.add(
                DroppedItemEntity(
                    id = nextEntityId++,
                    item = dropItem,
                    count = 1,
                    x = bx + 0.5f,
                    y = by + 0.4f,
                    z = bz + 0.5f
                )
            )
        }
    }

    fun placeOrInteract() {
        swingAnim = 0.85f
        val hit = targetHit
        if (hit != null) {
            when (hit.blockType) {
                BlockType.CRAFTING_TABLE -> {
                    workbenchOpenedDirectly = true
                    setModal(ActiveModal.CRAFTING)
                    showBanner("Crafting Table Active — 3×3 Recipes Unlocked!")
                    return
                }
                BlockType.FURNACE -> {
                    setModal(ActiveModal.FURNACE)
                    return
                }
                BlockType.CHEST -> {
                    handleChestInteract(hit.blockX, hit.blockY, hit.blockZ)
                    return
                }
                BlockType.LOCKED_DOOR -> {
                    handleLockedDoorInteract(hit.blockX, hit.blockY, hit.blockZ)
                    return
                }
                BlockType.BOSS_ALTAR -> {
                    handleBossAltarInteract()
                    return
                }
                else -> {}
            }
        }

        val held = getHeldItem() ?: return
        if (held.category == ItemCategory.FOOD) {
            consumeHeldFood(held)
            return
        }
        if (held.category == ItemCategory.ARMOR) {
            equipArmor(held)
            return
        }
        if (held.category == ItemCategory.RANGED || held.id == ItemRegistry.TRIDENT_DEEP.id) {
            fireHeldProjectile(held)
            return
        }
        if (held.category == ItemCategory.KEY) {
            useDungeonKey(held)
            return
        }
        if (held.id == ItemRegistry.AETHER_CRYSTAL.id) {
            val hud = _hudState.value
            val healed = (hud.health + 6f).coerceAtMost(hud.maxHealth)
            vitalityBuffTimer = max(vitalityBuffTimer, 10f)
            useAnim = 0.9f
            _hudState.value = hud.copy(health = healed, vitalityBuffSec = vitalityBuffTimer)
            if (hud.gameMode == GameMode.SURVIVAL) {
                consumeFromSlot(hud.selectedSlot, 1)
            }
            soundEngine.playSuccess()
            showBanner("Aether Crystal Surge! +6 HP & Swiftness")
            return
        }
        if (held.id == ItemRegistry.BONE.id) {
            val nearbyPassive = creatures
                .filter { it.kind.disposition == CreatureDisposition.PASSIVE }
                .minByOrNull { c ->
                    val dx = c.x - px
                    val dz = c.z - pz
                    dx * dx + dz * dz
                }
            val hud = _hudState.value
            if (nearbyPassive != null) {
                val dx = nearbyPassive.x - px
                val dz = nearbyPassive.z - pz
                if (dx * dx + dz * dz <= 30f) {
                    val gift = if (nearbyPassive.kind == CreatureKind.SHEEP) ItemRegistry.WOOL else ItemRegistry.APPLE
                    addItemToInventory(gift, 1)
                    _hudState.value = hud.copy(health = (hud.health + 2f).coerceAtMost(hud.maxHealth))
                    if (hud.gameMode == GameMode.SURVIVAL) consumeFromSlot(hud.selectedSlot, 1)
                    useAnim = 0.85f
                    soundEngine.playSuccess()
                    showBanner("Befriended ${nearbyPassive.kind.displayName}! +2 HP & ${gift.displayName}")
                    return
                }
            }
            _hudState.value = hud.copy(health = (hud.health + 1f).coerceAtMost(hud.maxHealth))
            if (hud.gameMode == GameMode.SURVIVAL) consumeFromSlot(hud.selectedSlot, 1)
            useAnim = 0.7f
            soundEngine.playSuccess()
            showBanner("Ancient Bone Rallied! +1 HP")
            return
        }
        if (held.id == ItemRegistry.COAL.id) {
            showBanner("Coal Fuel ready — tap a Smelter Furnace to smelt ores!")
            return
        }

        val placeBlock = held.placeBlock ?: return
        val target = hit ?: return
        if (target.placeY !in 1 until Chunk.CHUNK_HEIGHT) return
        // Don't place inside player body
        if (abs(target.placeX + 0.5f - px) < 0.72f &&
            abs(target.placeZ + 0.5f - pz) < 0.72f &&
            target.placeY >= floor(py).toInt() &&
            target.placeY <= floor(py + 1.7f).toInt()
        ) {
            return
        }

        worldManager.setBlock(target.placeX, target.placeY, target.placeZ, placeBlock)
        onBlockChanged(target.placeX, target.placeY, target.placeZ, placeBlock.id)
        if (placeBlock == BlockType.CRAFTING_TABLE) {
            nearbyWorkbenchCached = true
            showBanner("Crafting Table placed — 3×3 Recipes Unlocked!")
        }
        useAnim = 0.85f
        soundEngine.playBlockPlace()

        if (_hudState.value.gameMode != GameMode.CREATIVE) {
            consumeFromSlot(_hudState.value.selectedSlot, 1)
        }
    }

    private fun useDungeonKey(key: GameItem) {
        val dungeon = DungeonType.entries.firstOrNull { it.specialKeyId == key.id } ?: return
        // First scan nearby blocks (within 8 blocks) for a LOCKED_DOOR matching this dungeon
        val cx = floor(px).toInt()
        val cy = floor(py).toInt()
        val cz = floor(pz).toInt()
        val nearDungeon = findNearestDungeon(px, pz)
        if (nearDungeon == dungeon) {
            for (dx in -8..8) {
                for (dy in -4..4) {
                    for (dz in -8..8) {
                        if (worldManager.getBlock(cx + dx, cy + dy, cz + dz) == BlockType.LOCKED_DOOR) {
                            handleLockedDoorInteract(cx + dx, cy + dy, cz + dz)
                            return
                        }
                    }
                }
            }
        }
        // Otherwise act as a Vault Compass pointing toward that dungeon
        val dx = dungeon.centerX + 0.5f - px
        val dz = dungeon.centerZ + 0.5f - pz
        val dist = sqrt(dx * dx + dz * dz).toInt()
        val bearing = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).let { deg ->
            val norm = ((deg % 360.0) + 360.0) % 360.0
            when {
                norm < 22.5 || norm >= 337.5 -> "South"
                norm < 67.5 -> "South-East"
                norm < 112.5 -> "East"
                norm < 157.5 -> "North-East"
                norm < 202.5 -> "North"
                norm < 247.5 -> "North-West"
                norm < 292.5 -> "West"
                else -> "South-West"
            }
        }
        useAnim = 0.65f
        soundEngine.playSuccess()
        showBanner("${key.displayName}: ${dungeon.displayName} is ${dist}m $bearing")
    }

    private fun handleChestInteract(bx: Int, by: Int, bz: Int) {
        val d = findNearestDungeon(bx.toFloat(), bz.toFloat())
        val chestKey = "${bx}_${by}_${bz}"
        if (d != null && lootedDungeonChests.add(chestKey)) {
            val bonusKey = when (d) {
                DungeonType.ANCIENT_TEMPLE -> ItemRegistry.KEY_TEMPLE
                DungeonType.JUNGLE_DUNGEON -> ItemRegistry.KEY_JUNGLE
                DungeonType.FROZEN_DUNGEON -> ItemRegistry.KEY_FROZEN
                DungeonType.OCEAN_DUNGEON -> ItemRegistry.KEY_OCEAN
                DungeonType.VOLCANIC_DUNGEON -> ItemRegistry.KEY_VOLCANIC
                DungeonType.NECROMANCER_CASTLE -> ItemRegistry.KEY_NECROMANCER
                DungeonType.ENDLESS_ABYSS -> ItemRegistry.KEY_ABYSS
            }
            addItemToInventory(bonusKey, 1)
            addItemToInventory(ItemRegistry.GOLDEN_APPLE, 1)
            addItemToInventory(ItemRegistry.DIAMOND, 2)
            showBanner("Secret Vault Looted! Found ${bonusKey.displayName} + Diamonds!")
            soundEngine.playSuccess()
        }
        setModal(ActiveModal.CHEST)
    }

    private fun handleLockedDoorInteract(bx: Int, by: Int, bz: Int) {
        val d = findNearestDungeon(bx.toFloat(), bz.toFloat()) ?: return
        val hasKey = _hudState.value.gameMode == GameMode.CREATIVE ||
            CraftingSystem.countItem(_hudState.value.inventory, d.specialKeyId) > 0
        if (hasKey) {
            if (_hudState.value.gameMode == GameMode.SURVIVAL) {
                removeItems(d.specialKeyId, 1)
            }
            for (y in (d.depthY + 1)..(d.depthY + 3)) {
                worldManager.setBlock(bx, y, bz, BlockType.AIR)
            }
            showBanner("${d.displayName} Sealed Gate Unlocked!")
            soundEngine.playSuccess()
        } else {
            showBanner("Locked! Requires ${d.displayName} Key or Rune Trigger.")
        }
    }

    private fun handleBossAltarInteract() {
        val d = findNearestDungeon(px, pz) ?: return
        val existingBoss = creatures.firstOrNull { it.kind.dungeonType == d }
        if (existingBoss != null) {
            showBanner("${d.bossName} is already awakened!")
            return
        }
        val defeatedCount = _hudState.value.defeatedBossIds.size
        if (_hudState.value.gameMode == GameMode.SURVIVAL && defeatedCount < d.requiredPreviousBosses()) {
            showBanner("Sealed Altar! Defeat ${d.requiredPreviousBosses()} bosses first (You have $defeatedCount).")
            return
        }

        val bossKind = CreatureKind.entries.first { it.dungeonType == d }
        val boss = CreatureEntity(
            id = nextEntityId++,
            kind = bossKind,
            x = d.centerX.toFloat() + 0.5f,
            y = (d.depthY + 2).toFloat(),
            z = (d.centerZ + 4).toFloat(),
            hp = bossKind.maxHp
        )
        creatures.add(boss)
        soundEngine.playBossRoar()
        showBanner("${bossKind.displayName} — ${d.bossTitle} Awakens!")
    }

    fun teleportToDungeon(dungeon: DungeonType) {
        val surfaceY = worldManager.getSurfaceY(dungeon.centerX, dungeon.centerZ - 12).toFloat()
        px = dungeon.centerX + 0.5f
        py = surfaceY + 0.5f
        pz = (dungeon.centerZ - 12) + 0.5f
        vx = 0f; vy = 0f; vz = 0f
        fallPeakY = py
        worldManager.updateActiveChunks(px, pz)
        setModal(ActiveModal.NONE)
        showBanner("Arrived at ${dungeon.displayName} Entrance!")
    }

    private fun consumeHeldFood(food: GameItem) {
        val hud = _hudState.value
        val newHunger = (hud.hunger + food.hungerRestore).coerceAtMost(hud.maxHunger)
        val newHealth = (hud.health + food.healthRestore).coerceAtMost(hud.maxHealth)
        if (food.id == ItemRegistry.GOLDEN_APPLE.id) {
            vitalityBuffTimer = max(vitalityBuffTimer, 15f)
        }
        useAnim = 1.0f
        _hudState.value = hud.copy(
            health = newHealth,
            hunger = newHunger,
            vitalityBuffSec = vitalityBuffTimer
        )
        if (hud.gameMode == GameMode.SURVIVAL) {
            consumeFromSlot(hud.selectedSlot, 1)
        }
        soundEngine.playSuccess()
        val msg = if (food.id == ItemRegistry.GOLDEN_APPLE.id) {
            "Sunforged Vitality Surge! Speed, Regen & Armor Boost"
        } else {
            "Consumed ${food.displayName}"
        }
        showBanner(msg)
    }

    fun equipArmor(armor: GameItem) {
        heroLoadout = heroLoadout.copy(equippedArmorId = armor.id)
        _hudState.value = _hudState.value.copy(
            equippedArmor = armor,
            armorDefense = armor.defenseBonus,
            heroLoadout = heroLoadout
        )
        soundEngine.playSuccess()
        val effectNote = if (armor.specialEffect.isNotEmpty()) " (${armor.specialEffect})" else ""
        showBanner("Equipped ${armor.displayName}$effectNote")
    }

    fun updateLoadout(newLoadout: HeroLoadoutConfig) {
        val armorChanged = newLoadout.equippedArmorId != heroLoadout.equippedArmorId
        heroLoadout = newLoadout
        val newMaxHp = if (newLoadout.power == HeroPower.IRON_VITALITY) 26f else 20f
        val cur = _hudState.value
        val nextArmor = if (armorChanged) newLoadout.equippedArmor else cur.equippedArmor
        _hudState.value = cur.copy(
            maxHealth = newMaxHp,
            health = cur.health.coerceAtMost(newMaxHp),
            equippedArmor = nextArmor,
            armorDefense = nextArmor?.defenseBonus ?: 0f,
            heroLoadout = heroLoadout,
            skillCooldownMaxSec = heroLoadout.skill.cooldownSec
        )
        syncHud()
    }

    fun triggerActiveSkill(): Boolean {
        val hud = _hudState.value
        if (hud.isDead || hud.activeModal != ActiveModal.NONE) return false
        if (skillCooldownTimer > 0f) {
            showBanner("${heroLoadout.skill.displayName} recharging (${skillCooldownTimer.toInt() + 1}s)")
            return false
        }
        val skill = heroLoadout.skill
        skillCooldownTimer = skill.cooldownSec
        swingAnim = 1.0f
        useAnim = 1.0f
        when (skill) {
            HeroSkill.KNIGHT_SLASH -> {
                val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
                val fwdX = -sin(yawRad)
                val fwdZ = cos(yawRad)
                vx += fwdX * 5.5f
                vz += fwdZ * 5.5f
                val target = creatures
                    .filter { it.kind.disposition != CreatureDisposition.PASSIVE }
                    .mapNotNull { c ->
                        val dx = c.x - px
                        val dz = c.z - pz
                        val dist = sqrt(dx * dx + dz * dz)
                        if (dist <= 5.4f && dist > 0.05f) {
                            val dot = (dx * fwdX + dz * fwdZ) / dist
                            if (dot >= 0.35f) c to dist else null
                        } else null
                    }
                    .minByOrNull { it.second }?.first
                if (target != null) {
                    damageCreature(target, customDamage = 12f, customItemId = "skill_knight_slash")
                    soundEngine.playSuccess()
                } else {
                    soundEngine.playAttack()
                }
                showBanner("${skill.displayName}!")
            }
            HeroSkill.WHIRLWIND_CLEAVE -> {
                var hits = 0
                for (c in creatures.toList()) {
                    if (c.kind.disposition == CreatureDisposition.PASSIVE) continue
                    val dx = c.x - px
                    val dz = c.z - pz
                    if (dx * dx + dz * dz <= 4.2f * 4.2f) {
                        damageCreature(c, customDamage = 18f, customItemId = "skill_whirlwind")
                        hits++
                    }
                }
                soundEngine.playAttack()
                showBanner(if (hits > 0) "Whirlwind Cleave struck $hits foes!" else "Whirlwind Cleave!")
            }
            HeroSkill.SHADOW_DASH -> {
                val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
                val fwdX = -sin(yawRad)
                val fwdZ = cos(yawRad)
                vx = fwdX * 14f
                vz = fwdZ * 14f
                dashBuffTimer = 4f
                vitalityBuffTimer = max(vitalityBuffTimer, 4f)
                soundEngine.playJump()
                showBanner("Phantom Dash! +Swiftness & Ward")
            }
            HeroSkill.ARCANE_NOVA -> {
                var hits = 0
                for (c in creatures.toList()) {
                    if (c.kind.disposition == CreatureDisposition.PASSIVE) continue
                    val dx = c.x - px
                    val dz = c.z - pz
                    if (dx * dx + dz * dz <= 5.5f * 5.5f) {
                        damageCreature(c, customDamage = 22f, customItemId = "skill_arcane_nova")
                        c.chillTimer = max(c.chillTimer, 4.0f)
                        hits++
                    }
                }
                soundEngine.playBossRoar()
                showBanner(if (hits > 0) "Arcane Shockwave blasted & chilled $hits foes!" else "Arcane Shockwave!")
            }
            HeroSkill.HEALING_AURA -> {
                val healed = (hud.health + 8f).coerceAtMost(hud.maxHealth)
                vitalityBuffTimer = max(vitalityBuffTimer, 6f)
                _hudState.value = hud.copy(health = healed, vitalityBuffSec = vitalityBuffTimer)
                soundEngine.playSuccess()
                showBanner("Vitality Mend! +8 HP & 6s Surge")
            }
        }
        syncHud()
        return true
    }

    fun craftRecipe(recipe: CraftingRecipe): Boolean {
        val hud = _hudState.value
        if (hud.gameMode == GameMode.SURVIVAL && recipe.requiresWorkbench && !isWorkbenchNearby() && !workbenchOpenedDirectly) {
            showBanner("Place & use a Crafting Table for 3×3 recipes!")
            return false
        }
        if (hud.gameMode == GameMode.SURVIVAL && !CraftingSystem.canCraft(recipe, hud.inventory)) {
            return false
        }
        if (hud.gameMode == GameMode.SURVIVAL) {
            recipe.ingredients.forEach { removeItems(it.item.id, it.count) }
        }
        addItemToInventory(recipe.output, recipe.outputCount)
        soundEngine.playSuccess()
        showBanner("Crafted ${recipe.outputCount}x ${recipe.output.displayName}")
        return true
    }

    fun smeltItem(recipe: SmeltingRecipe): Boolean {
        val hud = _hudState.value
        val hasFuel = hud.gameMode == GameMode.CREATIVE ||
            CraftingSystem.countItem(hud.inventory, ItemRegistry.COAL.id) >= 1 ||
            CraftingSystem.countItem(hud.inventory, ItemRegistry.PLANKS.id) >= 2
        val hasInput = hud.gameMode == GameMode.CREATIVE ||
            CraftingSystem.countItem(hud.inventory, recipe.input.id) >= 1
        if (!hasFuel || !hasInput) return false

        if (hud.gameMode == GameMode.SURVIVAL) {
            removeItems(recipe.input.id, 1)
            if (CraftingSystem.countItem(hud.inventory, ItemRegistry.COAL.id) >= 1) {
                removeItems(ItemRegistry.COAL.id, 1)
            } else {
                removeItems(ItemRegistry.PLANKS.id, 2)
            }
        }
        addItemToInventory(recipe.output, recipe.outputCount)
        soundEngine.playSuccess()
        showBanner("Smelted ${recipe.output.displayName}!")
        return true
    }

    fun moveInventorySlot(fromIndex: Int, toIndex: Int) {
        val list = _hudState.value.inventory.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val a = list[fromIndex]
        val b = list[toIndex]
        if (a != null && b != null && a.item.id == b.item.id && a.item.maxStack > 1) {
            val total = a.count + b.count
            val capped = min(total, a.item.maxStack)
            list[toIndex] = InventorySlot(a.item, capped)
            list[fromIndex] = if (total > capped) InventorySlot(a.item, total - capped) else null
        } else {
            list[fromIndex] = b
            list[toIndex] = a
        }
        _hudState.value = _hudState.value.copy(inventory = list, hotbar = list.take(9))
    }

    fun transferToChest(invIndex: Int) {
        val inv = _hudState.value.inventory.toMutableList()
        val chest = _hudState.value.chestSlots.toMutableList()
        val slot = inv.getOrNull(invIndex) ?: return
        val emptyIdx = chest.indexOfFirst { it == null }
        if (emptyIdx >= 0) {
            chest[emptyIdx] = slot
            inv[invIndex] = null
            _hudState.value = _hudState.value.copy(inventory = inv, hotbar = inv.take(9), chestSlots = chest)
        }
    }

    fun transferFromChest(chestIndex: Int) {
        val chest = _hudState.value.chestSlots.toMutableList()
        val slot = chest.getOrNull(chestIndex) ?: return
        if (addItemToInventory(slot.item, slot.count)) {
            chest[chestIndex] = null
            _hudState.value = _hudState.value.copy(chestSlots = chest)
        }
    }

    fun grantCreativeItem(item: GameItem) {
        addItemToInventory(item, item.maxStack.coerceAtMost(16))
        soundEngine.playSuccess()
    }

    private fun isRangedEquipped(): Boolean {
        val cat = getHeldItem()?.category
        return cat == ItemCategory.RANGED
    }

    private fun getHeldItem(): GameItem? {
        val hud = _hudState.value
        return hud.hotbar.getOrNull(hud.selectedSlot)?.item
    }

    private fun raycastCreature(maxDist: Float): CreatureEntity? {
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val dx = -sin(yawRad) * cos(pitchRad)
        val dy = sin(pitchRad)
        val dz = cos(yawRad) * cos(pitchRad)

        var best: CreatureEntity? = null
        var bestDist = maxDist
        for (c in creatures) {
            val rx = c.x - px
            val ry = (c.y + c.kind.scale * 0.9f) - (py + 1.5f)
            val rz = c.z - pz
            val dist = sqrt(rx * rx + ry * ry + rz * rz)
            if (dist <= bestDist && dist > 0.1f) {
                val dot = (rx * dx + ry * dy + rz * dz) / dist
                if (dot > 0.86f) {
                    best = c
                    bestDist = dist
                }
            }
        }
        return best
    }

    fun fireHeldProjectile(item: GameItem): Boolean {
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val dx = -sin(yawRad) * cos(pitchRad)
        val dy = sin(pitchRad)
        val dz = cos(yawRad) * cos(pitchRad)
        val speed = when (item.id) {
            ItemRegistry.SHADOW_STAFF.id -> 24f
            ItemRegistry.TRIDENT_DEEP.id -> 21f
            else -> 22f
        }
        val gravity = when (item.id) {
            ItemRegistry.SHADOW_STAFF.id -> 0.5f
            ItemRegistry.TRIDENT_DEEP.id -> 3.4f
            else -> 5.5f
        }
        val splash = if (item.id == ItemRegistry.SHADOW_STAFF.id) 2.6f else 0f
        val dmg = if (item.id == ItemRegistry.TRIDENT_DEEP.id) item.attackDamage * 0.9f else item.attackDamage
        projectiles.add(
            ProjectileEntity(
                id = nextEntityId++,
                itemId = item.id,
                x = px + dx * 0.7f,
                y = py + currentEyeHeight - 0.12f + dy * 0.7f,
                z = pz + dz * 0.7f,
                vx = dx * speed,
                vy = dy * speed + if (gravity > 2f) 1.2f else 0f,
                vz = dz * speed,
                damage = dmg,
                colorHex = item.tintHex,
                gravity = gravity,
                splashRadius = splash,
                appliesChill = (item.id == ItemRegistry.TRIDENT_DEEP.id),
                appliesBurn = (item.id == ItemRegistry.NATURE_BOW.id || item.id == ItemRegistry.SHADOW_STAFF.id)
            )
        )
        swingAnim = 1.0f
        useAnim = 0.85f
        soundEngine.playAttack()
        return true
    }

    private fun stepProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.age += dt
            if (p.age >= p.maxAge) {
                projectiles.remove(p)
                continue
            }
            p.vy -= p.gravity * dt
            val nx = p.x + p.vx * dt
            val ny = p.y + p.vy * dt
            val nz = p.z + p.vz * dt

            var hitCreature: CreatureEntity? = null
            for (c in creatures) {
                val dx = nx - c.x
                val dy = ny - (c.y + c.kind.scale * 0.85f)
                val dz = nz - c.z
                val hitR = c.kind.scale * 0.85f + 0.55f
                if (dx * dx + dy * dy + dz * dz <= hitR * hitR) {
                    hitCreature = c
                    break
                }
            }

            if (hitCreature != null) {
                damageCreature(hitCreature, customDamage = p.damage, customItemId = p.itemId)
                if (p.appliesChill) hitCreature.chillTimer = max(hitCreature.chillTimer, 3.5f)
                if (p.appliesBurn) hitCreature.burnTimer = max(hitCreature.burnTimer, 3.5f)
                if (p.splashRadius > 0f) {
                    applyProjectileSplash(nx, ny, nz, p, excludeId = hitCreature.id)
                }
                projectiles.remove(p)
                continue
            }

            val hitBlock = worldManager.getBlock(floor(nx).toInt(), floor(ny).toInt(), floor(nz).toInt())
            if (hitBlock.isSolid) {
                if (p.splashRadius > 0f) {
                    applyProjectileSplash(nx, ny, nz, p, excludeId = -1)
                }
                soundEngine.playHit()
                projectiles.remove(p)
                continue
            }

            p.x = nx
            p.y = ny
            p.z = nz
        }
    }

    private fun applyProjectileSplash(sx: Float, sy: Float, sz: Float, p: ProjectileEntity, excludeId: Int) {
        val rSq = p.splashRadius * p.splashRadius
        for (c in creatures.toList()) {
            if (c.id == excludeId) continue
            val dx = c.x - sx
            val dy = (c.y + c.kind.scale * 0.7f) - sy
            val dz = c.z - sz
            if (dx * dx + dy * dy + dz * dz <= rSq) {
                damageCreature(c, customDamage = p.damage * 0.55f, customItemId = p.itemId)
                if (p.appliesBurn) c.burnTimer = max(c.burnTimer, 3.0f)
            }
        }
    }

    private fun damageCreature(c: CreatureEntity, customDamage: Float? = null, customItemId: String? = null) {
        val held = getHeldItem()
        val itemId = customItemId ?: held?.id
        var dmg = customDamage ?: (held?.attackDamage ?: 2.5f)
        val armorId = _hudState.value.equippedArmor?.id
        if (armorId == ItemRegistry.VOID_ARMOR.id) {
            dmg *= 1.15f
        }
        if (heroLoadout.power == HeroPower.TITAN_MIGHT) {
            dmg *= 1.25f
        }
        if (itemId == ItemRegistry.TRIDENT_DEEP.id &&
            (inWater || c.kind == CreatureKind.BOSS_KRAKEN || c.kind == CreatureKind.DROWNED_WARRIOR)
        ) {
            dmg *= 1.45f
        }
        // Boss weaknesses & shatter
        if (c.kind.disposition == CreatureDisposition.BOSS) {
            if (itemId == ItemRegistry.VOID_SWORD.id) {
                dmg *= if (c.isEnraged) 1.5f else 1.35f
            } else if (itemId == ItemRegistry.CRYSTAL_SWORD.id) {
                dmg *= 1.35f
            } else if (c.kind == CreatureKind.BOSS_INFERNO_DRAGON && itemId == ItemRegistry.ICE_BLADE.id) {
                dmg *= 1.5f
            } else if (c.kind == CreatureKind.BOSS_FROST_KING && itemId == ItemRegistry.FIRE_SWORD.id) {
                dmg *= 1.5f
            }
        }

        // Weapon elemental status effects
        if (itemId == ItemRegistry.ICE_BLADE.id) {
            c.chillTimer = max(c.chillTimer, 4.5f)
        }
        if (itemId == ItemRegistry.FIRE_SWORD.id) {
            c.burnTimer = max(c.burnTimer, 4.0f)
        }

        c.hp -= dmg
        c.hitFlash = 0.25f
        val pushX = c.x - px
        val pushZ = c.z - pz
        val len = max(0.1f, sqrt(pushX * pushX + pushZ * pushZ))
        c.vx = (pushX / len) * 4.5f
        c.vz = (pushZ / len) * 4.5f
        c.vy = 2.8f
        soundEngine.playHit()

        // Dark Armor lifesteal
        if (armorId == ItemRegistry.DARK_ARMOR.id && _hudState.value.gameMode != GameMode.CREATIVE) {
            val hud = _hudState.value
            val heal = (dmg * 0.20f).coerceIn(0.5f, 4f)
            _hudState.value = hud.copy(health = (hud.health + heal).coerceAtMost(hud.maxHealth))
        }

        // Melee weapon cleave arcs (Fire Sword Magma Cleave, Crystal Sword Arcane Cleave)
        if (customDamage == null && (itemId == ItemRegistry.FIRE_SWORD.id || itemId == ItemRegistry.CRYSTAL_SWORD.id)) {
            val cleaveR = if (itemId == ItemRegistry.CRYSTAL_SWORD.id) 3.0f else 2.5f
            val cleaveFrac = if (itemId == ItemRegistry.CRYSTAL_SWORD.id) 0.50f else 0.45f
            for (other in creatures.toList()) {
                if (other.id == c.id) continue
                val ox = other.x - c.x
                val oz = other.z - c.z
                if (ox * ox + oz * oz <= cleaveR * cleaveR) {
                    damageCreature(other, customDamage = dmg * cleaveFrac, customItemId = itemId)
                }
            }
        }

        if (c.hp <= 0f) {
            creatures.remove(c)
            handleCreatureDefeated(c)
        }
    }

    private fun handleCreatureDefeated(c: CreatureEntity) {
        pushEvent("Slain ${c.kind.displayName}")
        val isZombieMode = _hudState.value.gameMode == GameMode.ZOMBIES
        if (isZombieMode && c.kind.disposition != CreatureDisposition.PASSIVE) {
            zombieKills++
        }
        when (c.kind) {
            CreatureKind.COW, CreatureKind.PIG -> addItemOrDrop(c, ItemRegistry.RAW_MEAT, 2)
            CreatureKind.SHEEP -> addItemOrDrop(c, ItemRegistry.WOOL, 2)
            CreatureKind.CHICKEN -> addItemOrDrop(c, ItemRegistry.RAW_MEAT, 1)
            CreatureKind.ZOMBIE, CreatureKind.ZOMBIE_RUNNER -> {
                addItemOrDrop(c, if (isZombieMode) ItemRegistry.COOKED_STEAK else ItemRegistry.BONE, 1)
            }
            CreatureKind.ZOMBIE_BRUTE -> {
                addItemOrDrop(c, ItemRegistry.GOLDEN_APPLE, 1)
            }
            CreatureKind.SKELETON, CreatureKind.SPIDER -> addItemOrDrop(c, ItemRegistry.BONE, 1)
            CreatureKind.MAGMA_IMP -> addItemOrDrop(c, ItemRegistry.GOLD_INGOT, 1)
            CreatureKind.FROST_WRAITH -> addItemOrDrop(c, ItemRegistry.DIAMOND, 1)
            CreatureKind.DROWNED_WARRIOR -> addItemOrDrop(c, ItemRegistry.PRISMARINE_BRICK, 2)
            CreatureKind.BOSS_ZOMBIE_BUTCHER -> {
                addItemToInventory(ItemRegistry.DIAMOND_SWORD, 1)
                addItemToInventory(ItemRegistry.GOLDEN_APPLE, 1)
                soundEngine.playSuccess()
                showBanner("ZOMBIE BOSS SLAIN! Zombie Butcher defeated! Earned Diamond Sword!")
            }
            CreatureKind.BOSS_PLAGUE_TYRANT -> {
                addItemToInventory(ItemRegistry.FIRE_SWORD, 1)
                addItemToInventory(ItemRegistry.GOLDEN_APPLE, 2)
                soundEngine.playSuccess()
                showBanner("APEX ZOMBIE BOSS SLAIN! Plague Overlord defeated! Earned Fire Sword!")
            }
            CreatureKind.BOSS_ANCIENT_GUARDIAN -> grantBossVictory(c.kind, ItemRegistry.GUARDIAN_ARMOR)
            CreatureKind.BOSS_INFERNO_DRAGON -> grantBossVictory(c.kind, ItemRegistry.FIRE_SWORD, ItemRegistry.FLAME_ARMOR)
            CreatureKind.BOSS_FROST_KING -> grantBossVictory(c.kind, ItemRegistry.ICE_BLADE, ItemRegistry.FROZEN_CROWN)
            CreatureKind.BOSS_NECROMANCER_LORD -> grantBossVictory(c.kind, ItemRegistry.SHADOW_STAFF, ItemRegistry.DARK_ARMOR)
            CreatureKind.BOSS_KRAKEN -> grantBossVictory(c.kind, ItemRegistry.TRIDENT_DEEP, ItemRegistry.OCEAN_ARMOR)
            CreatureKind.BOSS_JUNGLE_TITAN -> grantBossVictory(c.kind, ItemRegistry.NATURE_BOW, ItemRegistry.JUNGLE_ARMOR)
            CreatureKind.BOSS_VOID_OVERLORD -> grantBossVictory(c.kind, ItemRegistry.VOID_SWORD, ItemRegistry.VOID_ARMOR)
        }
    }

    private fun grantBossVictory(boss: CreatureKind, vararg rewards: GameItem) {
        val dungeonId = boss.dungeonType?.id ?: return
        val updated = _hudState.value.defeatedBossIds + dungeonId
        _hudState.value = _hudState.value.copy(defeatedBossIds = updated)
        rewards.forEach { addItemToInventory(it, 1) }
        soundEngine.playSuccess()
        showBanner("VICTORY! ${boss.displayName} defeated! Earned ${rewards.joinToString(" & ") { it.displayName }}!")
    }

    private fun addItemOrDrop(c: CreatureEntity, item: GameItem, count: Int) {
        drops.add(DroppedItemEntity(nextEntityId++, item, count, c.x, c.y + 0.4f, c.z))
    }

    private fun isProtectedArenaBlock(bx: Int, by: Int, bz: Int): Boolean {
        return abs(bx) >= ZOMBIE_ARENA_RADIUS || abs(bz) >= ZOMBIE_ARENA_RADIUS || by < ZOMBIE_ARENA_FLOOR_Y
    }

    private fun buildZombieArena() {
        val r = ZOMBIE_ARENA_RADIUS
        val floorY = ZOMBIE_ARENA_FLOOR_Y
        val hasBorderWall = worldManager.getBlock(r, floorY, 0) == BlockType.OBSIDIAN &&
            worldManager.getBlock(-r, floorY, 0) == BlockType.OBSIDIAN
        if (hasBorderWall) return

        val hasCustomInterior = (-1..1).any { cx ->
            (-1..1).any { cz ->
                worldManager.chunks[com.example.world.ChunkCoord(cx, cz)]?.isModified == true
            }
        }
        if (hasCustomInterior) {
            for (x in -r..r) {
                for (z in -r..r) {
                    if (abs(x) != r && abs(z) != r) continue
                    val surf = max(floorY, worldManager.getSurfaceY(x, z))
                    worldManager.setBlock(x, surf - 2, z, BlockType.BEDROCK, markModified = false)
                    worldManager.setBlock(x, surf - 1, z, BlockType.OBSIDIAN, markModified = false)
                    for (wy in surf..(surf + 3)) {
                        val wallBlk = if (wy == surf) BlockType.OBSIDIAN else BlockType.DARK_BRICK
                        worldManager.setBlock(x, wy, z, wallBlk, markModified = false)
                    }
                    if ((abs(x) == r && abs(z) == r) || (abs(x) % 8 == 0 && abs(z) == r) || (abs(z) % 8 == 0 && abs(x) == r)) {
                        worldManager.setBlock(x, surf + 4, z, BlockType.TORCH_BLOCK, markModified = false)
                    }
                }
            }
            return
        }

        for (x in -r..r) {
            for (z in -r..r) {
                val isBorder = abs(x) == r || abs(z) == r
                val isCorner = abs(x) == r && abs(z) == r
                val isCenterRing = abs(x) <= 2 && abs(z) <= 2
                val floorBlock = when {
                    isBorder -> BlockType.OBSIDIAN
                    isCenterRing -> BlockType.MOSSY_BRICK
                    ((x + z) and 1) == 0 -> BlockType.DARK_BRICK
                    else -> BlockType.ANCIENT_BRICK
                }
                worldManager.setBlock(x, floorY - 1, z, floorBlock, markModified = false)
                worldManager.setBlock(x, floorY - 2, z, BlockType.BEDROCK, markModified = false)
                for (y in floorY..(floorY + 10)) {
                    worldManager.setBlock(x, y, z, BlockType.AIR, markModified = false)
                }
                if (isBorder) {
                    for (wy in floorY..(floorY + 3)) {
                        val wallBlk = if (wy == floorY) BlockType.OBSIDIAN else BlockType.DARK_BRICK
                        worldManager.setBlock(x, wy, z, wallBlk, markModified = false)
                    }
                    if (isCorner || (abs(x) % 8 == 0 && abs(z) == r) || (abs(z) % 8 == 0 && abs(x) == r)) {
                        worldManager.setBlock(x, floorY + 4, z, BlockType.TORCH_BLOCK, markModified = false)
                    }
                }
            }
        }
        // 4 tactical cover pillars inside the arena
        val pillarCoords = listOf(-7 to -7, 7 to -7, -7 to 7, 7 to 7)
        for ((pxC, pzC) in pillarCoords) {
            worldManager.setBlock(pxC, floorY, pzC, BlockType.OBSIDIAN, markModified = false)
            worldManager.setBlock(pxC, floorY + 1, pzC, BlockType.ANCIENT_BRICK, markModified = false)
            worldManager.setBlock(pxC, floorY + 2, pzC, BlockType.TORCH_BLOCK, markModified = false)
        }
    }

    private fun startNextZombieWave() {
        zombieWave++
        pendingZombieQueue.clear()
        when {
            zombieWave == 1 -> {
                repeat(4) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE) }
                pendingZombieQueue.addLast(CreatureKind.ZOMBIE_RUNNER)
            }
            zombieWave % 4 == 0 -> {
                pendingZombieQueue.addLast(CreatureKind.BOSS_PLAGUE_TYRANT)
                repeat(3 + zombieWave / 2) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE) }
                repeat(2) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE_RUNNER) }
                pendingZombieQueue.addLast(CreatureKind.ZOMBIE_BRUTE)
            }
            zombieWave % 2 == 0 -> {
                pendingZombieQueue.addLast(CreatureKind.BOSS_ZOMBIE_BUTCHER)
                repeat(2 + zombieWave / 2) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE) }
                repeat(2) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE_RUNNER) }
            }
            else -> {
                repeat(3 + zombieWave) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE) }
                repeat(1 + zombieWave / 2) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE_RUNNER) }
                repeat(max(1, zombieWave / 2)) { pendingZombieQueue.addLast(CreatureKind.ZOMBIE_BRUTE) }
            }
        }
        zombiesPendingInWave = pendingZombieQueue.size
        spawnTimer = 1.0f
        val hasBoss = pendingZombieQueue.any { it.disposition == CreatureDisposition.BOSS }
        if (hasBoss) {
            val bossName = pendingZombieQueue.first { it.disposition == CreatureDisposition.BOSS }.displayName
            soundEngine.playBossRoar()
            showBanner("BOSS WAVE $zombieWave: $bossName Enters the Arena!")
        } else {
            showBanner("WAVE $zombieWave: Defeat ${pendingZombieQueue.size} Zombies!")
        }
    }

    private fun spawnArenaZombie(kind: CreatureKind) {
        val ring = ZOMBIE_ARENA_RADIUS - 3.2f
        var sx = 0f
        var sz = 0f
        repeat(8) {
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val candX = (cos(ang) * ring).coerceIn(-arenaBound + 1f, arenaBound - 1f)
            val candZ = (sin(ang) * ring).coerceIn(-arenaBound + 1f, arenaBound - 1f)
            val dx = candX - px
            val dz = candZ - pz
            if (dx * dx + dz * dz >= 30f || it == 7) {
                sx = candX
                sz = candZ
                return@repeat
            }
        }
        val bonusScale = 1f + ((zombieWave - 1).coerceAtLeast(0) * 0.06f)
        val spawnSurfaceY = max(
            ZOMBIE_ARENA_FLOOR_Y.toFloat(),
            worldManager.getSurfaceY(floor(sx).toInt(), floor(sz).toInt()).toFloat()
        )
        creatures.add(
            CreatureEntity(
                id = nextEntityId++,
                kind = kind,
                x = sx,
                y = spawnSurfaceY,
                z = sz,
                hp = kind.maxHp * bonusScale
            )
        )
    }

    private fun stepZombieArenaWaves(dt: Float) {
        val activeHostiles = creatures.count { it.kind.disposition != CreatureDisposition.PASSIVE }
        if (pendingZombieQueue.isNotEmpty()) {
            spawnTimer += dt
            if (spawnTimer >= 1.1f && activeHostiles < 7) {
                spawnTimer = 0f
                val nextKind = pendingZombieQueue.removeFirst()
                zombiesPendingInWave = pendingZombieQueue.size
                spawnArenaZombie(nextKind)
            }
        } else if (activeHostiles == 0) {
            if (waveCooldownTimer <= 0f) {
                waveCooldownTimer = 2.6f
                val hud = _hudState.value
                _hudState.value = hud.copy(
                    health = (hud.health + 3f).coerceAtMost(hud.maxHealth),
                    hunger = (hud.hunger + 4f).coerceAtMost(hud.maxHunger)
                )
                addItemToInventory(ItemRegistry.COOKED_STEAK, 2)
                if (zombieWave % 2 == 0) {
                    addItemToInventory(ItemRegistry.GOLDEN_APPLE, 1)
                }
                soundEngine.playSuccess()
                showBanner("WAVE $zombieWave CLEARED! +3 HP & Rations — Next Wave Incoming!")
            } else {
                waveCooldownTimer -= dt
                if (waveCooldownTimer <= 0f) {
                    waveCooldownTimer = 0f
                    startNextZombieWave()
                }
            }
        }
    }

    private fun stepCreatures(dt: Float) {
        val mode = _hudState.value.gameMode
        if (mode == GameMode.ZOMBIES) {
            stepZombieArenaWaves(dt)
        } else {
            spawnTimer += dt
            if (spawnTimer >= 4.0f && creatures.size < 14) {
                spawnTimer = 0f
                trySpawnNearbyCreature()
            }
        }

        val isCombatMode = mode == GameMode.SURVIVAL || mode == GameMode.ZOMBIES
        val aggroRange = if (mode == GameMode.ZOMBIES) 42f else 18f
        val equippedArmorId = _hudState.value.equippedArmor?.id
        var frostPulse = false
        if (equippedArmorId == ItemRegistry.FROZEN_CROWN.id) {
            frostAuraTimer += dt
            if (frostAuraTimer >= 2.0f) {
                frostAuraTimer = 0f
                frostPulse = true
            }
        } else {
            frostAuraTimer = 0f
        }

        val iter = creatures.iterator()
        while (iter.hasNext()) {
            val c = iter.next()
            c.animPhase += dt * 4.5f
            if (c.hitFlash > 0f) c.hitFlash = (c.hitFlash - dt).coerceAtLeast(0f)
            if (c.chillTimer > 0f) c.chillTimer = (c.chillTimer - dt).coerceAtLeast(0f)
            if (c.burnTimer > 0f) {
                c.burnTimer = (c.burnTimer - dt).coerceAtLeast(0f)
                c.burnTickAccum += dt
                if (c.burnTickAccum >= 0.8f) {
                    c.burnTickAccum = 0f
                    c.hp -= 2.5f
                    c.hitFlash = 0.15f
                    if (c.hp <= 0f) {
                        creatures.remove(c)
                        handleCreatureDefeated(c)
                        continue
                    }
                }
            }
            if (c.attackCooldown > 0f) c.attackCooldown = (c.attackCooldown - dt).coerceAtLeast(0f)
            if (c.specialCooldown > 0f) c.specialCooldown = (c.specialCooldown - dt).coerceAtLeast(0f)

            val dx = px - c.x
            val dz = pz - c.z
            val dist = sqrt(dx * dx + dz * dz)

            // Frozen Crown Frost Nova Aura
            if (frostPulse && c.kind.disposition != CreatureDisposition.PASSIVE && dist <= 5.5f) {
                c.chillTimer = max(c.chillTimer, 2.5f)
                c.hp -= 1.5f
                c.hitFlash = 0.15f
                if (c.hp <= 0f) {
                    creatures.remove(c)
                    handleCreatureDefeated(c)
                    continue
                }
            }

            // Despawn distant non-bosses
            if (mode != GameMode.ZOMBIES && dist > 48f && c.kind.disposition != CreatureDisposition.BOSS) {
                creatures.remove(c)
                continue
            }

            // Boss Multi-Phase Progression & Special Abilities
            if (c.kind.disposition == CreatureDisposition.BOSS) {
                val ratio = c.hp / c.kind.maxHp
                val newPhase = when {
                    ratio < 0.30f -> 3
                    ratio < 0.65f -> 2
                    else -> 1
                }
                if (newPhase > c.bossPhase) {
                    c.bossPhase = newPhase
                    c.isEnraged = (newPhase == 3)
                    soundEngine.playBossRoar()
                    showBanner("${c.kind.displayName} entered Phase $newPhase!")
                }
                if (isCombatMode && dist < 12f && c.specialCooldown <= 0f) {
                    c.specialCooldown = if (c.bossPhase == 3) 4.0f else 6.5f
                    if (dist < 6.5f) {
                        applyPlayerDamage(c.kind.attackDamage * 0.7f, "${c.kind.displayName} Special Attack")
                        vy = 4.5f
                    }
                }
            }

            if (c.kind.disposition != CreatureDisposition.PASSIVE && dist < aggroRange && isCombatMode) {
                val chillMult = if (c.chillTimer > 0f) 0.50f else 1.0f
                val speed = c.kind.moveSpeed * (if (c.isEnraged) 1.3f else 1.0f) * chillMult
                c.yaw = -Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                if (dist > 1.7f) {
                    c.vx = (dx / dist) * speed
                    c.vz = (dz / dist) * speed
                } else {
                    c.vx *= 0.5f; c.vz *= 0.5f
                    if (c.attackCooldown <= 0f) {
                        c.attackCooldown = if (c.kind.disposition == CreatureDisposition.BOSS) 1.3f else 1.6f
                        applyPlayerDamage(c.kind.attackDamage, c.kind.displayName)
                    }
                }
            } else {
                c.wanderTimer -= dt
                if (c.wanderTimer <= 0f) {
                    c.wanderTimer = 2.5f + Random.nextFloat() * 3f
                    val ang = Random.nextFloat() * 2f * PI.toFloat()
                    c.vx = cos(ang) * c.kind.moveSpeed * 0.55f
                    c.vz = sin(ang) * c.kind.moveSpeed * 0.55f
                    c.yaw = -Math.toDegrees(atan2(c.vx.toDouble(), c.vz.toDouble())).toFloat()
                }
            }

            // Simple voxel gravity + step-up
            c.vy -= 18f * dt
            val nx = c.x + c.vx * dt
            val nz = c.z + c.vz * dt
            val groundAtNext = worldManager.getBlock(floor(nx).toInt(), floor(c.y + 0.1f).toInt(), floor(nz).toInt())
            if (groundAtNext.isSolid) {
                val above = worldManager.getBlock(floor(nx).toInt(), floor(c.y + 1.1f).toInt(), floor(nz).toInt())
                if (!above.isSolid) {
                    c.y += 1.05f
                    c.x = nx; c.z = nz
                } else {
                    c.vx = -c.vx; c.vz = -c.vz
                }
            } else {
                c.x = nx; c.z = nz
            }
            if (mode == GameMode.ZOMBIES) {
                c.x = c.x.coerceIn(-arenaBound + 0.3f, arenaBound - 0.3f)
                c.z = c.z.coerceIn(-arenaBound + 0.3f, arenaBound - 0.3f)
            }
            c.y += c.vy * dt
            val floorBelow = worldManager.getBlock(floor(c.x).toInt(), floor(c.y - 0.05f).toInt(), floor(c.z).toInt())
            if (floorBelow.isSolid && c.vy < 0f) {
                c.y = floor(c.y - 0.05f) + 1f
                c.vy = 0f
            }
        }
    }

    private fun trySpawnNearbyCreature() {
        val ang = Random.nextFloat() * 2f * PI.toFloat()
        val dist = 10f + Random.nextFloat() * 14f
        val sx = floor(px + cos(ang) * dist).toInt()
        val sz = floor(pz + sin(ang) * dist).toInt()
        val sy = worldManager.getSurfaceY(sx, sz)
        val isNight = _hudState.value.timeOfDay > 0.55f || _hudState.value.timeOfDay < 0.05f
        val nearbyDungeon = findNearestDungeon(sx.toFloat(), sz.toFloat())

        val kind = when {
            nearbyDungeon == DungeonType.VOLCANIC_DUNGEON -> CreatureKind.MAGMA_IMP
            nearbyDungeon == DungeonType.FROZEN_DUNGEON -> CreatureKind.FROST_WRAITH
            nearbyDungeon == DungeonType.OCEAN_DUNGEON -> CreatureKind.DROWNED_WARRIOR
            isNight -> listOf(CreatureKind.ZOMBIE, CreatureKind.SKELETON, CreatureKind.SPIDER).random()
            else -> listOf(CreatureKind.COW, CreatureKind.SHEEP, CreatureKind.PIG, CreatureKind.CHICKEN).random()
        }
        creatures.add(
            CreatureEntity(
                id = nextEntityId++,
                kind = kind,
                x = sx + 0.5f,
                y = sy.toFloat(),
                z = sz + 0.5f,
                hp = kind.maxHp
            )
        )
    }

    private fun stepDrops(dt: Float) {
        val iter = drops.iterator()
        while (iter.hasNext()) {
            val d = iter.next()
            d.age += dt
            d.spin = (d.spin + dt * 110f) % 360f
            d.vy -= 14f * dt
            d.y += d.vy * dt
            val below = worldManager.getBlock(floor(d.x).toInt(), floor(d.y).toInt(), floor(d.z).toInt())
            if (below.isSolid && d.vy < 0f) {
                d.y = floor(d.y) + 1f
                d.vy = 0f
            }
            val dx = px - d.x
            val dy = (py + 0.8f) - d.y
            val dz = pz - d.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < 2.2f) {
                if (addItemToInventory(d.item, d.count)) {
                    drops.remove(d)
                    soundEngine.playFootstep()
                }
            }
        }
    }

    private fun applyPlayerDamage(rawDmg: Float, source: String) {
        val hud = _hudState.value
        if (hud.gameMode == GameMode.CREATIVE || hud.isDead) return
        val armorId = hud.equippedArmor?.id
        var extraMitigation = 1f
        if (armorId == ItemRegistry.OCEAN_ARMOR.id && (source.contains("Kraken") || source.contains("Drowned"))) {
            extraMitigation *= 0.65f
        }
        if (vitalityBuffTimer > 0f) {
            extraMitigation *= 0.80f
        }
        if (heroLoadout.power == HeroPower.THORN_GUARD) {
            extraMitigation *= 0.88f
        }
        val mitigated = (rawDmg * (1f - hud.armorDefense) * extraMitigation).coerceAtLeast(0.5f)
        val newHp = (hud.health - mitigated).coerceAtLeast(0f)
        hurtRecoil = 1.0f
        soundEngine.playHurt()
        _hudState.value = hud.copy(
            health = newHp,
            isDead = newHp <= 0f,
            statusBanner = if (newHp <= 0f) "Defeated by $source" else null
        )
        if (newHp <= 0f) bannerTimer = 3f

        // Armor & Aether Bulwark reactive perks
        if (armorId == ItemRegistry.GUARDIAN_ARMOR.id ||
            armorId == ItemRegistry.FLAME_ARMOR.id ||
            heroLoadout.power == HeroPower.THORN_GUARD
        ) {
            val attacker = creatures
                .filter { it.kind.disposition != CreatureDisposition.PASSIVE }
                .minByOrNull { c ->
                    val dx = c.x - px
                    val dz = c.z - pz
                    dx * dx + dz * dz
                }
            if (attacker != null) {
                val dx = attacker.x - px
                val dz = attacker.z - pz
                if (dx * dx + dz * dz <= 18f) {
                    var reflectRatio = 0f
                    if (armorId == ItemRegistry.GUARDIAN_ARMOR.id) reflectRatio += 0.25f
                    if (heroLoadout.power == HeroPower.THORN_GUARD) reflectRatio += 0.20f
                    if (reflectRatio > 0f) {
                        damageCreature(attacker, customDamage = rawDmg * reflectRatio, customItemId = armorId ?: "thorn_guard")
                    }
                    if (armorId == ItemRegistry.FLAME_ARMOR.id) {
                        attacker.burnTimer = max(attacker.burnTimer, 3.0f)
                    }
                }
            }
        }
    }

    fun addItemToInventory(item: GameItem, count: Int): Boolean {
        val list = _hudState.value.inventory.toMutableList()
        var remaining = count
        if (item.maxStack > 1) {
            for (i in list.indices) {
                val cur = list[i]
                if (cur != null && cur.item.id == item.id && cur.count < item.maxStack) {
                    val add = min(remaining, item.maxStack - cur.count)
                    list[i] = InventorySlot(item, cur.count + add)
                    remaining -= add
                    if (remaining <= 0) break
                }
            }
        }
        while (remaining > 0) {
            val emptyIdx = list.indexOfFirst { it == null }
            if (emptyIdx < 0) break
            val add = min(remaining, item.maxStack)
            list[emptyIdx] = InventorySlot(item, add)
            remaining -= add
        }
        _hudState.value = _hudState.value.copy(inventory = list, hotbar = list.take(9))
        return remaining < count
    }

    private fun consumeFromSlot(slotIndex: Int, amount: Int) {
        val list = _hudState.value.inventory.toMutableList()
        val cur = list.getOrNull(slotIndex) ?: return
        val left = cur.count - amount
        list[slotIndex] = if (left > 0) InventorySlot(cur.item, left) else null
        _hudState.value = _hudState.value.copy(inventory = list, hotbar = list.take(9))
    }

    private fun removeItems(itemId: String, amount: Int) {
        val list = _hudState.value.inventory.toMutableList()
        var rem = amount
        for (i in list.indices) {
            val cur = list[i] ?: continue
            if (cur.item.id == itemId) {
                val take = min(rem, cur.count)
                val left = cur.count - take
                list[i] = if (left > 0) InventorySlot(cur.item, left) else null
                rem -= take
                if (rem <= 0) break
            }
        }
        _hudState.value = _hudState.value.copy(inventory = list, hotbar = list.take(9))
    }

    private fun findNearestDungeon(x: Float, z: Float): DungeonType? {
        return DungeonType.entries.firstOrNull { d ->
            abs(x - d.centerX) <= 16f && abs(z - d.centerZ) <= 16f
        }
    }

    private fun pushEvent(msg: String) {
        val next = (listOf(msg) + _hudState.value.recentEvents).take(3)
        _hudState.value = _hudState.value.copy(recentEvents = next)
    }

    private fun showBanner(msg: String) {
        pushEvent(msg)
        _hudState.value = _hudState.value.copy(statusBanner = msg)
        bannerTimer = 3.5f
    }

    private fun buildMinimapSnapshot(): MinimapSnapshot {
        val grid = 21
        val half = grid / 2
        val step = 2
        val mapRadius = (half * step).toFloat()
        val colors = IntArray(grid * grid)
        val cxBlock = floor(px).toInt()
        val czBlock = floor(pz).toInt()

        for (gz in 0 until grid) {
            val wz = czBlock + (gz - half) * step
            for (gx in 0 until grid) {
                val wx = cxBlock + (gx - half) * step
                val (block, h) = worldManager.getTopBlockForMap(wx, wz)
                colors[gz * grid + gx] = blockMapColor(block, h)
            }
        }

        val blips = mutableListOf<MinimapBlip>()
        for (c in creatures) {
            val rx = (c.x - px) / mapRadius
            val rz = (c.z - pz) / mapRadius
            if (abs(rx) <= 1f && abs(rz) <= 1f) {
                val kind = when (c.kind.disposition) {
                    CreatureDisposition.BOSS -> MinimapBlipKind.BOSS
                    CreatureDisposition.HOSTILE -> MinimapBlipKind.HOSTILE
                    CreatureDisposition.PASSIVE -> MinimapBlipKind.PASSIVE
                }
                blips.add(MinimapBlip(rx, rz, kind))
            }
        }
        for (rp in remotePlayersProvider()) {
            val rx = (rp.x - px) / mapRadius
            val rz = (rp.z - pz) / mapRadius
            if (abs(rx) <= 1f && abs(rz) <= 1f) {
                blips.add(MinimapBlip(rx, rz, MinimapBlipKind.ALLY))
            }
        }
        for (d in DungeonType.entries) {
            val rx = ((d.centerX + 0.5f) - px) / (mapRadius * 2.5f)
            val rz = ((d.centerZ + 0.5f) - pz) / (mapRadius * 2.5f)
            if (abs(rx) <= 1f && abs(rz) <= 1f) {
                blips.add(MinimapBlip(rx, rz, MinimapBlipKind.DUNGEON))
            }
        }
        return MinimapSnapshot(gridSize = grid, colors = colors, blips = blips)
    }

    private fun blockMapColor(block: BlockType, height: Int): Int {
        val base = when (block) {
            BlockType.GRASS -> 0xFF4C8C4A.toInt()
            BlockType.DIRT -> 0xFF7B563A.toInt()
            BlockType.STONE -> 0xFF6E7785.toInt()
            BlockType.SAND -> 0xFFD6C287.toInt()
            BlockType.GRAVEL -> 0xFF8C8D91.toInt()
            BlockType.WOOD_LOG, BlockType.PLANKS, BlockType.CRAFTING_TABLE -> 0xFF8A5E34.toInt()
            BlockType.LEAVES -> 0xFF2D6A31.toInt()
            BlockType.WATER -> 0xFF22699E.toInt()
            BlockType.LAVA -> 0xFFEA580C.toInt()
            BlockType.SNOW_GRASS -> 0xFFE2E8F0.toInt()
            BlockType.ICE -> 0xFF7DD3FC.toInt()
            BlockType.OBSIDIAN, BlockType.DARK_BRICK, BlockType.VOID_STONE -> 0xFF4C1D95.toInt()
            BlockType.ANCIENT_BRICK, BlockType.MOSSY_BRICK -> 0xFF8C8265.toInt()
            BlockType.VOLCANIC_ROCK -> 0xFF57221B.toInt()
            BlockType.FROST_STONE -> 0xFF38BDF8.toInt()
            BlockType.PRISMARINE_BRICK -> 0xFF0D9488.toInt()
            BlockType.GOLD_ORE, BlockType.BOSS_ALTAR -> 0xFFF59E0B.toInt()
            BlockType.DIAMOND_ORE, BlockType.CRYSTAL_ORE -> 0xFF06B6D4.toInt()
            else -> 0xFF525E70.toInt()
        }
        val shade = ((height - 34) * 2).coerceIn(-24, 24)
        val r = (((base ushr 16) and 0xFF) + shade).coerceIn(0, 255)
        val g = (((base ushr 8) and 0xFF) + shade).coerceIn(0, 255)
        val b = ((base and 0xFF) + shade).coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun syncHud(timeOverride: Float? = null) {
        val cur = _hudState.value
        val activeBoss = creatures.firstOrNull { it.kind.disposition == CreatureDisposition.BOSS }
        val biome = worldManager.getBiomeAt(floor(px).toInt(), floor(pz).toInt())
        val dungeon = findNearestDungeon(px, pz)
        val bossTitle = activeBoss?.let { boss ->
            boss.kind.dungeonType?.bossTitle ?: when (boss.kind) {
                CreatureKind.BOSS_ZOMBIE_BUTCHER -> "Arena Wave Boss"
                CreatureKind.BOSS_PLAGUE_TYRANT -> "Apex Plague Boss"
                else -> "World Boss"
            }
        }
        val aliveZombies = creatures.count { it.kind.disposition != CreatureDisposition.PASSIVE }
        _hudState.value = cur.copy(
            playerX = px,
            playerY = py,
            playerZ = pz,
            yawDeg = yawDeg,
            stance = stance,
            isClimbing = isClimbing,
            isWallClimbEnabled = isWallClimbEnabled,
            isSwimming = inWater,
            isEmoting = emoteAnim > 0.02f,
            currentBiome = biome,
            currentDungeon = dungeon,
            timeOfDay = timeOverride ?: cur.timeOfDay,
            targetBlockName = targetHit?.blockType?.displayName,
            miningProgress = miningDamage.coerceIn(0f, 1f),
            activeBossName = activeBoss?.kind?.displayName,
            activeBossTitle = bossTitle,
            activeBossHp = activeBoss?.hp ?: 0f,
            activeBossMaxHp = activeBoss?.kind?.maxHp ?: 100f,
            activeBossPhase = activeBoss?.bossPhase ?: 1,
            furnaceFuelCount = CraftingSystem.countItem(cur.inventory, ItemRegistry.COAL.id),
            hasNearbyWorkbench = cur.gameMode == GameMode.CREATIVE || workbenchOpenedDirectly || nearbyWorkbenchCached,
            vitalityBuffSec = vitalityBuffTimer,
            heroLoadout = heroLoadout,
            skillCooldownSec = skillCooldownTimer,
            skillCooldownMaxSec = heroLoadout.skill.cooldownSec,
            zombieWave = zombieWave,
            zombieKills = zombieKills,
            zombiesRemainingInWave = if (cur.gameMode == GameMode.ZOMBIES) zombiesPendingInWave + aliveZombies else 0,
            minimap = cachedMinimap
        )
    }

    fun buildRenderSnapshot(settings: GameSettings): VoxelGLRenderer.RenderSnapshot {
        val held = getHeldItem()
        val armor = _hudState.value.equippedArmor
        val armorHex = armor?.tintHex ?: heroLoadout.skin.plateColorHex
        val armorAccent = when (armor?.id) {
            "guardian_armor" -> 0xFFFDE047L
            "jungle_armor" -> 0xFF86EFACL
            "frozen_crown" -> 0xFFE0F2FEL
            "ocean_armor" -> 0xFF5EEAD4L
            "flame_armor" -> 0xFFFACC15L
            "dark_armor" -> 0xFFC084FCL
            "void_armor" -> 0xFFF472B6L
            "diamond_armor" -> 0xFFBAE6FDL
            else -> heroLoadout.visor.glowColorHex
        }
        val armorTrim = heroLoadout.skin.trimColorHex
        val heldIsTool = held == null ||
            held.category == ItemCategory.PICKAXE ||
            held.category == ItemCategory.SWORD ||
            held.category == ItemCategory.RANGED
        val bobY = if (onGround && lastHorizSpeed > 0.4f && !isClimbing) {
            sin(animClock * (if (isSprinting) 11f else 7.5f)) * (if (stance == PlayerStance.LYING) 0.025f else 0.045f)
        } else 0f
        val camYPos = py + currentEyeHeight - landSquash * 0.14f + bobY
        return VoxelGLRenderer.RenderSnapshot(
            camX = px,
            camY = camYPos,
            camZ = pz,
            playerX = px,
            playerY = py,
            playerZ = pz,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            timeOfDay = _hudState.value.timeOfDay,
            inWater = inWater,
            inLava = inLava,
            isThirdPerson = isThirdPerson,
            animTime = animClock,
            walkAmount = (lastHorizSpeed / 5.2f).coerceIn(0f, 1.45f),
            swingProgress = swingAnim,
            heldItemColorHex = held?.tintHex ?: 0xFF22D3EEL,
            heldIsWeaponOrTool = heldIsTool,
            heldItemCategory = held?.category ?: ItemCategory.SWORD,
            heldItemId = held?.id,
            heldBlock = held?.placeBlock,
            armorColorHex = armorHex,
            armorAccentHex = armorAccent,
            armorTrimHex = armorTrim,
            equippedArmorId = armor?.id,
            capeStyleId = heroLoadout.capeStyleId,
            heldLightBoost = if (held?.id == ItemRegistry.TORCH.id) 0.42f else 0f,
            heroAnim = HeroAnimState(
                stance = stance,
                isSprinting = isSprinting && stance == PlayerStance.STANDING,
                isClimbing = isClimbing,
                isSwimming = inWater,
                isFlying = isFlying,
                isAirborne = !onGround && !isClimbing && !inWater && !isFlying,
                verticalVelocity = vy,
                climbAmount = climbSpeedNorm,
                climbPhase = climbClock,
                crouchBlend = crouchBlend,
                proneBlend = proneBlend,
                climbBlend = climbBlend,
                swimBlend = swimBlend,
                airBlend = airBlend,
                flyBlend = flyBlend,
                landSquash = landSquash,
                hurtRecoil = hurtRecoil,
                useProgress = useAnim,
                emoteProgress = emoteAnim,
                emoteType = emoteCounter
            ),
            targetHit = targetHit,
            creatures = creatures.toList(),
            projectiles = projectiles.toList(),
            drops = drops.toList(),
            remotePlayers = remotePlayersProvider(),
            fogDistance = settings.renderDistance * 16f
        )
    }
}
