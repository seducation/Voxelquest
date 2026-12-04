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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.HeroCapeStyle
import com.example.game.HeroLoadoutCatalog
import com.example.game.HeroLoadoutConfig
import com.example.game.HeroPower
import com.example.game.HeroSkinPreset
import com.example.game.HeroSkill
import com.example.game.HeroVisorPreset
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCyan
import com.example.ui.theme.VoxelEmerald
import com.example.ui.theme.VoxelViolet

@Composable
fun HeroLoadoutOverlayContent(
    loadout: HeroLoadoutConfig,
    onUpdateLoadout: (HeroLoadoutConfig) -> Unit,
    onDone: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 520.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HeroLoadoutPreviewPane(
                    loadout = loadout,
                    onDone = onDone,
                    modifier = Modifier.width(216.dp).fillMaxHeight()
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LoadoutTabBar(tabIndex = tabIndex, onSelect = { tabIndex = it })
                    LoadoutTabBody(
                        tabIndex = tabIndex,
                        loadout = loadout,
                        onUpdateLoadout = onUpdateLoadout,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroLoadoutCompactBanner(loadout = loadout, onDone = onDone)
                LoadoutTabBar(tabIndex = tabIndex, onSelect = { tabIndex = it })
                LoadoutTabBody(
                    tabIndex = tabIndex,
                    loadout = loadout,
                    onUpdateLoadout = onUpdateLoadout,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LoadoutTabBar(tabIndex: Int, onSelect: (Int) -> Unit) {
    TabRow(selectedTabIndex = tabIndex) {
        Tab(
            selected = tabIndex == 0,
            onClick = { onSelect(0) },
            text = { Text("Character", maxLines = 1) },
            icon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.testTag("loadout_tab_character")
        )
        Tab(
            selected = tabIndex == 1,
            onClick = { onSelect(1) },
            text = { Text("Equip Armor", maxLines = 1) },
            icon = { Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.testTag("loadout_tab_armor")
        )
        Tab(
            selected = tabIndex == 2,
            onClick = { onSelect(2) },
            text = { Text("Skills & Power", maxLines = 1) },
            icon = { Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.testTag("loadout_tab_skills")
        )
    }
}

@Composable
private fun HeroLoadoutPreviewPane(
    loadout: HeroLoadoutConfig,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val armor = loadout.equippedArmor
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
                Text("HERO PREVIEW", style = MaterialTheme.typography.labelLarge, color = VoxelAmber, fontWeight = FontWeight.Bold)
                Text("360°", style = MaterialTheme.typography.labelSmall, color = VoxelCyan)
            }

            VoxelHeroGearPreview(
                equippedArmor = armor,
                heldItem = loadout.displayWeapon,
                heroLoadout = loadout,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                    .testTag("loadout_3d_preview")
            )

            Surface(
                color = SlateSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${loadout.skin.displayName} • ${loadout.capeStyle.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = armor?.let { "${it.displayName} (${(it.defenseBonus * 100).toInt()}% Def)" } ?: "Custom Armor Plate",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxelCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Skill: ${loadout.skill.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(loadout.skill.accentColorHex),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Power: ${loadout.power.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(loadout.power.accentColorHex),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("loadout_save_done_btn")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save & Equip", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HeroLoadoutCompactBanner(
    loadout: HeroLoadoutConfig,
    onDone: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SlateSurfaceElevated)
            .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VoxelHeroGearPreview(
            equippedArmor = loadout.equippedArmor,
            heldItem = loadout.displayWeapon,
            heroLoadout = loadout,
            modifier = Modifier
                .width(96.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                .testTag("loadout_3d_preview")
        )
        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "${loadout.skin.displayName} • ${loadout.equippedArmor?.displayName ?: "Starter Plate"}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${loadout.skill.displayName} • ${loadout.power.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = VoxelCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(containerColor = VoxelEmerald),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.fillMaxWidth().height(38.dp).testTag("loadout_save_done_btn")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save & Equip", style = MaterialTheme.typography.labelMedium, color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LoadoutTabBody(
    tabIndex: Int,
    loadout: HeroLoadoutConfig,
    onUpdateLoadout: (HeroLoadoutConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    when (tabIndex) {
        0 -> CharacterAppearanceTab(loadout = loadout, onUpdateLoadout = onUpdateLoadout, modifier = modifier)
        1 -> EquipArmorTab(loadout = loadout, onUpdateLoadout = onUpdateLoadout, modifier = modifier)
        else -> SkillsAndPowersTab(loadout = loadout, onUpdateLoadout = onUpdateLoadout, modifier = modifier)
    }
}

@Composable
private fun CharacterAppearanceTab(
    loadout: HeroLoadoutConfig,
    onUpdateLoadout: (HeroLoadoutConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("ARMOR & SKIN THEME", style = MaterialTheme.typography.labelLarge, color = VoxelAmber)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 135.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().height(128.dp)
        ) {
            items(HeroSkinPreset.entries, key = { it.id }) { preset ->
                val selected = loadout.skinId == preset.id
                Surface(
                    color = if (selected) Color(0xFF172536) else SlateSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Color(preset.trimColorHex) else SlateBorder),
                    modifier = Modifier
                        .height(54.dp)
                        .clickable { onUpdateLoadout(loadout.copy(skinId = preset.id)) }
                        .testTag("loadout_skin_${preset.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(preset.plateColorHex))
                                .border(2.dp, Color(preset.trimColorHex), CircleShape)
                        )
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color(preset.trimColorHex) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Text("VISOR & RUNE GLOW", style = MaterialTheme.typography.labelLarge, color = VoxelCyan)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeroVisorPreset.entries.forEach { visor ->
                val selected = loadout.visorId == visor.id
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Color(visor.glowColorHex).copy(alpha = 0.25f) else SlateSurfaceElevated)
                        .border(if (selected) 2.dp else 1.dp, Color(visor.glowColorHex), RoundedCornerShape(8.dp))
                        .clickable { onUpdateLoadout(loadout.copy(visorId = visor.id)) }
                        .testTag("loadout_visor_${visor.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(visor.glowColorHex))
                    )
                }
            }
        }

        Text("CAPE & BACK GEAR", style = MaterialTheme.typography.labelLarge, color = VoxelViolet)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HeroCapeStyle.entries.forEach { cape ->
                val selected = loadout.capeStyleId == cape.id
                Surface(
                    color = if (selected) Color(0xFF1E1B3A) else SlateSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) VoxelViolet else SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateLoadout(loadout.copy(capeStyleId = cape.id)) }
                        .testTag("loadout_cape_${cape.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cape.displayName, style = MaterialTheme.typography.labelLarge, color = if (selected) VoxelViolet else Color.White)
                            Text(cape.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = VoxelViolet, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        Text("DISPLAY WEAPON", style = MaterialTheme.typography.labelLarge, color = VoxelEmerald)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().height(175.dp)
        ) {
            items(HeroLoadoutCatalog.weaponChoices, key = { it.id }) { weapon ->
                val selected = loadout.displayWeaponId == weapon.id
                Surface(
                    color = if (selected) Color(0xFF123026) else SlateSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Color(weapon.rarity.colorHex) else SlateBorder),
                    modifier = Modifier
                        .height(66.dp)
                        .clickable { onUpdateLoadout(loadout.copy(displayWeaponId = weapon.id)) }
                        .testTag("loadout_weapon_${weapon.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VoxelItemIcon(item = weapon, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = weapon.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(weapon.rarity.colorHex),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EquipArmorTab(
    loadout: HeroLoadoutConfig,
    onUpdateLoadout: (HeroLoadoutConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        items(HeroLoadoutCatalog.armorChoices, key = { it?.id ?: "starter" }) { armor ->
            val selected = loadout.equippedArmorId == armor?.id
            val accent = armor?.let { Color(it.rarity.colorHex) } ?: VoxelCyan
            Surface(
                color = if (selected) Color(0xFF172536) else SlateSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateLoadout(loadout.copy(equippedArmorId = armor?.id)) }
                    .testTag("loadout_armor_${armor?.id ?: "starter"}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0B121E)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (armor != null) {
                            VoxelItemIcon(item = armor, modifier = Modifier.size(32.dp))
                        } else {
                            Icon(Icons.Default.Shield, contentDescription = "Starter Plate", tint = VoxelCyan, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = armor?.displayName ?: "Custom Knight Plate",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) accent else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (armor != null) {
                                "+${(armor.defenseBonus * 100).toInt()}% Defense • ${armor.specialEffect.ifEmpty { armor.rarity.displayName }}"
                            } else {
                                "Uses your selected Skin & Visor theme directly"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Equipped", tint = accent, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillsAndPowersTab(
    loadout: HeroLoadoutConfig,
    onUpdateLoadout: (HeroLoadoutConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "skills_header") {
            Text(
                text = "ACTIVE COMBAT SKILL (HUD SKILL BUTTON)",
                style = MaterialTheme.typography.labelLarge,
                color = VoxelAmber
            )
        }
        items(HeroSkill.entries, key = { it.id }) { skill ->
            val selected = loadout.skillId == skill.id
            val accent = Color(skill.accentColorHex)
            Surface(
                color = if (selected) Color(0xFF172536) else SlateSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateLoadout(loadout.copy(skillId = skill.id)) }
                    .testTag("loadout_skill_${skill.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(skill.displayName, style = MaterialTheme.typography.titleSmall, color = if (selected) accent else Color.White, fontWeight = FontWeight.Bold)
                            Text("${skill.cooldownSec}s CD", style = MaterialTheme.typography.labelSmall, color = VoxelCyan)
                        }
                        Text(skill.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Equipped", tint = accent, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        item(key = "powers_header") {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "PASSIVE HERO POWER (ALWAYS ACTIVE)",
                style = MaterialTheme.typography.labelLarge,
                color = VoxelEmerald
            )
        }
        items(HeroPower.entries, key = { it.id }) { power ->
            val selected = loadout.powerId == power.id
            val accent = Color(power.accentColorHex)
            Surface(
                color = if (selected) Color(0xFF132920) else SlateSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateLoadout(loadout.copy(powerId = power.id)) }
                    .testTag("loadout_power_${power.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(power.displayName, style = MaterialTheme.typography.titleSmall, color = if (selected) accent else Color.White, fontWeight = FontWeight.Bold)
                        Text(power.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Equipped", tint = accent, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}
