package com.example.game

import com.example.world.BlockType

enum class ItemRarity(val displayName: String, val colorHex: Long) {
    COMMON("Common", 0xFFCBD5E1),
    UNCOMMON("Uncommon", 0xFF4ADE80),
    RARE("Rare", 0xFF38BDF8),
    EPIC("Epic", 0xFFC084FC),
    LEGENDARY("Legendary", 0xFFFBBF24),
    MYTHIC("Mythic", 0xFFFB7185)
}

enum class ItemCategory {
    BLOCK, PICKAXE, SWORD, RANGED, ARMOR, FOOD, MATERIAL, KEY
}

data class GameItem(
    val id: String,
    val displayName: String,
    val category: ItemCategory,
    val rarity: ItemRarity = ItemRarity.COMMON,
    val placeBlock: BlockType? = null,
    val attackDamage: Float = 2f,
    val miningPower: Float = 1f,
    val defenseBonus: Float = 0f,
    val hungerRestore: Float = 0f,
    val healthRestore: Float = 0f,
    val maxStack: Int = 64,
    val tintHex: Long = 0xFF94A3B8,
    val specialEffect: String = ""
)

data class InventorySlot(
    val item: GameItem,
    val count: Int
)

object ItemRegistry {
    // Blocks
    val GRASS = blockItem(BlockType.GRASS, 0xFF49A844)
    val DIRT = blockItem(BlockType.DIRT, 0xFF7D5536)
    val STONE = blockItem(BlockType.STONE, 0xFF7D858E)
    val SAND = blockItem(BlockType.SAND, 0xFFE3CA86)
    val GRAVEL = blockItem(BlockType.GRAVEL, 0xFF8C8480)
    val WOOD_LOG = blockItem(BlockType.WOOD_LOG, 0xFF6E4A2D)
    val LEAVES = blockItem(BlockType.LEAVES, 0xFF2E8B3D)
    val PLANKS = blockItem(BlockType.PLANKS, 0xFFB6834C)
    val GLASS = blockItem(BlockType.GLASS, 0xFF7DD3FC)
    val BRICKS = blockItem(BlockType.BRICKS, 0xFF9F3E32)
    val CRAFTING_TABLE = blockItem(BlockType.CRAFTING_TABLE, 0xFFC28E56)
    val FURNACE = blockItem(BlockType.FURNACE, 0xFF64748B)
    val CHEST = blockItem(BlockType.CHEST, 0xFF9C6631)
    val TORCH = blockItem(BlockType.TORCH_BLOCK, 0xFFFDE047)
    val LADDER = blockItem(BlockType.LADDER, 0xFFB6834C)
    val OBSIDIAN = blockItem(BlockType.OBSIDIAN, 0xFF4C1D95, ItemRarity.UNCOMMON)
    val SNOW_GRASS = blockItem(BlockType.SNOW_GRASS, 0xFFF1F5F9)
    val ICE = blockItem(BlockType.ICE, 0xFF7DD3FC)
    val ANCIENT_BRICK = blockItem(BlockType.ANCIENT_BRICK, 0xFF9CA3AF, ItemRarity.UNCOMMON)
    val VOLCANIC_ROCK = blockItem(BlockType.VOLCANIC_ROCK, 0xFFEA580C, ItemRarity.UNCOMMON)
    val FROST_STONE = blockItem(BlockType.FROST_STONE, 0xFF3B6E8C, ItemRarity.UNCOMMON)
    val DARK_BRICK = blockItem(BlockType.DARK_BRICK, 0xFF4338CA, ItemRarity.RARE)
    val PRISMARINE_BRICK = blockItem(BlockType.PRISMARINE_BRICK, 0xFF14B8A6, ItemRarity.RARE)
    val MOSSY_BRICK = blockItem(BlockType.MOSSY_BRICK, 0xFF22C55E, ItemRarity.UNCOMMON)
    val VOID_STONE = blockItem(BlockType.VOID_STONE, 0xFFD946EF, ItemRarity.EPIC)

