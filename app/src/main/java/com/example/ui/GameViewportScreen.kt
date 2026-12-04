package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AirlineSeatFlat
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ImageSizeOption
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HudLayoutConfig
import com.example.data.HudPosition
import com.example.game.ActiveModal
import com.example.game.AiPanelUiState
import com.example.game.GameSimulation
import com.example.game.HudState
import com.example.game.MinimapBlipKind
import com.example.game.MinimapSnapshot
import com.example.game.PlayerStance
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
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

import androidx.compose.material.icons.filled.Bolt
private enum class HudSlotId(val label: String) {
    MENU("MENU"),
    MAP("MAP"),
    JOYSTICK("JOYSTICK"),
    CROUCH("CROUCH"),
    LIE("LIE"),
    CLIMB("CLIMB"),
    EMOTE("WAVE"),
    SKILL("SKILL"),
    RUN("RUN"),
    JUMP("JUMP"),
    HIT("HIT"),
    USE("USE"),
    HOTBAR("HOTBAR")
}

private fun HudLayoutConfig.getSlot(id: HudSlotId): HudPosition = when (id) {
    HudSlotId.MENU -> topMenu
    HudSlotId.MAP -> minimap
    HudSlotId.JOYSTICK -> dpad
    HudSlotId.CROUCH -> crouch
    HudSlotId.LIE -> lie
    HudSlotId.CLIMB -> climb
    HudSlotId.EMOTE -> emote
    HudSlotId.SKILL -> skill
    HudSlotId.RUN -> sprint
    HudSlotId.JUMP -> jumpFly
    HudSlotId.HIT -> mineHit
    HudSlotId.USE -> placeUse
    HudSlotId.HOTBAR -> hotbar
}

