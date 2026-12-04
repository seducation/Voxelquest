package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ImageSizeOption
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.game.ActiveModal
import com.example.game.AiPanelUiState
import com.example.game.CraftingSystem
import com.example.game.GameItem
import com.example.game.GameSimulation
import com.example.game.HudState
import com.example.game.InventorySlot
import com.example.game.ItemCategory
import com.example.game.ItemRegistry
import com.example.multiplayer.ChatMessage
import com.example.multiplayer.MultiplayerEngine
import com.example.multiplayer.MultiplayerState
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCrimson
import com.example.ui.theme.VoxelCyan
import com.example.ui.theme.VoxelEmerald
import com.example.ui.theme.VoxelViolet
import com.example.world.DungeonType

@Composable
fun GameModalHost(
    hud: HudState,
    sim: GameSimulation,
    settings: GameSettings,
    aiState: AiPanelUiState,
    selectedImageSize: ImageSizeOption,
    multiplayerState: MultiplayerState,
    chatMessages: List<ChatMessage>,
    multiplayerEngine: MultiplayerEngine,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onSelectImageSize: (ImageSizeOption) -> Unit,
    onRunScout: () -> Unit,
    onRunBlueprint: (String) -> Unit,
    onRunConceptArt: (String) -> Unit,
    onCustomizeHud: () -> Unit,
    onResetHud: () -> Unit,
    onSaveNow: () -> Unit,
    onSaveAndExit: () -> Unit
) {
    if (hud.activeModal == ActiveModal.NONE) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .pointerInput(Unit) {}
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f),
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.5.dp, SlateBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                // Modal Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (hud.activeModal) {
                            ActiveModal.INVENTORY -> "INVENTORY & GEAR"
                            ActiveModal.CRAFTING -> "WORKBENCH CRAFTING"
                            ActiveModal.FURNACE -> "SMELTER FORGE"
                            ActiveModal.CHEST -> "VAULT CHEST"
                            ActiveModal.PAUSE -> "GAME PAUSED"
                            ActiveModal.SETTINGS -> "SETTINGS"
                            ActiveModal.DUNGEONS -> "DUNGEONS & BOSS COMPENDIUM"
                            ActiveModal.AI_ORACLE -> "AI WORLD ORACLE"
                            ActiveModal.MULTIPLAYER -> "MULTIPLAYER & CHAT"
                            ActiveModal.NONE -> ""
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = VoxelAmber
                    )
                    IconButton(
                        onClick = { sim.setModal(ActiveModal.NONE) },
                        modifier = Modifier.size(48.dp).testTag("close_modal_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Modal")
                    }
                }

                Spacer(Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (hud.activeModal) {
                        ActiveModal.INVENTORY -> InventoryModalContent(hud, sim)
                        ActiveModal.CRAFTING -> CraftingModalContent(hud, sim)
                        ActiveModal.FURNACE -> FurnaceModalContent(hud, sim)
                        ActiveModal.CHEST -> ChestModalContent(hud, sim)
                        ActiveModal.DUNGEONS -> DungeonsModalContent(hud, sim)
                        ActiveModal.AI_ORACLE -> AiOracleModalContent(
                            aiState = aiState,
                            selectedImageSize = selectedImageSize,
                            onSelectImageSize = onSelectImageSize,
                            onRunScout = onRunScout,
                            onRunBlueprint = onRunBlueprint,
                            onRunConceptArt = onRunConceptArt
                        )
                        ActiveModal.MULTIPLAYER -> MultiplayerModalContent(
                            sim = sim,
                            mpState = multiplayerState,
                            chat = chatMessages,
                            mpEngine = multiplayerEngine
                        )
                        ActiveModal.PAUSE -> PauseModalContent(
                            hud = hud,
                            sim = sim,
                            onCustomizeHud = {
                                sim.setModal(ActiveModal.NONE)
                                onCustomizeHud()
                            },
                            onSaveNow = onSaveNow,
                            onSaveAndExit = onSaveAndExit
                        )
                        ActiveModal.SETTINGS -> Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        ) {
                            SettingsPanelContent(
                                settings = settings,
                                onUpdateSettings = onUpdateSettings,
                                onClose = { sim.setModal(ActiveModal.PAUSE) },
                                isThirdPerson = hud.isThirdPerson,
                                onToggleCamera = { sim.toggleCameraView() },
                                onCustomizeHud = {
                                    sim.setModal(ActiveModal.NONE)
                                    onCustomizeHud()
                                },
                                onResetHud = onResetHud
                            )
                        }
                        ActiveModal.NONE -> {}
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryModalContent(hud: HudState, sim: GameSimulation) {
    var selectedSlotIdx by remember { mutableStateOf<Int?>(null) }
    var tabIndex by remember { mutableIntStateOf(0) }

    val activeHeldItem = hud.hotbar.getOrNull(hud.selectedSlot)?.item
    val inspectedItem = selectedSlotIdx?.let { hud.inventory.getOrNull(it)?.item } ?: activeHeldItem

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 520.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Pane: 360° 3D Hero & Equipped Gear Preview
                HeroGearPreviewCard(
                    hud = hud,
                    heldItem = activeHeldItem,
                    inspectedItem = inspectedItem,
                    modifier = Modifier.width(196.dp).fillMaxHeight()
                )

                // Right Pane: Tabs + Grid
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hud.gameMode == GameMode.CREATIVE) {
                        TabRow(selectedTabIndex = tabIndex) {
                            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Backpack") })
                            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Creative Catalog") })
                        }
                    }

                    InventoryInstructionStrip(selectedSlotIdx = selectedSlotIdx, inspectedItem = inspectedItem)

                    InventoryGridArea(
                        tabIndex = tabIndex,
                        hud = hud,
                        sim = sim,
                        selectedSlotIdx = selectedSlotIdx,
                        onSelectSlot = { selectedSlotIdx = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hud.gameMode == GameMode.CREATIVE) {
                    TabRow(selectedTabIndex = tabIndex) {
                        Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Backpack") })
                        Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Creative Catalog") })
                    }
                }

                // Compact top 3D Hero & Gear strip for portrait screens
                CompactHeroGearStrip(
                    hud = hud,
                    heldItem = activeHeldItem,
                    inspectedItem = inspectedItem,
                    selectedSlotIdx = selectedSlotIdx
                )

                InventoryGridArea(
                    tabIndex = tabIndex,
                    hud = hud,
                    sim = sim,
                    selectedSlotIdx = selectedSlotIdx,
                    onSelectSlot = { selectedSlotIdx = it },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroGearPreviewCard(
    hud: HudState,
    heldItem: GameItem?,
    inspectedItem: GameItem?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
        border = BorderStroke(1.5.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "3D HERO & GEAR",
                    style = MaterialTheme.typography.labelLarge,
                    color = VoxelAmber,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Drag 360°",
                    style = MaterialTheme.typography.labelSmall,
                    color = VoxelCyan
                )
            }

            VoxelHeroGearPreview(
                equippedArmor = hud.equippedArmor,
                heldItem = heldItem,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                    .testTag("inventory_3d_hero_preview")
            )

            // Equipped Armor display row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SlateSurface)
                    .border(
                        1.dp,
                        hud.equippedArmor?.let { Color(it.rarity.colorHex).copy(alpha = 0.7f) } ?: SlateBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hud.equippedArmor != null) {
                        VoxelItemIcon(item = hud.equippedArmor, modifier = Modifier.size(26.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Default Armor",
                            tint = VoxelCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hud.equippedArmor?.displayName ?: "Starter Knight Plate",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Defense: ${(hud.armorDefense * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxelCyan
                    )
                }
            }

            // Active / Selected Item inspection badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    if (inspectedItem != null) {
                        VoxelItemIcon(item = inspectedItem, modifier = Modifier.size(26.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = inspectedItem?.displayName ?: "Empty Hand",
                        style = MaterialTheme.typography.labelMedium,
                        color = inspectedItem?.let { Color(it.rarity.colorHex) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = itemStatsSummary(inspectedItem),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactHeroGearStrip(
    hud: HudState,
    heldItem: GameItem?,
    inspectedItem: GameItem?,
    selectedSlotIdx: Int?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(138.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SlateSurfaceElevated)
            .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VoxelHeroGearPreview(
            equippedArmor = hud.equippedArmor,
            heldItem = heldItem,
            modifier = Modifier
                .width(110.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                .testTag("inventory_3d_hero_preview")
        )

        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hud.equippedArmor != null) {
                        VoxelItemIcon(item = hud.equippedArmor, modifier = Modifier.size(24.dp))
                    } else {
                        Icon(Icons.Default.Shield, contentDescription = "Armor", tint = VoxelCyan, modifier = Modifier.size(18.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hud.equippedArmor?.displayName ?: "Starter Knight Plate",
                        style = MaterialTheme.typography.labelMedium,
                        color = VoxelCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Defense ${(hud.armorDefense * 100).toInt()}% • Drag 3D model",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    if (inspectedItem != null) {
                        VoxelItemIcon(item = inspectedItem, modifier = Modifier.size(24.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = inspectedItem?.displayName ?: "No Item Selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = inspectedItem?.let { Color(it.rarity.colorHex) } ?: Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedSlotIdx != null) "Tap destination slot to move" else itemStatsSummary(inspectedItem),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedSlotIdx != null) VoxelAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryInstructionStrip(selectedSlotIdx: Int?, inspectedItem: GameItem?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SlateSurfaceElevated)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (inspectedItem != null) "${inspectedItem.displayName} • ${itemStatsSummary(inspectedItem)}" else "Backpack (Slots 1-9 = Hotbar)",
            style = MaterialTheme.typography.labelMedium,
            color = inspectedItem?.let { Color(it.rarity.colorHex) } ?: VoxelCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (selectedSlotIdx != null) "Tap destination slot" else "Tap slot to move/equip",
            style = MaterialTheme.typography.labelSmall,
            color = if (selectedSlotIdx != null) VoxelAmber else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InventoryGridArea(
    tabIndex: Int,
    hud: HudState,
    sim: GameSimulation,
    selectedSlotIdx: Int?,
    onSelectSlot: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabIndex == 0) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 68.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = modifier
        ) {
            items(36) { idx ->
                val slot = hud.inventory.getOrNull(idx)
                val isSel = selectedSlotIdx == idx
                ItemSlotTile(
                    slot = slot,
                    isSelected = isSel,
                    labelPrefix = if (idx < 9) "${idx + 1}" else null,
                    onClick = {
                        val first = selectedSlotIdx
                        if (first == null) {
                            if (slot?.item?.category == ItemCategory.ARMOR) {
                                sim.equipArmor(slot.item)
                            } else {
                                onSelectSlot(idx)
                            }
                        } else {
                            sim.moveInventorySlot(first, idx)
                            onSelectSlot(null)
                        }
                    }
                )
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 90.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = modifier
        ) {
            items(ItemRegistry.ALL_ITEMS, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .height(86.dp)
                        .clickable { sim.grantCreativeItem(item) }
                        .testTag("creative_item_${item.id}"),
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                    border = BorderStroke(1.dp, Color(item.rarity.colorHex).copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF0F172A)),
                            contentAlignment = Alignment.Center
                        ) {
                            VoxelItemIcon(
                                item = item,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun itemStatsSummary(item: GameItem?): String = when {
    item == null -> "Tap a slot or select hotbar"
    item.category == ItemCategory.ARMOR -> "Tap to equip • +${(item.defenseBonus * 100).toInt()}% Defense"
    item.category == ItemCategory.SWORD || item.category == ItemCategory.RANGED -> "Damage ${item.attackDamage.toInt()} • ${item.rarity.displayName}"
    item.category == ItemCategory.PICKAXE -> "Mining Power ${item.miningPower}x"
    item.category == ItemCategory.FOOD -> "Restores +${item.hungerRestore.toInt()} Food"
    item.category == ItemCategory.BLOCK -> "Placeable Block • ${item.rarity.displayName}"
    item.category == ItemCategory.KEY -> "Unlocks Boss Vault"
    else -> "${item.rarity.displayName} Material"
}

@Composable
private fun CraftingModalContent(hud: HudState, sim: GameSimulation) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(CraftingSystem.craftingRecipes, key = { it.id }) { recipe ->
            val canCraft = hud.gameMode == GameMode.CREATIVE || CraftingSystem.canCraft(recipe, hud.inventory)
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                border = BorderStroke(1.dp, if (canCraft) VoxelEmerald else SlateBorder)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(recipe.output.rarity.colorHex).copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            VoxelItemIcon(
                                item = recipe.output,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${recipe.outputCount}x ${recipe.output.displayName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(recipe.output.rarity.colorHex)
                            )
                            Text(
                                text = recipe.ingredients.joinToString(" + ") {
                                    "${it.count} ${it.item.displayName} (${CraftingSystem.countItem(hud.inventory, it.item.id)})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { sim.craftRecipe(recipe) },
                        enabled = canCraft,
                        modifier = Modifier.height(48.dp).testTag("craft_${recipe.id}")
                    ) {
                        Text("Craft")
                    }
                }
            }
        }
    }
}

@Composable
private fun FurnaceModalContent(hud: HudState, sim: GameSimulation) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Coal Fuel Available: ${hud.furnaceFuelCount} (or 2x Planks per smelt)",
            style = MaterialTheme.typography.bodyMedium,
            color = VoxelAmber
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CraftingSystem.smeltingRecipes, key = { it.id }) { recipe ->
                val countIn = CraftingSystem.countItem(hud.inventory, recipe.input.id)
                val hasFuel = hud.gameMode == GameMode.CREATIVE ||
                    hud.furnaceFuelCount >= 1 ||
                    CraftingSystem.countItem(hud.inventory, ItemRegistry.PLANKS.id) >= 2
                val canSmelt = hud.gameMode == GameMode.CREATIVE || (countIn >= 1 && hasFuel)
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                    border = BorderStroke(1.dp, if (canSmelt) VoxelAmber else SlateBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF0F172A)),
                                contentAlignment = Alignment.Center
                            ) {
                                VoxelItemIcon(item = recipe.input, modifier = Modifier.size(28.dp))
                            }
                            Text("→", color = VoxelAmber, fontWeight = FontWeight.Bold)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF0F172A))
                                    .border(1.dp, Color(recipe.output.rarity.colorHex).copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                VoxelItemIcon(item = recipe.output, modifier = Modifier.size(28.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${recipe.input.displayName} → ${recipe.output.displayName}", style = MaterialTheme.typography.titleMedium)
                                Text("In stock: $countIn", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(
                            onClick = { sim.smeltItem(recipe) },
                            enabled = canSmelt,
                            modifier = Modifier.height(48.dp).testTag("smelt_${recipe.id}")
                        ) {
                            Text("Smelt")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChestModalContent(hud: HudState, sim: GameSimulation) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        Text("Vault Chest (Tap item to withdraw)", style = MaterialTheme.typography.titleMedium, color = VoxelAmber)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 64.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(18) { idx ->
                ItemSlotTile(
                    slot = hud.chestSlots.getOrNull(idx),
                    isSelected = false,
                    onClick = { sim.transferFromChest(idx) }
                )
            }
        }

        Text("Backpack (Tap item to deposit)", style = MaterialTheme.typography.titleMedium, color = VoxelEmerald)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 64.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(18) { idx ->
                ItemSlotTile(
                    slot = hud.inventory.getOrNull(idx),
                    isSelected = false,
                    onClick = { sim.transferToChest(idx) }
                )
            }
        }
    }
}

@Composable
private fun DungeonsModalContent(hud: HudState, sim: GameSimulation) {
    val defeatedCount = hud.defeatedBossIds.size
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Boss Progression: $defeatedCount / 7 Guardians Defeated",
            style = MaterialTheme.typography.titleMedium,
            color = VoxelEmerald
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(DungeonType.entries, key = { it.id }) { d ->
                val isDefeated = hud.defeatedBossIds.contains(d.id)
                val isUnlocked = hud.gameMode == GameMode.CREATIVE || defeatedCount >= d.requiredPreviousBosses()
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isDefeated -> VoxelEmerald
                            isUnlocked -> VoxelAmber
                            else -> SlateBorder
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${d.displayName} • ${d.rarityLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isDefeated) VoxelEmerald else VoxelAmber
                                )
                                Text(
                                    text = "Boss: ${d.bossName} (${d.bossTitle}) • Tier ${d.difficulty}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (isDefeated) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Defeated", tint = VoxelEmerald)
                            } else if (!isUnlocked) {
                                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Text(d.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Coords: (${d.centerX}, ${d.depthY}, ${d.centerZ}) • Weakness: ${d.weakness} • Resist: ${d.resistance}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelCyan
                        )
                        Text(
                            "Reward: ${d.rewardSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelAmber
                        )

                        Button(
                            onClick = { sim.teleportToDungeon(d) },
                            enabled = isUnlocked,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("travel_${d.id}")
                        ) {
                            Icon(Icons.Default.Explore, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isUnlocked) "Travel to Dungeon Entrance" else "Defeat ${d.requiredPreviousBosses()} Bosses to Unlock")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiOracleModalContent(
    aiState: AiPanelUiState,
    selectedImageSize: ImageSizeOption,
    onSelectImageSize: (ImageSizeOption) -> Unit,
    onRunScout: () -> Unit,
    onRunBlueprint: (String) -> Unit,
    onRunConceptArt: (String) -> Unit
) {
    var blueprintPrompt by remember { mutableStateOf("Crystal Watchtower") }
    var artPrompt by remember { mutableStateOf("Ancient voxel temple glowing beneath twilight aurora") }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2D1B4E)),
                border = BorderStroke(1.dp, VoxelViolet)
            ) {
                Text(
                    text = "Notice: Gemini AI & gemini-3-pro-image-preview require Firebase AI Logic. Placeholder sample responses are active below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunScout,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ai_scout_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Scout Biome & Boss")
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Architecture Blueprint", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = blueprintPrompt,
                        onValueChange = { blueprintPrompt = it },
                        label = { Text("Structure Idea") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ai_blueprint_input")
                    )
                    Button(
                        onClick = { onRunBlueprint(blueprintPrompt) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_blueprint_button")
                    ) {
                        Text("Generate Build Plan")
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Concept Art Generator (gemini-3-pro-image-preview)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = artPrompt,
                        onValueChange = { artPrompt = it },
                        label = { Text("Voxel Scene Prompt") },
                        modifier = Modifier.fillMaxWidth().testTag("ai_art_input")
                    )
                    Text("Output Resolution:", style = MaterialTheme.typography.labelSmall, color = VoxelCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageSizeOption.entries.forEach { opt ->
                            FilterChip(
                                selected = selectedImageSize == opt,
                                onClick = { onSelectImageSize(opt) },
                                label = { Text("${opt.label} (${opt.pixels}px)") },
                                modifier = Modifier.testTag("img_size_${opt.label}")
                            )
                        }
                    }
                    Button(
                        onClick = { onRunConceptArt(artPrompt) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_art_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Synthesize ${selectedImageSize.label} Concept Art")
                    }
                }
            }
        }

        item {
            when (aiState) {
                is AiPanelUiState.Idle -> {}
                is AiPanelUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Consulting Oracle...")
                    }
                }
                is AiPanelUiState.AdviceLoaded -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                        border = BorderStroke(1.dp, VoxelCyan)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(aiState.advice.title, style = MaterialTheme.typography.titleMedium, color = VoxelCyan)
                            Text(aiState.advice.content, style = MaterialTheme.typography.bodyMedium)
                            Text(aiState.advice.notice, style = MaterialTheme.typography.labelSmall, color = VoxelAmber)
                        }
                    }
                }
                is AiPanelUiState.ImageLoaded -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
                        border = BorderStroke(1.dp, VoxelViolet)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(aiState.image.modelLabel, style = MaterialTheme.typography.titleMedium, color = VoxelViolet)
                            Text(aiState.image.statusNote, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is AiPanelUiState.Error -> {
                    Text(aiState.message, color = VoxelCrimson)
                }
            }
        }
    }
}

@Composable
private fun MultiplayerModalContent(
    sim: GameSimulation,
    mpState: MultiplayerState,
    chat: List<ChatMessage>,
    mpEngine: MultiplayerEngine
) {
    var joinIp by remember { mutableStateOf("192.168.1.100") }
    var chatInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
            border = BorderStroke(1.dp, if (mpState.isConnected) VoxelEmerald else SlateBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${mpState.modeLabel} • ${mpState.statusText}", style = MaterialTheme.typography.titleMedium, color = VoxelCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { mpEngine.hostLanServer(25565, sim.worldManager.seed) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("mp_host_button")
                    ) {
                        Text("Host LAN")
                    }
                    OutlinedButton(
                        onClick = { mpEngine.toggleCompanion({ sim.px }, { sim.py }, { sim.pz }) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("mp_companion_button")
                    ) {
                        Icon(Icons.Default.Group, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (mpState.companionActive) "Dismiss Ally" else "Summon Ally")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = joinIp,
                        onValueChange = { joinIp = it },
                        label = { Text("Friend IP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("mp_join_ip_input")
                    )
                    Button(
                        onClick = { mpEngine.joinLanServer(joinIp, 25565) },
                        modifier = Modifier.height(52.dp).testTag("mp_join_button")
                    ) {
                        Text("Join")
                    }
                }
            }
        }

        // Chat Log
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(SlateSurfaceElevated)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(chat, key = { it.id }) { msg ->
                Text(
                    text = if (msg.isSystem) "[SYS] ${msg.text}" else "${msg.sender}: ${msg.text}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (msg.isSystem) VoxelAmber else Color.White
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = chatInput,
                onValueChange = { chatInput = it },
                placeholder = { Text("Send chat message...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("mp_chat_input")
            )
            IconButton(
                onClick = {
                    mpEngine.sendChat(chatInput)
                    chatInput = ""
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(VoxelEmerald)
                    .testTag("mp_chat_send")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Chat", tint = Color.Black)
            }
        }
    }
}

@Composable
private fun PauseModalContent(
    hud: HudState,
    sim: GameSimulation,
    onCustomizeHud: () -> Unit,
    onSaveNow: () -> Unit,
    onSaveAndExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${hud.worldName} • ${hud.gameMode} • ${hud.currentBiome.displayName}",
            style = MaterialTheme.typography.titleMedium,
            color = VoxelCyan
        )
        Button(
            onClick = { sim.setModal(ActiveModal.NONE) },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
        ) {
            Text("Resume Adventure")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { sim.setModal(ActiveModal.DUNGEONS) },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).height(46.dp).testTag("pause_dungeons_button")
            ) {
                Icon(Icons.Default.Explore, contentDescription = null, tint = VoxelAmber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Dungeons", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { sim.setModal(ActiveModal.AI_ORACLE) },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).height(46.dp).testTag("pause_ai_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VoxelViolet, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Oracle", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { sim.setModal(ActiveModal.MULTIPLAYER) },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).height(46.dp).testTag("pause_mp_button")
            ) {
                Icon(Icons.Default.Group, contentDescription = null, tint = VoxelCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Co-op", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        OutlinedButton(
            onClick = onCustomizeHud,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_customize_hud_button")
        ) {
            Icon(Icons.Default.OpenWith, contentDescription = null, tint = VoxelEmerald)
            Spacer(Modifier.width(8.dp))
            Text("Move & Resize HUD Buttons")
        }
        OutlinedButton(
            onClick = {
                onSaveNow()
                sim.setModal(ActiveModal.NONE)
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_save_button")
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save World Progress")
        }
        OutlinedButton(
            onClick = { sim.setModal(ActiveModal.SETTINGS) },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button")
        ) {
            Text("Game Settings")
        }
        Button(
            onClick = onSaveAndExit,
            colors = ButtonDefaults.buttonColors(containerColor = VoxelCrimson),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_exit_button")
        ) {
            Text("Save & Return to Title Menu", color = Color.White)
        }
    }
}

@Composable
fun ItemSlotTile(
    slot: InventorySlot?,
    isSelected: Boolean,
    labelPrefix: String? = null,
    onClick: () -> Unit
) {
    val borderColor = when {
        isSelected -> VoxelAmber
        slot != null -> Color(slot.item.rarity.colorHex).copy(alpha = 0.72f)
        else -> SlateBorder
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) SlateSurfaceElevated else Color(0xFF0E1623))
            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        if (labelPrefix != null) {
            Text(
                text = labelPrefix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }
        if (slot != null) {
            VoxelItemIcon(
                item = slot.item,
                modifier = Modifier
                    .size(34.dp)
                    .align(Alignment.Center)
                    .padding(bottom = 4.dp)
            )
            Text(
                text = slot.item.displayName.split(" ").last(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            )
            if (slot.count > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Color(0xCC09101A))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${slot.count}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxelAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