    // Materials & Ores
    val STICK = GameItem("stick", "Timber Stick", ItemCategory.MATERIAL, ItemRarity.COMMON, tintHex = 0xFFA27646)
    val COAL = GameItem("coal", "Coal Lump", ItemCategory.MATERIAL, ItemRarity.COMMON, tintHex = 0xFF1F2429)
    val RAW_IRON = GameItem("raw_iron", "Raw Iron Ore", ItemCategory.MATERIAL, ItemRarity.UNCOMMON, tintHex = 0xFFD8B094)
    val IRON_INGOT = GameItem("iron_ingot", "Iron Ingot", ItemCategory.MATERIAL, ItemRarity.UNCOMMON, tintHex = 0xFFE2E8F0)
    val RAW_GOLD = GameItem("raw_gold", "Raw Gold Ore", ItemCategory.MATERIAL, ItemRarity.RARE, tintHex = 0xFFFACC15)
    val GOLD_INGOT = GameItem("gold_ingot", "Gold Ingot", ItemCategory.MATERIAL, ItemRarity.RARE, tintHex = 0xFFFDE047)
    val DIAMOND = GameItem("diamond", "Azure Diamond", ItemCategory.MATERIAL, ItemRarity.EPIC, tintHex = 0xFF38BDF8)
    val AETHER_CRYSTAL = GameItem("aether_crystal", "Aether Crystal", ItemCategory.MATERIAL, ItemRarity.LEGENDARY, tintHex = 0xFFA855F7)
    val BONE = GameItem("bone", "Ancient Bone", ItemCategory.MATERIAL, ItemRarity.COMMON, tintHex = 0xFFF1F5F9)
    val WOOL = GameItem("wool", "Cloud Fleece", ItemCategory.MATERIAL, ItemRarity.COMMON, tintHex = 0xFFFFFFFF)

    // Foods
    val APPLE = GameItem("apple", "Orchard Apple", ItemCategory.FOOD, ItemRarity.COMMON, hungerRestore = 4f, healthRestore = 1.5f, tintHex = 0xFFEF4444)
    val RAW_MEAT = GameItem("raw_meat", "Raw Roast", ItemCategory.FOOD, ItemRarity.COMMON, hungerRestore = 2.5f, healthRestore = 0.5f, tintHex = 0xFFFCA5A5)
    val COOKED_STEAK = GameItem("cooked_steak", "Seared Steak", ItemCategory.FOOD, ItemRarity.UNCOMMON, hungerRestore = 8f, healthRestore = 4f, tintHex = 0xFFB45309)
    val GOLDEN_APPLE = GameItem("golden_apple", "Sunforged Apple", ItemCategory.FOOD, ItemRarity.EPIC, hungerRestore = 10f, healthRestore = 10f, tintHex = 0xFFFBBF24, specialEffect = "Full Vitality Surge")

    // Tools & Weapons
    val WOOD_PICKAXE = GameItem("wood_pick", "Timber Pickaxe", ItemCategory.PICKAXE, ItemRarity.COMMON, attackDamage = 3f, miningPower = 2.2f, maxStack = 1, tintHex = 0xFFB6834C)
    val STONE_PICKAXE = GameItem("stone_pick", "Granite Pickaxe", ItemCategory.PICKAXE, ItemRarity.COMMON, attackDamage = 4f, miningPower = 3.6f, maxStack = 1, tintHex = 0xFF94A3B8)
    val IRON_PICKAXE = GameItem("iron_pick", "Iron Pickaxe", ItemCategory.PICKAXE, ItemRarity.UNCOMMON, attackDamage = 5f, miningPower = 5.5f, maxStack = 1, tintHex = 0xFFE2E8F0)
    val DIAMOND_PICKAXE = GameItem("diamond_pick", "Diamond Pickaxe", ItemCategory.PICKAXE, ItemRarity.RARE, attackDamage = 6f, miningPower = 8.5f, maxStack = 1, tintHex = 0xFF38BDF8)

    val WOOD_SWORD = GameItem("wood_sword", "Timber Blade", ItemCategory.SWORD, ItemRarity.COMMON, attackDamage = 5f, maxStack = 1, tintHex = 0xFFB6834C)
    val STONE_SWORD = GameItem("stone_sword", "Granite Blade", ItemCategory.SWORD, ItemRarity.COMMON, attackDamage = 7f, maxStack = 1, tintHex = 0xFF94A3B8)
    val IRON_SWORD = GameItem("iron_sword", "Iron Broadsword", ItemCategory.SWORD, ItemRarity.UNCOMMON, attackDamage = 10f, maxStack = 1, tintHex = 0xFFE2E8F0)
    val DIAMOND_SWORD = GameItem("diamond_sword", "Diamond Greatsword", ItemCategory.SWORD, ItemRarity.RARE, attackDamage = 14f, maxStack = 1, tintHex = 0xFF38BDF8)
    val CRYSTAL_SWORD = GameItem("crystal_sword", "Aether Runeblade", ItemCategory.SWORD, ItemRarity.EPIC, attackDamage = 18f, maxStack = 1, tintHex = 0xFFA855F7, specialEffect = "Arcane Cleave")

