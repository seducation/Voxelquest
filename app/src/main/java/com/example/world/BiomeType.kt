package com.example.world

enum class BiomeType(
    val displayName: String,
    val surfaceBlock: BlockType,
    val subSurfaceBlock: BlockType,
    val baseHeight: Int,
    val heightScale: Float,
    val treeDensity: Float,
    val ambientTintHex: Long
) {
    PLAINS("Emerald Plains", BlockType.GRASS, BlockType.DIRT, 34, 6f, 0.012f, 0xFF56B870),
    FOREST("Whispering Woods", BlockType.GRASS, BlockType.DIRT, 36, 9f, 0.065f, 0xFF2D8A4E),
    DESERT("Sunfire Dunes", BlockType.SAND, BlockType.SAND, 33, 5f, 0.002f, 0xFFE6C27A),
    MOUNTAINS("Crag Peaks", BlockType.STONE, BlockType.STONE, 44, 24f, 0.01f, 0xFF8C9BA5),
    SNOWY_TUNDRA("Frostbound Wastes", BlockType.SNOW_GRASS, BlockType.DIRT, 37, 11f, 0.02f, 0xFFB8E2F2),
    OCEAN("Sapphire Sea", BlockType.SAND, BlockType.GRAVEL, 22, 5f, 0f, 0xFF2B6CB0),
    JUNGLE("Verdant Canopy", BlockType.GRASS, BlockType.DIRT, 35, 8f, 0.09f, 0xFF1F7A3D),
    VOLCANIC_PEAKS("Ashen Caldera", BlockType.VOLCANIC_ROCK, BlockType.OBSIDIAN, 46, 20f, 0f, 0xFFB84A27)
}
