package com.example.world

import com.example.data.GameMode
import kotlin.math.abs
import kotlin.math.max

enum class MapTemplate(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val defaultMode: GameMode,
    val accentHex: Long,
    val isPrebuilt: Boolean,
    val defaultSeed: Long
) {
    CITADEL_BASTION(
        id = "citadel_bastion",
        displayName = "Citadel Bastion",
        subtitle = "Stone keep, towers & loot chest",
        defaultMode = GameMode.SURVIVAL,
        accentHex = 0xFFF59E0BL,
        isPrebuilt = true,
        defaultSeed = 104821L
    ),
    ZOMBIE_COLOSSEUM(
        id = "zombie_colosseum",
        displayName = "Zombie Colosseum",
        subtitle = "33×33 enclosed arena & cover pillars",
        defaultMode = GameMode.ZOMBIES,
        accentHex = 0xFFEF4444L,
        isPrebuilt = true,
        defaultSeed = 660412L
    ),
    FROST_CITADEL(
        id = "frost_citadel",
        displayName = "Frost Citadel",
        subtitle = "Snow fortress, ice moat & bridges",
        defaultMode = GameMode.SURVIVAL,
        accentHex = 0xFF38BDF8L,
        isPrebuilt = true,
        defaultSeed = 229914L
    ),
    DESERT_OASIS(
        id = "desert_oasis",
        displayName = "Desert Oasis",
        subtitle = "Sunlit dunes, spring & relic shrine",
        defaultMode = GameMode.SURVIVAL,
        accentHex = 0xFFFBBF24L,
        isPrebuilt = true,
        defaultSeed = 517330L
    ),
    VOLCANIC_FORGE(
        id = "volcanic_forge",
        displayName = "Volcanic Caldera",
        subtitle = "Obsidian citadel & magma channels",
        defaultMode = GameMode.SURVIVAL,
        accentHex = 0xFFF97316L,
        isPrebuilt = true,
        defaultSeed = 883201L
    ),
    FLAT_MEADOW(
        id = "flat_meadow",
        displayName = "Builder Meadow",
        subtitle = "Level grass plateau & timber plaza",
        defaultMode = GameMode.CREATIVE,
        accentHex = 0xFF34D399L,
        isPrebuilt = true,
        defaultSeed = 409281L
    ),
    NATURAL_SEED(
        id = "natural_seed",
        displayName = "Seeded Terrain",
        subtitle = "Procedural biomes & underground caves",
        defaultMode = GameMode.SURVIVAL,
        accentHex = 0xFFA855F7L,
        isPrebuilt = false,
        defaultSeed = 409281L
    );

    companion object {
        val prebuiltMaps: List<MapTemplate> = entries.filter { it.isPrebuilt }

        fun fromId(id: String?): MapTemplate =
            entries.firstOrNull { it.id == id } ?: CITADEL_BASTION
    }
}

enum class MapBrushTool(
    val id: String,
    val label: String,
    val block: BlockType,
    val pillarHeight: Int,
    val colorArgb: Int,
    val isSpawnTool: Boolean = false
) {
    GRASS("grass", "Grass", BlockType.GRASS, 0, 0xFF4ADE80.toInt()),
    STONE("stone", "Stone", BlockType.STONE, 0, 0xFF94A3B8.toInt()),
    SAND("sand", "Sand", BlockType.SAND, 0, 0xFFFDE047.toInt()),
    SNOW("snow", "Snow", BlockType.SNOW_GRASS, 0, 0xFFE2E8F0.toInt()),
    WOOD_WALL("wood_wall", "Wood Wall", BlockType.WOOD_LOG, 3, 0xFF92400E.toInt()),
    BRICK_WALL("brick_wall", "Brick Wall", BlockType.BRICKS, 3, 0xFFDC2626.toInt()),
    OBSIDIAN_WALL("obsidian_wall", "Obsidian", BlockType.OBSIDIAN, 4, 0xFF4338CA.toInt()),
    WATER("water", "Water", BlockType.WATER, 0, 0xFF0EA5E9.toInt()),
    LAVA("lava", "Lava", BlockType.LAVA, 0, 0xFFF97316.toInt()),
    TORCH("torch", "Torch", BlockType.TORCH_BLOCK, 1, 0xFFFACC15.toInt()),
    WORKBENCH("workbench", "Table", BlockType.CRAFTING_TABLE, 1, 0xFFD97706.toInt()),
    CHEST("chest", "Chest", BlockType.CHEST, 1, 0xFFA16207.toInt()),
    BOSS_ALTAR("altar", "Altar", BlockType.BOSS_ALTAR, 1, 0xFFC084FC.toInt()),
    SET_SPAWN("spawn", "Spawn Pt", BlockType.AIR, 0, 0xFF22D3EE.toInt(), isSpawnTool = true)
}