    // Standard Armor
    val IRON_ARMOR = GameItem("iron_armor", "Iron Brigandine", ItemCategory.ARMOR, ItemRarity.UNCOMMON, defenseBonus = 0.25f, maxStack = 1, tintHex = 0xFFCBD5E1)
    val DIAMOND_ARMOR = GameItem("diamond_armor", "Diamond Aegis", ItemCategory.ARMOR, ItemRarity.RARE, defenseBonus = 0.40f, maxStack = 1, tintHex = 0xFF38BDF8)

    // Dungeon Keys
    val KEY_TEMPLE = GameItem("key_temple", "Relic Seal Key", ItemCategory.KEY, ItemRarity.RARE, maxStack = 16, tintHex = 0xFFFBBF24, specialEffect = "Opens Ancient Temple Gate")
    val KEY_JUNGLE = GameItem("key_jungle", "Verdant Key", ItemCategory.KEY, ItemRarity.RARE, maxStack = 16, tintHex = 0xFF22C55E, specialEffect = "Opens Jungle Dungeon Gate")
    val KEY_FROZEN = GameItem("key_frozen", "Glacial Key", ItemCategory.KEY, ItemRarity.RARE, maxStack = 16, tintHex = 0xFF38BDF8, specialEffect = "Opens Frozen Dungeon Gate")
    val KEY_OCEAN = GameItem("key_ocean", "Tidal Key", ItemCategory.KEY, ItemRarity.EPIC, maxStack = 16, tintHex = 0xFF2DD4BF, specialEffect = "Opens Ocean Dungeon Gate")
    val KEY_VOLCANIC = GameItem("key_volcanic", "Magma Key", ItemCategory.KEY, ItemRarity.EPIC, maxStack = 16, tintHex = 0xFFF97316, specialEffect = "Opens Volcanic Dungeon Gate")
    val KEY_NECROMANCER = GameItem("key_necromancer", "Soul Key", ItemCategory.KEY, ItemRarity.LEGENDARY, maxStack = 16, tintHex = 0xFFA855F7, specialEffect = "Opens Necromancer Castle Gate")
    val KEY_ABYSS = GameItem("key_abyss", "Void Key", ItemCategory.KEY, ItemRarity.MYTHIC, maxStack = 16, tintHex = 0xFFFB7185, specialEffect = "Opens Endless Abyss Gate")

    // Boss Rewards (Legendary & Mythic Equipment)
    val GUARDIAN_ARMOR = GameItem("guardian_armor", "Legendary Guardian Armor", ItemCategory.ARMOR, ItemRarity.LEGENDARY, defenseBonus = 0.50f, maxStack = 1, tintHex = 0xFFFBBF24, specialEffect = "Stone Ward (+50% Defense)")
    val NATURE_BOW = GameItem("nature_bow", "Nature Bow", ItemCategory.RANGED, ItemRarity.LEGENDARY, attackDamage = 19f, maxStack = 1, tintHex = 0xFF4ADE80, specialEffect = "Thorn Volley (Long Range)")
    val JUNGLE_ARMOR = GameItem("jungle_armor", "Jungle Armor", ItemCategory.ARMOR, ItemRarity.EPIC, defenseBonus = 0.45f, maxStack = 1, tintHex = 0xFF22C55E, specialEffect = "Poison Immunity & Regen")
    val ICE_BLADE = GameItem("ice_blade", "Ice Blade", ItemCategory.SWORD, ItemRarity.LEGENDARY, attackDamage = 22f, maxStack = 1, tintHex = 0xFF7DD3FC, specialEffect = "Chills & Slows Enemies")
    val FROZEN_CROWN = GameItem("frozen_crown", "Frozen Crown", ItemCategory.ARMOR, ItemRarity.LEGENDARY, defenseBonus = 0.52f, maxStack = 1, tintHex = 0xFF38BDF8, specialEffect = "Frost Nova Aura")
    val TRIDENT_DEEP = GameItem("trident_deep", "Trident of the Deep", ItemCategory.SWORD, ItemRarity.LEGENDARY, attackDamage = 24f, maxStack = 1, tintHex = 0xFF2DD4BF, specialEffect = "Tidal Strike & Swim Boost")
    val OCEAN_ARMOR = GameItem("ocean_armor", "Ocean Armor", ItemCategory.ARMOR, ItemRarity.LEGENDARY, defenseBonus = 0.55f, maxStack = 1, tintHex = 0xFF0EA5E9, specialEffect = "Infinite Underwater Breath")
    val FIRE_SWORD = GameItem("fire_sword", "Fire Sword", ItemCategory.SWORD, ItemRarity.LEGENDARY, attackDamage = 26f, maxStack = 1, tintHex = 0xFFF97316, specialEffect = "Ignites Targets + Magma Cleave")
    val FLAME_ARMOR = GameItem("flame_armor", "Flame Armor", ItemCategory.ARMOR, ItemRarity.LEGENDARY, defenseBonus = 0.60f, maxStack = 1, tintHex = 0xFFEA580C, specialEffect = "Fire & Lava Resistance")
    val SHADOW_STAFF = GameItem("shadow_staff", "Shadow Staff", ItemCategory.RANGED, ItemRarity.MYTHIC, attackDamage = 30f, maxStack = 1, tintHex = 0xFFC084FC, specialEffect = "Fires Arcane Void Bolts")
    val DARK_ARMOR = GameItem("dark_armor", "Dark Armor", ItemCategory.ARMOR, ItemRarity.LEGENDARY, defenseBonus = 0.65f, maxStack = 1, tintHex = 0xFF6366F1, specialEffect = "Lifesteal + Shadow Ward")
    val VOID_SWORD = GameItem("void_sword", "Void Sword", ItemCategory.SWORD, ItemRarity.MYTHIC, attackDamage = 38f, maxStack = 1, tintHex = 0xFFFB7185, specialEffect = "Shatters Boss Defenses")
    val VOID_ARMOR = GameItem("void_armor", "Legendary Void Armor", ItemCategory.ARMOR, ItemRarity.MYTHIC, defenseBonus = 0.75f, maxStack = 1, tintHex = 0xFFD946EF, specialEffect = "Mythic Aegis (+75% Defense)")

