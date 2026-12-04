package com.example.game

enum class HeroSkinPreset(
    val id: String,
    val displayName: String,
    val plateColorHex: Long,
    val trimColorHex: Long
) {
    CLASSIC_KNIGHT("classic", "Steel Knight", 0xFF475569L, 0xFFF59E0BL),
    OBSIDIAN_SHADOW("obsidian", "Obsidian Dusk", 0xFF1E1B2EL, 0xFFC084FCL),
    EMERALD_RANGER("emerald", "Sylvan Ranger", 0xFF166534L, 0xFF4ADE80L),
    FROST_WARDEN("frost", "Glacier Warden", 0xFF0369A1L, 0xFFE0F2FEL),
    SOLAR_PALADIN("solar", "Solar Paladin", 0xFFB45309L, 0xFFFDE047L),
    CRIMSON_VANGUARD("crimson", "Crimson Vanguard", 0xFF991B1BL, 0xFFF97316L);

    companion object {
        fun fromId(id: String?): HeroSkinPreset =
            entries.firstOrNull { it.id == id } ?: CLASSIC_KNIGHT
    }
}

enum class HeroVisorPreset(
    val id: String,
    val displayName: String,
    val glowColorHex: Long
) {
    CYBER_CYAN("cyan", "Cyber Cyan", 0xFF38BDF8L),
    EMERALD_RUNE("emerald", "Emerald Rune", 0xFF4ADE80L),
    SOLAR_GOLD("gold", "Solar Gold", 0xFFFACC15L),
    CRIMSON_FURY("crimson", "Crimson Fury", 0xFFFB7185L),
    VOID_MAGENTA("void", "Void Arcane", 0xFFD946EFL),
    FROST_WHITE("frost", "Frost Crystal", 0xFFE0F2FEL);

    companion object {
        fun fromId(id: String?): HeroVisorPreset =
            entries.firstOrNull { it.id == id } ?: CYBER_CYAN
    }
}

enum class HeroCapeStyle(
    val id: String,
    val displayName: String,
    val description: String
) {
    KNIGHT("knight", "Knight Cloak", "Classic flowing battle cloak"),
    ROYAL("royal", "Royal Mantle", "Wide shouldered mantle with crest trim"),
    WINGED("winged", "Aether Wings", "Twin angled voxel wings"),
    SHADOW("shadow", "Shadow Shroud", "Slim tapered stealth drape"),
    NONE("none", "No Cape", "Lightweight unencumbered back");

    companion object {
        fun fromId(id: String?): HeroCapeStyle =
            entries.firstOrNull { it.id == id } ?: KNIGHT
    }
}

enum class HeroSkill(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val cooldownSec: Float,
    val accentColorHex: Long,
    val description: String
) {
    KNIGHT_SLASH(
        id = "knight_slash",
        displayName = "Power Slash",
        shortLabel = "SLASH",
        cooldownSec = 3.5f,
        accentColorHex = 0xFF38BDF8L,
        description = "Lunging strike dealing 12 damage to foes ahead."
    ),
    WHIRLWIND_CLEAVE(
        id = "whirlwind_cleave",
        displayName = "Whirlwind Cleave",
        shortLabel = "SPIN",
        cooldownSec = 6.0f,
        accentColorHex = 0xFFF59E0BL,
        description = "360° blade spin hitting all enemies within 4.2m for 18 damage."
    ),
    SHADOW_DASH(
        id = "shadow_dash",
        displayName = "Phantom Dash",
        shortLabel = "DASH",
        cooldownSec = 5.0f,
        accentColorHex = 0xFFC084FCL,
        description = "Surges forward rapidly and grants 4s swiftness & ward."
    ),
    ARCANE_NOVA(
        id = "arcane_nova",
        displayName = "Arcane Shockwave",
        shortLabel = "NOVA",
        cooldownSec = 8.0f,
        accentColorHex = 0xFF2DD4BFL,
        description = "Releases a frost-arcane blast dealing 22 AoE damage & chilling foes."
    ),
    HEALING_AURA(
        id = "healing_aura",
        displayName = "Vitality Mend",
        shortLabel = "HEAL",
        cooldownSec = 11.0f,
        accentColorHex = 0xFF4ADE80L,
        description = "Restores +8 HP immediately and grants 6s Vitality Surge."
    );

    companion object {
        fun fromId(id: String?): HeroSkill =
            entries.firstOrNull { it.id == id } ?: KNIGHT_SLASH
    }
}

