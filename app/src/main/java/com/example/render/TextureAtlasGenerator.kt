package com.example.render

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

object TextureAtlasGenerator {
    const val GRID_SIZE = 16
    const val TILE_PX = 16
    const val ATLAS_PX = GRID_SIZE * TILE_PX // 256x256

    fun generateAtlasBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(ATLAS_PX, ATLAS_PX, Bitmap.Config.ARGB_8888)
        for (tileIndex in 0..45) {
            val tx = (tileIndex % GRID_SIZE) * TILE_PX
            val ty = (tileIndex / GRID_SIZE) * TILE_PX
            drawTile(bmp, tileIndex, tx, ty)
        }
        return bmp
    }

    private fun drawTile(bmp: Bitmap, tile: Int, ox: Int, oy: Int) {
        for (py in 0 until TILE_PX) {
            for (px in 0 until TILE_PX) {
                val n = hash(tile, px, py)
                val color = when (tile) {
                    // 1: Grass top
                    1 -> shade(0xFF49A844.toInt(), ((n % 26) - 13))
                    // 2: Grass side (green fringe top 4px + dirt below)
                    2 -> {
                        val edge = 4 + (hash(tile, px, 99) % 2)
                        if (py < edge) shade(0xFF49A844.toInt(), (n % 20) - 10)
                        else shade(0xFF7D5536.toInt(), (n % 24) - 12)
                    }
                    // 3: Dirt
                    3 -> shade(0xFF7D5536.toInt(), (n % 28) - 14)
                    // 4: Stone
                    4 -> shade(0xFF7D858E.toInt(), (n % 24) - 12)
                    // 5: Sand
                    5 -> shade(0xFFE3CA86.toInt(), (n % 18) - 9)
                    // 6: Gravel
                    6 -> shade(0xFF8C8480.toInt(), (n % 34) - 17)
                    // 7: Wood Log side (vertical bark ridges)
                    7 -> shade(if (px % 4 == 0) 0xFF563922.toInt() else 0xFF6E4A2D.toInt(), (n % 14) - 7)
                    // 8: Wood Log top (rings)
                    8 -> {
                        val dist = maxOf(abs(px - 7.5f), abs(py - 7.5f))
                        if (dist > 6f) 0xFF563922.toInt()
                        else if (dist.toInt() % 2 == 0) 0xFFB88D5A.toInt()
                        else 0xFFA27646.toInt()
                    }
                    // 9: Leaves
                    9 -> if (n % 7 == 0) 0xFF1B5E20.toInt() else shade(0xFF2E8B3D.toInt(), (n % 28) - 14)
                    // 10: Planks
                    10 -> {
                        val seam = (py % 4 == 0) || (px == 0 && (py / 4) % 2 == 0) || (px == 8 && (py / 4) % 2 == 1)
                        if (seam) 0xFF6B4726.toInt() else shade(0xFFB6834C.toInt(), (n % 14) - 7)
                    }
                    // 11: Coal Ore
                    11 -> oreTile(px, py, n, 0xFF7D858E.toInt(), 0xFF1F2429.toInt())
                    // 12: Iron Ore
                    12 -> oreTile(px, py, n, 0xFF7D858E.toInt(), 0xFFD8B094.toInt())
                    // 13: Gold Ore
                    13 -> oreTile(px, py, n, 0xFF7D858E.toInt(), 0xFFFACC15.toInt())
                    // 14: Diamond Ore
                    14 -> oreTile(px, py, n, 0xFF7D858E.toInt(), 0xFF38BDF8.toInt())
                    // 15: Aether Crystal Ore
                    15 -> oreTile(px, py, n, 0xFF475569.toInt(), 0xFFA855F7.toInt())
                    // 16: Water
                    16 -> {
                        val wave = ((px + py * 2) % 8 == 0)
                        val base = if (wave) 0xCC48A8F0.toInt() else 0xC02578C8.toInt()
                        base
                    }
                    // 17: Lava
                    17 -> {
                        val bright = ((px * 3 + py * 5 + n) % 9 < 3)
                        if (bright) 0xFFFDE047.toInt() else shade(0xFFEA580C.toInt(), (n % 30) - 15)
                    }
                    // 18: Glass
                    18 -> {
                        val border = px == 0 || py == 0 || px == 15 || py == 15
                        val glint = (px == 2 && py in 2..4) || (px == 3 && py == 2)
                        when {
                            border -> 0xFFBAE6FD.toInt()
                            glint -> 0xFFFFFFFF.toInt()
                            else -> 0x44A5F3FC
                        }
                    }
                    // 19: Bricks
                    19 -> {
                        val mortar = py % 4 == 0 || (px % 8 == (if ((py / 4) % 2 == 0) 0 else 4))
                        if (mortar) 0xFFCBD5E1.toInt() else shade(0xFF9F3E32.toInt(), (n % 20) - 10)
                    }
                    // 20: Crafting Table top (grid)
                    20 -> {
                        val border = px == 0 || py == 0 || px == 15 || py == 15
                        val grid = px == 5 || px == 10 || py == 5 || py == 10
                        when {
                            border -> 0xFF5C3A1E.toInt()
                            grid -> 0xFF432812.toInt()
                            else -> shade(0xFFC28E56.toInt(), (n % 12) - 6)
                        }
                    }
                    // 21: Crafting Table side
                    21 -> {
                        if (py < 3) 0xFF5C3A1E.toInt()
                        else if (px in 4..6 && py in 5..11) 0xFF94A3B8.toInt()
                        else shade(0xFFA6733E.toInt(), (n % 16) - 8)
                    }
                    // 22: Furnace top
                    22 -> shade(0xFF64748B.toInt(), (n % 16) - 8)
                    // 23: Furnace front/side (glowing embers)
                    23 -> {
                        if (px in 4..11 && py in 9..13) 0xFFF97316.toInt()
                        else if (px in 3..12 && py in 3..6) 0xFF1E293B.toInt()
                        else shade(0xFF64748B.toInt(), (n % 20) - 10)
                    }
                    // 24: Chest top
                    24 -> if (px == 0 || py == 0 || px == 15 || py == 15) 0xFF4A2E14.toInt() else shade(0xFF9C6631.toInt(), (n % 12) - 6)
                    // 25: Chest side (gold latch)
                    25 -> {
                        if (px in 6..9 && py in 4..7) 0xFFFACC15.toInt()
                        else if (py == 4) 0xFF4A2E14.toInt()
                        else shade(0xFF9C6631.toInt(), (n % 14) - 7)
                    }
                    // 26: Snow top
                    26 -> shade(0xFFF1F5F9.toInt(), (n % 10) - 5)
                    // 27: Snow side
                    27 -> if (py < 4) shade(0xFFF1F5F9.toInt(), (n % 10) - 5) else shade(0xFF7D5536.toInt(), (n % 22) - 11)
                    // 28: Ice
                    28 -> if ((px + py) % 7 == 0) 0xDDF0F9FF.toInt() else 0xCC7DD3FC.toInt()
                    // 29: Obsidian
                    29 -> if (n % 9 == 0) 0xFF4C1D95.toInt() else shade(0xFF1B1626.toInt(), (n % 14) - 7)
                    // 30: Ancient Brick
                    30 -> {
                        val carved = (px == 3 || px == 12 || py == 3 || py == 12)
                        if (carved) 0xFF6B7280.toInt() else shade(0xFF9CA3AF.toInt(), (n % 18) - 9)
                    }
                    // 31: Volcanic Rock
                    31 -> if (n % 11 == 0) 0xFFEA580C.toInt() else shade(0xFF2B2121.toInt(), (n % 18) - 9)
                    // 32: Frost Stone
                    32 -> if (px % 8 == 0 || py % 8 == 0) 0xFFBAE6FD.toInt() else shade(0xFF3B6E8C.toInt(), (n % 16) - 8)
                    // 33: Dark Brick
                    33 -> if (py % 4 == 0 || px % 8 == 0) 0xFF111827.toInt() else shade(0xFF312E4A.toInt(), (n % 16) - 8)
                    // 34: Prismarine Brick
                    34 -> if ((px + py) % 6 == 0) 0xFF2DD4BF.toInt() else shade(0xFF0F766E.toInt(), (n % 18) - 9)
                    // 35: Mossy Brick
                    35 -> if (n % 5 == 0) 0xFF22C55E.toInt() else shade(0xFF6B7280.toInt(), (n % 20) - 10)
                    // 36: Void Stone
                    36 -> if ((px - 7) * (px - 7) + (py - 7) * (py - 7) < 10) 0xFFD946EF.toInt() else shade(0xFF170B2B.toInt(), (n % 16) - 8)
                    // 37: Glow Lantern / Torch Block
                    37 -> {
                        val frame = px == 0 || py == 0 || px == 15 || py == 15 || px == 1 || py == 1 || px == 14 || py == 14
                        if (frame) 0xFF475569.toInt() else 0xFFFDE047.toInt()
                    }
                    // 38: Rune Pressure Plate
                    38 -> if (px in 3..12 && py in 3..12) 0xFF38BDF8.toInt() else 0xFF6B7280.toInt()
                    // 39: Sealed Gate / Locked Door
                    39 -> {
                        if (px in 6..9 && py in 6..10) 0xFFFBBF24.toInt()
                        else if (px % 4 == 0) 0xFF1E293B.toInt()
                        else 0xFF581C87.toInt()
                    }
                    // 40: Boss Altar Top
                    40 -> {
                        val ring = abs(px - 7.5f) + abs(py - 7.5f)
                        if (ring < 4.5f) 0xFFF43F5E.toInt() else if (ring < 7f) 0xFFFBBF24.toInt() else 0xFF1E1B4B.toInt()
                    }
                    // 41: Boss Altar Side
                    41 -> if (py in 4..11 && px in 5..10) 0xFFF43F5E.toInt() else 0xFF1E1B4B.toInt()
                    // 42: Core Bedrock
                    42 -> shade(0xFF1E293B.toInt(), (n % 32) - 16)
                    // 43: Timber Ladder (vertical rails + horizontal rungs with alpha gaps)
                    43 -> {
                        val rail = px == 2 || px == 3 || px == 12 || px == 13
                        val rung = (py in 2..3 || py in 6..7 || py in 10..11 || py in 14..15) && px in 2..13
                        when {
                            rail -> shade(0xFF7C4E26.toInt(), (n % 12) - 6)
                            rung -> shade(0xFFB6834C.toInt(), (n % 12) - 6)
                            else -> 0x00000000
                        }
                    }
                    else -> 0xFFFF00FF.toInt()
                }
                bmp.setPixel(ox + px, oy + py, color)
            }
        }
    }

    private fun oreTile(px: Int, py: Int, n: Int, baseColor: Int, oreColor: Int): Int {
        val spot = ((px in 3..5 && py in 3..5) ||
            (px in 10..12 && py in 4..6) ||
            (px in 5..7 && py in 10..12) ||
            (px in 11..13 && py in 10..12)) && (n % 3 != 0)
        return if (spot) oreColor else shade(baseColor, (n % 20) - 10)
    }

    private fun shade(argb: Int, delta: Int): Int {
        val a = Color.alpha(argb)
        val r = (Color.red(argb) + delta).coerceIn(0, 255)
        val g = (Color.green(argb) + delta).coerceIn(0, 255)
        val b = (Color.blue(argb) + delta).coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    private fun hash(tile: Int, x: Int, y: Int): Int {
        var h = tile * 73856093 xor x * 19349663 xor y * 83492791
        h = (h xor (h ushr 13)) * 1274126177
        return abs(h xor (h ushr 16))
    }
}
