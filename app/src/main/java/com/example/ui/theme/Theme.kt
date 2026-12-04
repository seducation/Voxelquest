package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VoxelDarkColorScheme = darkColorScheme(
    primary = VoxelEmerald,
    onPrimary = Color(0xFF042F1E),
    primaryContainer = Color(0xFF0B3B2A),
    onPrimaryContainer = VoxelEmerald,
    secondary = VoxelAmber,
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = Color(0xFF3D2807),
    onSecondaryContainer = VoxelAmber,
    tertiary = VoxelCyan,
    onTertiary = Color(0xFF052436),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = SlateBorder,
    error = VoxelCrimson,
    onError = Color.White
)

private val VoxelLightColorScheme = lightColorScheme(
    primary = VoxelEmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = VoxelAmber,
    onSecondary = Color.White,
    tertiary = VoxelCyan,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFFCBD5E1),
    error = VoxelCrimson,
    onError = Color.White
)

val VoxelShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VoxelQuestTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) VoxelDarkColorScheme else VoxelLightColorScheme,
        typography = VoxelTypography,
        shapes = VoxelShapes,
        content = content
    )
}
