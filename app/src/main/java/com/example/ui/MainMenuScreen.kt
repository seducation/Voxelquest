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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.game.HeroLoadoutConfig
import com.example.render.LobbyHeroGLRenderer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCrimson
import com.example.ui.theme.VoxelCyan
import com.example.ui.theme.VoxelEmerald
import com.example.ui.theme.VoxelViolet
import com.example.world.DungeonType
import com.example.world.MapEditorSession
import com.example.world.MapTemplate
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
    ZOMBIES("ZOMBIES", "Arena • Waves & Bosses", GameMode.ZOMBIES, VoxelCrimson, Icons.Default.Dangerous),
    MULTIPLAYER("MULTIPLAYER", "LAN Co-op • Shared World", GameMode.SURVIVAL, VoxelViolet, Icons.Default.Group)
}

private enum class LobbyOverlay {
    NONE, CREATE_WORLD, WORLDS, SETTINGS, BOSSES, HUD_HELP, HERO_LOADOUT
}

@Composable
fun MainMenuScreen(
    worlds: List<WorldEntity>,
    settings: GameSettings,
    onCreateWorld: (String, String, GameMode) -> Unit,
    onLaunchWorld: (WorldEntity, GameMode?) -> Unit,
    onCreatePrebuiltMap: (MapTemplate, GameMode) -> Unit,
    onOpenMapSession: (WorldEntity?, String, String, GameMode, MapTemplate?) -> MapEditorSession,
    onSaveMapSession: (MapEditorSession, WorldEntity?, Boolean, (WorldEntity) -> Unit) -> Unit,
    onDeleteWorld: (String) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit
) {
    var worldName by remember { mutableStateOf("Aether Frontier") }
    var worldSeed by remember { mutableStateOf("409281") }
    var selectedLobbyMode by remember { mutableStateOf(LobbyModeTile.SURVIVAL) }
    var selectedWorldId by remember { mutableStateOf<String?>(null) }
    var selectedPrebuiltMap by remember { mutableStateOf<MapTemplate?>(null) }
    var activeOverlay by remember { mutableStateOf(LobbyOverlay.NONE) }
    var worldsTabIndex by remember { mutableIntStateOf(0) }
    var previewPoseIndex by remember { mutableStateOf(0) }
    var editingMapSession by remember { mutableStateOf<MapEditorSession?>(null) }
    var editingSourceWorld by remember { mutableStateOf<WorldEntity?>(null) }

    LaunchedEffect(worlds) {
        if (selectedPrebuiltMap == null && (selectedWorldId == null || worlds.none { it.worldId == selectedWorldId })) {
            selectedWorldId = worlds.firstOrNull { it.gameMode == selectedLobbyMode.gameMode.name }?.worldId
                ?: worlds.firstOrNull()?.worldId
        }
    }

    val activeWorld = if (selectedPrebuiltMap == null) {
        worlds.firstOrNull { it.worldId == selectedWorldId }
    } else null

    val totalBossesDefeated = remember(worlds) {
        worlds.flatMap { it.defeatedBossesCsv.split(",") }.filter { it.isNotBlank() }.toSet().size
    }
    val explorerLevel = 1 + totalBossesDefeated * 5 + worlds.size

    fun openWorldsHub(initialTab: Int = 0, worldToEdit: WorldEntity? = null, templateToEdit: MapTemplate? = null) {
        worldsTabIndex = initialTab
        if (initialTab == 2 || worldToEdit != null || templateToEdit != null || editingMapSession == null) {
            editingSourceWorld = worldToEdit
            editingMapSession = onOpenMapSession(
                worldToEdit,
                worldToEdit?.name ?: templateToEdit?.displayName ?: worldName,
                worldToEdit?.seed?.toString() ?: worldSeed,
                selectedLobbyMode.gameMode,
                templateToEdit
            )
        }
        activeOverlay = LobbyOverlay.WORLDS
    }

    fun launchPrimaryAction() {
        val prebuilt = selectedPrebuiltMap
        val chosen = activeWorld
        when {
            prebuilt != null -> onCreatePrebuiltMap(prebuilt, selectedLobbyMode.gameMode)
            chosen != null -> onLaunchWorld(chosen, selectedLobbyMode.gameMode)
            else -> {
                val baseName = "${worldName.take(18)} (${selectedLobbyMode.title})"
                onCreateWorld(baseName, worldSeed, selectedLobbyMode.gameMode)
            }
        }
    }

    val heroRenderer = remember { LobbyHeroGLRenderer() }
    LaunchedEffect(previewPoseIndex) {
        heroRenderer.previewPoseIndex = previewPoseIndex
    }
    LaunchedEffect(selectedLobbyMode, settings.heroLoadout) {
        val loadout = settings.heroLoadout
        val armor = loadout.equippedArmor
        val weapon = loadout.displayWeapon
        heroRenderer.armorColorHex = armor?.tintHex ?: loadout.skin.plateColorHex
        heroRenderer.trimColorHex = loadout.skin.trimColorHex
        heroRenderer.accentColorHex = when (armor?.id) {
            "void_armor" -> 0xFFD946EFL
            "flame_armor" -> 0xFFF97316L
            "frozen_crown" -> 0xFF7DD3FCL
            "diamond_armor" -> 0xFF22D3EEL
            else -> loadout.visor.glowColorHex
        }
        heroRenderer.weaponColorHex = weapon.tintHex
        heroRenderer.heldItemId = weapon.id
        heroRenderer.heldCategory = weapon.category
        heroRenderer.equippedArmorId = armor?.id
        heroRenderer.capeStyleId = loadout.capeStyleId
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
                        0.0f to Color(0xB0060B14),
                        0.26f to Color(0x44060B14),
                        0.50f to Color.Transparent,
                        0.74f to Color(0x44060B14),
                        1.0f to Color(0xB0060B14)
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
                        onOpenHeroLoadout = { activeOverlay = LobbyOverlay.HERO_LOADOUT },
                        onOpenWorlds = { openWorldsHub(0) },
                        onOpenHudHelp = { activeOverlay = LobbyOverlay.HUD_HELP },
                        onToggleAudio = {
                            onUpdateSettings { it.copy(sfxEnabled = !it.sfxEnabled, musicEnabled = !it.sfxEnabled) }
                        },
                        onOpenSettings = { activeOverlay = LobbyOverlay.SETTINGS }
                    )

                    // Middle Row: Left Game Mode Menu | Center 3D Hero | Right Mode Options + Active World Summary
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
                            },
                            modifier = Modifier
                                .widthIn(min = 175.dp, max = 220.dp)
                                .fillMaxHeight()
                        )

                        // Center Spacer keeping the 3D Hero unobstructed + Customize Layout button + Pose preview & Realm badge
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
                                HeroCustomizeButton(
                                    loadout = settings.heroLoadout,
                                    accent = selectedLobbyMode.accent,
                                    onClick = { activeOverlay = LobbyOverlay.HERO_LOADOUT }
                                )
                                HeroPoseCyclePill(
                                    poseLabel = LobbyHeroGLRenderer.POSE_LABELS[previewPoseIndex],
                                    accent = selectedLobbyMode.accent,
                                    onCycle = {
                                        previewPoseIndex = (previewPoseIndex + 1) % LobbyHeroGLRenderer.POSE_LABELS.size
                                    }
                                )
                                ActiveRealmPill(
                                    activeWorld = activeWorld,
                                    selectedPrebuilt = selectedPrebuiltMap,
                                    draftName = worldName,
                                    selectedMode = selectedLobbyMode,
                                    onClick = { launchPrimaryAction() }
                                )
                            }
                        }

                        // Right Side: Previous Saved Worlds & Create
                        LobbyRightOptionsAndWorldsPanel(
                            worlds = worlds,
                            selectedWorldId = activeWorld?.worldId,
                            selectedPrebuiltMap = selectedPrebuiltMap,
                            onSelectWorld = { w ->
                                selectedWorldId = w.worldId
                                selectedPrebuiltMap = null
                            },
                            onLaunchWorld = { w ->
                                onLaunchWorld(w, selectedLobbyMode.gameMode)
                            },
                            onEditWorld = { w ->
                                selectedWorldId = w.worldId
                                selectedPrebuiltMap = null
                                openWorldsHub(initialTab = 2, worldToEdit = w, templateToEdit = null)
                            },
                            onCreateWorldClick = {
                                openWorldsHub(initialTab = 2, worldToEdit = null, templateToEdit = null)
                            },
                            onOpenWorldsTab = { tab -> openWorldsHub(tab) },
                            modifier = Modifier
                                .widthIn(min = 215.dp, max = 270.dp)
                                .fillMaxHeight()
                        )
                    }

                    // Bottom Bar: Bottom-Left Co-op / Join | Bottom-Right WORLDS (Map Tabs) + BOSSES + LOADOUT + PLAY
                    LobbyBottomBar(
                        activeWorld = activeWorld,
                        selectedPrebuilt = selectedPrebuiltMap,
                        selectedMode = selectedLobbyMode,
                        onOpenWorlds = { openWorldsHub(0) },
                        onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                        onOpenLoadout = { activeOverlay = LobbyOverlay.HERO_LOADOUT },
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
                        onOpenHeroLoadout = { activeOverlay = LobbyOverlay.HERO_LOADOUT },
                        onOpenWorlds = { openWorldsHub(0) },
                        onOpenHudHelp = { activeOverlay = LobbyOverlay.HUD_HELP },
                        onToggleAudio = {
                            onUpdateSettings { it.copy(sfxEnabled = !it.sfxEnabled, musicEnabled = !it.sfxEnabled) }
                        },
                        onOpenSettings = { activeOverlay = LobbyOverlay.SETTINGS }
                    )

                    Box(
                        modifier = Modifier
                            .weight(0.72f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            HeroCustomizeButton(
                                loadout = settings.heroLoadout,
                                accent = selectedLobbyMode.accent,
                                onClick = { activeOverlay = LobbyOverlay.HERO_LOADOUT }
                            )
                            HeroPoseCyclePill(
                                poseLabel = LobbyHeroGLRenderer.POSE_LABELS[previewPoseIndex],
                                accent = selectedLobbyMode.accent,
                                onCycle = {
                                    previewPoseIndex = (previewPoseIndex + 1) % LobbyHeroGLRenderer.POSE_LABELS.size
                                }
                            )
                            ActiveRealmPill(
                                activeWorld = activeWorld,
                                selectedPrebuilt = selectedPrebuiltMap,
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
                            },
                            modifier = Modifier.weight(0.95f).fillMaxHeight()
                        )
                        LobbyRightOptionsAndWorldsPanel(
                            worlds = worlds,
                            selectedWorldId = activeWorld?.worldId,
                            selectedPrebuiltMap = selectedPrebuiltMap,
                            onSelectWorld = { w ->
                                selectedWorldId = w.worldId
                                selectedPrebuiltMap = null
                            },
                            onLaunchWorld = { w ->
                                onLaunchWorld(w, selectedLobbyMode.gameMode)
                            },
                            onEditWorld = { w ->
                                selectedWorldId = w.worldId
                                selectedPrebuiltMap = null
                                openWorldsHub(initialTab = 2, worldToEdit = w, templateToEdit = null)
                            },
                            onCreateWorldClick = {
                                openWorldsHub(initialTab = 2, worldToEdit = null, templateToEdit = null)
                            },
                            onOpenWorldsTab = { tab -> openWorldsHub(tab) },
                            modifier = Modifier.weight(1.1f).fillMaxHeight()
                        )
                    }

                    LobbyBottomBar(
                        activeWorld = activeWorld,
                        selectedPrebuilt = selectedPrebuiltMap,
                        selectedMode = selectedLobbyMode,
                        onOpenWorlds = { openWorldsHub(0) },
                        onOpenBosses = { activeOverlay = LobbyOverlay.BOSSES },
                        onOpenLoadout = { activeOverlay = LobbyOverlay.HERO_LOADOUT },
                        onJoinOrCoop = {
                            selectedLobbyMode = LobbyModeTile.MULTIPLAYER
                            launchPrimaryAction()
                        },
                        onPrimaryPlay = { launchPrimaryAction() }
                    )
                }
            }
        }

        // Overlay Dialogs (Worlds Hub Tabs, Hero Studio, Settings, Bosses, HUD Info)
        if (activeOverlay != LobbyOverlay.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.76f))
                    .pointerInput(Unit) {}
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .widthIn(
                            max = when (activeOverlay) {
                                LobbyOverlay.CREATE_WORLD -> 520.dp
                                LobbyOverlay.HERO_LOADOUT, LobbyOverlay.WORLDS -> 840.dp
                                else -> 680.dp
                            }
                        )
                        .fillMaxWidth()
                        .fillMaxHeight(
                            when (activeOverlay) {
                                LobbyOverlay.CREATE_WORLD -> 0.78f
                                LobbyOverlay.HERO_LOADOUT, LobbyOverlay.WORLDS -> 0.94f
                                else -> 0.90f
                            }
                        ),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, VoxelAmber.copy(alpha = 0.45f))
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
                                    LobbyOverlay.WORLDS -> "WORLDS • MAP SELECTION & CREATOR"
                                    LobbyOverlay.SETTINGS -> "GAME & CONTROL SETTINGS"
                                    LobbyOverlay.BOSSES -> "DUNGEON GUARDIANS ($totalBossesDefeated / 7)"
                                    LobbyOverlay.HUD_HELP -> "CUSTOM HUD CONTROLS"
                                    LobbyOverlay.HERO_LOADOUT -> "HERO STUDIO • ARMOR & SKILLS"
                                    LobbyOverlay.NONE -> ""
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = VoxelAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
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
                                    tabIndex = worldsTabIndex,
                                    onSelectTab = { newTab ->
                                        if (newTab == 2 && editingMapSession == null) {
                                            editingSourceWorld = null
                                            editingMapSession = onOpenMapSession(
                                                null,
                                                worldName,
                                                worldSeed,
                                                selectedLobbyMode.gameMode,
                                                selectedPrebuiltMap
                                            )
                                        }
                                        worldsTabIndex = newTab
                                    },
                                    worlds = worlds,
                                    selectedWorldId = activeWorld?.worldId,
                                    selectedPrebuiltMap = selectedPrebuiltMap,
                                    worldName = worldName,
                                    worldSeed = worldSeed,
                                    selectedMode = selectedLobbyMode.gameMode,
                                    editingMapSession = editingMapSession,
                                    onNameChange = { worldName = it },
                                    onSeedChange = { worldSeed = it },
                                    onSelectMode = { gm ->
                                        selectedLobbyMode = when (gm) {
                                            GameMode.CREATIVE -> LobbyModeTile.CREATIVE
                                            GameMode.ZOMBIES -> LobbyModeTile.ZOMBIES
                                            GameMode.SURVIVAL -> LobbyModeTile.SURVIVAL
                                        }
                                    },
                                    onSelectPrebuilt = { tpl ->
                                        selectedPrebuiltMap = tpl
                                        selectedWorldId = null
                                        activeOverlay = LobbyOverlay.NONE
                                    },
                                    onLaunchPrebuilt = { tpl ->
                                        activeOverlay = LobbyOverlay.NONE
                                        onCreatePrebuiltMap(tpl, selectedLobbyMode.gameMode)
                                    },
                                    onEditPrebuilt = { tpl ->
                                        selectedPrebuiltMap = tpl
                                        openWorldsHub(initialTab = 2, worldToEdit = null, templateToEdit = tpl)
                                    },
                                    onSelectWorld = { w ->
                                        selectedWorldId = w.worldId
                                        selectedPrebuiltMap = null
                                        activeOverlay = LobbyOverlay.NONE
                                    },
                                    onEditWorld = { w ->
                                        selectedWorldId = w.worldId
                                        selectedPrebuiltMap = null
                                        openWorldsHub(initialTab = 2, worldToEdit = w, templateToEdit = null)
                                    },
                                    onStartNewMapDraft = {
                                        openWorldsHub(initialTab = 2, worldToEdit = null, templateToEdit = null)
                                    },
                                    onCreateAndPlay = {
                                        activeOverlay = LobbyOverlay.NONE
                                        onCreateWorld(worldName, worldSeed, selectedLobbyMode.gameMode)
                                    },
                                    onLaunchWorld = { w ->
                                        activeOverlay = LobbyOverlay.NONE
                                        onLaunchWorld(w, selectedLobbyMode.gameMode)
                                    },
                                    onDeleteWorld = onDeleteWorld,
                                    onCancelMapEdit = { worldsTabIndex = 0 },
                                    onSaveMapOnly = {
                                        val sess = editingMapSession
                                        val srcWorld = editingSourceWorld
                                        if (sess != null) {
                                            onSaveMapSession(sess, srcWorld, false) { saved ->
                                                selectedWorldId = saved.worldId
                                                selectedPrebuiltMap = null
                                                worldsTabIndex = 0
                                            }
                                        }
                                    },
                                    onSaveMapAndPlay = {
                                        val sess = editingMapSession
                                        val srcWorld = editingSourceWorld
                                        if (sess != null) {
                                            activeOverlay = LobbyOverlay.NONE
                                            onSaveMapSession(sess, srcWorld, true) { saved ->
                                                selectedWorldId = saved.worldId
                                                selectedPrebuiltMap = null
                                            }
                                        }
                                    }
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
                                            "2. Drag the D-Pad, Sprint, Mine/Hit, Use/Place, Jump/Fly, Hotbar, Skill, or Minimap to your favorite spot.\n" +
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
                                LobbyOverlay.HERO_LOADOUT -> HeroLoadoutOverlayContent(
                                    loadout = settings.heroLoadout,
                                    onUpdateLoadout = { updated ->
                                        onUpdateSettings { it.copy(heroLoadout = updated) }
                                    },
                                    onDone = { activeOverlay = LobbyOverlay.NONE }
                                )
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
    onOpenHeroLoadout: () -> Unit,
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
                color = Color(0xB80D1522),
                shape = CircleShape,
                border = BorderStroke(1.dp, VoxelAmber.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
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
                color = Color(0x9E0D1522),
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.clickable(onClick = onOpenWorlds)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(15.dp))
                    Text("$worldsCount Worlds", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }

            Surface(
                color = Color(0x9E0D1522),
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.clickable(onClick = onOpenBosses)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = VoxelAmber, modifier = Modifier.size(15.dp))
                    Text("$bossesDefeated/7 Bosses", style = MaterialTheme.typography.labelMedium, color = VoxelAmber)
                }
            }
        }

        // Right: Compact Icon Strip (Hero Studio, Bosses, HUD Layout, Audio, Settings)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LobbyTopIconButton(Icons.Default.Palette, "Hero Studio", VoxelViolet, "menu_hero_loadout_btn", onOpenHeroLoadout)
            LobbyTopIconButton(Icons.Default.WorkspacePremium, "Boss Pass", VoxelAmber, "menu_bosses_button", onOpenBosses)
            LobbyTopIconButton(Icons.Default.OpenWith, "HUD Layout", VoxelEmerald, "menu_hud_layout_card", onOpenHudHelp)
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
                color = if (isSelected) Color(0xD817273C) else Color(0x880A111D),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) mode.accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f)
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
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(mode.accent.copy(alpha = if (isSelected) 0.28f else 0.14f)),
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
    worlds: List<WorldEntity>,
    selectedWorldId: String?,
    selectedPrebuiltMap: MapTemplate?,
    onSelectWorld: (WorldEntity) -> Unit,
    onLaunchWorld: (WorldEntity) -> Unit,
    onEditWorld: (WorldEntity) -> Unit,
    onCreateWorldClick: () -> Unit,
    onOpenWorldsTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.testTag("lobby_right_options_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Previous Saved Worlds Translucent Panel
        Surface(
            color = Color(0x9C0B121E),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("right_saved_worlds_card")
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SAVED WORLDS (${worlds.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxelCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "All Maps >",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxelAmber,
                        modifier = Modifier
                            .clickable { onOpenWorldsTab(0) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("right_all_worlds_link")
                    )
                }

                if (selectedPrebuiltMap != null) {
                    Surface(
                        color = Color(0x28F59E0B),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenWorldsTab(1) }
                    ) {
                        Text(
                            text = "Prebuilt active: ${selectedPrebuiltMap.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (worlds.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x4D060B14))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Public,
                                contentDescription = null,
                                tint = VoxelCyan.copy(alpha = 0.7f),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "No saved worlds yet",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tap Create below to build one",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(worlds, key = { it.worldId }) { world ->
                            val isSelected = selectedPrebuiltMap == null && world.worldId == selectedWorldId
                            Surface(
                                color = if (isSelected) Color(0xCC182B42) else Color(0x66060B14),
                                shape = RoundedCornerShape(14.dp),
                                border = if (isSelected) BorderStroke(1.dp, VoxelAmber.copy(alpha = 0.85f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectWorld(world) }
                                    .testTag("right_saved_world_${world.worldId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = world.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) VoxelAmber else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${world.gameMode} • ${world.seed}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFCBD5E1),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEditWorld(world) },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("right_edit_world_${world.worldId}")
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Edit ${world.name}",
                                            tint = VoxelCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onLaunchWorld(world) },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("right_play_world_${world.worldId}")
                                    ) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Play ${world.name}",
                                            tint = VoxelEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pill Create Button
        Button(
            onClick = onCreateWorldClick,
            colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("right_create_world_btn")
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "CREATE",
                style = MaterialTheme.typography.labelLarge,
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun HeroCustomizeButton(
    loadout: HeroLoadoutConfig,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xBA111A2B),
        shape = CircleShape,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("lobby_customize_hero_btn")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Palette,
                contentDescription = "Customize Hero",
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    text = "HERO STUDIO • ARMOR & SKILLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "${loadout.equippedArmor?.displayName ?: loadout.skin.displayName} • ${loadout.skill.shortLabel} • ${loadout.power.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.Bolt,
                contentDescription = null,
                tint = VoxelAmber,
                modifier = Modifier.size(15.dp)
            )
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
    selectedPrebuilt: MapTemplate?,
    draftName: String,
    selectedMode: LobbyModeTile,
    onClick: () -> Unit
) {
    val realmTitle = when {
        selectedPrebuilt != null -> "${selectedPrebuilt.displayName} (Prebuilt)"
        activeWorld != null -> activeWorld.name
        else -> draftName
    }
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
                text = "$realmTitle • ${selectedMode.title} • Drag 3D Hero",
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
    selectedPrebuilt: MapTemplate?,
    selectedMode: LobbyModeTile,
    onOpenWorlds: () -> Unit,
    onOpenBosses: () -> Unit,
    onOpenLoadout: () -> Unit,
    onJoinOrCoop: () -> Unit,
    onPrimaryPlay: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Bottom-Left: Co-op / Join Strip
        Surface(
            color = Color(0xAE0B121E),
            shape = CircleShape,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Group, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(16.dp))
                Text(
                    text = when {
                        selectedPrebuilt != null -> "Prebuilt • ${selectedPrebuilt.displayName}"
                        activeWorld != null -> "World • ${activeWorld.name}"
                        else -> "LAN Co-op Ready"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onJoinOrCoop,
                    colors = ButtonDefaults.buttonColors(containerColor = VoxelAmber),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    shape = CircleShape,
                    modifier = Modifier.height(36.dp).testTag("menu_join_coop_button")
                ) {
                    Text("JOIN", style = MaterialTheme.typography.labelMedium, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Bottom-Right: Quick Utility Links + Primary START/PLAY Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenWorlds,
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0x880B121E)),
                border = BorderStroke(1.dp, VoxelCyan.copy(alpha = 0.65f)),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(44.dp).testTag("bottom_worlds_button")
            ) {
                Icon(Icons.Default.Public, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("WORLDS", style = MaterialTheme.typography.labelSmall, color = VoxelCyan, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onOpenBosses,
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0x880B121E)),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(44.dp).testTag("bottom_bosses_button")
            ) {
                Icon(Icons.Default.Explore, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("BOSSES", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            OutlinedButton(
                onClick = onOpenLoadout,
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0x880B121E)),
                border = BorderStroke(1.dp, VoxelAmber.copy(alpha = 0.5f)),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(44.dp).testTag("bottom_settings_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VoxelAmber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("LOADOUT", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            Button(
                onClick = onPrimaryPlay,
                colors = ButtonDefaults.buttonColors(containerColor = selectedMode.accent),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier.height(48.dp).testTag("create_world_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (activeWorld != null || selectedPrebuilt != null) "PLAY" else "START",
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
            .clip(CircleShape)
            .background(Color(0x9E0D1522))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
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
    tabIndex: Int,
    onSelectTab: (Int) -> Unit,
    worlds: List<WorldEntity>,
    selectedWorldId: String?,
    selectedPrebuiltMap: MapTemplate?,
    worldName: String,
    worldSeed: String,
    selectedMode: GameMode,
    editingMapSession: MapEditorSession?,
    onNameChange: (String) -> Unit,
    onSeedChange: (String) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectPrebuilt: (MapTemplate) -> Unit,
    onLaunchPrebuilt: (MapTemplate) -> Unit,
    onEditPrebuilt: (MapTemplate) -> Unit,
    onSelectWorld: (WorldEntity) -> Unit,
    onEditWorld: (WorldEntity) -> Unit,
    onStartNewMapDraft: () -> Unit,
    onCreateAndPlay: () -> Unit,
    onLaunchWorld: (WorldEntity) -> Unit,
    onDeleteWorld: (String) -> Unit,
    onCancelMapEdit: () -> Unit,
    onSaveMapOnly: () -> Unit,
    onSaveMapAndPlay: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(
                selected = tabIndex == 0,
                onClick = { onSelectTab(0) },
                text = { Text("Saved (${worlds.size})", maxLines = 1) },
                icon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("worlds_tab_saved")
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { onSelectTab(1) },
                text = { Text("Prebuilt (${MapTemplate.prebuiltMaps.size})", maxLines = 1) },
                icon = { Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("worlds_tab_prebuilt")
            )
            Tab(
                selected = tabIndex == 2,
                onClick = { onSelectTab(2) },
                text = { Text("Create / Edit", maxLines = 1) },
                icon = { Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("worlds_tab_create")
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tabIndex) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                            border = BorderStroke(1.dp, VoxelEmerald.copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("QUICK WORLD GENERATOR", style = MaterialTheme.typography.titleMedium, color = VoxelEmerald)
                                    OutlinedButton(
                                        onClick = onStartNewMapDraft,
                                        border = BorderStroke(1.dp, VoxelCyan),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.height(34.dp).testTag("worlds_open_map_painter_btn")
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Open Map Creator", style = MaterialTheme.typography.labelSmall, color = VoxelCyan)
                                    }
                                }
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
                                    FilterChip(
                                        selected = selectedMode == GameMode.ZOMBIES,
                                        onClick = { onSelectMode(GameMode.ZOMBIES) },
                                        label = { Text("Zombies") },
                                        modifier = Modifier.testTag("mode_zombies_chip")
                                    )
                                }
                                Button(
                                    onClick = onCreateAndPlay,
                                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("generate_new_world_button"),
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
                            text = "SAVED WORLDS — SELECT ANY MAP TO PLAY (${worlds.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = VoxelCyan
                        )
                    }

                    if (worlds.isEmpty()) {
                        item {
                            Surface(
                                color = SlateSurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, SlateBorder)
                            ) {
                                Text(
                                    text = "No saved worlds yet. Generate one above, pick a Prebuilt Map, or build one in Create / Edit.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFCBD5E1),
                                    modifier = Modifier.fillMaxWidth().padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(worlds, key = { it.worldId }) { world ->
                            val isSel = world.worldId == selectedWorldId && selectedPrebuiltMap == null
                            val bossCount = world.defeatedBossesCsv.split(",").count { it.isNotBlank() }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectWorld(world) }
                                    .testTag("saved_world_${world.worldId}"),
                                colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                                border = BorderStroke(1.5.dp, if (isSel) VoxelAmber else SlateBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = world.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isSel) VoxelAmber else Color.White,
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
                                        OutlinedButton(
                                            onClick = { onSelectWorld(world) },
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.height(44.dp).testTag("select_world_${world.worldId}")
                                        ) {
                                            Text(if (isSel) "Selected" else "Select")
                                        }
                                        IconButton(
                                            onClick = { onEditWorld(world) },
                                            modifier = Modifier.size(44.dp).testTag("edit_world_${world.worldId}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Modify World Map", tint = VoxelCyan)
                                        }
                                        IconButton(
                                            onClick = { onDeleteWorld(world.worldId) },
                                            modifier = Modifier.size(44.dp).testTag("delete_world_${world.worldId}")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete World", tint = MaterialTheme.colorScheme.error)
                                        }
                                        Button(
                                            onClick = { onLaunchWorld(world) },
                                            modifier = Modifier.height(44.dp).testTag("play_world_${world.worldId}")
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

                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "SELECT A PREBUILT WORLD OR MODIFY IT BEFORE ENTERING",
                            style = MaterialTheme.typography.labelLarge,
                            color = VoxelAmber
                        )
                    }
                    items(MapTemplate.prebuiltMaps, key = { it.id }) { tpl ->
                        val isSel = selectedPrebuiltMap == tpl
                        val accent = Color(tpl.accentHex)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectPrebuilt(tpl) }
                                .testTag("prebuilt_world_${tpl.id}"),
                            colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                            border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) accent else SlateBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.displayName, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                                    Text("${tpl.defaultMode.name} • ${tpl.subtitle}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onSelectPrebuilt(tpl) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(42.dp).testTag("select_prebuilt_${tpl.id}")
                                    ) {
                                        Text(if (isSel) "Selected" else "Select")
                                    }
                                    OutlinedButton(
                                        onClick = { onEditPrebuilt(tpl) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(42.dp).testTag("edit_prebuilt_${tpl.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Modify")
                                    }
                                    Button(
                                        onClick = { onLaunchPrebuilt(tpl) },
                                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                                        modifier = Modifier.height(42.dp).testTag("play_prebuilt_${tpl.id}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (editingMapSession != null) {
                        MapCreatorOverlayContent(
                            session = editingMapSession,
                            onCancel = onCancelMapEdit,
                            onSaveOnly = onSaveMapOnly,
                            onSaveAndPlay = onSaveMapAndPlay
                        )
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
