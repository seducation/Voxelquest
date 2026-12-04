package com.example.game

import com.example.world.DungeonType

enum class CreatureDisposition {
    PASSIVE, HOSTILE, BOSS
}

enum class CreatureKind(
    val displayName: String,
    val disposition: CreatureDisposition,
    val maxHp: Float,
    val moveSpeed: Float,
    val attackDamage: Float,
    val bodyColorHex: Long,
    val accentColorHex: Long,
    val scale: Float,
    val dungeonType: DungeonType? = null
) {
    // Passive Animals
    COW("Meadow Cow", CreatureDisposition.PASSIVE, 14f, 1.8f, 0f, 0xFF6B4423, 0xFFF1F5F9, 1.0f),
    SHEEP("Cloud Sheep", CreatureDisposition.PASSIVE, 10f, 1.9f, 0f, 0xFFF8FAFC, 0xFFD6B99B, 0.9f),
    PIG("Truffle Pig", CreatureDisposition.PASSIVE, 10f, 2.0f, 0f, 0xFFF48FB1, 0xFFEC407A, 0.8f),
    CHICKEN("Crested Hen", CreatureDisposition.PASSIVE, 6f, 2.3f, 0f, 0xFFFFFFFF, 0xFFEF4444, 0.55f),

    // Hostile Monsters
    ZOMBIE("Crypt Walker", CreatureDisposition.HOSTILE, 22f, 2.2f, 3.0f, 0xFF2E7D32, 0xFF1E3A8A, 1.0f),
    ZOMBIE_RUNNER("Feral Sprinter", CreatureDisposition.HOSTILE, 20f, 3.7f, 3.4f, 0xFF4ADE80, 0xFF14532D, 0.94f),
    ZOMBIE_BRUTE("Plague Brute", CreatureDisposition.HOSTILE, 46f, 1.95f, 5.8f, 0xFF166534, 0xFF7C2D12, 1.32f),
    SKELETON("Bone Archer", CreatureDisposition.HOSTILE, 18f, 2.5f, 3.5f, 0xFFE2E8F0, 0xFF475569, 1.0f),
    SPIDER("Shadow Arachnid", CreatureDisposition.HOSTILE, 16f, 3.4f, 2.8f, 0xFF1E1B2E, 0xFFEF4444, 0.85f),
    MAGMA_IMP("Magma Imp", CreatureDisposition.HOSTILE, 26f, 2.9f, 4.5f, 0xFFEA580C, 0xFFFACC15, 0.9f),
    FROST_WRAITH("Frost Wraith", CreatureDisposition.HOSTILE, 24f, 2.8f, 4.0f, 0xFF38BDF8, 0xFFE0F2FE, 1.0f),
    DROWNED_WARRIOR("Drowned Raider", CreatureDisposition.HOSTILE, 28f, 2.6f, 4.8f, 0xFF0F766E, 0xFF5EEAD4, 1.05f),

    // Arena Zombie Bosses
    BOSS_ZOMBIE_BUTCHER("Zombie Butcher", CreatureDisposition.BOSS, 165f, 2.6f, 7.5f, 0xFF3F6212, 0xFFEF4444, 2.15f),
    BOSS_PLAGUE_TYRANT("Plague Overlord", CreatureDisposition.BOSS, 280f, 2.9f, 10.5f, 0xFF14532D, 0xFFC084FC, 2.45f),

    // 7 Unique Dungeon Bosses
    BOSS_ANCIENT_GUARDIAN("Ancient Guardian", CreatureDisposition.BOSS, 140f, 2.3f, 7f, 0xFF9CA3AF, 0xFFFBBF24, 2.2f, DungeonType.ANCIENT_TEMPLE),
    BOSS_JUNGLE_TITAN("Jungle Titan", CreatureDisposition.BOSS, 175f, 2.5f, 8.5f, 0xFF15803D, 0xFF84CC16, 2.4f, DungeonType.JUNGLE_DUNGEON),
    BOSS_FROST_KING("Frost King", CreatureDisposition.BOSS, 210f, 2.8f, 9.5f, 0xFF0284C7, 0xFFE0F2FE, 2.3f, DungeonType.FROZEN_DUNGEON),
    BOSS_KRAKEN("Kraken", CreatureDisposition.BOSS, 250f, 2.6f, 11f, 0xFF0F766E, 0xFF2DD4BF, 2.8f, DungeonType.OCEAN_DUNGEON),
    BOSS_INFERNO_DRAGON("Inferno Dragon", CreatureDisposition.BOSS, 290f, 3.2f, 12.5f, 0xFF991B1B, 0xFFF97316, 2.9f, DungeonType.VOLCANIC_DUNGEON),
    BOSS_NECROMANCER_LORD("Necromancer Lord", CreatureDisposition.BOSS, 340f, 3.0f, 14f, 0xFF312E81, 0xFFC084FC, 2.4f, DungeonType.NECROMANCER_CASTLE),
    BOSS_VOID_OVERLORD("Void Overlord", CreatureDisposition.BOSS, 440f, 3.4f, 16.5f, 0xFF170B2B, 0xFFFB7185, 3.1f, DungeonType.ENDLESS_ABYSS)
}

