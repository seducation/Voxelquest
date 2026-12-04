package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ImageSizeOption
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.game.ActiveModal
import com.example.game.AiPanelUiState
import com.example.game.GameSimulation
import com.example.game.HudState
import com.example.multiplayer.ChatMessage
import com.example.multiplayer.MultiplayerEngine
import com.example.multiplayer.MultiplayerState
import com.example.render.VoxelGLRenderer
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCrimson
import com.example.ui.theme.VoxelCyan
import com.example.ui.theme.VoxelEmerald
import com.example.ui.theme.VoxelViolet
import kotlin.math.roundToInt

@Composable
fun GameViewportScreen(
    sim: GameSimulation,
    settings: GameSettings,
    aiState: AiPanelUiState,
    selectedImageSize: ImageSizeOption,
    multiplayerState: MultiplayerState,
    chatMessages: List<ChatMessage>,
    multiplayerEngine: MultiplayerEngine,
    onAttachRenderer: (VoxelGLRenderer) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onSelectImageSize: (ImageSizeOption) -> Unit,
    onRunScout: () -> Unit,
    onRunBlueprint: (String) -> Unit,
    onRunConceptArt: (String) -> Unit,
    onSaveNow: () -> Unit,
    onSaveAndExit: () -> Unit
) {
    val hud by sim.hudState.collectAsStateWithLifecycle()

    BackHandler {
        if (hud.activeModal != ActiveModal.NONE) {
            sim.setModal(ActiveModal.NONE)
        } else {
            sim.setModal(ActiveModal.PAUSE)
        }
    }

    val renderer = remember(sim.worldId) {
        VoxelGLRenderer(
            worldProvider = { sim.worldManager },
            snapshotProvider = { sim.buildRenderSnapshot(settings) }
        ).also { onAttachRenderer(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D OpenGL Voxel Viewport
        var glViewRef: GLSurfaceView? = remember { null }
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(settings.lookSensitivity, settings.invertY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        sim.lookDelta(
                            dx = dragAmount.x,
                            dy = dragAmount.y,
                            sensitivity = settings.lookSensitivity,
                            invertY = settings.invertY
                        )
                    }
                }
        )

        DisposableEffect(Unit) {
            onDispose { glViewRef?.onPause() }
        }

        // Center Crosshair & Mining Indicator
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .border(2.dp, Color.White.copy(alpha = 0.88f), CircleShape)
            )
            if (hud.miningProgress > 0.02f) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { hud.miningProgress },
                    modifier = Modifier.width(64.dp).height(5.dp).clip(RoundedCornerShape(4.dp)),
                    color = VoxelAmber,
                    trackColor = Color.Black.copy(alpha = 0.5f)
                )
            }
            hud.targetBlockName?.let { blockName ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = blockName,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // HUD Layer with safe insets
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Biome, Coords, Quick Menu Buttons, Boss Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Location & Day/Night Chip
                    Surface(
                        color = SlateSurface.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isNight = hud.timeOfDay > 0.55f || hud.timeOfDay < 0.05f
                            Icon(
                                imageVector = if (isNight) Icons.Default.NightsStay else Icons.Default.WbSunny,
                                contentDescription = "Time of day",
                                tint = if (isNight) VoxelCyan else VoxelAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = hud.currentDungeon?.displayName ?: hud.currentBiome.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (hud.currentDungeon != null) VoxelAmber else VoxelEmerald,
                                    maxLines = 1
                                )
                                Text(
                                    text = "X:${hud.playerX.roundToInt()} Y:${hud.playerY.roundToInt()} Z:${hud.playerZ.roundToInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Top Right Utility Bar
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudIconButton(Icons.Default.Explore, "Dungeons", VoxelAmber, "hud_dungeons_btn") {
                            sim.setModal(ActiveModal.DUNGEONS)
                        }
                        HudIconButton(Icons.Default.AutoAwesome, "AI Oracle", VoxelViolet, "hud_ai_btn") {
                            sim.setModal(ActiveModal.AI_ORACLE)
                        }
                        HudIconButton(Icons.Default.Group, "Multiplayer", VoxelCyan, "hud_mp_btn") {
                            sim.setModal(ActiveModal.MULTIPLAYER)
                        }
                        HudIconButton(Icons.Default.Backpack, "Inventory", VoxelEmerald, "hud_inv_btn") {
                            sim.setModal(ActiveModal.INVENTORY)
                        }
                        HudIconButton(Icons.Default.Pause, "Pause", Color.White, "hud_pause_btn") {
                            sim.setModal(ActiveModal.PAUSE)
                        }
                    }
                }

                // Boss Health Bar when fighting any Dungeon Boss
                hud.activeBossName?.let { bossName ->
                    Card(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).align(Alignment.CenterHorizontally),
                        colors = CardDefaults.cardColors(containerColor = Color(0xCC2A0B18)),
                        border = BorderStroke(1.5.dp, VoxelCrimson)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "$bossName • ${hud.activeBossTitle.orEmpty()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "Phase ${hud.activeBossPhase} (${hud.activeBossHp.roundToInt()}/${hud.activeBossMaxHp.roundToInt()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoxelAmber
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (hud.activeBossHp / hud.activeBossMaxHp).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = VoxelCrimson,
                                trackColor = Color.Black.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                // Event / Loot / Gate Status Banner
                hud.statusBanner?.let { msg ->
                    Surface(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        color = SlateSurface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, VoxelAmber)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VoxelAmber,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Bottom HUD: Controls + Survival Bars + 9-Slot Hotbar
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Left: Movement Pad (D-Pad + Sprint)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HoldButton(
                            icon = Icons.Default.ArrowUpward,
                            label = "W",
                            tag = "ctrl_forward",
                            onPress = { sim.inputForward = 1f },
                            onRelease = { sim.inputForward = 0f }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HoldButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                label = "A",
                                tag = "ctrl_left",
                                onPress = { sim.inputStrafe = -1f },
                                onRelease = { sim.inputStrafe = 0f }
                            )
                            HoldButton(
                                icon = Icons.Default.ArrowDownward,
                                label = "S",
                                tag = "ctrl_back",
                                onPress = { sim.inputForward = -1f },
                                onRelease = { sim.inputForward = 0f }
                            )
                            HoldButton(
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                label = "D",
                                tag = "ctrl_right",
                                onPress = { sim.inputStrafe = 1f },
                                onRelease = { sim.inputStrafe = 0f }
                            )
                        }
                        Surface(
                            color = if (hud.isSprinting) VoxelAmber else SlateSurface.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .height(36.dp)
                                .clickable { sim.toggleSprint() }
                                .padding(horizontal = 10.dp)
                                .testTag("ctrl_sprint")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = if (hud.isSprinting) "SPRINT ON" else "SPRINT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.isSprinting) Color.Black else Color.White
                                )
                            }
                        }
                    }

                    // Right: Break/Attack, Place/Use, Jump/Fly
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (hud.gameMode == GameMode.CREATIVE) {
                                HudIconButton(
                                    icon = Icons.Default.Flight,
                                    desc = "Toggle Fly",
                                    tint = if (hud.isFlying) VoxelCyan else Color.White,
                                    tag = "ctrl_fly"
                                ) { sim.toggleFlight() }

                                HoldButton(
                                    icon = Icons.Default.ArrowDownward,
                                    label = "DN",
                                    tag = "ctrl_descend",
                                    onPress = { sim.inputDescendHeld = true },
                                    onRelease = { sim.inputDescendHeld = false }
                                )
                            }
                            HoldButton(
                                icon = Icons.Default.ArrowUpward,
                                label = if (hud.isFlying) "UP" else "JMP",
                                tag = "ctrl_jump",
                                onPress = { sim.inputJumpHeld = true },
                                onRelease = { sim.inputJumpHeld = false }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Break / Attack (tap or hold)
                            Surface(
                                color = VoxelCrimson.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(width = 74.dp, height = 54.dp)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                sim.isMiningHeld = true
                                                tryAwaitRelease()
                                                sim.isMiningHeld = false
                                            },
                                            onTap = { sim.attackOrTapBreak() }
                                        )
                                    }
                                    .testTag("ctrl_break_attack")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Construction, contentDescription = "Break or Attack", tint = Color.White, modifier = Modifier.size(20.dp))
                                    Text("MINE/HIT", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }

                            // Place / Interact / Eat
                            Surface(
                                color = VoxelEmerald.copy(alpha = 0.90f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(width = 74.dp, height = 54.dp)
                                    .clickable { sim.placeOrInteract() }
                                    .testTag("ctrl_place_use")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = "Place or Use", tint = Color(0xFF042F1E), modifier = Modifier.size(20.dp))
                                    Text("USE/PUT", style = MaterialTheme.typography.labelSmall, color = Color(0xFF042F1E))
                                }
                            }
                        }
                    }
                }

                // Survival Health & Hunger Bars
                if (hud.gameMode == GameMode.SURVIVAL) {
                    Row(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).align(Alignment.CenterHorizontally),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatBar(
                            icon = Icons.Default.Favorite,
                            label = "HP ${hud.health.roundToInt()}/20",
                            fraction = hud.health / hud.maxHealth,
                            color = VoxelCrimson,
                            modifier = Modifier.weight(1f)
                        )
                        StatBar(
                            icon = Icons.Default.Restaurant,
                            label = "Food ${hud.hunger.roundToInt()}/20",
                            fraction = hud.hunger / hud.maxHunger,
                            color = VoxelAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 9-Slot Hotbar
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SlateSurface.copy(alpha = 0.9f))
                        .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (i in 0 until 9) {
                        val slot = hud.hotbar.getOrNull(i)
                        val selected = hud.selectedSlot == i
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) Color(0xFF334155) else Color(0xFF131B24))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) VoxelAmber else SlateBorder,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { sim.selectHotbarSlot(i) }
                                .testTag("hotbar_slot_$i"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (slot != null) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(slot.item.tintHex))
                                )
                                if (slot.count > 1) {
                                    Text(
                                        text = "${slot.count}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(1.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "${i + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Respawn Overlay
        if (hud.isDead) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB3B0612)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(2.dp, VoxelCrimson),
                    modifier = Modifier.widthIn(max = 360.dp).padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("YOU FELL IN BATTLE", style = MaterialTheme.typography.headlineSmall, color = VoxelCrimson)
                        Text(
                            hud.statusBanner ?: "Your health reached zero.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = { sim.respawnPlayer() },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("respawn_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald)
                        ) {
                            Text("Respawn at Camp", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Active Modal Dialog Overlay
        GameModalHost(
            hud = hud,
            sim = sim,
            settings = settings,
            aiState = aiState,
            selectedImageSize = selectedImageSize,
            multiplayerState = multiplayerState,
            chatMessages = chatMessages,
            multiplayerEngine = multiplayerEngine,
            onUpdateSettings = onUpdateSettings,
            onSelectImageSize = onSelectImageSize,
            onRunScout = onRunScout,
            onRunBlueprint = onRunBlueprint,
            onRunConceptArt = onRunConceptArt,
            onSaveNow = onSaveNow,
            onSaveAndExit = onSaveAndExit
        )
    }
}

@Composable
private fun HudIconButton(
    icon: ImageVector,
    desc: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SlateSurface.copy(alpha = 0.85f))
            .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun HoldButton(
    icon: ImageVector,
    label: String,
    tag: String,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    Surface(
        color = SlateSurface.copy(alpha = 0.82f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .size(48.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    }
                )
            }
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Clip)
        }
    }
}

@Composable
private fun StatBar(
    icon: ImageVector,
    label: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SlateSurface.copy(alpha = 0.82f))
            .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = color,
                trackColor = Color.Black.copy(alpha = 0.5f)
            )
        }
    }
}