class MapEditorSession(
    val worldId: String,
    val isExistingWorld: Boolean,
    var mapName: String,
    var seed: Long,
    var gameMode: GameMode,
    var worldManager: WorldManager,
    var spawnX: Int = 0,
    var spawnZ: Int = 0,
    initialTemplate: MapTemplate = MapTemplate.NATURAL_SEED
) {
    var activeTemplate: MapTemplate = initialTemplate
        private set

    var editCount: Int = 0
        private set

    init {
        preloadEditableChunks()
        if (!isExistingWorld && initialTemplate != MapTemplate.NATURAL_SEED) {
            applyTemplate(initialTemplate)
        }
    }

    fun preloadEditableChunks() {
        for (cx in -1..1) {
            for (cz in -1..1) {
                worldManager.getOrLoadChunk(cx, cz)
            }
        }
    }

    fun updateSeed(newSeed: Long) {
        if (seed == newSeed) return
        seed = newSeed
        if (!isExistingWorld) {
            val fresh = WorldManager(worldId = worldId, seed = newSeed, chunkDir = null, renderRadius = 3)
            worldManager = fresh
            preloadEditableChunks()
            if (activeTemplate != MapTemplate.NATURAL_SEED) {
                applyTemplate(activeTemplate)
            }
        }
    }

    fun applyTemplate(template: MapTemplate) {
        activeTemplate = template
        val floorY = DEFAULT_FLOOR_Y

        if (template == MapTemplate.NATURAL_SEED) {
            val fresh = WorldGenerator(seed)
            for (cx in -1..1) {
                for (cz in -1..1) {
                    val generated = fresh.generateChunk(cx, cz)
                    generated.isModified = true
                    generated.isDirtyMesh = true
                    worldManager.chunks[ChunkCoord(cx, cz)] = generated
                }
            }
            spawnX = 0
            spawnZ = 0
            editCount++
            return
        }

        // Base clean arena/plateau across -16..16
        for (x in GRID_MIN..GRID_MAX) {
            for (z in GRID_MIN..GRID_MAX) {
                for (y in 1..(floorY - 4)) {
                    worldManager.setBlock(x, y, z, BlockType.STONE, markModified = true)
                }
                val subBlock = when (template) {
                    MapTemplate.DESERT_OASIS -> BlockType.SAND
                    MapTemplate.VOLCANIC_FORGE -> BlockType.VOLCANIC_ROCK
                    MapTemplate.ZOMBIE_COLOSSEUM -> BlockType.BEDROCK
                    else -> BlockType.DIRT
                }
                for (y in (floorY - 3)..(floorY - 2)) {
                    worldManager.setBlock(x, y, z, subBlock, markModified = true)
                }

                val isEdge = abs(x) == GRID_MAX || abs(z) == GRID_MAX
                val floorBlock = when (template) {
                    MapTemplate.FLAT_MEADOW -> BlockType.GRASS
                    MapTemplate.CITADEL_BASTION -> {
                        if (abs(x) <= 7 && abs(z) <= 7) BlockType.ANCIENT_BRICK else BlockType.GRASS
                    }
                    MapTemplate.FROST_CITADEL -> {
                        val isMoat = (abs(x) in 9..11 || abs(z) in 9..11) && abs(x) > 1 && abs(z) > 1 && abs(x) <= 11 && abs(z) <= 11
                        if (isMoat) BlockType.ICE else BlockType.SNOW_GRASS
                    }
                    MapTemplate.DESERT_OASIS -> {
                        val inPool = (x * x + z * z) <= 20 && abs(x - 6) <= 4 && abs(z - 5) <= 4
                        if (inPool) BlockType.WATER else BlockType.SAND
                    }
                    MapTemplate.VOLCANIC_FORGE -> {
                        val isLavaRing = (abs(x) == 10 || abs(z) == 10) && abs(x) <= 10 && abs(z) <= 10 && abs(x) > 1 && abs(z) > 1
                        if (isLavaRing) BlockType.LAVA else BlockType.VOLCANIC_ROCK
                    }
                    MapTemplate.ZOMBIE_COLOSSEUM -> when {
                        isEdge -> BlockType.OBSIDIAN
                        abs(x) <= 2 && abs(z) <= 2 -> BlockType.MOSSY_BRICK
                        ((x + z) and 1) == 0 -> BlockType.DARK_BRICK
                        else -> BlockType.ANCIENT_BRICK
                    }
                    MapTemplate.NATURAL_SEED -> BlockType.GRASS
                }
                worldManager.setBlock(x, floorY - 1, z, floorBlock, markModified = true)
                for (y in floorY..(floorY + 12)) {
                    worldManager.setBlock(x, y, z, BlockType.AIR, markModified = true)
                }
            }
        }

        // Template-specific prebuilt architecture
        when (template) {
            MapTemplate.FLAT_MEADOW -> {
                // Cozy starter plaza + workbench + torches
                for (x in -2..2) {
                    for (z in -2..2) {
                        worldManager.setBlock(x, floorY - 1, z, BlockType.PLANKS, markModified = true)
                    }
                }
                worldManager.setBlock(-2, floorY, -2, BlockType.TORCH_BLOCK, markModified = true)
                worldManager.setBlock(2, floorY, -2, BlockType.TORCH_BLOCK, markModified = true)
                worldManager.setBlock(2, floorY, 2, BlockType.CRAFTING_TABLE, markModified = true)
                worldManager.setBlock(-2, floorY, 2, BlockType.CHEST, markModified = true)
            }
            MapTemplate.CITADEL_BASTION -> {
                // Battlement keep wall with gates and 4 corner watchtowers
                for (x in -7..7) {
                    for (z in -7..7) {
                        val onWall = abs(x) == 7 || abs(z) == 7
                        val isGate = (x in -1..1 && abs(z) == 7) || (z in -1..1 && abs(x) == 7)
                        if (onWall && !isGate) {
                            for (wy in floorY..(floorY + 2)) {
                                worldManager.setBlock(x, wy, z, BlockType.BRICKS, markModified = true)
                            }
                        }
                    }
                }
                for ((tx, tz) in listOf(-7 to -7, 7 to -7, -7 to 7, 7 to 7)) {
                    for (wy in floorY..(floorY + 4)) {
                        worldManager.setBlock(tx, wy, tz, BlockType.STONE, markModified = true)
                    }
                    worldManager.setBlock(tx, floorY + 5, tz, BlockType.TORCH_BLOCK, markModified = true)
                }
                worldManager.setBlock(-4, floorY, -4, BlockType.CRAFTING_TABLE, markModified = true)
                worldManager.setBlock(-3, floorY, -4, BlockType.FURNACE, markModified = true)
                worldManager.setBlock(4, floorY, -4, BlockType.CHEST, markModified = true)
                worldManager.setBlock(0, floorY, -4, BlockType.TORCH_BLOCK, markModified = true)
            }
            MapTemplate.FROST_CITADEL -> {
                // Frozen keep + bridges across ice moat + twin frost pillars
                for (x in -12..12) {
                    for (z in -12..12) {
                        if (abs(x) <= 1 && abs(z) in 9..11) {
                            worldManager.setBlock(x, floorY - 1, z, BlockType.PLANKS, markModified = true)
                        }
                        if (abs(z) <= 1 && abs(x) in 9..11) {
                            worldManager.setBlock(x, floorY - 1, z, BlockType.PLANKS, markModified = true)
                        }
                    }
                }
                for ((tx, tz) in listOf(-6 to -6, 6 to -6, -6 to 6, 6 to 6)) {
                    for (wy in floorY..(floorY + 3)) {
                        worldManager.setBlock(tx, wy, tz, BlockType.FROST_STONE, markModified = true)
                    }
                    worldManager.setBlock(tx, floorY + 4, tz, BlockType.TORCH_BLOCK, markModified = true)
                }
                worldManager.setBlock(3, floorY, 3, BlockType.CRAFTING_TABLE, markModified = true)
                worldManager.setBlock(-3, floorY, 3, BlockType.CHEST, markModified = true)
            }
            MapTemplate.DESERT_OASIS -> {
                // Central oasis pool + sandstone ruins & shelter
                for (x in 3..9) {
                    for (z in 2..8) {
                        val dist = (x - 6) * (x - 6) + (z - 5) * (z - 5)
                        if (dist <= 7) {
                            worldManager.setBlock(x, floorY - 1, z, BlockType.WATER, markModified = true)
                        } else if (dist <= 12) {
                            worldManager.setBlock(x, floorY - 1, z, BlockType.GRASS, markModified = true)
                        }
                    }
                }
                // Palm trees
                for ((tx, tz) in listOf(2 to 5, 10 to 5)) {
                    for (wy in floorY..(floorY + 3)) {
                        worldManager.setBlock(tx, wy, tz, BlockType.WOOD_LOG, markModified = true)
                    }
                    for (dx in -1..1) {
                        for (dz in -1..1) {
                            worldManager.setBlock(tx + dx, floorY + 4, tz + dz, BlockType.LEAVES, markModified = true)
                        }
                    }
                }
                // Ancient sandstone shrine near (-6, -6)
                for ((px, pz) in listOf(-8 to -8, -4 to -8, -8 to -4, -4 to -4)) {
                    for (wy in floorY..(floorY + 2)) {
                        worldManager.setBlock(px, wy, pz, BlockType.ANCIENT_BRICK, markModified = true)
                    }
                    worldManager.setBlock(px, floorY + 3, pz, BlockType.TORCH_BLOCK, markModified = true)
                }
                worldManager.setBlock(-6, floorY, -6, BlockType.CHEST, markModified = true)
                worldManager.setBlock(-2, floorY, 0, BlockType.CRAFTING_TABLE, markModified = true)
            }
            MapTemplate.VOLCANIC_FORGE -> {
                // Obsidian citadel walkways over lava moat + forge & boss altar
                for (x in -10..10) {
                    for (z in -10..10) {
                        if (abs(x) <= 1 && abs(z) == 10) {
                            worldManager.setBlock(x, floorY - 1, z, BlockType.OBSIDIAN, markModified = true)
                        }
                        if (abs(z) <= 1 && abs(x) == 10) {
                            worldManager.setBlock(x, floorY - 1, z, BlockType.OBSIDIAN, markModified = true)
                        }
                    }
                }
                for ((px, pz) in listOf(-5 to -5, 5 to -5, -5 to 5, 5 to 5)) {
                    for (wy in floorY..(floorY + 3)) {
                        worldManager.setBlock(px, wy, pz, BlockType.OBSIDIAN, markModified = true)
                    }
                    worldManager.setBlock(px, floorY + 4, pz, BlockType.TORCH_BLOCK, markModified = true)
                }
                worldManager.setBlock(0, floorY, 6, BlockType.BOSS_ALTAR, markModified = true)
                worldManager.setBlock(-3, floorY, -2, BlockType.FURNACE, markModified = true)
                worldManager.setBlock(-3, floorY, -3, BlockType.CRAFTING_TABLE, markModified = true)
                worldManager.setBlock(3, floorY, -3, BlockType.CHEST, markModified = true)
            }
            MapTemplate.ZOMBIE_COLOSSEUM -> {
                for (x in -GRID_MAX..GRID_MAX) {
                    for (z in -GRID_MAX..GRID_MAX) {
                        val isBorder = abs(x) == GRID_MAX || abs(z) == GRID_MAX
                        val isCorner = abs(x) == GRID_MAX && abs(z) == GRID_MAX
                        if (isBorder) {
                            for (wy in floorY..(floorY + 3)) {
                                val wallBlk = if (wy == floorY) BlockType.OBSIDIAN else BlockType.DARK_BRICK
                                worldManager.setBlock(x, wy, z, wallBlk, markModified = true)
                            }
                            if (isCorner || (abs(x) % 8 == 0 && abs(z) == GRID_MAX) || (abs(z) % 8 == 0 && abs(x) == GRID_MAX)) {
                                worldManager.setBlock(x, floorY + 4, z, BlockType.TORCH_BLOCK, markModified = true)
                            }
                        }
                    }
                }
                for ((pxC, pzC) in listOf(-7 to -7, 7 to -7, -7 to 7, 7 to 7)) {
                    worldManager.setBlock(pxC, floorY, pzC, BlockType.OBSIDIAN, markModified = true)
                    worldManager.setBlock(pxC, floorY + 1, pzC, BlockType.ANCIENT_BRICK, markModified = true)
                    worldManager.setBlock(pxC, floorY + 2, pzC, BlockType.TORCH_BLOCK, markModified = true)
                }
            }
            MapTemplate.NATURAL_SEED -> {}
        }

        spawnX = 0
        spawnZ = 0
        editCount++
    }

    fun paintAt(wx: Int, wz: Int, tool: MapBrushTool, brushRadius: Int) {
        if (tool.isSpawnTool) {
            setSpawnPoint(wx, wz)
            return
        }
        val clampedRadius = brushRadius.coerceIn(0, 2)
        for (dx in -clampedRadius..clampedRadius) {
            for (dz in -clampedRadius..clampedRadius) {
                val tx = (wx + dx).coerceIn(GRID_MIN, GRID_MAX)
                val tz = (wz + dz).coerceIn(GRID_MIN, GRID_MAX)
                paintSingleColumn(tx, tz, tool)
            }
        }
        editCount++
    }

    private fun paintSingleColumn(wx: Int, wz: Int, tool: MapBrushTool) {
        val floorY = findBaseGroundY(wx, wz)
        if (tool.pillarHeight <= 0) {
            // Surface / terrain tile brush: replace floor block & clear structures above
            worldManager.setBlock(wx, floorY - 1, wz, tool.block, markModified = true)
            if (tool.block != BlockType.WATER && tool.block != BlockType.LAVA) {
                worldManager.setBlock(wx, floorY - 2, wz, BlockType.DIRT, markModified = true)
            } else {
                worldManager.setBlock(wx, floorY - 2, wz, BlockType.STONE, markModified = true)
            }
            for (y in floorY..(floorY + 10)) {
                worldManager.setBlock(wx, y, wz, BlockType.AIR, markModified = true)
            }
        } else {
            // Vertical structure / prop brush
            val groundNow = worldManager.getBlock(wx, floorY - 1, wz)
            if (!groundNow.isSolid) {
                worldManager.setBlock(wx, floorY - 1, wz, BlockType.STONE, markModified = true)
            }
            for (y in floorY..(floorY + 10)) {
                worldManager.setBlock(wx, y, wz, BlockType.AIR, markModified = true)
            }
            for (h in 0 until tool.pillarHeight) {
                worldManager.setBlock(wx, floorY + h, wz, tool.block, markModified = true)
            }
        }
    }

    fun setSpawnPoint(wx: Int, wz: Int) {
        val sx = wx.coerceIn(GRID_MIN + 1, GRID_MAX - 1)
        val sz = wz.coerceIn(GRID_MIN + 1, GRID_MAX - 1)
        spawnX = sx
        spawnZ = sz
        val floorY = findBaseGroundY(sx, sz)
        val ground = worldManager.getBlock(sx, floorY - 1, sz)
        if (!ground.isSolid || ground.isLiquid) {
            worldManager.setBlock(sx, floorY - 1, sz, BlockType.STONE, markModified = true)
        }
        for (y in floorY..(floorY + 4)) {
            worldManager.setBlock(sx, y, sz, BlockType.AIR, markModified = true)
        }
        editCount++
    }

    fun stampStarterShelter(cx: Int = 0, cz: Int = 0) {
        val baseX = cx.coerceIn(GRID_MIN + 3, GRID_MAX - 3)
        val baseZ = cz.coerceIn(GRID_MIN + 3, GRID_MAX - 3)
        val floorY = DEFAULT_FLOOR_Y
        for (dx in -2..2) {
            for (dz in -2..2) {
                val wx = baseX + dx
                val wz = baseZ + dz
                worldManager.setBlock(wx, floorY - 1, wz, BlockType.PLANKS, markModified = true)
                for (y in floorY..(floorY + 4)) {
                    worldManager.setBlock(wx, y, wz, BlockType.AIR, markModified = true)
                }
                val isWall = abs(dx) == 2 || abs(dz) == 2
                val isDoor = dx == 0 && dz == 2
                if (isWall && !isDoor) {
                    val mat = if (abs(dx) == 2 && abs(dz) == 2) BlockType.WOOD_LOG else BlockType.PLANKS
                    for (h in 0..2) {
                        worldManager.setBlock(wx, floorY + h, wz, mat, markModified = true)
                    }
                }
                worldManager.setBlock(wx, floorY + 3, wz, BlockType.PLANKS, markModified = true)
            }
        }
        worldManager.setBlock(baseX - 1, floorY, baseZ - 1, BlockType.CRAFTING_TABLE, markModified = true)
        worldManager.setBlock(baseX + 1, floorY, baseZ - 1, BlockType.CHEST, markModified = true)
        worldManager.setBlock(baseX, floorY + 1, baseZ, BlockType.TORCH_BLOCK, markModified = true)
        editCount++
    }

    fun stampBossArenaRing(cx: Int = 0, cz: Int = 0) {
        val baseX = cx.coerceIn(GRID_MIN + 4, GRID_MAX - 4)
        val baseZ = cz.coerceIn(GRID_MIN + 4, GRID_MAX - 4)
        val floorY = DEFAULT_FLOOR_Y
        for (dx in -3..3) {
            for (dz in -3..3) {
                val wx = baseX + dx
                val wz = baseZ + dz
                worldManager.setBlock(wx, floorY - 1, wz, BlockType.ANCIENT_BRICK, markModified = true)
                for (y in floorY..(floorY + 5)) {
                    worldManager.setBlock(wx, y, wz, BlockType.AIR, markModified = true)
                }
            }
        }
        for ((px, pz) in listOf(-3 to -3, 3 to -3, -3 to 3, 3 to 3)) {
            for (h in 0..2) {
                worldManager.setBlock(baseX + px, floorY + h, baseZ + pz, BlockType.OBSIDIAN, markModified = true)
            }
            worldManager.setBlock(baseX + px, floorY + 3, baseZ + pz, BlockType.TORCH_BLOCK, markModified = true)
        }
        worldManager.setBlock(baseX, floorY, baseZ, BlockType.BOSS_ALTAR, markModified = true)
        editCount++
    }

    fun clearStructures() {
        val floorY = DEFAULT_FLOOR_Y
        for (x in GRID_MIN..GRID_MAX) {
            for (z in GRID_MIN..GRID_MAX) {
                worldManager.setBlock(x, floorY - 1, z, BlockType.GRASS, markModified = true)
                worldManager.setBlock(x, floorY - 2, z, BlockType.DIRT, markModified = true)
                for (y in floorY..(floorY + 12)) {
                    worldManager.setBlock(x, y, z, BlockType.AIR, markModified = true)
                }
            }
        }
        editCount++
    }

    fun getTopBlockAndHeight(wx: Int, wz: Int): Pair<BlockType, Int> =
        worldManager.getTopBlockForMap(wx, wz)

    fun getCellColor(wx: Int, wz: Int): Int {
        val (block, height) = worldManager.getTopBlockForMap(wx, wz)
        val base = when (block) {
            BlockType.GRASS -> 0xFF4C8C4A.toInt()
            BlockType.DIRT -> 0xFF7B563A.toInt()
            BlockType.STONE -> 0xFF6E7785.toInt()
            BlockType.SAND -> 0xFFD6C287.toInt()
            BlockType.GRAVEL -> 0xFF8C8D91.toInt()
            BlockType.WOOD_LOG, BlockType.PLANKS, BlockType.CRAFTING_TABLE -> 0xFF9A632EL.toInt()
            BlockType.CHEST -> 0xFFD97706.toInt()
            BlockType.FURNACE -> 0xFF52525B.toInt()
            BlockType.LEAVES -> 0xFF2D6A31.toInt()
            BlockType.WATER -> 0xFF0EA5E9.toInt()
            BlockType.LAVA -> 0xFFEA580C.toInt()
            BlockType.SNOW_GRASS -> 0xFFE2E8F0.toInt()
            BlockType.ICE -> 0xFF7DD3FC.toInt()
            BlockType.OBSIDIAN, BlockType.DARK_BRICK, BlockType.VOID_STONE -> 0xFF4338CA.toInt()
            BlockType.ANCIENT_BRICK, BlockType.MOSSY_BRICK -> 0xFF94896EL.toInt()
            BlockType.BRICKS -> 0xFFDC2626.toInt()
            BlockType.VOLCANIC_ROCK -> 0xFF57221B.toInt()
            BlockType.FROST_STONE -> 0xFFBAE6FD.toInt()
            BlockType.TORCH_BLOCK -> 0xFFFACC15.toInt()
            BlockType.BOSS_ALTAR -> 0xFFD946EF.toInt()
            else -> 0xFF334155.toInt()
        }
        val shade = ((height - 34) * 5).coerceIn(-30, 38)
        val r = (((base ushr 16) and 0xFF) + shade).coerceIn(0, 255)
        val g = (((base ushr 8) and 0xFF) + shade).coerceIn(0, 255)
        val b = ((base and 0xFF) + shade).coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun getSafeSpawnY(): Float {
        val (_, sy, _) = worldManager.findSafeSpawn(spawnX, spawnZ)
        return sy
    }

    fun commitAndSave() {
        worldManager.saveAllModifiedChunks()
    }

    private fun findBaseGroundY(wx: Int, wz: Int): Int {
        val cx = WorldManager.floorDiv(wx, Chunk.CHUNK_SIZE)
        val cz = WorldManager.floorDiv(wz, Chunk.CHUNK_SIZE)
        val chunk = worldManager.getOrLoadChunk(cx, cz)
        val lx = wx - cx * Chunk.CHUNK_SIZE
        val lz = wz - cz * Chunk.CHUNK_SIZE
        val topSolid = (Chunk.CHUNK_HEIGHT - 4 downTo 6).firstOrNull { y ->
            val b = chunk.getBlock(lx, y, lz)
            b != BlockType.AIR
        } ?: (DEFAULT_FLOOR_Y - 1)
        return max(DEFAULT_FLOOR_Y, minOf(topSolid + 1, Chunk.CHUNK_HEIGHT - 12))
    }

    companion object {
        const val GRID_MIN = -16
        const val GRID_MAX = 16
        const val GRID_SIZE = 33
        const val DEFAULT_FLOOR_Y = 38
    }
}