    val ALL_ITEMS: List<GameItem> by lazy {
        listOf(
            GRASS, DIRT, STONE, SAND, GRAVEL, WOOD_LOG, LEAVES, PLANKS, GLASS, BRICKS,
            CRAFTING_TABLE, FURNACE, CHEST, TORCH, LADDER, OBSIDIAN, SNOW_GRASS, ICE,
            ANCIENT_BRICK, VOLCANIC_ROCK, FROST_STONE, DARK_BRICK, PRISMARINE_BRICK, MOSSY_BRICK, VOID_STONE,
            STICK, COAL, RAW_IRON, IRON_INGOT, RAW_GOLD, GOLD_INGOT, DIAMOND, AETHER_CRYSTAL, BONE, WOOL,
            APPLE, RAW_MEAT, COOKED_STEAK, GOLDEN_APPLE,
            WOOD_PICKAXE, STONE_PICKAXE, IRON_PICKAXE, DIAMOND_PICKAXE,
            WOOD_SWORD, STONE_SWORD, IRON_SWORD, DIAMOND_SWORD, CRYSTAL_SWORD,
            IRON_ARMOR, DIAMOND_ARMOR,
            KEY_TEMPLE, KEY_JUNGLE, KEY_FROZEN, KEY_OCEAN, KEY_VOLCANIC, KEY_NECROMANCER, KEY_ABYSS,
            GUARDIAN_ARMOR, NATURE_BOW, JUNGLE_ARMOR, ICE_BLADE, FROZEN_CROWN,
            TRIDENT_DEEP, OCEAN_ARMOR, FIRE_SWORD, FLAME_ARMOR, SHADOW_STAFF, DARK_ARMOR,
            VOID_SWORD, VOID_ARMOR
        )
    }

    private val byId by lazy { ALL_ITEMS.associateBy { it.id } }

    fun findById(id: String): GameItem? = byId[id]

    fun dropForBlock(block: BlockType): GameItem? = when (block) {
        BlockType.AIR, BlockType.WATER, BlockType.LAVA, BlockType.BEDROCK, BlockType.LOCKED_DOOR -> null
        BlockType.COAL_ORE -> COAL
        BlockType.IRON_ORE -> RAW_IRON
        BlockType.GOLD_ORE -> RAW_GOLD
        BlockType.DIAMOND_ORE -> DIAMOND
        BlockType.CRYSTAL_ORE -> AETHER_CRYSTAL
        BlockType.LEAVES -> if ((0..4).random() == 0) APPLE else LEAVES
        else -> ALL_ITEMS.firstOrNull { it.placeBlock == block } ?: STONE
    }

    private fun blockItem(block: BlockType, tint: Long, rarity: ItemRarity = ItemRarity.COMMON) =
        GameItem(
            id = "blk_${block.name.lowercase()}",
            displayName = block.displayName,
            category = ItemCategory.BLOCK,
            rarity = rarity,
            placeBlock = block,
            tintHex = tint
        )
}
