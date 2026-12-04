package com.example.world

enum class BlockCategory {
    AIR, NATURAL, WOOD, ORE, LIQUID, BUILDING, INTERACTIVE, DUNGEON, UTILITY
}

enum class BlockType(
    val id: Byte,
    val displayName: String,
    val isSolid: Boolean,
    val isTransparent: Boolean,
    val isLiquid: Boolean,
    val hardness: Float,
    val lightEmission: Float,
    val topTile: Int,
    val sideTile: Int,
    val bottomTile: Int,
    val category: BlockCategory
) {
    AIR(0, "Air", false, true, false, 0f, 0f, 0, 0, 0, BlockCategory.AIR),
    GRASS(1, "Meadow Turf", true, false, false, 0.6f, 0f, 1, 2, 3, BlockCategory.NATURAL),
    DIRT(2, "Loam Soil", true, false, false, 0.5f, 0f, 3, 3, 3, BlockCategory.NATURAL),
    STONE(3, "Granite Stone", true, false, false, 1.5f, 0f, 4, 4, 4, BlockCategory.NATURAL),
    SAND(4, "Dune Sand", true, false, false, 0.5f, 0f, 5, 5, 5, BlockCategory.NATURAL),
    GRAVEL(5, "River Gravel", true, false, false, 0.6f, 0f, 6, 6, 6, BlockCategory.NATURAL),
    WOOD_LOG(6, "Timber Log", true, false, false, 1.2f, 0f, 8, 7, 8, BlockCategory.WOOD),
    LEAVES(7, "Canopy Leaves", true, true, false, 0.25f, 0f, 9, 9, 9, BlockCategory.WOOD),
    PLANKS(8, "Carved Planks", true, false, false, 1.0f, 0f, 10, 10, 10, BlockCategory.WOOD),
    COAL_ORE(9, "Coal Vein", true, false, false, 1.8f, 0f, 11, 11, 11, BlockCategory.ORE),
    IRON_ORE(10, "Iron Vein", true, false, false, 2.2f, 0f, 12, 12, 12, BlockCategory.ORE),
    GOLD_ORE(11, "Gold Vein", true, false, false, 2.5f, 0.1f, 13, 13, 13, BlockCategory.ORE),
    DIAMOND_ORE(12, "Diamond Vein", true, false, false, 3.0f, 0.25f, 14, 14, 14, BlockCategory.ORE),
    CRYSTAL_ORE(13, "Aether Crystal", true, false, false, 3.2f, 0.45f, 15, 15, 15, BlockCategory.ORE),
    WATER(14, "Spring Water", false, true, true, 0f, 0f, 16, 16, 16, BlockCategory.LIQUID),
    LAVA(15, "Magma Flow", false, false, true, 0f, 0.95f, 17, 17, 17, BlockCategory.LIQUID),
    GLASS(16, "Clear Glass", true, true, false, 0.4f, 0f, 18, 18, 18, BlockCategory.BUILDING),
    BRICKS(17, "Kiln Bricks", true, false, false, 1.8f, 0f, 19, 19, 19, BlockCategory.BUILDING),
    CRAFTING_TABLE(18, "Workbench", true, false, false, 1.2f, 0f, 20, 21, 10, BlockCategory.INTERACTIVE),
    FURNACE(19, "Smelter Forge", true, false, false, 2.0f, 0.4f, 22, 23, 4, BlockCategory.INTERACTIVE),
    CHEST(20, "Vault Chest", true, false, false, 1.4f, 0.1f, 24, 25, 10, BlockCategory.INTERACTIVE),
    SNOW_GRASS(21, "Frost Turf", true, false, false, 0.6f, 0f, 26, 27, 3, BlockCategory.NATURAL),
    ICE(22, "Glacial Ice", true, true, false, 0.5f, 0.1f, 28, 28, 28, BlockCategory.NATURAL),
    OBSIDIAN(23, "Obsidian", true, false, false, 5.0f, 0.1f, 29, 29, 29, BlockCategory.DUNGEON),
    ANCIENT_BRICK(24, "Relic Stone", true, false, false, 2.4f, 0.05f, 30, 30, 30, BlockCategory.DUNGEON),
    VOLCANIC_ROCK(25, "Basalt Ash", true, false, false, 2.2f, 0.15f, 31, 31, 31, BlockCategory.DUNGEON),
    FROST_STONE(26, "Permafrost Brick", true, false, false, 2.2f, 0.15f, 32, 32, 32, BlockCategory.DUNGEON),
    DARK_BRICK(27, "Cursed Masonry", true, false, false, 2.6f, 0.05f, 33, 33, 33, BlockCategory.DUNGEON),
    PRISMARINE_BRICK(28, "Abyssal Tile", true, false, false, 2.4f, 0.25f, 34, 34, 34, BlockCategory.DUNGEON),
    MOSSY_BRICK(29, "Overgrown Stone", true, false, false, 2.0f, 0.05f, 35, 35, 35, BlockCategory.DUNGEON),
    VOID_STONE(30, "Void Monolith", true, false, false, 3.8f, 0.35f, 36, 36, 36, BlockCategory.DUNGEON),
    TORCH_BLOCK(31, "Glow Lantern", true, false, false, 0.3f, 1.0f, 37, 37, 37, BlockCategory.UTILITY),
    PRESSURE_PLATE(32, "Rune Trigger", true, false, false, 0.8f, 0.35f, 38, 38, 30, BlockCategory.DUNGEON),
    LOCKED_DOOR(33, "Sealed Gate", true, false, false, 6.0f, 0.2f, 39, 39, 39, BlockCategory.DUNGEON),
    BOSS_ALTAR(34, "Summon Altar", true, false, false, 4.0f, 0.85f, 40, 41, 29, BlockCategory.DUNGEON),
    BEDROCK(35, "Core Bedrock", true, false, false, 999f, 0f, 42, 42, 42, BlockCategory.NATURAL),
    LADDER(36, "Timber Ladder", false, true, false, 0.4f, 0f, 43, 43, 43, BlockCategory.UTILITY);

    val isClimbable: Boolean
        get() = this == LADDER

    companion object {
        private val byId = Array(256) { AIR }
        init {
            entries.forEach { byId[it.id.toInt() and 0xFF] = it }
        }
        fun fromId(id: Byte): BlockType = byId[id.toInt() and 0xFF]
    }
}