enum class HeroPower(
    val id: String,
    val displayName: String,
    val accentColorHex: Long,
    val description: String
) {
    TITAN_MIGHT(
        id = "titan_might",
        displayName = "Titan Strength",
        accentColorHex = 0xFFFB7185L,
        description = "+25% melee and ranged attack damage."
    ),
    MINER_HASTE(
        id = "miner_haste",
        displayName = "Excavator Haste",
        accentColorHex = 0xFFFBBF24L,
        description = "+45% faster block mining power."
    ),
    SWIFT_STRIDE(
        id = "swift_stride",
        displayName = "Windrunner Stride",
        accentColorHex = 0xFF38BDF8L,
        description = "+22% movement speed and higher jump."
    ),
    IRON_VITALITY(
        id = "iron_vitality",
        displayName = "Juggernaut Heart",
        accentColorHex = 0xFF4ADE80L,
        description = "+6 Max Health (26 HP) with steady passive regeneration."
    ),
    THORN_GUARD(
        id = "thorn_guard",
        displayName = "Aether Bulwark",
        accentColorHex = 0xFFA855F7L,
        description = "+12% damage reduction and 20% melee thorns reflection."
    );

    companion object {
        fun fromId(id: String?): HeroPower =
            entries.firstOrNull { it.id == id } ?: TITAN_MIGHT
    }
}

data class HeroLoadoutConfig(
    val skinId: String = HeroSkinPreset.CLASSIC_KNIGHT.id,
    val visorId: String = HeroVisorPreset.CYBER_CYAN.id,
    val capeStyleId: String = HeroCapeStyle.KNIGHT.id,
    val equippedArmorId: String? = null,
    val displayWeaponId: String = ItemRegistry.DIAMOND_SWORD.id,
    val skillId: String = HeroSkill.WHIRLWIND_CLEAVE.id,
    val powerId: String = HeroPower.TITAN_MIGHT.id
) {
    val skin: HeroSkinPreset get() = HeroSkinPreset.fromId(skinId)
    val visor: HeroVisorPreset get() = HeroVisorPreset.fromId(visorId)
    val capeStyle: HeroCapeStyle get() = HeroCapeStyle.fromId(capeStyleId)
    val skill: HeroSkill get() = HeroSkill.fromId(skillId)
    val power: HeroPower get() = HeroPower.fromId(powerId)
    val equippedArmor: GameItem? get() = equippedArmorId?.let { ItemRegistry.findById(it) }?.takeIf { it.category == ItemCategory.ARMOR }
    val displayWeapon: GameItem get() = ItemRegistry.findById(displayWeaponId) ?: ItemRegistry.DIAMOND_SWORD
}

object HeroLoadoutCatalog {
    val armorChoices: List<GameItem?> = listOf(
        null,
        ItemRegistry.IRON_ARMOR,
        ItemRegistry.DIAMOND_ARMOR,
        ItemRegistry.JUNGLE_ARMOR,
        ItemRegistry.GUARDIAN_ARMOR,
        ItemRegistry.FROZEN_CROWN,
        ItemRegistry.OCEAN_ARMOR,
        ItemRegistry.FLAME_ARMOR,
        ItemRegistry.DARK_ARMOR,
        ItemRegistry.VOID_ARMOR
    )

    val weaponChoices: List<GameItem> = listOf(
        ItemRegistry.WOOD_SWORD,
        ItemRegistry.IRON_SWORD,
        ItemRegistry.DIAMOND_SWORD,
        ItemRegistry.CRYSTAL_SWORD,
        ItemRegistry.NATURE_BOW,
        ItemRegistry.ICE_BLADE,
        ItemRegistry.TRIDENT_DEEP,
        ItemRegistry.FIRE_SWORD,
        ItemRegistry.SHADOW_STAFF,
        ItemRegistry.VOID_SWORD
    )
}
