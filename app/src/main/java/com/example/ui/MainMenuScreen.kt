package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.WorldEntity
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCyan
import com.example.ui.theme.VoxelEmerald
import kotlin.math.roundToInt

@Composable
fun MainMenuScreen(
    worlds: List<WorldEntity>,
    settings: GameSettings,
    onCreateWorld: (String, String, GameMode) -> Unit,
    onLaunchWorld: (WorldEntity) -> Unit,
    onDeleteWorld: (String) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit
) {
    var worldName by remember { mutableStateOf("Aether Frontier") }
    var worldSeed by remember { mutableStateOf("409281") }
    var selectedMode by remember { mutableStateOf(GameMode.SURVIVAL) }
    var showSettings by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Hero background banner
        Image(
            painter = painterResource(id = R.drawable.img_voxel_hero_1796406536802),
            contentDescription = "VoxelQuest fantasy world panorama",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.25f),
                            ObsidianBg.copy(alpha = 0.72f),
                            ObsidianBg
                        )
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(top = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "VOXELQUEST",
                                style = MaterialTheme.typography.displayLarge,
                                color = VoxelEmerald
                            )
                            Text(
                                text = "3D Voxel Sandbox • 7 Dungeons & Bosses",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showSettings = !showSettings },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SlateSurface.copy(alpha = 0.85f))
                                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                                .testTag("menu_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Open Settings",
                                tint = VoxelAmber
                            )
                        }
                    }
                }
            }

            if (showSettings) {
                item {
                    Card(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        SettingsPanelContent(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onClose = { showSettings = false }
                        )
                    }
                }
            }

            // World Creation Card
            item {
                Card(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SlateSurface.copy(alpha = 0.96f)),
                    border = BorderStroke(1.dp, VoxelEmerald.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Explore, contentDescription = null, tint = VoxelEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "CREATE NEW WORLD",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = worldName,
                                onValueChange = { worldName = it },
                                label = { Text("World Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f).testTag("world_name_input")
                            )
                            OutlinedTextField(
                                value = worldSeed,
                                onValueChange = { worldSeed = it },
                                label = { Text("Seed") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("world_seed_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedMode == GameMode.SURVIVAL,
                                onClick = { selectedMode = GameMode.SURVIVAL },
                                label = { Text("Survival") },
                                leadingIcon = {
                                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier.testTag("mode_survival_chip")
                            )
                            FilterChip(
                                selected = selectedMode == GameMode.CREATIVE,
                                onClick = { selectedMode = GameMode.CREATIVE },
                                label = { Text("Creative") },
                                leadingIcon = {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier.testTag("mode_creative_chip")
                            )
                        }

                        Button(
                            onClick = { onCreateWorld(worldName, worldSeed, selectedMode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("create_world_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "GENERATE & ENTER WORLD",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF042F1E)
                            )
                        }
                    }
                }
            }

            // Saved Worlds Section
            item {
                Row(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SAVED WORLDS (${worlds.size})",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Stored Locally",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxelCyan
                    )
                }
            }

            if (worlds.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SlateSurface.copy(alpha = 0.65f)),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No saved realms yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap Generate & Enter World above to carve out biomes, caves, and 7 boss dungeons.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(worlds, key = { it.worldId }) { world ->
                    val bossCount = world.defeatedBossesCsv.split(",").count { it.isNotBlank() }
                    Card(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .clickable { onLaunchWorld(world) }
                            .testTag("saved_world_${world.worldId}"),
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = world.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${world.gameMode} • Seed ${world.seed} • Bosses $bossCount/7",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoxelAmber
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = { onDeleteWorld(world.worldId) },
                                    modifier = Modifier.size(48.dp).testTag("delete_world_${world.worldId}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete World",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                                Button(
                                    onClick = { onLaunchWorld(world) },
                                    modifier = Modifier.height(48.dp).testTag("play_world_${world.worldId}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsPanelContent(
    settings: GameSettings,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("GAME SETTINGS", style = MaterialTheme.typography.headlineSmall, color = VoxelAmber)
            OutlinedButton(onClick = onClose, modifier = Modifier.testTag("close_settings_button")) {
                Text("Done")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sound Effects", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = settings.sfxEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(sfxEnabled = v) } },
                modifier = Modifier.testTag("toggle_sfx")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ambient Music", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = settings.musicEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(musicEnabled = v) } },
                modifier = Modifier.testTag("toggle_music")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Invert Look Y-Axis", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = settings.invertY,
                onCheckedChange = { v -> onUpdateSettings { it.copy(invertY = v) } },
                modifier = Modifier.testTag("toggle_invert_y")
            )
        }

        Column {
            Text(
                "Render Distance: ${settings.renderDistance} chunks",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = settings.renderDistance.toFloat(),
                onValueChange = { v -> onUpdateSettings { it.copy(renderDistance = v.roundToInt().coerceIn(2, 5)) } },
                valueRange = 2f..5f,
                steps = 2
            )
        }

        Column {
            Text(
                "Look Sensitivity: ${(settings.lookSensitivity * 100).roundToInt()}%",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = settings.lookSensitivity,
                onValueChange = { v -> onUpdateSettings { it.copy(lookSensitivity = v) } },
                valueRange = 0.4f..2.2f
            )
        }
    }
}