private fun HudLayoutConfig.withSlot(id: HudSlotId, pos: HudPosition): HudLayoutConfig = when (id) {
    HudSlotId.MENU -> copy(topMenu = pos.clamped())
    HudSlotId.MAP -> copy(minimap = pos.clamped())
    HudSlotId.JOYSTICK -> copy(dpad = pos.clamped())
    HudSlotId.CROUCH -> copy(crouch = pos.clamped())
    HudSlotId.LIE -> copy(lie = pos.clamped())
    HudSlotId.CLIMB -> copy(climb = pos.clamped())
    HudSlotId.EMOTE -> copy(emote = pos.clamped())
    HudSlotId.SKILL -> copy(skill = pos.clamped())
    HudSlotId.RUN -> copy(sprint = pos.clamped())
    HudSlotId.JUMP -> copy(jumpFly = pos.clamped())
    HudSlotId.HIT -> copy(mineHit = pos.clamped())
    HudSlotId.USE -> copy(placeUse = pos.clamped())
    HudSlotId.HOTBAR -> copy(hotbar = pos.clamped())
}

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
    var isEditingHud by remember { mutableStateOf(false) }
    var draftLayout by remember(settings.hudLayout) { mutableStateOf(settings.hudLayout) }
    var selectedEditSlot by remember { mutableStateOf(HudSlotId.MENU) }

    BackHandler {
        when {
            isEditingHud -> {
                onUpdateSettings { it.copy(hudLayout = draftLayout) }
                isEditingHud = false
            }
            hud.activeModal != ActiveModal.NONE -> sim.setModal(ActiveModal.NONE)
            else -> sim.setModal(ActiveModal.PAUSE)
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
                .pointerInput(settings.lookSensitivity, settings.invertY, isEditingHud) {
                    if (!isEditingHud) {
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
                }
        )

        DisposableEffect(Unit) {
            onDispose { glViewRef?.onPause() }
        }

        // Center Crosshair & Mining Indicator
        if (!isEditingHud) {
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
        }

        // Tactical HUD Layer with Movable Buttons & Live Minimap
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            val density = LocalDensity.current
            val containerWidthPx = with(density) { maxWidth.toPx() }
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val isNarrow = maxWidth < 520.dp

            // 1. Top-Left Tactical Crest + Status & Event Feed (matching Image 1 top-left)
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TacticalCrestStatusCard(hud = hud)

                if (hud.recentEvents.isNotEmpty() && !isEditingHud) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        hud.recentEvents.take(3).forEach { ev ->
                            Text(
                                text = ev,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = if (isNarrow) 190.dp else 280.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x88090F1A))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // 2. Top-Center Boss Health Bar & Status Banner / Edit HUD Toolbar
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isEditingHud) {
                    val activePos = draftLayout.getSlot(selectedEditSlot)
                    Surface(
                        color = Color(0xEA0F172A),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, VoxelAmber),
                        modifier = Modifier.widthIn(max = 520.dp).testTag("hud_edit_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.OpenWith, contentDescription = null, tint = VoxelAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Drag to move • Drag corner or slide to resize",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                OutlinedButton(
                                    onClick = { draftLayout = HudLayoutConfig() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(34.dp).testTag("hud_edit_reset_btn")
                                ) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                                }
                                Button(
                                    onClick = {
                                        onUpdateSettings { it.copy(hudLayout = draftLayout) }
                                        isEditingHud = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(34.dp).testTag("hud_edit_done_btn")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Done", style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${selectedEditSlot.label} ${(activePos.scale * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoxelCyan,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(88.dp)
                                )
                                IconButton(
                                    onClick = {
                                        val next = activePos.copy(scale = activePos.scale - 0.1f).clamped()
                                        draftLayout = draftLayout.withSlot(selectedEditSlot, next)
                                    },
                                    modifier = Modifier.size(32.dp).testTag("hud_scale_minus_btn")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Shrink Button", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                                Slider(
                                    value = activePos.scale,
                                    onValueChange = { s ->
                                        draftLayout = draftLayout.withSlot(selectedEditSlot, activePos.copy(scale = s).clamped())
                                    },
                                    valueRange = 0.65f..1.65f,
                                    modifier = Modifier.weight(1f).height(28.dp).testTag("hud_scale_slider")
                                )
                                IconButton(
                                    onClick = {
                                        val next = activePos.copy(scale = activePos.scale + 0.1f).clamped()
                                        draftLayout = draftLayout.withSlot(selectedEditSlot, next)
                                    },
                                    modifier = Modifier.size(32.dp).testTag("hud_scale_plus_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Enlarge Button", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                } else {
                    hud.activeBossName?.let { bossName ->
                        Card(
                            modifier = Modifier.widthIn(max = 420.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xCC2A0B18)),
                            border = BorderStroke(1.5.dp, VoxelCrimson)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("$bossName • ${hud.activeBossTitle.orEmpty()}", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    Text("P${hud.activeBossPhase} ${hud.activeBossHp.roundToInt()}/${hud.activeBossMaxHp.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = VoxelAmber)
                                }
                                Spacer(Modifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = { (hud.activeBossHp / hud.activeBossMaxHp).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = VoxelCrimson,
                                    trackColor = Color.Black.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }

                    hud.statusBanner?.let { msg ->
                        Surface(
                            color = SlateSurface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, VoxelAmber)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = VoxelAmber,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // 3. Organized, Movable & Resizable Quick Menu Strip (Inventory, Settings, Pause)
            // Sound, 1P/3P Camera, Move/Resize HUD, Dungeons, AI Oracle, Multiplayer are organized cleanly inside Settings & Pause
            DraggableHudSlot(
                position = draftLayout.topMenu,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.MENU,
                label = "MENU",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.MENU },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(topMenu = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                val btnSize = (38.dp * draftLayout.topMenu.scale).coerceIn(26.dp, 68.dp)
                val iconSize = (18.dp * draftLayout.topMenu.scale).coerceIn(13.dp, 32.dp)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xAA090F1A))
                        .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudIconButton(
                        if (hud.isThirdPerson) Icons.Default.Visibility else Icons.Default.Person,
                        "Toggle 1P or 3P Camera",
                        if (hud.isThirdPerson) VoxelCyan else Color.White,
                        "hud_camera_btn",
                        btnSize,
                        iconSize
                    ) {
                        sim.toggleCameraView()
                    }
                    HudIconButton(Icons.Default.Backpack, "Inventory", VoxelEmerald, "hud_inv_btn", btnSize, iconSize) {
                        sim.setModal(ActiveModal.INVENTORY)
                    }
                    HudIconButton(
                        Icons.Default.Handyman,
                        "Crafting Table",
                        if (hud.hasNearbyWorkbench) VoxelAmber else Color(0xFFE2E8F0),
                        "hud_craft_btn",
                        btnSize,
                        iconSize
                    ) {
                        sim.setModal(ActiveModal.CRAFTING)
                    }
                    HudIconButton(Icons.Default.Settings, "Settings", VoxelAmber, "hud_settings_btn", btnSize, iconSize) {
                        sim.setModal(ActiveModal.SETTINGS)
                    }
                    HudIconButton(Icons.Default.Pause, "Pause Menu", Color.White, "hud_pause_btn", btnSize, iconSize) {
                        sim.setModal(ActiveModal.PAUSE)
                    }
                }
            }

            // 4. Movable & Resizable Minimap (Default Top-Right)
            DraggableHudSlot(
                position = draftLayout.minimap,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.MAP,
                label = "MAP",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.MAP },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(minimap = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                TacticalMinimapCard(
                    hud = hud,
                    sizeDp = (if (isNarrow) 94.dp else 112.dp) * draftLayout.minimap.scale,
                    onClick = { sim.setModal(ActiveModal.DUNGEONS) }
                )
            }

            // 5. Movable & Resizable 360° Virtual Joystick with Auto-Sprint Lock (Default Bottom-Left)
            DraggableHudSlot(
                position = draftLayout.dpad,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.JOYSTICK,
                label = "JOYSTICK",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.JOYSTICK },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(dpad = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                VirtualJoystick(
                    outerDiameter = (if (isNarrow) 104.dp else 116.dp) * draftLayout.dpad.scale,
                    thumbDiameter = (if (isNarrow) 40.dp else 44.dp) * draftLayout.dpad.scale,
                    externalLockCancelSignal = hud.isDead,
                    onMoveChange = { strafe, forward, locked ->
                        sim.setJoystickInput(strafe, forward, locked)
                    }
                )
            }

            // 5b. Separate Movable & Resizable Crouch Button
            DraggableHudSlot(
                position = draftLayout.crouch,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.CROUCH,
                label = "CROUCH",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.CROUCH },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(crouch = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                StanceToggleButton(
                    icon = Icons.Default.KeyboardArrowDown,
                    label = "CRCH",
                    contentDesc = "Toggle Crouch",
                    active = hud.stance == PlayerStance.CROUCHING,
                    activeColor = VoxelCyan,
                    tag = "ctrl_crouch",
                    buttonSize = (48.dp * draftLayout.crouch.scale).coerceIn(36.dp, 76.dp),
                    onClick = { sim.toggleCrouch() }
                )
            }

            // 5c. Separate Movable & Resizable Lie / Prone Button
            DraggableHudSlot(
                position = draftLayout.lie,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.LIE,
                label = "LIE",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.LIE },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(lie = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                StanceToggleButton(
                    icon = Icons.Default.AirlineSeatFlat,
                    label = "LIE",
                    contentDesc = "Toggle Lying Down",
                    active = hud.stance == PlayerStance.LYING,
                    activeColor = VoxelEmerald,
                    tag = "ctrl_lie",
                    buttonSize = (48.dp * draftLayout.lie.scale).coerceIn(36.dp, 76.dp),
                    onClick = { sim.toggleLying() }
                )
            }

            // 5d. Separate Movable & Resizable Climb Button
            DraggableHudSlot(
                position = draftLayout.climb,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.CLIMB,
                label = "CLIMB",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.CLIMB },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(climb = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                StanceToggleButton(
                    icon = Icons.Default.Stairs,
                    label = "CLMB",
                    contentDesc = "Toggle Wall Climbing",
                    active = hud.isClimbing || hud.isWallClimbEnabled,
                    activeColor = VoxelAmber,
                    tag = "ctrl_climb",
                    buttonSize = (48.dp * draftLayout.climb.scale).coerceIn(36.dp, 76.dp),
                    onClick = { sim.toggleWallClimb() }
                )
            }

            // 5e. Separate Movable & Resizable Wave Emote Button
            DraggableHudSlot(
                position = draftLayout.emote,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.EMOTE,
                label = "WAVE",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.EMOTE },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(emote = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                StanceToggleButton(
                    icon = Icons.Default.EmojiEmotions,
                    label = "WAVE",
                    contentDesc = "Trigger Emote Animation",
                    active = hud.isEmoting,
                    activeColor = VoxelViolet,
                    tag = "ctrl_emote",
                    buttonSize = (48.dp * draftLayout.emote.scale).coerceIn(36.dp, 76.dp),
                    onClick = { sim.triggerEmote() }
                )
            }

            // 6. Movable & Resizable Sprint Button
            DraggableHudSlot(
                position = draftLayout.sprint,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.RUN,
                label = "RUN",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.RUN },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(sprint = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                val sprintSize = 48.dp * draftLayout.sprint.scale
                Surface(
                    color = if (hud.isSprinting) VoxelAmber else SlateSurface.copy(alpha = 0.85f),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, if (hud.isSprinting) Color.White else SlateBorder),
                    modifier = Modifier
                        .size(sprintSize)
                        .clickable { sim.toggleSprint() }
                        .testTag("ctrl_sprint")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.DirectionsRun,
                            contentDescription = "Toggle Sprint",
                            tint = if (hud.isSprinting) Color.Black else Color.White,
                            modifier = Modifier.size(20.dp * draftLayout.sprint.scale)
                        )
                        Text(
                            text = if (hud.isSprinting) "RUN" else "WALK",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.isSprinting) Color.Black else Color.White
                        )
                    }
                }
            }

            // 7. Movable & Resizable Jump / Fly / Descend Cluster
            DraggableHudSlot(
                position = draftLayout.jumpFly,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.JUMP,
                label = "JUMP",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.JUMP },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(jumpFly = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                val jumpScale = draftLayout.jumpFly.scale
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (hud.gameMode == GameMode.CREATIVE) {
                        HudIconButton(
                            icon = Icons.Default.Flight,
                            desc = "Toggle Fly",
                            tint = if (hud.isFlying) VoxelCyan else Color.White,
                            tag = "ctrl_fly",
                            buttonSize = 46.dp * jumpScale,
                            iconSize = 18.dp * jumpScale
                        ) { sim.toggleFlight() }

                        HoldButton(
                            icon = Icons.Default.ArrowDownward,
                            label = "DN",
                            tag = "ctrl_descend",
                            buttonSize = 46.dp * jumpScale,
                            onPress = { sim.inputDescendHeld = true },
                            onRelease = { sim.inputDescendHeld = false }
                        )
                    }
                    HoldButton(
                        icon = Icons.Default.ArrowUpward,
                        label = if (hud.isFlying) "UP" else "JMP",
                        tag = "ctrl_jump",
                        buttonSize = 46.dp * jumpScale,
                        onPress = { sim.inputJumpHeld = true },
                        onRelease = { sim.inputJumpHeld = false }
                    )
                }
            }

            // 8. Movable & Resizable Primary Mine / Hit Button
            DraggableHudSlot(
                position = draftLayout.mineHit,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.HIT,
                label = "HIT",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.HIT },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(mineHit = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                val hitScale = draftLayout.mineHit.scale
                Surface(
                    color = VoxelAmber.copy(alpha = 0.90f),
                    shape = CircleShape,
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .size(66.dp * hitScale)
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
                        Icon(Icons.Default.Construction, contentDescription = "Break or Attack", tint = Color(0xFF1A1204), modifier = Modifier.size(22.dp * hitScale))
                        Text("HIT", style = MaterialTheme.typography.labelSmall, color = Color(0xFF1A1204), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // 9. Movable & Resizable Secondary Place / Use / Eat Button
            DraggableHudSlot(
                position = draftLayout.placeUse,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.USE,
                label = "USE",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.USE },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(placeUse = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                val useScale = draftLayout.placeUse.scale
                Surface(
                    color = VoxelEmerald.copy(alpha = 0.90f),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .size(56.dp * useScale)
                        .clickable { sim.placeOrInteract() }
                        .testTag("ctrl_place_use")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Build, contentDescription = "Place or Use", tint = Color(0xFF042F1E), modifier = Modifier.size(19.dp * useScale))
                        Text("USE", style = MaterialTheme.typography.labelSmall, color = Color(0xFF042F1E), fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 9b. Movable & Resizable Active Hero Skill Button
            DraggableHudSlot(
                position = draftLayout.skill,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.SKILL,
                label = "SKILL",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.SKILL },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(skill = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                val skillScale = draftLayout.skill.scale
                val activeSkill = hud.heroLoadout.skill
                val onCooldown = hud.skillCooldownSec > 0.05f
                val skillColor = Color(activeSkill.accentColorHex)
                Surface(
                    color = if (onCooldown) SlateSurface.copy(alpha = 0.78f) else skillColor.copy(alpha = 0.92f),
                    shape = CircleShape,
                    border = BorderStroke(
                        width = 1.8.dp,
                        color = if (onCooldown) skillColor.copy(alpha = 0.6f) else Color.White
                    ),
                    modifier = Modifier
                        .size(52.dp * skillScale)
                        .clip(CircleShape)
                        .clickable { sim.triggerActiveSkill() }
                        .testTag("ctrl_skill")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Use Hero Skill ${activeSkill.displayName}",
                            tint = if (onCooldown) skillColor else Color(0xFF090F1A),
                            modifier = Modifier.size(18.dp * skillScale)
                        )
                        Text(
                            text = if (onCooldown) "${hud.skillCooldownSec.roundToInt()}s" else activeSkill.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (onCooldown) Color.White else Color(0xFF090F1A),
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }

            // 10. Movable & Resizable Bottom-Center HP/Hunger + 9-Slot Hotbar
            DraggableHudSlot(
                position = draftLayout.hotbar,
                isEditing = isEditingHud,
                isSelected = selectedEditSlot == HudSlotId.HOTBAR,
                label = "HOTBAR",
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onSelect = { selectedEditSlot = HudSlotId.HOTBAR },
                onUpdatePosition = { pos -> draftLayout = draftLayout.copy(hotbar = pos) },
                onCommit = { onUpdateSettings { it.copy(hudLayout = draftLayout) } }
            ) {
                val hotbarScale = draftLayout.hotbar.scale
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hud.gameMode != GameMode.CREATIVE) {
                        Row(
                            modifier = Modifier.width((if (isNarrow) 260.dp else 330.dp) * hotbarScale),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatBar(
                                icon = Icons.Default.Favorite,
                                label = "HP ${hud.health.roundToInt()}",
                                fraction = hud.health / hud.maxHealth,
                                color = VoxelCrimson,
                                modifier = Modifier.weight(1f)
                            )
                            StatBar(
                                icon = Icons.Default.Restaurant,
                                label = "Food ${hud.hunger.roundToInt()}",
                                fraction = hud.hunger / hud.maxHunger,
                                color = VoxelAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val slotSize = (if (isNarrow) 34.dp else 40.dp) * hotbarScale
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xDA0B121E))
                            .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (i in 0 until 9) {
                            val slot = hud.hotbar.getOrNull(i)
                            val selected = hud.selectedSlot == i
                            Box(
                                modifier = Modifier
                                    .size(slotSize)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (selected) Color(0xFF283548) else Color(0xFF131B24))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) VoxelAmber else SlateBorder,
                                        shape = RoundedCornerShape(5.dp)
                                    )
                                    .clickable { sim.selectHotbarSlot(i) }
                                    .testTag("hotbar_slot_$i"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (slot != null) {
                                    VoxelItemIcon(
                                        item = slot.item,
                                        modifier = Modifier.size((if (isNarrow) 23.dp else 28.dp) * hotbarScale)
                                    )
                                    if (slot.count > 1) {
                                        Text(
                                            text = "${slot.count}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VoxelAmber,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(Color(0xCC09101A))
                                                .padding(horizontal = 2.dp)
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
            onCustomizeHud = {
                draftLayout = settings.hudLayout
                isEditingHud = true
            },
            onResetHud = {
                val reset = HudLayoutConfig()
                draftLayout = reset
                onUpdateSettings { it.copy(hudLayout = reset) }
            },
            onSaveNow = onSaveNow,
            onSaveAndExit = onSaveAndExit
        )
    }
}

@Composable
private fun DraggableHudSlot(
    position: HudPosition,
    isEditing: Boolean,
    isSelected: Boolean,
    label: String,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onSelect: () -> Unit,
    onUpdatePosition: (HudPosition) -> Unit,
    onCommit: () -> Unit,
    content: @Composable () -> Unit
) {
    var widgetSize by remember { mutableStateOf(IntSize.Zero) }
    val availW = (containerWidthPx - widgetSize.width).coerceAtLeast(1f)
    val availH = (containerHeightPx - widgetSize.height).coerceAtLeast(1f)
    val offsetX = (position.xFrac * availW).roundToInt()
    val offsetY = (position.yFrac * availH).roundToInt()

    val currentPos by rememberUpdatedState(position)
    val currentAvailW by rememberUpdatedState(availW)
    val currentAvailH by rememberUpdatedState(availH)

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .onSizeChanged { widgetSize = it }
            .then(
                if (isEditing) {
                    val accent = if (isSelected) VoxelCyan else VoxelAmber
                    Modifier
                        .border(if (isSelected) 2.dp else 1.5.dp, accent, RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = if (isSelected) 0.22f else 0.12f), RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
    ) {
        content()

        if (isEditing) {
            val accent = if (isSelected) VoxelCyan else VoxelAmber
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onSelect() })
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { onSelect() },
                            onDragEnd = { onCommit() },
                            onDragCancel = { onCommit() }
                        ) { change, dragAmount ->
                            change.consume()
                            val curX = currentPos.xFrac * currentAvailW + dragAmount.x
                            val curY = currentPos.yFrac * currentAvailH + dragAmount.y
                            onUpdatePosition(
                                currentPos.copy(
                                    xFrac = (curX / currentAvailW).coerceIn(0f, 1f),
                                    yFrac = (curY / currentAvailH).coerceIn(0f, 1f)
                                ).clamped()
                            )
                        }
                    }
            ) {
                Surface(
                    color = accent,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Text(
                        text = if (isSelected) "$label ${(position.scale * 100).roundToInt()}%" else label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                // Bottom-right corner drag handle to resize the button directly on screen
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                        .background(accent)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { onSelect() },
                                onDragEnd = { onCommit() },
                                onDragCancel = { onCommit() }
                            ) { change, dragAmount ->
                                change.consume()
                                val delta = (dragAmount.x + dragAmount.y) / 140f
                                onUpdatePosition(
                                    currentPos.copy(scale = currentPos.scale + delta).clamped()
                                )
                            }
                        }
                        .testTag("resize_handle_${label.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.OpenInFull,
                        contentDescription = "Drag to resize $label",
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TacticalCrestStatusCard(hud: HudState) {
    val isNight = hud.timeOfDay > 0.55f || hud.timeOfDay < 0.05f
    val totalMinutes = (hud.timeOfDay * 24f * 60f).toInt().coerceIn(0, 1439)
    val hour = totalMinutes / 60
    val min = totalMinutes % 60
    val timeLabel = "%02d:%02d".format(hour, min)

    Surface(
        color = Color(0xC80B121E),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tactical Shield Crest (like Image 1 top-left emblem)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF172536))
                    .border(1.dp, VoxelCyan, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(20.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                if (hud.gameMode == GameMode.ZOMBIES) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "WAVE ${hud.zombieWave}",
                            style = MaterialTheme.typography.titleSmall,
                            color = VoxelCrimson,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${hud.zombiesRemainingInWave} LEFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = "• ${hud.zombieKills} KILLS",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelAmber
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${hud.defeatedBossIds.size}/7",
                            style = MaterialTheme.typography.titleSmall,
                            color = VoxelCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "BOSSES",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = "• ${(hud.armorDefense * 100).roundToInt()}% DEF",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelEmerald
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isNight) Icons.Default.NightsStay else Icons.Default.WbSunny,
                        contentDescription = "Time of day",
                        tint = if (isNight) VoxelCyan else VoxelAmber,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "$timeLabel • ${hud.gameMode.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxelAmber
                    )
                    val stateLabel = when {
                        hud.isClimbing -> "CLIMB"
                        hud.stance == PlayerStance.LYING -> "PRONE"
                        hud.stance == PlayerStance.CROUCHING -> "CROUCH"
                        hud.isSwimming -> "SWIM"
                        hud.isFlying -> "FLY"
                        else -> null
                    }
                    if (stateLabel != null) {
                        Text(
                            text = "• $stateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (hud.vitalityBuffSec > 0.5f) {
                        Text(
                            text = "• SURGE ${hud.vitalityBuffSec.roundToInt()}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalMinimapCard(
    hud: HudState,
    sizeDp: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xD80A111C),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, VoxelCyan.copy(alpha = 0.7f)),
        modifier = Modifier
            .width(sizeDp)
            .clickable(onClick = onClick)
            .testTag("hud_minimap")
    ) {
        Column {
            Box(modifier = Modifier.size(sizeDp)) {
                VoxelMinimapCanvas(
                    snapshot = hud.minimap,
                    yawDeg = hud.yawDeg,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = "N",
                    style = MaterialTheme.typography.labelSmall,
                    color = VoxelAmber,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                )
                Text(
                    text = "${hud.playerX.roundToInt()}, ${hud.playerZ.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .background(Color(0x99000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (hud.gameMode == GameMode.ZOMBIES) {
                        "ARENA (${hud.arenaRadius * 2}×${hud.arenaRadius * 2})"
                    } else {
                        (hud.currentDungeon?.displayName ?: hud.currentBiome.displayName).uppercase()
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hud.gameMode == GameMode.ZOMBIES) VoxelCrimson else if (hud.currentDungeon != null) VoxelAmber else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VoxelMinimapCanvas(
    snapshot: MinimapSnapshot,
    yawDeg: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val grid = snapshot.gridSize.coerceAtLeast(1)
        val cellW = size.width / grid
        val cellH = size.height / grid
        val colors = snapshot.colors

        for (gz in 0 until grid) {
            for (gx in 0 until grid) {
                val idx = gz * grid + gx
                val cInt = if (idx < colors.size) colors[idx] else 0xFF1E293B.toInt()
                drawRect(
                    color = Color(cInt),
                    topLeft = Offset(gx * cellW, gz * cellH),
                    size = Size(cellW + 0.6f, cellH + 0.6f)
                )
            }
        }

        // Subtle tactical grid lines
        val midX = size.width * 0.5f
        val midY = size.height * 0.5f
        drawLine(Color.White.copy(alpha = 0.14f), Offset(midX, 0f), Offset(midX, size.height), strokeWidth = 1f)
        drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1f)

        // Blips (creatures, bosses, allies, nearby dungeons)
        for (blip in snapshot.blips) {
            val bx = (0.5f + blip.relX * 0.46f) * size.width
            val bz = (0.5f + blip.relZ * 0.46f) * size.height
            val color = when (blip.kind) {
                MinimapBlipKind.PASSIVE -> VoxelEmerald
                MinimapBlipKind.HOSTILE -> VoxelCrimson
                MinimapBlipKind.BOSS -> VoxelAmber
                MinimapBlipKind.ALLY -> VoxelCyan
                MinimapBlipKind.DUNGEON -> VoxelViolet
            }
            val radius = when (blip.kind) {
                MinimapBlipKind.BOSS -> 4.8f
                MinimapBlipKind.DUNGEON -> 4.0f
                else -> 3.0f
            }
            drawCircle(color = color, radius = radius, center = Offset(bx, bz))
        }

        // Player directional triangle in center
        rotate(degrees = -yawDeg + 180f, pivot = Offset(midX, midY)) {
            val path = Path().apply {
                moveTo(midX, midY - 7f)
                lineTo(midX + 5f, midY + 5f)
                lineTo(midX, midY + 2f)
                lineTo(midX - 5f, midY + 5f)
                close()
            }
            drawPath(path = path, color = Color(0xFFFACC15))
        }
    }
}

@Composable
private fun HudIconButton(
    icon: ImageVector,
    desc: String,
    tint: Color,
    tag: String,
    buttonSize: Dp = 40.dp,
    iconSize: Dp = 18.dp,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(buttonSize)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xC80B121E))
            .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun HoldButton(
    icon: ImageVector,
    label: String,
    tag: String,
    buttonSize: Dp = 46.dp,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    Surface(
        color = SlateSurface.copy(alpha = 0.82f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .size(buttonSize)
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
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size((buttonSize * 0.37f).coerceIn(12.dp, 28.dp)))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Clip)
        }
    }
}

@Composable
private fun StanceToggleButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    active: Boolean,
    activeColor: Color,
    tag: String,
    buttonSize: Dp = 48.dp,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) activeColor else SlateSurface.copy(alpha = 0.85f),
        shape = CircleShape,
        border = BorderStroke(1.5.dp, if (active) Color.White else SlateBorder),
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (active) Color.Black else Color.White,
                modifier = Modifier.size((buttonSize * 0.38f).coerceIn(13.dp, 26.dp))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) Color.Black else Color.White,
                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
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
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xCC0B121E))
            .border(1.dp, SlateBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = color,
                trackColor = Color.Black.copy(alpha = 0.5f)
            )
        }
    }
}
