package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import com.example.game.GameItem
import com.example.game.HeroLoadoutConfig
import com.example.game.ItemCategory
import com.example.world.BlockType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun Color.shade(factor: Float): Color =
    if (factor >= 1f) lerp(this, Color.White, ((factor - 1f) * 0.65f).coerceIn(0f, 0.85f))
    else lerp(this, Color.Black, (1f - factor).coerceIn(0f, 0.9f))

@Composable
fun VoxelItemIcon(
    item: GameItem,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val base = Color(item.tintHex)
        val w = size.width
        val h = size.height
        val s = minOf(w, h)

        when (item.category) {
            ItemCategory.BLOCK -> drawBlockIcon(item, base, s)
            ItemCategory.SWORD -> drawSwordOrTridentIcon(item, base, s)
            ItemCategory.PICKAXE -> drawPickaxeIcon(base, s)
            ItemCategory.RANGED -> drawRangedIcon(item, base, s)
            ItemCategory.ARMOR -> drawArmorIcon(item, base, s)
            ItemCategory.FOOD -> drawFoodIcon(item, base, s)
            ItemCategory.KEY -> drawKeyIcon(base, s)
            ItemCategory.MATERIAL -> drawMaterialIcon(item, base, s)
        }
    }
}

private fun DrawScope.drawBlockIcon(item: GameItem, base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val block = item.placeBlock

    if (block == BlockType.LADDER) {
        val railW = s * 0.13f
        val leftX = cx - s * 0.28f
        val rightX = cx + s * 0.15f
        val railColor = base.shade(0.88f)
        val rungColor = base.shade(1.22f)
        drawRoundRect(railColor, Offset(leftX, cy - s * 0.42f), Size(railW, s * 0.84f), CornerRadius(2f, 2f))
        drawRoundRect(railColor, Offset(rightX, cy - s * 0.42f), Size(railW, s * 0.84f), CornerRadius(2f, 2f))
        for (i in -1..1) {
            val ry = cy + i * s * 0.24f - railW * 0.45f
            drawRoundRect(rungColor, Offset(leftX - s * 0.03f, ry), Size(s * 0.62f, railW * 0.9f), CornerRadius(2f, 2f))
        }
        return
    }

    if (block == BlockType.TORCH_BLOCK) {
        val stickW = s * 0.18f
        drawRoundRect(Color(0xFF8A5A36), Offset(cx - stickW * 0.5f, cy - s * 0.05f), Size(stickW, s * 0.47f), CornerRadius(2f, 2f))
        drawCircle(Color(0x44FDE047), radius = s * 0.34f, center = Offset(cx, cy - s * 0.18f))
        drawRoundRect(Color(0xFFF97316), Offset(cx - s * 0.14f, cy - s * 0.26f), Size(s * 0.28f, s * 0.26f), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFFFEF08A), Offset(cx - s * 0.09f, cy - s * 0.34f), Size(s * 0.18f, s * 0.22f), CornerRadius(4f, 4f))
        return
    }

    // Isometric 3D voxel cube
    val rx = s * 0.38f
    val ry = s * 0.20f
    val hSide = s * 0.38f
    val topY = cy - hSide * 0.52f
    val midY = topY + ry * 2f
    val botY = midY + hSide

    val topCol = when (block) {
        BlockType.GRASS -> Color(0xFF56C44D)
        BlockType.SNOW_GRASS -> Color(0xFFF8FAFC)
        BlockType.CRAFTING_TABLE -> Color(0xFFD99B58)
        else -> base.shade(1.24f)
    }
    val leftCol = when (block) {
        BlockType.GRASS, BlockType.SNOW_GRASS -> Color(0xFF7D5536)
        else -> base.shade(0.95f)
    }
    val rightCol = when (block) {
        BlockType.GRASS, BlockType.SNOW_GRASS -> Color(0xFF634127)
        else -> base.shade(0.72f)
    }

    val topPath = Path().apply {
        moveTo(cx, topY)
        lineTo(cx + rx, topY + ry)
        lineTo(cx, midY)
        lineTo(cx - rx, topY + ry)
        close()
    }
    val leftPath = Path().apply {
        moveTo(cx - rx, topY + ry)
        lineTo(cx, midY)
        lineTo(cx, botY)
        lineTo(cx - rx, botY - ry)
        close()
    }
    val rightPath = Path().apply {
        moveTo(cx, midY)
        lineTo(cx + rx, topY + ry)
        lineTo(cx + rx, botY - ry)
        lineTo(cx, botY)
        close()
    }

    drawPath(leftPath, leftCol)
    drawPath(rightPath, rightCol)
    drawPath(topPath, topCol)

    // Grass / Snow cap overhang strip
    if (block == BlockType.GRASS || block == BlockType.SNOW_GRASS) {
        val capH = hSide * 0.28f
        val capColor = if (block == BlockType.SNOW_GRASS) Color(0xFFF8FAFC) else Color(0xFF4ADE80)
        val capL = Path().apply {
            moveTo(cx - rx, topY + ry)
            lineTo(cx, midY)
            lineTo(cx, midY + capH)
            lineTo(cx - rx, topY + ry + capH)
            close()
        }
        val capR = Path().apply {
            moveTo(cx, midY)
            lineTo(cx + rx, topY + ry)
            lineTo(cx + rx, topY + ry + capH)
            lineTo(cx, midY + capH)
            close()
        }
        drawPath(capL, capColor.shade(0.95f))
        drawPath(capR, capColor.shade(0.78f))
    }

    // Special block accents
    when (block) {
        BlockType.FURNACE -> {
            drawRect(Color(0xFF1E293B), Offset(cx - rx * 0.68f, midY + hSide * 0.25f), Size(rx * 0.48f, hSide * 0.52f))
            drawRect(Color(0xFFF97316), Offset(cx - rx * 0.62f, midY + hSide * 0.42f), Size(rx * 0.36f, hSide * 0.30f))
        }
        BlockType.CHEST -> {
            drawLine(Color(0xFF334155), Offset(cx - rx, topY + ry + hSide * 0.34f), Offset(cx, midY + hSide * 0.34f), strokeWidth = s * 0.06f)
            drawLine(Color(0xFF334155), Offset(cx, midY + hSide * 0.34f), Offset(cx + rx, topY + ry + hSide * 0.34f), strokeWidth = s * 0.06f)
            drawRect(Color(0xFFFACC15), Offset(cx - rx * 0.55f, midY + hSide * 0.18f), Size(s * 0.11f, s * 0.14f))
        }
        BlockType.GLASS, BlockType.ICE -> {
            drawLine(Color.White.copy(alpha = 0.78f), Offset(cx - rx * 0.55f, midY + hSide * 0.2f), Offset(cx - rx * 0.15f, midY + hSide * 0.55f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.65f), Offset(cx - rx * 0.2f, topY + ry), Offset(cx + rx * 0.25f, topY + ry * 0.7f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
        }
        BlockType.BRICKS, BlockType.ANCIENT_BRICK, BlockType.DARK_BRICK, BlockType.PRISMARINE_BRICK, BlockType.MOSSY_BRICK -> {
            val mortar = Color.Black.copy(alpha = 0.32f)
            drawLine(mortar, Offset(cx - rx, topY + ry + hSide * 0.48f), Offset(cx, midY + hSide * 0.48f), strokeWidth = 1.5f)
            drawLine(mortar, Offset(cx, midY + hSide * 0.48f), Offset(cx + rx, topY + ry + hSide * 0.48f), strokeWidth = 1.5f)
        }
        BlockType.VOID_STONE, BlockType.OBSIDIAN, BlockType.VOLCANIC_ROCK -> {
            val glow = if (block == BlockType.VOLCANIC_ROCK) Color(0xFFFACC15) else Color(0xFFF0ABFC)
            drawCircle(glow, radius = s * 0.06f, center = Offset(cx - rx * 0.45f, midY + hSide * 0.35f))
            drawCircle(glow, radius = s * 0.045f, center = Offset(cx + rx * 0.42f, midY + hSide * 0.25f))
        }
        else -> {}
    }

    // Crisp rim outline
    val outline = Path().apply {
        moveTo(cx, topY)
        lineTo(cx + rx, topY + ry)
        lineTo(cx + rx, botY - ry)
        lineTo(cx, botY)
        lineTo(cx - rx, botY - ry)
        lineTo(cx - rx, topY + ry)
        close()
    }
    drawPath(outline, Color.White.copy(alpha = 0.35f), style = Stroke(width = 1.4f, join = StrokeJoin.Round))
}

private fun DrawScope.drawSwordOrTridentIcon(item: GameItem, base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    if (item.id == "trident_deep") {
        // 3-pronged Trident
        val shaft = Color(0xFF0F766E)
        drawLine(shaft, Offset(cx - s * 0.32f, cy + s * 0.34f), Offset(cx + s * 0.18f, cy - s * 0.16f), strokeWidth = s * 0.10f, cap = StrokeCap.Round)
        drawLine(base.shade(1.25f), Offset(cx + s * 0.04f, cy - s * 0.28f), Offset(cx + s * 0.32f, cy - s * 0.02f), strokeWidth = s * 0.11f, cap = StrokeCap.Round)
        drawLine(base.shade(1.35f), Offset(cx + s * 0.12f, cy - s * 0.12f), Offset(cx + s * 0.38f, cy - s * 0.38f), strokeWidth = s * 0.10f, cap = StrokeCap.Round)
        drawLine(base.shade(1.20f), Offset(cx + s * 0.04f, cy - s * 0.26f), Offset(cx + s * 0.22f, cy - s * 0.40f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
        drawLine(base.shade(1.20f), Offset(cx + s * 0.26f, cy - s * 0.04f), Offset(cx + s * 0.40f, cy - s * 0.22f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
        return
    }

    // Sword blade (bottom-left hilt to top-right tip)
    val tip = Offset(cx + s * 0.36f, cy - s * 0.36f)
    val baseBlade = Offset(cx - s * 0.10f, cy + s * 0.10f)
    val pommel = Offset(cx - s * 0.32f, cy + s * 0.32f)

    // Glow aura for Epic/Legendary/Mythic blades
    if (item.rarity.ordinal >= 2) {
        drawLine(base.copy(alpha = 0.32f), baseBlade, tip, strokeWidth = s * 0.24f, cap = StrokeCap.Round)
    }
    // Blade body & bright edge
    drawLine(base.shade(0.85f), baseBlade, tip, strokeWidth = s * 0.16f, cap = StrokeCap.Square)
    drawLine(base.shade(1.35f), Offset(baseBlade.x - s * 0.02f, baseBlade.y - s * 0.02f), tip, strokeWidth = s * 0.07f, cap = StrokeCap.Round)
    // Crossguard
    drawLine(
        Color(0xFFF59E0B),
        Offset(cx - s * 0.24f, cy - s * 0.02f),
        Offset(cx + s * 0.02f, cy + s * 0.24f),
        strokeWidth = s * 0.11f,
        cap = StrokeCap.Round
    )
    // Handle & pommel
    drawLine(Color(0xFF5C4033), baseBlade, pommel, strokeWidth = s * 0.09f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFFBBF24), radius = s * 0.07f, center = pommel)
}

private fun DrawScope.drawPickaxeIcon(base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    // Handle
    drawLine(
        Color(0xFF8A5A36),
        Offset(cx - s * 0.32f, cy + s * 0.32f),
        Offset(cx + s * 0.22f, cy - s * 0.22f),
        strokeWidth = s * 0.10f,
        cap = StrokeCap.Round
    )
    // Curved pickaxe head
    val headPath = Path().apply {
        moveTo(cx - s * 0.12f, cy - s * 0.36f)
        quadraticTo(cx + s * 0.22f, cy - s * 0.28f, cx + s * 0.36f, cy + s * 0.12f)
    }
    drawPath(headPath, base.shade(0.95f), style = Stroke(width = s * 0.14f, cap = StrokeCap.Round))
    drawPath(headPath, base.shade(1.35f), style = Stroke(width = s * 0.05f, cap = StrokeCap.Round))
}

private fun DrawScope.drawRangedIcon(item: GameItem, base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    if (item.id == "shadow_staff") {
        drawLine(Color(0xFF312E81), Offset(cx - s * 0.30f, cy + s * 0.34f), Offset(cx + s * 0.18f, cy - s * 0.18f), strokeWidth = s * 0.10f, cap = StrokeCap.Round)
        drawCircle(base.copy(alpha = 0.38f), radius = s * 0.23f, center = Offset(cx + s * 0.22f, cy - s * 0.22f))
        drawCircle(base.shade(1.25f), radius = s * 0.13f, center = Offset(cx + s * 0.22f, cy - s * 0.22f))
        drawCircle(Color.White, radius = s * 0.05f, center = Offset(cx + s * 0.19f, cy - s * 0.25f))
        return
    }
    // Bow + string + nocked arrow
    val bowPath = Path().apply {
        moveTo(cx - s * 0.26f, cy - s * 0.34f)
        quadraticTo(cx + s * 0.32f, cy - s * 0.28f, cx + s * 0.32f, cy + s * 0.30f)
    }
    drawPath(bowPath, base, style = Stroke(width = s * 0.10f, cap = StrokeCap.Round))
    drawLine(Color(0xFFE2E8F0), Offset(cx - s * 0.24f, cy - s * 0.32f), Offset(cx + s * 0.30f, cy + s * 0.28f), strokeWidth = s * 0.035f)
    drawLine(Color(0xFFFEF08A), Offset(cx - s * 0.10f, cy + s * 0.10f), Offset(cx + s * 0.32f, cy - s * 0.32f), strokeWidth = s * 0.06f, cap = StrokeCap.Round)
}

private fun DrawScope.drawArmorIcon(item: GameItem, base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f

    if (item.id == "frozen_crown") {
        val crown = Path().apply {
            moveTo(cx - s * 0.36f, cy + s * 0.24f)
            lineTo(cx - s * 0.36f, cy - s * 0.14f)
            lineTo(cx - s * 0.16f, cy + s * 0.04f)
            lineTo(cx, cy - s * 0.30f)
            lineTo(cx + s * 0.16f, cy + s * 0.04f)
            lineTo(cx + s * 0.36f, cy - s * 0.14f)
            lineTo(cx + s * 0.36f, cy + s * 0.24f)
            close()
        }
        drawPath(crown, base.shade(1.1f))
        drawPath(crown, Color.White.copy(alpha = 0.65f), style = Stroke(width = 1.8f, join = StrokeJoin.Round))
        drawCircle(Color.White, radius = s * 0.07f, center = Offset(cx, cy + s * 0.08f))
        return
    }

    // Armored Chestplate with shoulder pauldrons + chest core + trim
    val bodyW = s * 0.52f
    val bodyH = s * 0.64f
    val top = cy - bodyH * 0.45f

    // Shoulder pauldrons
    drawRoundRect(base.shade(0.85f), Offset(cx - s * 0.40f, top), Size(s * 0.22f, s * 0.24f), CornerRadius(4f, 4f))
    drawRoundRect(base.shade(0.85f), Offset(cx + s * 0.18f, top), Size(s * 0.22f, s * 0.24f), CornerRadius(4f, 4f))

    // Torso plate
    drawRoundRect(base.shade(1.05f), Offset(cx - bodyW * 0.5f, top + s * 0.05f), Size(bodyW, bodyH), CornerRadius(5f, 5f))
    // Collar cutout
    drawRect(Color(0xFF0F172A), Offset(cx - s * 0.11f, top + s * 0.04f), Size(s * 0.22f, s * 0.10f))
    // Glowing chest core
    drawRoundRect(Color.White.copy(alpha = 0.88f), Offset(cx - s * 0.08f, cy - s * 0.08f), Size(s * 0.16f, s * 0.16f), CornerRadius(3f, 3f))
    // Waist belt
    drawRect(Color(0xFFF59E0B), Offset(cx - bodyW * 0.5f, top + bodyH * 0.72f), Size(bodyW, s * 0.08f))
    drawRoundRect(Color.White.copy(alpha = 0.42f), Offset(cx - bodyW * 0.5f, top + s * 0.05f), Size(bodyW, bodyH), CornerRadius(5f, 5f), style = Stroke(1.5f))
}

private fun DrawScope.drawFoodIcon(item: GameItem, base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    if (item.id.contains("apple")) {
        drawCircle(base, radius = s * 0.30f, center = Offset(cx, cy + s * 0.06f))
        drawCircle(base.shade(1.4f), radius = s * 0.09f, center = Offset(cx - s * 0.10f, cy - s * 0.04f))
        drawLine(Color(0xFF78350F), Offset(cx, cy - s * 0.20f), Offset(cx + s * 0.04f, cy - s * 0.36f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
        drawCircle(Color(0xFF4ADE80), radius = s * 0.08f, center = Offset(cx + s * 0.12f, cy - s * 0.28f))
    } else {
        // Steak / Roast
        drawRoundRect(base, Offset(cx - s * 0.34f, cy - s * 0.22f), Size(s * 0.68f, s * 0.46f), CornerRadius(s * 0.18f, s * 0.18f))
        drawRoundRect(base.shade(1.30f), Offset(cx - s * 0.22f, cy - s * 0.12f), Size(s * 0.24f, s * 0.10f), CornerRadius(4f, 4f))
        drawCircle(Color(0xFFF1F5F9), radius = s * 0.08f, center = Offset(cx + s * 0.16f, cy + s * 0.04f))
    }
}

private fun DrawScope.drawKeyIcon(base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    drawCircle(base.copy(alpha = 0.28f), radius = s * 0.22f, center = Offset(cx - s * 0.16f, cy - s * 0.16f))
    drawCircle(base.shade(1.2f), radius = s * 0.15f, center = Offset(cx - s * 0.16f, cy - s * 0.16f), style = Stroke(width = s * 0.08f))
    drawLine(base.shade(1.1f), Offset(cx - s * 0.06f, cy - s * 0.06f), Offset(cx + s * 0.30f, cy + s * 0.30f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
    drawLine(base.shade(1.3f), Offset(cx + s * 0.16f, cy + s * 0.16f), Offset(cx + s * 0.04f, cy + s * 0.28f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
    drawLine(base.shade(1.3f), Offset(cx + s * 0.26f, cy + s * 0.26f), Offset(cx + s * 0.14f, cy + s * 0.38f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
}

private fun DrawScope.drawMaterialIcon(item: GameItem, base: Color, s: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    when (item.id) {
        "stick" -> {
            drawLine(base, Offset(cx - s * 0.32f, cy + s * 0.32f), Offset(cx + s * 0.32f, cy - s * 0.32f), strokeWidth = s * 0.12f, cap = StrokeCap.Round)
            drawLine(base.shade(1.3f), Offset(cx - s * 0.16f, cy + s * 0.16f), Offset(cx + s * 0.22f, cy - s * 0.22f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
        }
        "bone" -> {
            val boneCol = Color(0xFFF8FAFC)
            drawLine(boneCol, Offset(cx - s * 0.24f, cy + s * 0.24f), Offset(cx + s * 0.24f, cy - s * 0.24f), strokeWidth = s * 0.12f, cap = StrokeCap.Round)
            drawCircle(boneCol, radius = s * 0.08f, center = Offset(cx - s * 0.28f, cy + s * 0.18f))
            drawCircle(boneCol, radius = s * 0.08f, center = Offset(cx - s * 0.18f, cy + s * 0.28f))
            drawCircle(boneCol, radius = s * 0.08f, center = Offset(cx + s * 0.18f, cy - s * 0.28f))
            drawCircle(boneCol, radius = s * 0.08f, center = Offset(cx + s * 0.28f, cy - s * 0.18f))
        }
        "iron_ingot", "gold_ingot" -> {
            val ingot = Path().apply {
                moveTo(cx - s * 0.34f, cy + s * 0.06f)
                lineTo(cx - s * 0.10f, cy - s * 0.22f)
                lineTo(cx + s * 0.34f, cy - s * 0.12f)
                lineTo(cx + s * 0.12f, cy + s * 0.20f)
                close()
            }
            drawPath(ingot, base.shade(1.15f))
            drawPath(ingot, Color.White.copy(alpha = 0.55f), style = Stroke(1.5f))
            drawLine(base.shade(0.72f), Offset(cx - s * 0.34f, cy + s * 0.08f), Offset(cx + s * 0.12f, cy + s * 0.22f), strokeWidth = s * 0.10f, cap = StrokeCap.Round)
        }
        "diamond", "aether_crystal" -> {
            val gem = Path().apply {
                moveTo(cx, cy - s * 0.36f)
                lineTo(cx + s * 0.28f, cy)
                lineTo(cx, cy + s * 0.36f)
                lineTo(cx - s * 0.28f, cy)
                close()
            }
            drawPath(gem, base)
            val facet = Path().apply {
                moveTo(cx, cy - s * 0.20f)
                lineTo(cx + s * 0.14f, cy)
                lineTo(cx, cy + s * 0.20f)
                lineTo(cx - s * 0.14f, cy)
                close()
            }
            drawPath(facet, base.shade(1.45f))
            drawPath(gem, Color.White.copy(alpha = 0.65f), style = Stroke(1.5f))
        }
        else -> {
            // Raw ore nugget / coal / wool
            drawCircle(base, radius = s * 0.28f, center = Offset(cx, cy))
            drawCircle(base.shade(1.38f), radius = s * 0.10f, center = Offset(cx - s * 0.09f, cy - s * 0.08f))
            drawCircle(base.shade(1.25f), radius = s * 0.07f, center = Offset(cx + s * 0.10f, cy + s * 0.08f))
            drawCircle(Color.White.copy(alpha = 0.30f), radius = s * 0.28f, center = Offset(cx, cy), style = Stroke(1.4f))
        }
    }
}

private data class PreviewBox(
    val x: Float, val y: Float, val z: Float,
    val sx: Float, val sy: Float, val sz: Float,
    val color: Color,
    val rotX: Float = 0f
)

private data class ProjectedFace(
    val depth: Float,
    val pts: List<Offset>,
    val color: Color
)

/**
 * Interactive 360-degree 3D-projected Voxel Knight & Gear Viewer for the Inventory & Gear screen.
 * Shows the player's equipped armor, helmet/crown, and currently held weapon/tool/block in real time.
 */
@Composable
fun VoxelHeroGearPreview(
    equippedArmor: GameItem?,
    heldItem: GameItem?,
    heroLoadout: HeroLoadoutConfig? = null,
    modifier: Modifier = Modifier
) {
    var yawDeg by remember { mutableFloatStateOf(24f) }
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var prev = 0L
        while (true) {
            withFrameNanos { ns ->
                if (prev != 0L) {
                    animTime += ((ns - prev) / 1_000_000_000f).coerceAtMost(0.05f)
                }
                prev = ns
            }
        }
    }

    val armorColor = equippedArmor?.let { Color(it.tintHex) }
        ?: heroLoadout?.skin?.plateColorHex?.let { Color(it) }
        ?: Color(0xFF475569)
    val accentColor = when (equippedArmor?.id) {
        "guardian_armor" -> Color(0xFFFDE047)
        "jungle_armor" -> Color(0xFF86EFAC)
        "frozen_crown" -> Color(0xFFE0F2FE)
        "ocean_armor" -> Color(0xFF5EEAD4)
        "flame_armor" -> Color(0xFFFACC15)
        "dark_armor" -> Color(0xFFC084FC)
        "void_armor" -> Color(0xFFF472B6)
        "diamond_armor" -> Color(0xFFBAE6FD)
        else -> heroLoadout?.visor?.glowColorHex?.let { Color(it) } ?: Color(0xFF38BDF8)
    }
    val darkSteel = armorColor.shade(0.68f)
    val bootColor = Color(0xFF1E293B)
    val trimGold = heroLoadout?.skin?.trimColorHex?.let { Color(it) } ?: Color(0xFFF59E0B)
    val capeStyle = heroLoadout?.capeStyleId ?: "knight"
    val isCrown = equippedArmor?.id == "frozen_crown"
    val weaponColor = heldItem?.let { Color(it.tintHex) } ?: Color(0xFF22D3EE)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { change, dragAmount ->
                change.consume()
                yawDeg = (yawDeg + dragAmount * 0.7f) % 360f
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.54f

        // Bright studio radial spotlight behind the 3D knight
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.25f), Color(0xFF0B121E)),
                center = Offset(cx, cy * 0.9f),
                radius = maxOf(w, h) * 0.65f
            )
        )

        val breath = sin(animTime * 2.2f) * 0.025f
        val swayYaw = yawDeg + sin(animTime * 0.9f) * 8f

        val boxes = mutableListOf(
            // Pedestal disc
            PreviewBox(0f, -0.06f, 0f, 1.35f, 0.12f, 1.35f, Color(0xFF1E293B)),
            PreviewBox(0f, 0.01f, 0f, 0.96f, 0.04f, 0.96f, accentColor),
            // Boots & Legs
            PreviewBox(-0.14f, 0.14f, 0f, 0.22f, 0.26f, 0.26f, bootColor),
            PreviewBox(0.14f, 0.14f, 0f, 0.22f, 0.26f, 0.26f, bootColor),
            PreviewBox(-0.14f, 0.44f, 0f, 0.21f, 0.38f, 0.22f, armorColor),
            PreviewBox(0.14f, 0.44f, 0f, 0.21f, 0.38f, 0.22f, armorColor),
            // Torso + Belt + Glowing Core
            PreviewBox(0f, 0.96f + breath, 0f, 0.56f, 0.70f, 0.32f, armorColor),
            PreviewBox(0f, 0.68f + breath, 0f, 0.59f, 0.10f, 0.34f, trimGold),
            PreviewBox(0f, 1.00f + breath, 0.15f, 0.24f, 0.24f, 0.06f, accentColor),
            // Pauldrons + Rare Armor Wing Fins
            PreviewBox(-0.37f, 1.24f + breath, 0f, 0.24f, 0.18f, 0.32f, darkSteel),
            PreviewBox(0.37f, 1.24f + breath, 0f, 0.24f, 0.18f, 0.32f, darkSteel),
            // Arms
            PreviewBox(-0.37f, 0.95f + breath, 0f, 0.18f, 0.48f, 0.18f, armorColor),
            PreviewBox(0.37f, 0.95f + breath, 0.10f, 0.18f, 0.48f, 0.18f, armorColor, rotX = -22f),
            // Head & Visor
            PreviewBox(0f, 1.54f + breath, 0f, 0.44f, 0.44f, 0.44f, darkSteel),
            PreviewBox(0f, 1.55f + breath, 0.22f, 0.34f, 0.11f, 0.05f, accentColor)
        )

        when (capeStyle) {
            "none" -> {}
            "winged" -> {
                boxes += PreviewBox(-0.34f, 1.02f + breath, -0.24f, 0.52f, 0.68f, 0.05f, darkSteel)
                boxes += PreviewBox(0.34f, 1.02f + breath, -0.24f, 0.52f, 0.68f, 0.05f, darkSteel)
                boxes += PreviewBox(-0.42f, 1.12f + breath, -0.27f, 0.38f, 0.16f, 0.05f, accentColor)
                boxes += PreviewBox(0.42f, 1.12f + breath, -0.27f, 0.38f, 0.16f, 0.05f, accentColor)
            }
            "royal" -> {
                boxes += PreviewBox(0f, 0.92f + breath, -0.22f, 0.52f, 0.78f, 0.05f, armorColor)
                boxes += PreviewBox(0f, 0.58f + breath, -0.24f, 0.48f, 0.12f, 0.06f, trimGold)
            }
            "shadow" -> {
                boxes += PreviewBox(0f, 0.94f + breath, -0.22f, 0.34f, 0.70f, 0.045f, Color(0xFF1E1B2E))
                boxes += PreviewBox(0f, 0.64f + breath, -0.24f, 0.22f, 0.14f, 0.05f, accentColor)
            }
            else -> {
                boxes += PreviewBox(0f, 0.92f + breath, -0.21f, 0.44f, 0.72f, 0.05f, darkSteel)
                boxes += PreviewBox(0f, 0.60f + breath, -0.23f, 0.40f, 0.11f, 0.05f, accentColor)
            }
        }

        if (equippedArmor?.id in listOf("guardian_armor", "flame_armor", "void_armor")) {
            boxes += PreviewBox(-0.46f, 1.35f + breath, 0f, 0.09f, 0.18f, 0.22f, accentColor)
            boxes += PreviewBox(0.46f, 1.35f + breath, 0f, 0.09f, 0.18f, 0.22f, accentColor)
        }

        if (isCrown) {
            boxes += PreviewBox(-0.14f, 1.84f + breath, 0f, 0.09f, 0.18f, 0.09f, accentColor)
            boxes += PreviewBox(0f, 1.88f + breath, 0f, 0.11f, 0.24f, 0.11f, Color.White)
            boxes += PreviewBox(0.14f, 1.84f + breath, 0f, 0.09f, 0.18f, 0.09f, accentColor)
        } else {
            boxes += PreviewBox(0f, 1.76f + breath, 0f, 0.48f, 0.08f, 0.48f, armorColor)
            boxes += PreviewBox(0f, 1.83f + breath, -0.02f, 0.10f, 0.13f, 0.34f, accentColor)
        }

        // Held item in right hand — distinct 3D geometry for every item category & block type
        when (heldItem?.category) {
            ItemCategory.PICKAXE -> {
                boxes += PreviewBox(0.39f, 0.88f + breath, 0.36f, 0.07f, 0.62f, 0.07f, Color(0xFF8A5A36), rotX = 48f)
                boxes += PreviewBox(0.39f, 1.12f + breath, 0.56f, 0.46f, 0.10f, 0.10f, weaponColor, rotX = 48f)
            }
            ItemCategory.RANGED -> {
                if (heldItem.id == "nature_bow") {
                    boxes += PreviewBox(0.39f, 0.90f + breath, 0.36f, 0.07f, 0.56f, 0.07f, weaponColor, rotX = 12f)
                    boxes += PreviewBox(0.39f, 0.90f + breath, 0.25f, 0.02f, 0.58f, 0.02f, Color(0xFFE2E8F0), rotX = 12f)
                    boxes += PreviewBox(0.39f, 0.90f + breath, 0.44f, 0.05f, 0.05f, 0.42f, Color(0xFFFDE047))
                } else {
                    boxes += PreviewBox(0.39f, 0.92f + breath, 0.34f, 0.07f, 0.78f, 0.07f, Color(0xFF312E81), rotX = 32f)
                    boxes += PreviewBox(0.39f, 1.24f + breath, 0.52f, 0.20f, 0.20f, 0.20f, weaponColor, rotX = 32f)
                }
            }
            ItemCategory.ARMOR -> {
                if (heldItem.id == "frozen_crown") {
                    boxes += PreviewBox(0.40f, 0.78f + breath, 0.28f, 0.28f, 0.09f, 0.28f, weaponColor)
                    boxes += PreviewBox(0.31f, 0.88f + breath, 0.36f, 0.07f, 0.14f, 0.07f, Color.White)
                    boxes += PreviewBox(0.40f, 0.91f + breath, 0.36f, 0.08f, 0.18f, 0.08f, Color.White)
                    boxes += PreviewBox(0.49f, 0.88f + breath, 0.36f, 0.07f, 0.14f, 0.07f, Color.White)
                } else {
                    boxes += PreviewBox(0.40f, 0.82f + breath, 0.28f, 0.28f, 0.34f, 0.18f, weaponColor)
                    boxes += PreviewBox(0.40f, 0.84f + breath, 0.38f, 0.12f, 0.12f, 0.05f, Color.White)
                }
            }
            ItemCategory.FOOD -> {
                if (heldItem.id.contains("apple")) {
                    boxes += PreviewBox(0.40f, 0.78f + breath, 0.28f, 0.24f, 0.22f, 0.24f, weaponColor)
                    boxes += PreviewBox(0.40f, 0.92f + breath, 0.28f, 0.05f, 0.09f, 0.05f, Color(0xFF78350F))
                    boxes += PreviewBox(0.46f, 0.92f + breath, 0.28f, 0.10f, 0.04f, 0.07f, Color(0xFF4ADE80))
                } else {
                    boxes += PreviewBox(0.40f, 0.78f + breath, 0.28f, 0.30f, 0.12f, 0.22f, weaponColor)
                    boxes += PreviewBox(0.46f, 0.82f + breath, 0.30f, 0.09f, 0.05f, 0.09f, Color(0xFFF8FAFC))
                }
            }
            ItemCategory.KEY -> {
                boxes += PreviewBox(0.40f, 0.72f + breath, 0.28f, 0.18f, 0.18f, 0.06f, weaponColor)
                boxes += PreviewBox(0.40f, 0.96f + breath, 0.34f, 0.06f, 0.36f, 0.06f, weaponColor, rotX = 24f)
                boxes += PreviewBox(0.48f, 1.08f + breath, 0.38f, 0.12f, 0.06f, 0.06f, weaponColor, rotX = 24f)
            }
            ItemCategory.MATERIAL -> {
                when (heldItem.id) {
                    "stick", "bone" -> {
                        val matCol = if (heldItem.id == "bone") Color(0xFFF8FAFC) else weaponColor
                        boxes += PreviewBox(0.40f, 0.88f + breath, 0.32f, 0.07f, 0.50f, 0.07f, matCol, rotX = 35f)
                    }
                    "iron_ingot", "gold_ingot" -> {
                        boxes += PreviewBox(0.40f, 0.76f + breath, 0.28f, 0.28f, 0.10f, 0.16f, weaponColor)
                        boxes += PreviewBox(0.40f, 0.82f + breath, 0.28f, 0.20f, 0.06f, 0.12f, Color.White)
                    }
                    "diamond", "aether_crystal" -> {
                        boxes += PreviewBox(0.40f, 0.84f + breath, 0.28f, 0.18f, 0.32f, 0.18f, weaponColor, rotX = 16f)
                    }
                    else -> {
                        boxes += PreviewBox(0.40f, 0.78f + breath, 0.28f, 0.22f, 0.20f, 0.22f, weaponColor)
                    }
                }
            }
            ItemCategory.BLOCK -> {
                when (heldItem.placeBlock) {
                    BlockType.TORCH_BLOCK -> {
                        boxes += PreviewBox(0.40f, 0.82f + breath, 0.30f, 0.08f, 0.38f, 0.08f, Color(0xFF8A5A36), rotX = 22f)
                        boxes += PreviewBox(0.40f, 1.04f + breath, 0.36f, 0.13f, 0.14f, 0.13f, Color(0xFFFDE047), rotX = 22f)
                    }
                    BlockType.LADDER -> {
                        boxes += PreviewBox(0.32f, 0.84f + breath, 0.28f, 0.05f, 0.44f, 0.05f, Color(0xFF7C4E26))
                        boxes += PreviewBox(0.48f, 0.84f + breath, 0.28f, 0.05f, 0.44f, 0.05f, Color(0xFF7C4E26))
                        boxes += PreviewBox(0.40f, 0.84f + breath, 0.28f, 0.22f, 0.05f, 0.05f, weaponColor)
                    }
                    BlockType.CRAFTING_TABLE -> {
                        boxes += PreviewBox(0.40f, 0.78f + breath, 0.28f, 0.28f, 0.24f, 0.28f, weaponColor)
                        boxes += PreviewBox(0.40f, 0.91f + breath, 0.28f, 0.29f, 0.05f, 0.29f, Color(0xFF5C3A1E))
                    }
                    BlockType.FURNACE -> {
                        boxes += PreviewBox(0.40f, 0.80f + breath, 0.28f, 0.28f, 0.28f, 0.28f, weaponColor)
                        boxes += PreviewBox(0.40f, 0.75f + breath, 0.42f, 0.15f, 0.11f, 0.04f, Color(0xFFF97316))
                    }
                    BlockType.CHEST -> {
                        boxes += PreviewBox(0.40f, 0.78f + breath, 0.28f, 0.28f, 0.24f, 0.24f, weaponColor)
                        boxes += PreviewBox(0.40f, 0.81f + breath, 0.40f, 0.07f, 0.09f, 0.04f, Color(0xFFFACC15))
                    }
                    else -> {
                        boxes += PreviewBox(0.40f, 0.80f + breath, 0.28f, 0.28f, 0.28f, 0.28f, weaponColor)
                    }
                }
            }
            else -> {
                if (heldItem?.id == "trident_deep") {
                    boxes += PreviewBox(0.39f, 0.92f + breath, 0.36f, 0.06f, 0.78f, 0.06f, Color(0xFF0F766E), rotX = 40f)
                    boxes += PreviewBox(0.39f, 1.24f + breath, 0.62f, 0.30f, 0.06f, 0.06f, Color(0xFFFACC15), rotX = 40f)
                    boxes += PreviewBox(0.39f, 1.36f + breath, 0.72f, 0.06f, 0.26f, 0.06f, weaponColor, rotX = 40f)
                } else {
                    boxes += PreviewBox(0.39f, 0.74f + breath, 0.26f, 0.26f, 0.07f, 0.09f, trimGold, rotX = 42f)
                    boxes += PreviewBox(0.39f, 1.06f + breath, 0.46f, 0.11f, 0.78f, 0.05f, weaponColor, rotX = 42f)
                }
            }
        }

        val yawRad = (swayYaw * PI / 180.0).toFloat()
        val pitchRad = (14f * PI / 180.0).toFloat()
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)
        val scalePx = minOf(w, h) * 0.37f
        val camDist = 5.4f

        val faces = ArrayList<ProjectedFace>(boxes.size * 3)

        fun transformPoint(vx: Float, vy: Float, vz: Float): Triple<Float, Float, Float> {
            // World Y centered at hero waist (0.90)
            val wy = vy - 0.90f
            val rx = vx * cosY + vz * sinY
            val rz1 = -vx * sinY + vz * cosY
            val ry = wy * cosP - rz1 * sinP
            val rz = wy * sinP + rz1 * cosP
            return Triple(rx, ry, rz)
        }

        val unitCorners = arrayOf(
            floatArrayOf(-0.5f, -0.5f, -0.5f),
            floatArrayOf(0.5f, -0.5f, -0.5f),
            floatArrayOf(0.5f, 0.5f, -0.5f),
            floatArrayOf(-0.5f, 0.5f, -0.5f),
            floatArrayOf(-0.5f, -0.5f, 0.5f),
            floatArrayOf(0.5f, -0.5f, 0.5f),
            floatArrayOf(0.5f, 0.5f, 0.5f),
            floatArrayOf(-0.5f, 0.5f, 0.5f)
        )
        val boxFaceIndices = arrayOf(
            intArrayOf(3, 2, 6, 7) to 1.24f, // +Y top
            intArrayOf(4, 5, 6, 7) to 1.05f, // +Z front
            intArrayOf(1, 0, 3, 2) to 0.90f, // -Z back
            intArrayOf(5, 1, 2, 6) to 0.82f, // +X right
            intArrayOf(0, 4, 7, 3) to 0.86f, // -X left
            intArrayOf(0, 1, 5, 4) to 0.65f  // -Y bottom
        )

        for (b in boxes) {
            val rxRad = (b.rotX * PI / 180.0).toFloat()
            val cRx = cos(rxRad)
            val sRx = sin(rxRad)

            val proj = Array(8) { idx ->
                val lx = unitCorners[idx][0] * b.sx
                val ly0 = unitCorners[idx][1] * b.sy
                val lz0 = unitCorners[idx][2] * b.sz
                val ly = ly0 * cRx - lz0 * sRx
                val lz = ly0 * sRx + lz0 * cRx
                val (tx, ty, tz) = transformPoint(b.x + lx, b.y + ly, b.z + lz)
                val perspective = camDist / (camDist - tz).coerceAtLeast(1.2f)
                Triple(cx + tx * scalePx * perspective, cy - ty * scalePx * perspective, tz)
            }

            for ((indices, shadeFactor) in boxFaceIndices) {
                val p0 = proj[indices[0]]
                val p1 = proj[indices[1]]
                val p2 = proj[indices[2]]
                val p3 = proj[indices[3]]
                // 2D cross product backface cull (screen Y points down)
                val cross = (p1.first - p0.first) * (p2.second - p0.second) - (p1.second - p0.second) * (p2.first - p0.first)
                if (cross < 0f) {
                    val avgZ = (p0.third + p1.third + p2.third + p3.third) * 0.25f
                    faces += ProjectedFace(
                        depth = avgZ,
                        pts = listOf(
                            Offset(p0.first, p0.second),
                            Offset(p1.first, p1.second),
                            Offset(p2.first, p2.second),
                            Offset(p3.first, p3.second)
                        ),
                        color = b.color.shade(shadeFactor)
                    )
                }
            }
        }

        faces.sortBy { it.depth }
        for (f in faces) {
            val path = Path().apply {
                moveTo(f.pts[0].x, f.pts[0].y)
                lineTo(f.pts[1].x, f.pts[1].y)
                lineTo(f.pts[2].x, f.pts[2].y)
                lineTo(f.pts[3].x, f.pts[3].y)
                close()
            }
            drawPath(path, f.color)
            drawPath(path, Color.Black.copy(alpha = 0.22f), style = Stroke(width = 0.9f))
        }
    }
}
