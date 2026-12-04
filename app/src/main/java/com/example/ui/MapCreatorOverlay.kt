package com.example.ui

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GameMode
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCrimson
import com.example.ui.theme.VoxelCyan
import com.example.ui.theme.VoxelEmerald
import com.example.ui.theme.VoxelViolet
import com.example.world.MapBrushTool
import com.example.world.MapEditorSession
import com.example.world.MapTemplate
import kotlin.math.floor

@Composable
fun MapCreatorOverlayContent(
    session: MapEditorSession,
    onCancel: () -> Unit,
    onSaveOnly: () -> Unit,
    onSaveAndPlay: () -> Unit
) {
    var mapName by remember(session) { mutableStateOf(session.mapName) }
    var seedText by remember(session) { mutableStateOf(session.seed.toString()) }
    var selectedMode by remember(session) { mutableStateOf(session.gameMode) }
    var selectedTemplate by remember(session) { mutableStateOf(session.activeTemplate) }
    var selectedTool by remember { mutableStateOf(MapBrushTool.BRICK_WALL) }
    var brushRadius by remember { mutableIntStateOf(0) } // 0 -> 1x1, 1 -> 3x3, 2 -> 5x5
    var paintRevision by remember { mutableIntStateOf(0) }
    var lastCursorCoord by remember { mutableStateOf(Pair(session.spawnX, session.spawnZ)) }

    fun handlePaint(offset: Offset, widthPx: Float, heightPx: Float) {
        if (widthPx <= 0f || heightPx <= 0f) return
        val gx = floor((offset.x / widthPx) * MapEditorSession.GRID_SIZE).toInt()
            .coerceIn(0, MapEditorSession.GRID_SIZE - 1)
        val gz = floor((offset.y / heightPx) * MapEditorSession.GRID_SIZE).toInt()
            .coerceIn(0, MapEditorSession.GRID_SIZE - 1)
        val wx = MapEditorSession.GRID_MIN + gx
        val wz = MapEditorSession.GRID_MIN + gz
        lastCursorCoord = wx to wz
        session.paintAt(wx, wz, selectedTool, brushRadius)
        paintRevision++
    }

    val (cursorBlock, cursorH) = remember(paintRevision, lastCursorCoord) {
        session.getTopBlockAndHeight(lastCursorCoord.first, lastCursorCoord.second)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 560.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MapCanvasPane(
                    session = session,
                    paintRevision = paintRevision,
                    selectedTool = selectedTool,
                    brushRadius = brushRadius,
                    cursorCoord = lastCursorCoord,
                    cursorInfo = "X:${lastCursorCoord.first} Z:${lastCursorCoord.second} • ${cursorBlock.displayName} (Y=$cursorH)",
                    onPaint = ::handlePaint,
                    onStampShelter = {
                        session.stampStarterShelter(0, 0)
                        paintRevision++
                    },
                    onStampAltar = {
                        session.stampBossArenaRing(0, 0)
                        paintRevision++
                    },
                    onFlatten = {
                        session.clearStructures()
                        paintRevision++
                    },
                    modifier = Modifier.width(276.dp).fillMaxHeight()
                )

                MapControlsPane(
                    session = session,
                    mapName = mapName,
                    seedText = seedText,
                    selectedMode = selectedMode,
                    selectedTemplate = selectedTemplate,
                    selectedTool = selectedTool,
                    brushRadius = brushRadius,
                    onNameChange = {
                        mapName = it
                        session.mapName = it
                    },
                    onSeedChange = { txt ->
                        seedText = txt
                        txt.toLongOrNull()?.let { session.updateSeed(it) }
                        paintRevision++
                    },
                    onRandomizeSeed = {
                        val s = ((System.nanoTime() xor 0x5DEECE66DL) and 0xFFFFFFL)
                        seedText = s.toString()
                        session.updateSeed(s)
                        paintRevision++
                    },
                    onSelectMode = { mode ->
                        selectedMode = mode
                        session.gameMode = mode
                    },
                    onSelectTemplate = { tpl ->
                        selectedTemplate = tpl
                        if (!session.isExistingWorld && mapName.isBlank()) {
                            mapName = tpl.displayName
                            session.mapName = tpl.displayName
                        }
                        if (tpl == MapTemplate.ZOMBIE_COLOSSEUM) {
                            selectedMode = GameMode.ZOMBIES
                            session.gameMode = GameMode.ZOMBIES
                        }
                        session.applyTemplate(tpl)
                        paintRevision++
                    },
                    onSelectTool = { selectedTool = it },
                    onSelectBrushRadius = { brushRadius = it },
                    onCancel = onCancel,
                    onSaveOnly = {
                        session.mapName = mapName.ifBlank { selectedTemplate.displayName }
                        onSaveOnly()
                    },
                    onSaveAndPlay = {
                        session.mapName = mapName.ifBlank { selectedTemplate.displayName }
                        onSaveAndPlay()
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MapCanvasPane(
                    session = session,
                    paintRevision = paintRevision,
                    selectedTool = selectedTool,
                    brushRadius = brushRadius,
                    cursorCoord = lastCursorCoord,
                    cursorInfo = "X:${lastCursorCoord.first} Z:${lastCursorCoord.second} • ${cursorBlock.displayName} (Y=$cursorH)",
                    onPaint = ::handlePaint,
                    onStampShelter = {
                        session.stampStarterShelter(0, 0)
                        paintRevision++
                    },
                    onStampAltar = {
                        session.stampBossArenaRing(0, 0)
                        paintRevision++
                    },
                    onFlatten = {
                        session.clearStructures()
                        paintRevision++
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                MapControlsPane(
                    session = session,
                    mapName = mapName,
                    seedText = seedText,
                    selectedMode = selectedMode,
                    selectedTemplate = selectedTemplate,
                    selectedTool = selectedTool,
                    brushRadius = brushRadius,
                    onNameChange = {
                        mapName = it
                        session.mapName = it
                    },
                    onSeedChange = { txt ->
                        seedText = txt
                        txt.toLongOrNull()?.let { session.updateSeed(it) }
                        paintRevision++
                    },
                    onRandomizeSeed = {
                        val s = ((System.nanoTime() xor 0x5DEECE66DL) and 0xFFFFFFL)
                        seedText = s.toString()
                        session.updateSeed(s)
                        paintRevision++
                    },
                    onSelectMode = { mode ->
                        selectedMode = mode
                        session.gameMode = mode
                    },
                    onSelectTemplate = { tpl ->
                        selectedTemplate = tpl
                        if (tpl == MapTemplate.ZOMBIE_COLOSSEUM) {
                            selectedMode = GameMode.ZOMBIES
                            session.gameMode = GameMode.ZOMBIES
                        }
                        session.applyTemplate(tpl)
                        paintRevision++
                    },
                    onSelectTool = { selectedTool = it },
                    onSelectBrushRadius = { brushRadius = it },
                    onCancel = onCancel,
                    onSaveOnly = {
                        session.mapName = mapName.ifBlank { selectedTemplate.displayName }
                        onSaveOnly()
                    },
                    onSaveAndPlay = {
                        session.mapName = mapName.ifBlank { selectedTemplate.displayName }
                        onSaveAndPlay()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun MapCanvasPane(
    session: MapEditorSession,
    paintRevision: Int,
    selectedTool: MapBrushTool,
    brushRadius: Int,
    cursorCoord: Pair<Int, Int>,
    cursorInfo: String,
    onPaint: (Offset, Float, Float) -> Unit,
    onStampShelter: () -> Unit,
    onStampAltar: () -> Unit,
    onFlatten: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("33×33 WORLD MAP (TAP/DRAG)", style = MaterialTheme.typography.labelMedium, color = VoxelCyan, fontWeight = FontWeight.Bold)
            Text(
                text = "Edits: ${session.editCount}",
                style = MaterialTheme.typography.labelSmall,
                color = VoxelAmber
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF070C14))
                .border(1.5.dp, SlateBorder, RoundedCornerShape(10.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("map_editor_canvas")
                    .pointerInput(selectedTool, brushRadius) {
                        detectTapGestures { offset ->
                            onPaint(offset, size.width.toFloat(), size.height.toFloat())
                        }
                    }
                    .pointerInput(selectedTool, brushRadius) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            onPaint(change.position, size.width.toFloat(), size.height.toFloat())
                        }
                    }
            ) {
                val rev = paintRevision // Trigger redraw on every edit
                val grid = MapEditorSession.GRID_SIZE
                val cellW = size.width / grid
                val cellH = size.height / grid
                for (gz in 0 until grid) {
                    val wz = MapEditorSession.GRID_MIN + gz
                    for (gx in 0 until grid) {
                        val wx = MapEditorSession.GRID_MIN + gx
                        val colorInt = session.getCellColor(wx, wz)
                        drawRect(
                            color = Color(colorInt),
                            topLeft = Offset(gx * cellW, gz * cellH),
                            size = Size(cellW + 0.6f, cellH + 0.6f)
                        )
                    }
                }
                // Subtle grid lines every 4 blocks
                for (i in 0..grid step 4) {
                    val px = i * cellW
                    val py = i * cellH
                    drawLine(Color.Black.copy(alpha = 0.25f), Offset(px, 0f), Offset(px, size.height), strokeWidth = 1f)
                    drawLine(Color.Black.copy(alpha = 0.25f), Offset(0f, py), Offset(size.width, py), strokeWidth = 1f)
                }

                // Highlight Spawn Position
                val spGx = (session.spawnX - MapEditorSession.GRID_MIN).coerceIn(0, grid - 1)
                val spGz = (session.spawnZ - MapEditorSession.GRID_MIN).coerceIn(0, grid - 1)
                val spCenter = Offset((spGx + 0.5f) * cellW, (spGz + 0.5f) * cellH)
                drawCircle(
                    color = Color(0xFF22D3EE),
                    radius = cellW * 0.72f,
                    center = spCenter
                )
                drawCircle(
                    color = Color.Black,
                    radius = cellW * 0.72f,
                    center = spCenter,
                    style = Stroke(width = 2.5f)
                )

                // Highlight Last Edited Cursor Cell
                val curGx = (cursorCoord.first - MapEditorSession.GRID_MIN).coerceIn(0, grid - 1)
                val curGz = (cursorCoord.second - MapEditorSession.GRID_MIN).coerceIn(0, grid - 1)
                drawRect(
                    color = Color.White,
                    topLeft = Offset(curGx * cellW, curGz * cellH),
                    size = Size(cellW, cellH),
                    style = Stroke(width = 2f)
                )
                if (rev < 0) Unit
            }
        }

        Text(
            text = cursorInfo,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFCBD5E1),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onStampShelter,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(34.dp).testTag("map_stamp_cabin_btn")
            ) {
                Text("+ Cabin", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            OutlinedButton(
                onClick = onStampAltar,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(34.dp).testTag("map_stamp_altar_btn")
            ) {
                Text("+ Altar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            OutlinedButton(
                onClick = onFlatten,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(34.dp).testTag("map_flatten_btn")
            ) {
                Text("Flatten", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MapControlsPane(
    session: MapEditorSession,
    mapName: String,
    seedText: String,
    selectedMode: GameMode,
    selectedTemplate: MapTemplate,
    selectedTool: MapBrushTool,
    brushRadius: Int,
    onNameChange: (String) -> Unit,
    onSeedChange: (String) -> Unit,
    onRandomizeSeed: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectTemplate: (MapTemplate) -> Unit,
    onSelectTool: (MapBrushTool) -> Unit,
    onSelectBrushRadius: (Int) -> Unit,
    onCancel: () -> Unit,
    onSaveOnly: () -> Unit,
    onSaveAndPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = mapName,
                    onValueChange = onNameChange,
                    label = { Text("World / Map Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f).testTag("map_editor_name_input")
                )
                OutlinedTextField(
                    value = seedText,
                    onValueChange = onSeedChange,
                    label = { Text("Seed") },
                    singleLine = true,
                    enabled = !session.isExistingWorld,
                    modifier = Modifier.weight(0.9f).testTag("map_editor_seed_input")
                )
                if (!session.isExistingWorld) {
                    OutlinedButton(
                        onClick = onRandomizeSeed,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(50.dp).testTag("map_editor_random_seed_btn")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Randomize Seed", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedMode == GameMode.SURVIVAL,
                    onClick = { onSelectMode(GameMode.SURVIVAL) },
                    label = { Text("Survival") },
                    leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("map_mode_survival")
                )
                FilterChip(
                    selected = selectedMode == GameMode.CREATIVE,
                    onClick = { onSelectMode(GameMode.CREATIVE) },
                    label = { Text("Creative") },
                    leadingIcon = { Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("map_mode_creative")
                )
                FilterChip(
                    selected = selectedMode == GameMode.ZOMBIES,
                    onClick = { onSelectMode(GameMode.ZOMBIES) },
                    label = { Text("Zombies") },
                    leadingIcon = { Icon(Icons.Default.Dangerous, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("map_mode_zombies")
                )
            }

            Text("PREBUILT WORLDS & TEMPLATES", style = MaterialTheme.typography.labelLarge, color = VoxelAmber)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(MapTemplate.entries, key = { it.id }) { tpl ->
                    val isSel = selectedTemplate == tpl
                    val accent = Color(tpl.accentHex)
                    Surface(
                        color = if (isSel) accent.copy(alpha = 0.22f) else SlateSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) accent else SlateBorder),
                        modifier = Modifier
                            .width(142.dp)
                            .clickable { onSelectTemplate(tpl) }
                            .testTag("map_template_${tpl.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text(
                                text = tpl.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSel) accent else Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tpl.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PAINT BRUSHES", style = MaterialTheme.typography.labelLarge, color = VoxelCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0 to "1×1", 1 to "3×3", 2 to "5×5").forEach { (rad, label) ->
                        val active = brushRadius == rad
                        Surface(
                            color = if (active) VoxelCyan.copy(alpha = 0.24f) else SlateSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (active) VoxelCyan else SlateBorder),
                            modifier = Modifier
                                .clickable { onSelectBrushRadius(rad) }
                                .testTag("map_brush_size_${rad}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) VoxelCyan else Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 90.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().height(148.dp)
            ) {
                items(MapBrushTool.entries, key = { it.id }) { tool ->
                    val isSel = selectedTool == tool
                    val swatch = Color(tool.colorArgb)
                    Surface(
                        color = if (isSel) swatch.copy(alpha = 0.24f) else SlateSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) swatch else SlateBorder),
                        modifier = Modifier
                            .height(42.dp)
                            .clickable { onSelectTool(tool) }
                            .testTag("map_brush_${tool.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(if (tool.isSpawnTool) CircleShape else RoundedCornerShape(3.dp))
                                    .background(swatch)
                                    .border(1.dp, Color.White.copy(alpha = 0.5f), if (tool.isSpawnTool) CircleShape else RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = tool.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(0.85f).height(46.dp).testTag("map_editor_cancel_btn")
            ) {
                Text("Cancel")
            }
            OutlinedButton(
                onClick = onSaveOnly,
                border = BorderStroke(1.dp, VoxelCyan),
                modifier = Modifier.weight(1f).height(46.dp).testTag("map_editor_save_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save World", color = VoxelCyan, maxLines = 1)
            }
            Button(
                onClick = onSaveAndPlay,
                colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald),
                modifier = Modifier.weight(1.25f).height(46.dp).testTag("map_editor_save_play_btn")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save & Play", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
