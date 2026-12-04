package com.example.world

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class WorldGenerator(val seed: Long) {
    private val elevationNoise = PerlinNoise(seed)
    private val detailNoise = PerlinNoise(seed + 101L)
    private val tempNoise = PerlinNoise(seed + 202L)
    private val moistNoise = PerlinNoise(seed + 303L)
    private val riverNoise = PerlinNoise(seed + 404L)
    private val caveNoise = PerlinNoise(seed + 505L)
    private val oreNoise = PerlinNoise(seed + 606L)

    fun getBiomeAt(wx: Int, wz: Int): BiomeType {
        // Keep spawn area (0,0) scenic plains/forest transition
        val distOrigin = max(abs(wx), abs(wz))
        if (distOrigin < 20) return BiomeType.PLAINS

        val ox = wx + 17.37f
        val oz = wz + 29.73f
        val cont = elevationNoise.fbm2D(ox * 0.0045f, oz * 0.0045f, 3)
        val temp = tempNoise.fbm2D(ox * 0.004f, oz * 0.004f, 3)
        val moist = moistNoise.fbm2D(ox * 0.004f, oz * 0.004f, 3)

        // Ensure dungeon home biomes near their coordinates for thematic immersion
        for (d in DungeonType.entries) {
            if (abs(wx - d.centerX) <= 28 && abs(wz - d.centerZ) <= 28) {
                return when (d) {
                    DungeonType.VOLCANIC_DUNGEON -> BiomeType.VOLCANIC_PEAKS
                    DungeonType.FROZEN_DUNGEON -> BiomeType.SNOWY_TUNDRA
                    DungeonType.OCEAN_DUNGEON -> BiomeType.OCEAN
                    DungeonType.JUNGLE_DUNGEON -> BiomeType.JUNGLE
                    else -> break
                }
            }
        }

        if (cont < -0.22f) return BiomeType.OCEAN
        if (cont > 0.34f) {
            return if (temp > 0.28f) BiomeType.VOLCANIC_PEAKS else BiomeType.MOUNTAINS
        }
        return when {
            temp < -0.18f -> BiomeType.SNOWY_TUNDRA
            temp > 0.20f && moist < -0.05f -> BiomeType.DESERT
            moist > 0.22f && temp > 0.05f -> BiomeType.JUNGLE
            moist > 0.04f -> BiomeType.FOREST
            else -> BiomeType.PLAINS
        }
    }

    fun getSurfaceHeight(wx: Int, wz: Int): Int {
        val biome = getBiomeAt(wx, wz)
        val ox = wx + 17.37f
        val oz = wz + 29.73f
        val base = elevationNoise.fbm2D(ox * 0.012f, oz * 0.012f, 4)
        val detail = detailNoise.fbm2D(ox * 0.045f, oz * 0.045f, 2)
        val riverVal = abs(riverNoise.fbm2D(ox * 0.008f, oz * 0.008f, 3))

        var h = biome.baseHeight + base * biome.heightScale + detail * 2.5f
        // Carve smooth rivers in non-mountain/non-ocean areas (keep immediate origin clear of forced rivers)
        val distOrigin = max(abs(wx), abs(wz))
        if (distOrigin > 10 && biome != BiomeType.OCEAN && biome != BiomeType.MOUNTAINS && riverVal < 0.045f) {
            val riverDepth = ((0.045f - riverVal) / 0.045f) * 8f
            h -= riverDepth
        }
        return h.roundToInt().coerceIn(6, Chunk.CHUNK_HEIGHT - 18)
    }

    fun generateChunk(cx: Int, cz: Int): Chunk {
        val chunk = Chunk(cx, cz)
        val baseX = cx * Chunk.CHUNK_SIZE
        val baseZ = cz * Chunk.CHUNK_SIZE

        // 1. Base terrain, caves, ores, water
        for (lx in 0 until Chunk.CHUNK_SIZE) {
            val wx = baseX + lx
            for (lz in 0 until Chunk.CHUNK_SIZE) {
                val wz = baseZ + lz
                val biome = getBiomeAt(wx, wz)
                val height = getSurfaceHeight(wx, wz)

                chunk.setBlock(lx, 0, lz, BlockType.BEDROCK)

                for (y in 1 until Chunk.CHUNK_HEIGHT) {
                    if (y > height) {
                        if (y <= Chunk.SEA_LEVEL && (biome == BiomeType.OCEAN || height < Chunk.SEA_LEVEL)) {
                            val block = if (biome == BiomeType.SNOWY_TUNDRA && y == Chunk.SEA_LEVEL) {
                                BlockType.ICE
                            } else {
                                BlockType.WATER
                            }
                            chunk.setBlock(lx, y, lz, block)
                        }
                        continue
                    }

                    // Cave carving below surface
                    if (y in 3..(height - 3)) {
                        val cave = caveNoise.noise3D(wx * 0.07f, y * 0.09f, wz * 0.07f)
                        val cave2 = caveNoise.noise3D(wx * 0.035f + 50f, y * 0.05f, wz * 0.035f + 50f)
                        if (abs(cave) < 0.08f && cave2 > 0.12f) {
                            if (y <= 6) {
                                chunk.setBlock(lx, y, lz, BlockType.LAVA)
                            }
                            continue
                        }
                    }

                    val block = when {
                        y == height -> {
                            if (height < Chunk.SEA_LEVEL - 1 && biome != BiomeType.VOLCANIC_PEAKS) {
                                BlockType.SAND
                            } else if (biome == BiomeType.MOUNTAINS && y > 54) {
                                BlockType.SNOW_GRASS
                            } else {
                                biome.surfaceBlock
                            }
                        }
                        y >= height - 3 -> biome.subSurfaceBlock
                        else -> pickSubterraneanBlock(wx, y, wz)
                    }
                    chunk.setBlock(lx, y, lz, block)
                }
            }
        }

        // 2. Deterministic trees (including edge-aware placement)
        generateTrees(chunk, baseX, baseZ)

        // 3. Carve & build any overlapping Dungeons
        for (dungeon in DungeonType.entries) {
            carveDungeonInChunk(chunk, baseX, baseZ, dungeon)
        }

        chunk.isDirtyMesh = true
        chunk.isModified = false
        return chunk
    }

    private fun pickSubterraneanBlock(wx: Int, y: Int, wz: Int): BlockType {
        val ore = oreNoise.noise3D(wx * 0.16f, y * 0.16f, wz * 0.16f)
        val ore2 = oreNoise.noise3D(wx * 0.25f + 19f, y * 0.25f, wz * 0.25f - 13f)
        return when {
            y < 14 && ore > 0.44f -> BlockType.CRYSTAL_ORE
            y < 18 && ore < -0.42f -> BlockType.DIAMOND_ORE
            y < 28 && ore2 > 0.40f -> BlockType.GOLD_ORE
            y < 42 && ore > 0.34f -> BlockType.IRON_ORE
            y < 52 && ore2 < -0.30f -> BlockType.COAL_ORE
            y < 24 && ore < -0.35f -> BlockType.GRAVEL
            else -> BlockType.STONE
        }
    }

    private fun generateTrees(chunk: Chunk, baseX: Int, baseZ: Int) {
        for (lx in 2 until Chunk.CHUNK_SIZE - 2) {
            val wx = baseX + lx
            for (lz in 2 until Chunk.CHUNK_SIZE - 2) {
                val wz = baseZ + lz
                val biome = getBiomeAt(wx, wz)
                if (biome.treeDensity <= 0f) continue
                val h = getSurfaceHeight(wx, wz)
                if (h <= Chunk.SEA_LEVEL || h >= Chunk.CHUNK_HEIGHT - 12) continue

                val hash = positionHash(wx, wz)
                val roll = (hash and 0xFFFF) / 65535f
                if (roll < biome.treeDensity && (wx % 3 == 0 || wz % 3 == 0)) {
                    val trunkHeight = if (biome == BiomeType.JUNGLE) 6 else 4 + ((hash ushr 16) % 2)
                    for (ty in 1..trunkHeight) {
                        chunk.setBlock(lx, h + ty, lz, BlockType.WOOD_LOG)
                    }
                    val crownStart = h + trunkHeight - 1
                    val crownRadius = if (biome == BiomeType.JUNGLE) 2 else 2
                    for (dy in 0..2) {
                        val r = if (dy == 2) 1 else crownRadius
                        for (dx in -r..r) {
                            for (dz in -r..r) {
                                if (abs(dx) == r && abs(dz) == r && dy != 1) continue
                                val tx = lx + dx
                                val tz = lz + dz
                                val ty = crownStart + dy
                                if (tx in 0 until Chunk.CHUNK_SIZE && tz in 0 until Chunk.CHUNK_SIZE && ty < Chunk.CHUNK_HEIGHT) {
                                    if (chunk.getBlock(tx, ty, tz) == BlockType.AIR) {
                                        chunk.setBlock(tx, ty, tz, BlockType.LEAVES)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun carveDungeonInChunk(chunk: Chunk, baseX: Int, baseZ: Int, d: DungeonType) {
        val radius = 14
        val minX = d.centerX - radius
        val maxX = d.centerX + radius
        val minZ = d.centerZ - radius
        val maxZ = d.centerZ + radius

        if (baseX + Chunk.CHUNK_SIZE - 1 < minX || baseX > maxX ||
            baseZ + Chunk.CHUNK_SIZE - 1 < minZ || baseZ > maxZ
        ) {
            return
        }

        val floorY = d.depthY
        val ceilingY = floorY + 7
        val surfaceAtEntrance = getSurfaceHeight(d.centerX, d.centerZ - radius + 1)

        for (lx in 0 until Chunk.CHUNK_SIZE) {
            val wx = baseX + lx
            if (wx !in minX..maxX) continue
            for (lz in 0 until Chunk.CHUNK_SIZE) {
                val wz = baseZ + lz
                if (wz !in minZ..maxZ) continue

                val dx = wx - d.centerX
                val dz = wz - d.centerZ

                // 1. Entrance Tower / Stairwell at (centerX, centerZ - 12) so player can find & descend!
                if (abs(dx) <= 2 && wz in (d.centerZ - 14)..(d.centerZ - 10)) {
                    val topGateY = max(surfaceAtEntrance + 5, ceilingY + 2)
                    for (y in floorY..topGateY) {
                        val isBorder = abs(dx) == 2 || wz == d.centerZ - 14
                        if (isBorder) {
                            chunk.setBlock(lx, y, lz, d.wallBlock)
                        } else if (y == floorY) {
                            chunk.setBlock(lx, y, lz, d.floorBlock)
                        } else {
                            chunk.setBlock(lx, y, lz, BlockType.AIR)
                        }
                    }
                    // Beacon torches on entrance pillars
                    if (abs(dx) == 2 && wz == d.centerZ - 14) {
                        chunk.setBlock(lx, topGateY + 1, lz, BlockType.TORCH_BLOCK)
                    }
                    // Step-down staircase & ladder shaft inside entrance
                    if (dx == 0 && wz in (d.centerZ - 13)..(d.centerZ - 11)) {
                        val stepY = floorY + (wz - (d.centerZ - 13)) * 2
                        chunk.setBlock(lx, stepY.coerceAtMost(surfaceAtEntrance), lz, d.wallBlock)
                    }
                    if (dx == 1 && wz == d.centerZ - 13) {
                        for (ly in (floorY + 1)..surfaceAtEntrance) {
                            chunk.setBlock(lx, ly, lz, BlockType.LADDER)
                        }
                    }
                }

                // 2. Main Dungeon Chamber & Boss Arena
                if (abs(dx) <= 12 && abs(dz) <= 12) {
                    val isOuterWall = abs(dx) == 12 || abs(dz) == 12
                    val isInnerGateWall = (dz == -5 && abs(dx) > 1) || (dz == -5 && abs(dx) == 1)
                    val isSecretTreasureWall = (dx == -7 && dz in -4..2)

                    for (y in floorY..ceilingY) {
                        when {
                            y == floorY -> {
                                // Hazard moat/corners in Boss Arena
                                val isArenaHazard = abs(dx) in 7..9 && dz in 2..8
                                val block = if (isArenaHazard && d != DungeonType.ANCIENT_TEMPLE) {
                                    d.hazardBlock
                                } else {
                                    d.floorBlock
                                }
                                chunk.setBlock(lx, y, lz, block)
                            }
                            y == ceilingY -> {
                                chunk.setBlock(lx, y, lz, d.wallBlock)
                            }
                            isOuterWall -> {
                                chunk.setBlock(lx, y, lz, d.wallBlock)
                            }
                            isInnerGateWall && y < ceilingY -> {
                                if (dx == 0 && dz == -5 && y in (floorY + 1)..(floorY + 3)) {
                                    chunk.setBlock(lx, y, lz, BlockType.LOCKED_DOOR)
                                } else {
                                    chunk.setBlock(lx, y, lz, d.wallBlock)
                                }
                            }
                            isSecretTreasureWall && y < ceilingY && dz != -1 -> {
                                chunk.setBlock(lx, y, lz, d.wallBlock)
                            }
                            else -> {
                                chunk.setBlock(lx, y, lz, BlockType.AIR)
                            }
                        }
                    }

                    // Special functional dungeon features
                    if (dx == 0 && dz == -7) {
                        // Rune pressure plate puzzle before the locked gate
                        chunk.setBlock(lx, floorY + 1, lz, BlockType.PRESSURE_PLATE)
                    }
                    if (dx == -10 && dz == -1) {
                        // Secret Treasure Room Chest
                        chunk.setBlock(lx, floorY + 1, lz, BlockType.CHEST)
                    }
                    if (dx == -10 && dz == 1) {
                        chunk.setBlock(lx, floorY + 1, lz, BlockType.CHEST)
                    }
                    if (dx == 4 && dz == -8) {
                        // Checkpoint Torch & Chest in ante-chamber
                        chunk.setBlock(lx, floorY + 1, lz, BlockType.TORCH_BLOCK)
                    }
                    if (dx == 0 && dz == 6) {
                        // Boss Summon Altar in Boss Arena center
                        chunk.setBlock(lx, floorY + 1, lz, BlockType.BOSS_ALTAR)
                    }
                    // Corner arena glow lanterns
                    if (abs(dx) == 10 && (dz == -10 || dz == 10)) {
                        chunk.setBlock(lx, floorY + 3, lz, BlockType.TORCH_BLOCK)
                    }
                    // Arena pillars
                    if (abs(dx) == 5 && (dz == 1 || dz == 9)) {
                        for (py in (floorY + 1) until ceilingY) {
                            chunk.setBlock(lx, py, lz, d.wallBlock)
                        }
                    }
                }
            }
        }
    }

    private fun positionHash(x: Int, z: Int): Int {
        var h = (x * 374761393 + z * 668265263 + (seed.toInt() * 1442695041))
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }
}
