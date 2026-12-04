package com.example.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HudLayoutConfig
import com.example.data.WorldEntity
import com.example.render.LobbyHeroGLRenderer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCyan
import com.example.ui.theme.VoxelEmerald
import com.example.ui.theme.VoxelViolet
import com.example.world.DungeonType
import kotlin.math.roundToInt

private enum class LobbyModeTile(
    val title: String,
    val subtitle: String,
    val gameMode: GameMode,
    val accent: Color,
    val icon: ImageVector
) {
    SURVIVAL("SURVIVAL", "Gather • Craft • Survive", GameMode.SURVIVAL, VoxelAmber, Icons.Default.Shield),
    CREATIVE("CREATIVE", "Fly • Unlimited Blocks", GameMode.CREATIVE, VoxelCyan, Icons.Default.Build),
    DUNGEON_RUSH("DUNGEON RUSH", "7 Realms • Boss Raids", GameMode.SURVIVAL, VoxelEmerald, Icons.Default.Explore),
    MULTIPLAYER("MULTIPLAYER", "LAN Co-op • Shared World", GameMode.SURVIVAL, VoxelViolet, Icons.Default.Group)
}

private enum class LobbyOverlay {
    NONE, CREATE_WORLD, WORLDS, SETTINGS, BOSSES, HUD_HELP
}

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
    var selectedLobbyMode by remember { mutableStateOf(LobbyModeTile.SURVIVAL) }
    var selectedWorldId by remember { mutableStateOf<String?>(null) }
    var activeOverlay by remember { mutableStateOf(LobbyOverlay.NONE) }
    var previewPoseIndex by remember { mutableStateOf(0) }

    LaunchedEffect(worlds, selectedLobbyMode) {
        val modeWorlds = worlds.filter { it.gameMode == selectedLobbyMode.gameMode.name }
        if (selectedWorldId == null || worlds.none { it.worldId == selectedWorldId }) {
            selectedWorldId = modeWorlds.firstOrNull()?.worldId ?: worlds.firstOrNull()?.worldId
        }
    }

    val activeWorld = worlds.firstOrNull { it.worldId == selectedWorldId } ?: worlds.firstOrNull()
    val totalBossesDefeated = remember(worlds) {
        worlds.flatMap { it.defeatedBossesCsv.split(",") }.filter { it.isNotBlank() }.toSet().size
    }
    val explorerLevel = 1 + totalBossesDefeated * 5 + worlds.size

    fun launchPrimaryAction() {
        val chosen = activeWorld
        if (chosen != null && chosen.gameMode == selectedLobbyMode.gameMode.name) {
            onLaunchWorld(chosen)
        } else {
            val baseName = if (chosen == null) worldName else "${worldName.take(18)} (${selectedLobbyMode.title})"
            onCreateWorld(baseName, worldSeed, selectedLobbyMode.gameMode)
        }
    }

    val heroRenderer = remember { LobbyHeroGLRenderer() }
    LaunchedEffect(previewPoseIndex) {
        heroRenderer.previewPoseIndex = previewPoseIndex
    }
    LaunchedEffect(selectedLobbyMode) {
        when (selectedLobbyMode) {
            LobbyModeTile.SURVIVAL -> {
                heroRenderer.armorColorHex = 0xFF334155L
                heroRenderer.accentColorHex = 0xFF38BDF8L
                heroRenderer.weaponColorHex = 0xFF22D3EEL
            }
            LobbyModeTile.CREATIVE -> {
                heroRenderer.armorColorHex = 0xFF1E3A5FL
                heroRenderer.accentColorHex = 0xFF10B981L
                heroRenderer.weaponColorHex = 0xFF34D399L
            }
            LobbyModeTile.DUNGEON_RUSH -> {
                heroRenderer.armorColorHex = 0xFF451A2BL
                heroRenderer.accentColorHex = 0xFFF59E0BL
                heroRenderer.weaponColorHex = 0xFFF97316L
            }
            LobbyModeTile.MULTIPLAYER -> {
                heroRenderer.armorColorHex = 0xFF2E1E4EL
                heroRenderer.accentColorHex = 0xFFC084FCL
                heroRenderer.weaponColorHex = 0xFF38BDF8L
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Live 3D Articulated Voxel Knight + Snowy Mountain Valley Stage
        var lobbyGlRef: GLSurfaceView? = remember { null }
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(heroRenderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    lobbyGlRef = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        heroRenderer.userYawDeg = (heroRenderer.userYawDeg + dragAmount * 0.45f) % 360f
                    }
                }
        )

        DisposableEffect(Unit) {
            onDispose { lobbyGlRef?.onPause() }
        }

        // Subtle side & top/bottom vignettes so HUD cards are high-contrast while keeping center 3D knight clear
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xCC060B14),
                        0.28f to Color(0x55060B14),
                        0.50f to Color.Transparent,
                        0.72f to Color(0x55060B14),
                        1.0f to Color(0xCC060B14)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xAA070C16),
                        0.18f to Color.Transparent,
                        0.78f to Color.Transparent,
                        1.0f to Color(0xBB070C16)
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            val isLandscapeLayout = maxWidth >= 560.dp

            if (isLandscapeLayout) {
                // Tactical Landscape Lobby Layout (Profile + Left Settings/Worlds + Center Character + Right Modes + Play CTA)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar
                    LobbyTopBar(
                        explorerLevel = explorerLevel,
                        worldsCount = worlds.size,
                        bossesDefeated = totalBossesDefeated,
                        settings = settings,
                        onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                        onOpenWorlds = { activeOverlay = LobbyOverlay.WORLDS },
                        onOpenHudHelp = { activeOverlay = LobbyOverlay.HUD_HELP },
                        onToggleAudio = {
                            onUpdateSettings { it.copy(sfxEnabled = !it.sfxEnabled, musicEnabled = !it.sfxEnabled) }
                        },
                        onOpenSettings = { activeOverlay = LobbyOverlay.SETTINGS }
                    )

                    // Middle Row: Left Game Mode Menu | Center 3D Hero | Right Mode Options + Built Worlds List
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Side: Game Mode Selector Menu
                        LobbyLeftModeMenu(
                            selectedMode = selectedLobbyMode,
                            onSelectMode = { mode ->
                                selectedLobbyMode = mode
                                val matching = worlds.firstOrNull { it.gameMode == mode.gameMode.name }
                                if (matching != null) selectedWorldId = matching.worldId
                            },
                            modifier = Modifier
                                .widthIn(min = 175.dp, max = 220.dp)
                                .fillMaxHeight()
                        )

                        // Center Spacer keeping the 3D Hero unobstructed + drag-to-rotate + Pose preview & Realm badge near feet
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 8.dp)
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        heroRenderer.userYawDeg = (heroRenderer.userYawDeg + dragAmount * 0.45f) % 360f
                                    }
                                },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                HeroPoseCyclePill(
                                    poseLabel = LobbyHeroGLRenderer.POSE_LABELS[previewPoseIndex],
                                    accent = selectedLobbyMode.accent,
                                    onCycle = {
                                        previewPoseIndex = (previewPoseIndex + 1) % LobbyHeroGLRenderer.POSE_LABELS.size
                                    }
                                )
                                ActiveRealmPill(
                                    activeWorld = activeWorld,
                                    draftName = worldName,
                                    selectedMode = selectedLobbyMode,
                                    onClick = { launchPrimaryAction() }
                                )
                            }
                        }

                        // Right Side: Scrollable Mode Options, Create World Tile & Saved Worlds (No outer box)
                        LobbyRightOptionsAndWorldsPanel(
                            selectedMode = selectedLobbyMode,
                            worlds = worlds,
                            selectedWorldId = activeWorld?.worldId,
                            totalBossesDefeated = totalBossesDefeated,
                            onOpenCreateWorld = { activeOverlay = LobbyOverlay.CREATE_WORLD },
                            onSelectWorld = { selectedWorldId = it.worldId },
                            onLaunchWorld = onLaunchWorld,
                            onDeleteWorld = onDeleteWorld,
                            onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                            modifier = Modifier
                                .widthIn(min = 235.dp, max = 300.dp)
                                .fillMaxHeight()
                        )
                    }

                    // Bottom Bar: Bottom-Left Co-op / Join | Bottom-Right Utility Strip + START
                    LobbyBottomBar(
                        activeWorld = activeWorld,
                        selectedMode = selectedLobbyMode,
                        onOpenWorlds = { activeOverlay = LobbyOverlay.WORLDS },
                        onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                        onOpenSettings = { activeOverlay = LobbyOverlay.SETTINGS },
                        onJoinOrCoop = {
                            selectedLobbyMode = LobbyModeTile.MULTIPLAYER
                            launchPrimaryAction()
                        },
                        onPrimaryPlay = { launchPrimaryAction() }
                    )
                }
            } else {
                // Portrait Fallback Layout
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    LobbyTopBar(
                        explorerLevel = explorerLevel,
                        worldsCount = worlds.size,
                        bossesDefeated = totalBossesDefeated,
                        settings = settings,
                        onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                        onOpenWorlds = { activeOverlay = LobbyOverlay.WORLDS },
                        onOpenHudHelp = { activeOverlay = LobbyOverlay.HUD_HELP },
                        onToggleAudio = {
                            onUpdateSettings { it.copy(sfxEnabled = !it.sfxEnabled, musicEnabled = !it.sfxEnabled) }
                        },
                        onOpenSettings = { activeOverlay = LobbyOverlay.SETTINGS }
                    )

                    Box(
                        modifier = Modifier
                            .weight(0.7f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            HeroPoseCyclePill(
                                poseLabel = LobbyHeroGLRenderer.POSE_LABELS[previewPoseIndex],
                                accent = selectedLobbyMode.accent,
                                onCycle = {
                                    previewPoseIndex = (previewPoseIndex + 1) % LobbyHeroGLRenderer.POSE_LABELS.size
                                }
                            )
                            ActiveRealmPill(
                                activeWorld = activeWorld,
                                draftName = worldName,
                                selectedMode = selectedLobbyMode,
                                onClick = { launchPrimaryAction() }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LobbyLeftModeMenu(
                            selectedMode = selectedLobbyMode,
                            onSelectMode = { mode ->
                                selectedLobbyMode = mode
                                val matching = worlds.firstOrNull { it.gameMode == mode.gameMode.name }
                                if (matching != null) selectedWorldId = matching.worldId
                            },
                            modifier = Modifier.weight(0.9f).fillMaxHeight()
                        )
                        LobbyRightOptionsAndWorldsPanel(
                            selectedMode = selectedLobbyMode,
                            worlds = worlds,
                            selectedWorldId = activeWorld?.worldId,
                            totalBossesDefeated = totalBossesDefeated,
                            onOpenCreateWorld = { activeOverlay = LobbyOverlay.CREATE_WORLD },
                            onSelectWorld = { selectedWorldId = it.worldId },
                            onLaunchWorld = onLaunchWorld,
                            onDeleteWorld = onDeleteWorld,
                            onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                            modifier = Modifier.weight(1.2f).fillMaxHeight()
                        )
                    }

                    LobbyBottomBar(
                        activeWorld = activeWorld,
                        selectedMode = selectedLobbyMode,
                        onOpenWorlds = { activeOverlay = LobbyOverlay.WORLDS },
                        onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                        onOpenSettings = { activeOverlay = LobbyOverlay.SETTINGS },
                        onJoinOrCoop = {
                            selectedLobbyMode = LobbyModeTile.MULTIPLAYER
                            launchPrimaryAction()
                        },
                        onPrimaryPlay = { launchPrimaryAction() }
                    )
                }
            }
        }

        // Overlay Dialogs (Worlds Manager, Settings, Bosses, HUD Info)
        if (activeOverlay != LobbyOverlay.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.76f))
                    .pointerInput(Unit) {}
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .widthIn(max = if (activeOverlay == LobbyOverlay.CREATE_WORLD) 520.dp else 680.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(if (activeOverlay == LobbyOverlay.CREATE_WORLD) 0.78f else 0.90f),
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.5.dp, VoxelAmber.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (activeOverlay) {
                                    LobbyOverlay.CREATE_WORLD -> "CREATE NEW WORLD"
                                    LobbyOverlay.WORLDS -> "REALMS & WORLD CREATOR"
                                    LobbyOverlay.SETTINGS -> "GAME & CONTROL SETTINGS"
                                    LobbyOverlay.BOSSES -> "DUNGEON GUARDIANS ($totalBossesDefeated / 7)"
                                    LobbyOverlay.HUD_HELP -> "CUSTOM HUD CONTROLS"
                                    LobbyOverlay.NONE -> ""
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = VoxelAmber
                            )
                            IconButton(
                                onClick = { activeOverlay = LobbyOverlay.NONE },
                                modifier = Modifier.size(48.dp).testTag("close_lobby_overlay")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (activeOverlay) {
                                LobbyOverlay.CREATE_WORLD -> CreateWorldPopupContent(
                                    worldName = worldName,
                                    worldSeed = worldSeed,
                                    accent = selectedLobbyMode.accent,
                                    modeLabel = selectedLobbyMode.title,
                                    onNameChange = { worldName = it },
                                    onSeedChange = { worldSeed = it },
                                    onRandomizeSeed = {
                                        worldSeed = ((System.nanoTime() xor 0x5DEECE66DL) and 0xFFFFFFL).toString()
                                    },
                                    onCancel = { activeOverlay = LobbyOverlay.NONE },
                                    onCreateAndPlay = {
                                        val chosenName = worldName
                                        val chosenSeed = worldSeed
                                        activeOverlay = LobbyOverlay.NONE
                                        worldSeed = ((System.nanoTime() xor 0x5DEECE66DL) and 0xFFFFFFL).toString()
                                        onCreateWorld(chosenName, chosenSeed, selectedLobbyMode.gameMode)
                                    }
                                )
                                LobbyOverlay.WORLDS -> WorldManagerOverlayContent(
                                    worlds = worlds,
                                    selectedWorldId = activeWorld?.worldId,
                                    worldName = worldName,
                                    worldSeed = worldSeed,
                                    selectedMode = selectedLobbyMode.gameMode,
                                    onNameChange = { worldName = it },
                                    onSeedChange = { worldSeed = it },
                                    onSelectMode = { gm ->
                                        selectedLobbyMode = if (gm == GameMode.CREATIVE) {
                                            LobbyModeTile.CREATIVE
                                        } else {
                                            LobbyModeTile.SURVIVAL
                                        }
                                    },
                                    onSelectWorld = { w ->
                                        selectedWorldId = w.worldId
                                        activeOverlay = LobbyOverlay.NONE
                                    },
                                    onCreateAndPlay = {
                                        activeOverlay = LobbyOverlay.NONE
                                        onCreateWorld(worldName, worldSeed, selectedLobbyMode.gameMode)
                                    },
                                    onLaunchWorld = { w ->
                                        activeOverlay = LobbyOverlay.NONE
                                        onLaunchWorld(w)
                                    },
                                    onDeleteWorld = onDeleteWorld
                                )
                                LobbyOverlay.SETTINGS -> Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                ) {
                                    SettingsPanelContent(
                                        settings = settings,
                                        onUpdateSettings = onUpdateSettings,
                                        onClose = { activeOverlay = LobbyOverlay.NONE },
                                        onResetHud = {
                                            onUpdateSettings { it.copy(hudLayout = HudLayoutConfig()) }
                                        }
                                    )
                                }
                                LobbyOverlay.BOSSES -> LobbyBossesOverview(
                                    defeatedIds = worlds.flatMap { it.defeatedBossesCsv.split(",") }.filter { it.isNotBlank() }.toSet()
                                )
                                LobbyOverlay.HUD_HELP -> Column(
                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        "Every on-screen button in VoxelQuest can be moved anywhere on the screen while playing!",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        "1. Enter any world and tap the Edit HUD icon beside the top-right Minimap (or open Pause -> Customize HUD Buttons).\n" +
                                            "2. Drag the D-Pad, Sprint, Mine/Hit, Use/Place, Jump/Fly, Hotbar, or Minimap to your favorite spot.\n" +
                                            "3. Tap Done to save your layout automatically.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = { onUpdateSettings { it.copy(hudLayout = HudLayoutConfig()) } },
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("lobby_reset_hud_button")
                                    ) {
                                        Icon(Icons.Default.RestartAlt, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Reset HUD Buttons to Default Positions")
                                    }
                                    Button(
                                        onClick = {
                                            activeOverlay = LobbyOverlay.NONE
                                            launchPrimaryAction()
                                        },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = VoxelAmber)
                                    ) {
                                        Text("Enter World & Customize Now", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                                LobbyOverlay.NONE -> {}
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyTopBar(
    explorerLevel: Int,
    worldsCount: Int,
    bossesDefeated: Int,
    settings: GameSettings,
    onOpenBosses: () -> Unit,
    onOpenWorlds: () -> Unit,
    onOpenHudHelp: () -> Unit,
    onToggleAudio: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Explorer Profile + Resource Chips
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = Color(0xD80D1522),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, VoxelAmber.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.linearGradient(listOf(VoxelCyan, VoxelEmerald))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF04141D), modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(
                            text = "VOXELQUEST",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "LV. $explorerLevel KNIGHT",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelAmber
                        )
                    }
                }
            }

            Surface(
                color = Color(0xC80D1522),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.clickable(onClick = onOpenWorlds)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(15.dp))
                    Text("$worldsCount Realms", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }

            Surface(
                color = Color(0xC80D1522),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.clickable(onClick = onOpenBosses)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = VoxelAmber, modifier = Modifier.size(15.dp))
                    Text("$bossesDefeated/7 Bosses", style = MaterialTheme.typography.labelMedium, color = VoxelAmber)
                }
            }
        }

        // Right: Compact Icon Strip (Bosses, HUD Layout, Worlds, Audio, Settings)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LobbyTopIconButton(Icons.Default.WorkspacePremium, "Boss Pass", VoxelAmber, "menu_bosses_button", onOpenBosses)
            LobbyTopIconButton(Icons.Default.OpenWith, "HUD Layout", VoxelEmerald, "menu_hud_layout_card", onOpenHudHelp)
            LobbyTopIconButton(Icons.Default.Public, "Worlds", VoxelCyan, "menu_worlds_top_button", onOpenWorlds)
            LobbyTopIconButton(
                if (settings.sfxEnabled || settings.musicEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                "Toggle Audio",
                VoxelEmerald,
                "menu_audio_button",
                onToggleAudio
            )
            LobbyTopIconButton(Icons.Default.Settings, "Open Settings", Color.White, "menu_settings_button", onOpenSettings)
        }
    }
}

