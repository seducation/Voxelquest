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
    initialDefeatedBosses: Set<String>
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
    var remotePlayersProvider: () -> List<RemotePlayerAvatar> = { emptyList() }
    var onBlockChanged: (Int, Int, Int, Byte) -> Unit = { _, _, _, _ -> }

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
        val (safeSx, safeSy, safeSz) = worldManager.findSafeSpawn(floor(px).toInt(), floor(pz).toInt())
        spawnX = safeSx
        spawnY = safeSy
        spawnZ = safeSz
        if (initialY < 0f || !isPositionSafeForPlayer(px, py, pz)) {
            px = safeSx
            py = safeSy
            pz = safeSz
        }
        fallPeakY = py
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

        // Entities: spawning, AI, Boss battles, dropped items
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

        val effectiveSprint = isSprinting && stance == PlayerStance.STANDING && !isClimbing && !inWater
        val baseSpeed = when {
            isFlying -> 11.5f
            isClimbing -> 2.7f
            inWater -> 3.6f
            stance == PlayerStance.LYING -> 1.95f
            stance == PlayerStance.CROUCHING -> 2.75f
            effectiveSprint -> 7.6f
            else -> 4.9f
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
            vy -= 6.5f * dt
            if (inputJumpHeld) vy = 4.2f
            if (inputDescendHeld) vy = -4.0f
            vy = vy.coerceIn(-4.5f, 4.5f)
            fallPeakY = py
        } else {
            climbSpeedNorm = 0f
            vy -= 22f * dt
            if (inputJumpHeld && onGround) {
                if (stance == PlayerStance.LYING && canOccupyHeight(1.75f)) {
                    stance = PlayerStance.STANDING
                    vy = 6.8f
                } else if (stance == PlayerStance.CROUCHING) {
                    vy = 6.6f
                } else {
                    vy = 8.2f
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
                if (!onGround && _hudState.value.gameMode == GameMode.SURVIVAL && !inWater && !isFlying && !isClimbing) {
                    val fallDist = fallPeakY - py
                    if (fallDist > 3.6f) {
                        val dmg = ((fallDist - 3.6f) * 1.8f).coerceAtMost(18f)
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
            _hudState.value = hud.copy(health = 20f, hunger = 20f)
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

        // Jungle Armor passive regeneration
        if (hud.equippedArmor?.id == ItemRegistry.JUNGLE_ARMOR.id && newHealth < hud.maxHealth) {
            newHealth = (newHealth + 0.45f * dt).coerceAtMost(hud.maxHealth)
        }

        if (newHealth <= 0f) {
            _hudState.value = hud.copy(health = 0f, isDead = true)
            soundEngine.playHurt()
        } else if (newHealth != hud.health || newHunger != hud.hunger) {
            _hudState.value = hud.copy(health = newHealth, hunger = newHunger)
        }
    }

    fun respawnPlayer() {
        val (safeSx, safeSy, safeSz) = worldManager.findSafeSpawn(floor(spawnX).toInt(), floor(spawnZ).toInt())
        spawnX = safeSx
        spawnY = safeSy
        spawnZ = safeSz
        px = safeSx
        py = safeSy
        pz = safeSz
        vx = 0f; vy = 0f; vz = 0f
        fallPeakY = py
        _hudState.value = _hudState.value.copy(
            health = 20f,
            hunger = 20f,
            isDead = false,
            statusBanner = "Respawned at Safe Camp!"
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

    fun setModal(modal: ActiveModal) {
        isMiningHeld = false
        _hudState.value = _hudState.value.copy(activeModal = modal)
    }

    fun attackOrTapBreak() {
        swingAnim = 1.0f
        val hitCreature = raycastCreature(maxDist = if (isRangedEquipped()) 14f else 4.8f)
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
        val power = held?.miningPower ?: 1f
        miningDamage += (power * dt) / hit.blockType.hardness.coerceAtLeast(0.2f)
        if (miningDamage >= 1f) {
            miningDamage = 0f
            breakBlockAt(hit.blockX, hit.blockY, hit.blockZ, hit.blockType)
        }
    }

    private fun breakBlockAt(bx: Int, by: Int, bz: Int, type: BlockType) {
        worldManager.setBlock(bx, by, bz, BlockType.AIR)
        onBlockChanged(bx, by, bz, BlockType.AIR.id)
        soundEngine.playBlockBreak()
        if (_hudState.value.gameMode == GameMode.SURVIVAL) {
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
                    setModal(ActiveModal.CRAFTING)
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
        useAnim = 0.85f
        soundEngine.playBlockPlace()

        if (_hudState.value.gameMode == GameMode.SURVIVAL) {
            consumeFromSlot(_hudState.value.selectedSlot, 1)
        }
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
        useAnim = 1.0f
        _hudState.value = hud.copy(health = newHealth, hunger = newHunger)
        if (hud.gameMode == GameMode.SURVIVAL) {
            consumeFromSlot(hud.selectedSlot, 1)
        }
        soundEngine.playSuccess()
        showBanner("Consumed ${food.displayName}")
    }

    fun equipArmor(armor: GameItem) {
        _hudState.value = _hudState.value.copy(
            equippedArmor = armor,
            armorDefense = armor.defenseBonus
        )
        soundEngine.playSuccess()
        showBanner("Equipped ${armor.displayName}")
    }

    fun craftRecipe(recipe: CraftingRecipe): Boolean {
        val hud = _hudState.value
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

    private fun damageCreature(c: CreatureEntity) {
        val held = getHeldItem()
        var dmg = held?.attackDamage ?: 2.5f
        // Apply Boss weakness/resistance flavor
        if (c.kind.disposition == CreatureDisposition.BOSS) {
            if (held?.id == ItemRegistry.VOID_SWORD.id || held?.id == ItemRegistry.CRYSTAL_SWORD.id) {
                dmg *= 1.35f
            } else if (c.kind == CreatureKind.BOSS_INFERNO_DRAGON && held?.id == ItemRegistry.ICE_BLADE.id) {
                dmg *= 1.5f
            } else if (c.kind == CreatureKind.BOSS_FROST_KING && held?.id == ItemRegistry.FIRE_SWORD.id) {
                dmg *= 1.5f
            }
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

        if (c.hp <= 0f) {
            creatures.remove(c)
            handleCreatureDefeated(c)
        }
    }

    private fun handleCreatureDefeated(c: CreatureEntity) {
        pushEvent("Slain ${c.kind.displayName}")
        when (c.kind) {
            CreatureKind.COW, CreatureKind.PIG -> addItemOrDrop(c, ItemRegistry.RAW_MEAT, 2)
            CreatureKind.SHEEP -> addItemOrDrop(c, ItemRegistry.WOOL, 2)
            CreatureKind.CHICKEN -> addItemOrDrop(c, ItemRegistry.RAW_MEAT, 1)
            CreatureKind.ZOMBIE, CreatureKind.SKELETON, CreatureKind.SPIDER -> addItemOrDrop(c, ItemRegistry.BONE, 1)
            CreatureKind.MAGMA_IMP -> addItemOrDrop(c, ItemRegistry.GOLD_INGOT, 1)
            CreatureKind.FROST_WRAITH -> addItemOrDrop(c, ItemRegistry.DIAMOND, 1)
            CreatureKind.DROWNED_WARRIOR -> addItemOrDrop(c, ItemRegistry.PRISMARINE_BRICK, 2)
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

    private fun stepCreatures(dt: Float) {
        spawnTimer += dt
        if (spawnTimer >= 4.0f && creatures.size < 14) {
            spawnTimer = 0f
            trySpawnNearbyCreature()
        }

        val isSurvival = _hudState.value.gameMode == GameMode.SURVIVAL
        val iter = creatures.iterator()
        while (iter.hasNext()) {
            val c = iter.next()
            c.animPhase += dt * 4.5f
            if (c.hitFlash > 0f) c.hitFlash = (c.hitFlash - dt).coerceAtLeast(0f)
            if (c.attackCooldown > 0f) c.attackCooldown = (c.attackCooldown - dt).coerceAtLeast(0f)
            if (c.specialCooldown > 0f) c.specialCooldown = (c.specialCooldown - dt).coerceAtLeast(0f)

            val dx = px - c.x
            val dz = pz - c.z
            val dist = sqrt(dx * dx + dz * dz)

            // Despawn distant non-bosses
            if (dist > 48f && c.kind.disposition != CreatureDisposition.BOSS) {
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
                if (isSurvival && dist < 12f && c.specialCooldown <= 0f) {
                    c.specialCooldown = if (c.bossPhase == 3) 4.0f else 6.5f
                    if (dist < 6.5f) {
                        applyPlayerDamage(c.kind.attackDamage * 0.7f, "${c.kind.displayName} Special Attack")
                        vy = 4.5f
                    }
                }
            }

            if (c.kind.disposition != CreatureDisposition.PASSIVE && dist < 18f && isSurvival) {
                val speed = c.kind.moveSpeed * (if (c.isEnraged) 1.3f else 1.0f)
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
        val mitigated = (rawDmg * (1f - hud.armorDefense)).coerceAtLeast(0.5f)
        val newHp = (hud.health - mitigated).coerceAtLeast(0f)
        hurtRecoil = 1.0f
        soundEngine.playHurt()
        _hudState.value = hud.copy(
            health = newHp,
            isDead = newHp <= 0f,
            statusBanner = if (newHp <= 0f) "Defeated by $source" else null
        )
        if (newHp <= 0f) bannerTimer = 3f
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
            activeBossTitle = activeBoss?.kind?.dungeonType?.bossTitle,
            activeBossHp = activeBoss?.hp ?: 0f,
            activeBossMaxHp = activeBoss?.kind?.maxHp ?: 100f,
            activeBossPhase = activeBoss?.bossPhase ?: 1,
            furnaceFuelCount = CraftingSystem.countItem(cur.inventory, ItemRegistry.COAL.id),
            minimap = cachedMinimap
        )
    }

    fun buildRenderSnapshot(settings: GameSettings): VoxelGLRenderer.RenderSnapshot {
        val held = getHeldItem()
        val armor = _hudState.value.equippedArmor
        val armorHex = armor?.tintHex ?: 0xFF475569L
        val armorAccent = when (armor?.id) {
            "guardian_armor" -> 0xFFFDE047L
            "jungle_armor" -> 0xFF86EFACL
            "frozen_crown" -> 0xFFE0F2FEL
            "ocean_armor" -> 0xFF5EEAD4L
            "flame_armor" -> 0xFFFACC15L
            "dark_armor" -> 0xFFC084FCL
            "void_armor" -> 0xFFF472B6L
            "diamond_armor" -> 0xFFBAE6FDL
            else -> 0xFF38BDF8L
        }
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
            armorColorHex = armorHex,
            armorAccentHex = armorAccent,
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
            drops = drops.toList(),
            remotePlayers = remotePlayersProvider(),
            fogDistance = settings.renderDistance * 16f
        )
    }
}