data class CreatureEntity(
    val id: Int,
    val kind: CreatureKind,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yaw: Float = 0f,
    var hp: Float = kind.maxHp,
    var animPhase: Float = 0f,
    var wanderTimer: Float = 0f,
    var attackCooldown: Float = 0f,
    var specialCooldown: Float = 4f,
    var hitFlash: Float = 0f,
    var chillTimer: Float = 0f,
    var burnTimer: Float = 0f,
    var burnTickAccum: Float = 0f,
    var bossPhase: Int = 1,
    var isEnraged: Boolean = false
)

data class ProjectileEntity(
    val id: Int,
    val itemId: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val damage: Float,
    val colorHex: Long,
    val gravity: Float = 6.5f,
    val splashRadius: Float = 0f,
    val appliesChill: Boolean = false,
    val appliesBurn: Boolean = false,
    var age: Float = 0f,
    val maxAge: Float = 3.0f
)

data class DroppedItemEntity(
    val id: Int,
    val item: GameItem,
    val count: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var vy: Float = 2.5f,
    var spin: Float = 0f,
    var age: Float = 0f
)

enum class PlayerStance(val label: String) {
    STANDING("STAND"),
    CROUCHING("CROUCH"),
    LYING("LIE")
}

data class HeroAnimState(
    val stance: PlayerStance = PlayerStance.STANDING,
    val isSprinting: Boolean = false,
    val isClimbing: Boolean = false,
    val isSwimming: Boolean = false,
    val isFlying: Boolean = false,
    val isAirborne: Boolean = false,
    val verticalVelocity: Float = 0f,
    val climbAmount: Float = 0f,
    val climbPhase: Float = 0f,
    val crouchBlend: Float = 0f,
    val proneBlend: Float = 0f,
    val climbBlend: Float = 0f,
    val swimBlend: Float = 0f,
    val airBlend: Float = 0f,
    val flyBlend: Float = 0f,
    val landSquash: Float = 0f,
    val hurtRecoil: Float = 0f,
    val useProgress: Float = 0f,
    val emoteProgress: Float = 0f,
    val emoteType: Int = 0
)

data class RemotePlayerAvatar(
    val id: String,
    val name: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    val colorHex: Long,
    var heldItemName: String,
    var isMoving: Boolean = false,
    var stance: PlayerStance = PlayerStance.STANDING,
    var isClimbing: Boolean = false,
    var isSwimming: Boolean = false,
    var isFlying: Boolean = false,
    var isSprinting: Boolean = false,
    var isAirborne: Boolean = false,
    var vy: Float = 0f,
    var swingProgress: Float = 0f
)