@Composable
private fun LobbyLeftModeMenu(
    selectedMode: LobbyModeTile,
    onSelectMode: (LobbyModeTile) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "GAME MODES",
            style = MaterialTheme.typography.labelSmall,
            color = VoxelCyan,
            modifier = Modifier.padding(start = 2.dp)
        )
        LobbyModeTile.entries.forEach { mode ->
            val isSelected = selectedMode == mode
            Surface(
                color = if (isSelected) Color(0xE8172536) else Color(0xBD0B121E),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) mode.accent else SlateBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clickable { onSelectMode(mode) }
                    .testTag("lobby_mode_${mode.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(mode.accent.copy(alpha = if (isSelected) 0.25f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(mode.icon, contentDescription = null, tint = mode.accent, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) mode.accent else Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = mode.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyRightOptionsAndWorldsPanel(
    selectedMode: LobbyModeTile,
    worlds: List<WorldEntity>,
    selectedWorldId: String?,
    totalBossesDefeated: Int,
    onOpenCreateWorld: () -> Unit,
    onSelectWorld: (WorldEntity) -> Unit,
    onLaunchWorld: (WorldEntity) -> Unit,
    onDeleteWorld: (String) -> Unit,
    onOpenBosses: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modeWorlds = remember(worlds, selectedMode) {
        worlds.filter { it.gameMode == selectedMode.gameMode.name }
    }

    LazyColumn(
        modifier = modifier.testTag("lobby_right_options_panel"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        // Floating Mode Option Strip (no outer box wrapper, no repeated mode title)
        item(key = "mode_options") {
            Surface(
                color = Color(0xBD0B121E),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, selectedMode.accent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (selectedMode) {
                                LobbyModeTile.SURVIVAL -> "Health, Hunger & Crafting"
                                LobbyModeTile.CREATIVE -> "Flight & Unlimited Blocks"
                                LobbyModeTile.DUNGEON_RUSH -> "Bosses Defeated: $totalBossesDefeated / 7"
                                LobbyModeTile.MULTIPLAYER -> "LAN Port 25565 • Co-op Sync"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (selectedMode) {
                                LobbyModeTile.SURVIVAL -> "Mine ore, craft gear & clear altars"
                                LobbyModeTile.CREATIVE -> "Instant break & infinite building"
                                LobbyModeTile.DUNGEON_RUSH -> "Craft eyes & summon dungeon bosses"
                                LobbyModeTile.MULTIPLAYER -> "Host or join friends on local Wi-Fi"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectedMode == LobbyModeTile.DUNGEON_RUSH) {
                        OutlinedButton(
                            onClick = onOpenBosses,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            border = BorderStroke(1.dp, VoxelAmber.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.height(36.dp).testTag("right_boss_roadmap_btn")
                        ) {
                            Text("Bosses", style = MaterialTheme.typography.labelSmall, color = VoxelAmber)
                        }
                    }
                }
            }
        }

        // Create World Button Tile (same floating tile UI as left menu & saved worlds; opens popup)
        item(key = "create_world_button_tile") {
            Surface(
                color = Color(0xBD0B121E),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.5.dp, selectedMode.accent.copy(alpha = 0.75f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clickable(onClick = onOpenCreateWorld)
                    .testTag("right_open_create_world_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(selectedMode.accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Create World",
                            tint = selectedMode.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CREATE WORLD",
                            style = MaterialTheme.typography.labelLarge,
                            color = selectedMode.accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "New realm • Custom name & seed",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Saved Worlds Section Label
        item(key = "saved_worlds_label") {
            Text(
                text = "SAVED WORLDS (${modeWorlds.size})",
                style = MaterialTheme.typography.labelSmall,
                color = VoxelCyan,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp)
            )
        }

        // Saved / Built Worlds List (no extra category chips, no repeated mode names)
        if (modeWorlds.isEmpty()) {
            item(key = "empty_worlds") {
                Surface(
                    color = Color(0x9E0B121E),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Text(
                        text = "No worlds built yet. Tap Create World above.",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCBD5E1),
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    )
                }
            }
        } else {
            items(modeWorlds, key = { it.worldId }) { world ->
                val isSel = world.worldId == selectedWorldId
                val bossCount = world.defeatedBossesCsv.split(",").count { it.isNotBlank() }
                Surface(
                    color = if (isSel) Color(0xE8172536) else Color(0xBD0B121E),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        width = if (isSel) 2.dp else 1.dp,
                        color = if (isSel) selectedMode.accent else SlateBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectWorld(world) }
                        .testTag("right_world_${world.worldId}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = world.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSel) selectedMode.accent else Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Seed ${world.seed} • $bossCount/7 Bosses",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { onDeleteWorld(world.worldId) },
                                modifier = Modifier.size(40.dp).testTag("right_delete_${world.worldId}")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete World",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onLaunchWorld(world) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(selectedMode.accent)
                                    .testTag("right_play_${world.worldId}")
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Play World",
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPoseCyclePill(
    poseLabel: String,
    accent: Color,
    onCycle: () -> Unit
) {
    Surface(
        color = Color(0xC8090F1A),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .clickable(onClick = onCycle)
            .testTag("lobby_pose_cycle_btn")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = "Cycle 3D Hero Animation Pose",
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "ANIM: $poseLabel • Tap",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ActiveRealmPill(
    activeWorld: WorldEntity?,
    draftName: String,
    selectedMode: LobbyModeTile,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xBA090F1A),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, selectedMode.accent.copy(alpha = 0.65f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(selectedMode.accent)
            )
            Text(
                text = "${activeWorld?.name ?: draftName} • ${selectedMode.title} • Drag 3D Hero",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LobbyBottomBar(
    activeWorld: WorldEntity?,
    selectedMode: LobbyModeTile,
    onOpenWorlds: () -> Unit,
    onOpenBosses: () -> Unit,
    onOpenSettings: () -> Unit,
    onJoinOrCoop: () -> Unit,
    onPrimaryPlay: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Bottom-Left: Co-op / Join Strip (matching Image 2 bottom-left chat/join bar)
        Surface(
            color = Color(0xD20B121E),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Group, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(16.dp))
                Text(
                    text = if (activeWorld != null) "LAN Ready • ${activeWorld.name}" else "LAN Co-op Ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onJoinOrCoop,
                    colors = ButtonDefaults.buttonColors(containerColor = VoxelAmber),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.height(36.dp).testTag("menu_join_coop_button")
                ) {
                    Text("JOIN", style = MaterialTheme.typography.labelMedium, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Bottom-Right: Quick Utility Links + Primary START Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenWorlds,
                border = BorderStroke(1.dp, SlateBorder),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(44.dp).testTag("bottom_worlds_button")
            ) {
                Icon(Icons.Default.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("WORLDS", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            OutlinedButton(
                onClick = onOpenBosses,
                border = BorderStroke(1.dp, SlateBorder),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(44.dp).testTag("bottom_bosses_button")
            ) {
                Icon(Icons.Default.Explore, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("BOSSES", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                border = BorderStroke(1.dp, SlateBorder),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(44.dp).testTag("bottom_settings_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VoxelAmber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("GEAR", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            Button(
                onClick = onPrimaryPlay,
                colors = ButtonDefaults.buttonColors(containerColor = selectedMode.accent),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(48.dp).testTag("create_world_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (activeWorld != null) "PLAY" else "START",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun LobbyTopIconButton(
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
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xCC0D1522))
            .border(1.dp, SlateBorder, RoundedCornerShape(6.dp))
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CreateWorldPopupContent(
    worldName: String,
    worldSeed: String,
    accent: Color,
    modeLabel: String,
    onNameChange: (String) -> Unit,
    onSeedChange: (String) -> Unit,
    onRandomizeSeed: () -> Unit,
    onCancel: () -> Unit,
    onCreateAndPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Creating a new $modeLabel realm",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFCBD5E1)
        )
        OutlinedTextField(
            value = worldName,
            onValueChange = onNameChange,
            label = { Text("World Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("popup_world_name_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = worldSeed,
                onValueChange = onSeedChange,
                label = { Text("Seed") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("popup_world_seed_input")
            )
            OutlinedButton(
                onClick = onRandomizeSeed,
                modifier = Modifier.height(52.dp).testTag("popup_random_seed_btn")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = "Randomize Seed")
                Spacer(Modifier.width(4.dp))
                Text("Random")
            }
        }
        Spacer(Modifier.weight(1f, fill = false))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).height(48.dp).testTag("popup_cancel_create_btn")
            ) {
                Text("Cancel")
            }
            Button(
                onClick = onCreateAndPlay,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier.weight(1.4f).height(48.dp).testTag("popup_create_play_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Build & Enter", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WorldManagerOverlayContent(
    worlds: List<WorldEntity>,
    selectedWorldId: String?,
    worldName: String,
    worldSeed: String,
    selectedMode: GameMode,
    onNameChange: (String) -> Unit,
    onSeedChange: (String) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectWorld: (WorldEntity) -> Unit,
    onCreateAndPlay: () -> Unit,
    onLaunchWorld: (WorldEntity) -> Unit,
    onDeleteWorld: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                border = BorderStroke(1.dp, VoxelEmerald.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CREATE NEW WORLD", style = MaterialTheme.typography.titleMedium, color = VoxelEmerald)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = worldName,
                            onValueChange = onNameChange,
                            label = { Text("World Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f).testTag("world_name_input")
                        )
                        OutlinedTextField(
                            value = worldSeed,
                            onValueChange = onSeedChange,
                            label = { Text("Seed") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("world_seed_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedMode == GameMode.SURVIVAL,
                            onClick = { onSelectMode(GameMode.SURVIVAL) },
                            label = { Text("Survival") },
                            modifier = Modifier.testTag("mode_survival_chip")
                        )
                        FilterChip(
                            selected = selectedMode == GameMode.CREATIVE,
                            onClick = { onSelectMode(GameMode.CREATIVE) },
                            label = { Text("Creative") },
                            modifier = Modifier.testTag("mode_creative_chip")
                        )
                    }
                    Button(
                        onClick = onCreateAndPlay,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_new_world_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black)
                        Spacer(Modifier.width(6.dp))
                        Text("Generate & Enter New Realm", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(
                text = "SAVED WORLDS (${worlds.size})",
                style = MaterialTheme.typography.titleMedium,
                color = VoxelCyan
            )
        }

        items(worlds, key = { it.worldId }) { world ->
            val isSel = world.worldId == selectedWorldId
            val bossCount = world.defeatedBossesCsv.split(",").count { it.isNotBlank() }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectWorld(world) }
                    .testTag("saved_world_${world.worldId}"),
                colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                border = BorderStroke(1.dp, if (isSel) VoxelAmber else SlateBorder)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(world.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${world.gameMode} • Seed ${world.seed} • Bosses $bossCount/7",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelAmber
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { onDeleteWorld(world.worldId) },
                            modifier = Modifier.size(48.dp).testTag("delete_world_${world.worldId}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete World", tint = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            onClick = { onLaunchWorld(world) },
                            modifier = Modifier.height(48.dp).testTag("play_world_${world.worldId}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyBossesOverview(defeatedIds: Set<String>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(DungeonType.entries, key = { it.id }) { d ->
            val beaten = defeatedIds.contains(d.id)
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                border = BorderStroke(1.dp, if (beaten) VoxelEmerald else SlateBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${d.displayName} • ${d.bossName}", style = MaterialTheme.typography.titleMedium, color = if (beaten) VoxelEmerald else VoxelAmber)
                        Text(if (beaten) "DEFEATED" else "TIER ${d.difficulty}", style = MaterialTheme.typography.labelSmall, color = VoxelCyan)
                    }
                    Text(d.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Reward: ${d.rewardSummary}", style = MaterialTheme.typography.labelSmall, color = VoxelAmber)
                }
            }
        }
    }
}

@Composable
fun SettingsPanelContent(
    settings: GameSettings,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onClose: () -> Unit,
    isThirdPerson: Boolean? = null,
    onToggleCamera: (() -> Unit)? = null,
    onCustomizeHud: (() -> Unit)? = null,
    onResetHud: (() -> Unit)? = null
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

        if (isThirdPerson != null && onToggleCamera != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("3rd-Person 3D Character", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = isThirdPerson,
                    onCheckedChange = { onToggleCamera() },
                    modifier = Modifier.testTag("toggle_camera_view")
                )
            }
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

        if (onCustomizeHud != null) {
            Button(
                onClick = onCustomizeHud,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_customize_hud_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald)
            ) {
                Icon(Icons.Default.OpenWith, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(8.dp))
                Text("Move & Resize HUD Buttons", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }

        if (onResetHud != null) {
            OutlinedButton(
                onClick = onResetHud,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_reset_hud_btn")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Reset HUD Positions & Sizes")
            }
        }
    }
}
