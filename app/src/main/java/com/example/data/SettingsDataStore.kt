package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.HeroLoadoutConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "voxelquest_settings")

data class HudPosition(
    val xFrac: Float,
    val yFrac: Float,
    val scale: Float = 1.0f
) {
    fun clamped(): HudPosition = HudPosition(
        xFrac = xFrac.coerceIn(0f, 1f),
        yFrac = yFrac.coerceIn(0f, 1f),
        scale = scale.coerceIn(0.65f, 1.65f)
    )
}

data class HudLayoutConfig(
    val dpad: HudPosition = HudPosition(0.02f, 0.88f, 1.0f),
    val sprint: HudPosition = HudPosition(0.24f, 0.90f, 1.0f),
    val mineHit: HudPosition = HudPosition(0.97f, 0.86f, 1.0f),
    val placeUse: HudPosition = HudPosition(0.81f, 0.90f, 1.0f),
    val jumpFly: HudPosition = HudPosition(0.97f, 0.54f, 1.0f),
    val minimap: HudPosition = HudPosition(0.99f, 0.02f, 1.0f),
    val topMenu: HudPosition = HudPosition(0.72f, 0.02f, 1.0f),
    val hotbar: HudPosition = HudPosition(0.50f, 0.98f, 1.0f),
    val crouch: HudPosition = HudPosition(0.20f, 0.66f, 1.0f),
    val lie: HudPosition = HudPosition(0.03f, 0.48f, 1.0f),
    val climb: HudPosition = HudPosition(0.83f, 0.67f, 1.0f),
    val emote: HudPosition = HudPosition(0.76f, 0.46f, 1.0f),
    val skill: HudPosition = HudPosition(0.70f, 0.72f, 1.0f)
) {
    fun clamped(): HudLayoutConfig = HudLayoutConfig(
        dpad = dpad.clamped(),
        sprint = sprint.clamped(),
        mineHit = mineHit.clamped(),
        placeUse = placeUse.clamped(),
        jumpFly = jumpFly.clamped(),
        minimap = minimap.clamped(),
        topMenu = topMenu.clamped(),
        hotbar = hotbar.clamped(),
        crouch = crouch.clamped(),
        lie = lie.clamped(),
        climb = climb.clamped(),
        emote = emote.clamped(),
        skill = skill.clamped()
    )
}

data class GameSettings(
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val renderDistance: Int = 3,
    val lookSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val hudLayout: HudLayoutConfig = HudLayoutConfig(),
    val heroLoadout: HeroLoadoutConfig = HeroLoadoutConfig()
)

class SettingsRepository(private val context: Context) {
    private val KEY_SFX = booleanPreferencesKey("sfx_enabled")
    private val KEY_MUSIC = booleanPreferencesKey("music_enabled")
    private val KEY_RENDER_DIST = intPreferencesKey("render_distance")
    private val KEY_SENSITIVITY = floatPreferencesKey("look_sensitivity")
    private val KEY_INVERT_Y = booleanPreferencesKey("invert_y")

    private val KEY_DPAD_X = floatPreferencesKey("hud_dpad_x")
    private val KEY_DPAD_Y = floatPreferencesKey("hud_dpad_y")
    private val KEY_DPAD_S = floatPreferencesKey("hud_dpad_s")
    private val KEY_SPRINT_X = floatPreferencesKey("hud_sprint_x")
    private val KEY_SPRINT_Y = floatPreferencesKey("hud_sprint_y")
    private val KEY_SPRINT_S = floatPreferencesKey("hud_sprint_s")
    private val KEY_MINE_X = floatPreferencesKey("hud_mine_x")
    private val KEY_MINE_Y = floatPreferencesKey("hud_mine_y")
    private val KEY_MINE_S = floatPreferencesKey("hud_mine_s")
    private val KEY_PLACE_X = floatPreferencesKey("hud_place_x")
    private val KEY_PLACE_Y = floatPreferencesKey("hud_place_y")
    private val KEY_PLACE_S = floatPreferencesKey("hud_place_s")
    private val KEY_JUMP_X = floatPreferencesKey("hud_jump_x")
    private val KEY_JUMP_Y = floatPreferencesKey("hud_jump_y")
    private val KEY_JUMP_S = floatPreferencesKey("hud_jump_s")
    private val KEY_MAP_X = floatPreferencesKey("hud_map_x")
    private val KEY_MAP_Y = floatPreferencesKey("hud_map_y")
    private val KEY_MAP_S = floatPreferencesKey("hud_map_s")
    private val KEY_TOPMENU_X = floatPreferencesKey("hud_topmenu_x")
    private val KEY_TOPMENU_Y = floatPreferencesKey("hud_topmenu_y")
    private val KEY_TOPMENU_S = floatPreferencesKey("hud_topmenu_s")
    private val KEY_HOTBAR_X = floatPreferencesKey("hud_hotbar_x")
    private val KEY_HOTBAR_Y = floatPreferencesKey("hud_hotbar_y")
    private val KEY_HOTBAR_S = floatPreferencesKey("hud_hotbar_s")
    private val KEY_CROUCH_X = floatPreferencesKey("hud_crouch_x")
    private val KEY_CROUCH_Y = floatPreferencesKey("hud_crouch_y")
    private val KEY_CROUCH_S = floatPreferencesKey("hud_crouch_s")
    private val KEY_LIE_X = floatPreferencesKey("hud_lie_x")
    private val KEY_LIE_Y = floatPreferencesKey("hud_lie_y")
    private val KEY_LIE_S = floatPreferencesKey("hud_lie_s")
    private val KEY_CLIMB_X = floatPreferencesKey("hud_climb_x")
    private val KEY_CLIMB_Y = floatPreferencesKey("hud_climb_y")
    private val KEY_CLIMB_S = floatPreferencesKey("hud_climb_s")
    private val KEY_EMOTE_X = floatPreferencesKey("hud_emote_x")
    private val KEY_EMOTE_Y = floatPreferencesKey("hud_emote_y")
    private val KEY_EMOTE_S = floatPreferencesKey("hud_emote_s")
    private val KEY_SKILL_X = floatPreferencesKey("hud_skill_x")
    private val KEY_SKILL_Y = floatPreferencesKey("hud_skill_y")
    private val KEY_SKILL_S = floatPreferencesKey("hud_skill_s")

    private val KEY_HERO_SKIN = stringPreferencesKey("hero_skin_id")
    private val KEY_HERO_VISOR = stringPreferencesKey("hero_visor_id")
    private val KEY_HERO_CAPE = stringPreferencesKey("hero_cape_id")
    private val KEY_HERO_ARMOR = stringPreferencesKey("hero_armor_id")
    private val KEY_HERO_WEAPON = stringPreferencesKey("hero_weapon_id")
    private val KEY_HERO_SKILL = stringPreferencesKey("hero_skill_id")
    private val KEY_HERO_POWER = stringPreferencesKey("hero_power_id")

    private fun readSettings(prefs: androidx.datastore.preferences.core.Preferences): GameSettings {
        val defaults = HudLayoutConfig()
        val layout = HudLayoutConfig(
            dpad = HudPosition(
                prefs[KEY_DPAD_X] ?: defaults.dpad.xFrac,
                prefs[KEY_DPAD_Y] ?: defaults.dpad.yFrac,
                prefs[KEY_DPAD_S] ?: defaults.dpad.scale
            ),
            sprint = HudPosition(
                prefs[KEY_SPRINT_X] ?: defaults.sprint.xFrac,
                prefs[KEY_SPRINT_Y] ?: defaults.sprint.yFrac,
                prefs[KEY_SPRINT_S] ?: defaults.sprint.scale
            ),
            mineHit = HudPosition(
                prefs[KEY_MINE_X] ?: defaults.mineHit.xFrac,
                prefs[KEY_MINE_Y] ?: defaults.mineHit.yFrac,
                prefs[KEY_MINE_S] ?: defaults.mineHit.scale
            ),
            placeUse = HudPosition(
                prefs[KEY_PLACE_X] ?: defaults.placeUse.xFrac,
                prefs[KEY_PLACE_Y] ?: defaults.placeUse.yFrac,
                prefs[KEY_PLACE_S] ?: defaults.placeUse.scale
            ),
            jumpFly = HudPosition(
                prefs[KEY_JUMP_X] ?: defaults.jumpFly.xFrac,
                prefs[KEY_JUMP_Y] ?: defaults.jumpFly.yFrac,
                prefs[KEY_JUMP_S] ?: defaults.jumpFly.scale
            ),
            minimap = HudPosition(
                prefs[KEY_MAP_X] ?: defaults.minimap.xFrac,
                prefs[KEY_MAP_Y] ?: defaults.minimap.yFrac,
                prefs[KEY_MAP_S] ?: defaults.minimap.scale
            ),
            topMenu = HudPosition(
                prefs[KEY_TOPMENU_X] ?: defaults.topMenu.xFrac,
                prefs[KEY_TOPMENU_Y] ?: defaults.topMenu.yFrac,
                prefs[KEY_TOPMENU_S] ?: defaults.topMenu.scale
            ),
            hotbar = HudPosition(
                prefs[KEY_HOTBAR_X] ?: defaults.hotbar.xFrac,
                prefs[KEY_HOTBAR_Y] ?: defaults.hotbar.yFrac,
                prefs[KEY_HOTBAR_S] ?: defaults.hotbar.scale
            ),
            crouch = HudPosition(
                prefs[KEY_CROUCH_X] ?: defaults.crouch.xFrac,
                prefs[KEY_CROUCH_Y] ?: defaults.crouch.yFrac,
                prefs[KEY_CROUCH_S] ?: defaults.crouch.scale
            ),
            lie = HudPosition(
                prefs[KEY_LIE_X] ?: defaults.lie.xFrac,
                prefs[KEY_LIE_Y] ?: defaults.lie.yFrac,
                prefs[KEY_LIE_S] ?: defaults.lie.scale
            ),
            climb = HudPosition(
                prefs[KEY_CLIMB_X] ?: defaults.climb.xFrac,
                prefs[KEY_CLIMB_Y] ?: defaults.climb.yFrac,
                prefs[KEY_CLIMB_S] ?: defaults.climb.scale
            ),
            emote = HudPosition(
                prefs[KEY_EMOTE_X] ?: defaults.emote.xFrac,
                prefs[KEY_EMOTE_Y] ?: defaults.emote.yFrac,
                prefs[KEY_EMOTE_S] ?: defaults.emote.scale
            ),
            skill = HudPosition(
                prefs[KEY_SKILL_X] ?: defaults.skill.xFrac,
                prefs[KEY_SKILL_Y] ?: defaults.skill.yFrac,
                prefs[KEY_SKILL_S] ?: defaults.skill.scale
            )
        ).clamped()
        val defaultLoadout = HeroLoadoutConfig()
        val loadout = HeroLoadoutConfig(
            skinId = prefs[KEY_HERO_SKIN] ?: defaultLoadout.skinId,
            visorId = prefs[KEY_HERO_VISOR] ?: defaultLoadout.visorId,
            capeStyleId = prefs[KEY_HERO_CAPE] ?: defaultLoadout.capeStyleId,
            equippedArmorId = prefs[KEY_HERO_ARMOR]?.takeIf { it.isNotBlank() },
            displayWeaponId = prefs[KEY_HERO_WEAPON] ?: defaultLoadout.displayWeaponId,
            skillId = prefs[KEY_HERO_SKILL] ?: defaultLoadout.skillId,
            powerId = prefs[KEY_HERO_POWER] ?: defaultLoadout.powerId
        )
        return GameSettings(
            sfxEnabled = prefs[KEY_SFX] ?: true,
            musicEnabled = prefs[KEY_MUSIC] ?: true,
            renderDistance = (prefs[KEY_RENDER_DIST] ?: 3).coerceIn(2, 5),
            lookSensitivity = (prefs[KEY_SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.2f),
            invertY = prefs[KEY_INVERT_Y] ?: false,
            hudLayout = layout,
            heroLoadout = loadout
        )
    }

    val settings: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        readSettings(prefs)
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = readSettings(prefs)
            val updated = transform(current).let { it.copy(hudLayout = it.hudLayout.clamped()) }
            prefs[KEY_SFX] = updated.sfxEnabled
            prefs[KEY_MUSIC] = updated.musicEnabled
            prefs[KEY_RENDER_DIST] = updated.renderDistance
            prefs[KEY_SENSITIVITY] = updated.lookSensitivity
            prefs[KEY_INVERT_Y] = updated.invertY
            prefs[KEY_DPAD_X] = updated.hudLayout.dpad.xFrac
            prefs[KEY_DPAD_Y] = updated.hudLayout.dpad.yFrac
            prefs[KEY_DPAD_S] = updated.hudLayout.dpad.scale
            prefs[KEY_SPRINT_X] = updated.hudLayout.sprint.xFrac
            prefs[KEY_SPRINT_Y] = updated.hudLayout.sprint.yFrac
            prefs[KEY_SPRINT_S] = updated.hudLayout.sprint.scale
            prefs[KEY_MINE_X] = updated.hudLayout.mineHit.xFrac
            prefs[KEY_MINE_Y] = updated.hudLayout.mineHit.yFrac
            prefs[KEY_MINE_S] = updated.hudLayout.mineHit.scale
            prefs[KEY_PLACE_X] = updated.hudLayout.placeUse.xFrac
            prefs[KEY_PLACE_Y] = updated.hudLayout.placeUse.yFrac
            prefs[KEY_PLACE_S] = updated.hudLayout.placeUse.scale
            prefs[KEY_JUMP_X] = updated.hudLayout.jumpFly.xFrac
            prefs[KEY_JUMP_Y] = updated.hudLayout.jumpFly.yFrac
            prefs[KEY_JUMP_S] = updated.hudLayout.jumpFly.scale
            prefs[KEY_MAP_X] = updated.hudLayout.minimap.xFrac
            prefs[KEY_MAP_Y] = updated.hudLayout.minimap.yFrac
            prefs[KEY_MAP_S] = updated.hudLayout.minimap.scale
            prefs[KEY_TOPMENU_X] = updated.hudLayout.topMenu.xFrac
            prefs[KEY_TOPMENU_Y] = updated.hudLayout.topMenu.yFrac
            prefs[KEY_TOPMENU_S] = updated.hudLayout.topMenu.scale
            prefs[KEY_HOTBAR_X] = updated.hudLayout.hotbar.xFrac
            prefs[KEY_HOTBAR_Y] = updated.hudLayout.hotbar.yFrac
            prefs[KEY_HOTBAR_S] = updated.hudLayout.hotbar.scale
            prefs[KEY_CROUCH_X] = updated.hudLayout.crouch.xFrac
            prefs[KEY_CROUCH_Y] = updated.hudLayout.crouch.yFrac
            prefs[KEY_CROUCH_S] = updated.hudLayout.crouch.scale
            prefs[KEY_LIE_X] = updated.hudLayout.lie.xFrac
            prefs[KEY_LIE_Y] = updated.hudLayout.lie.yFrac
            prefs[KEY_LIE_S] = updated.hudLayout.lie.scale
            prefs[KEY_CLIMB_X] = updated.hudLayout.climb.xFrac
            prefs[KEY_CLIMB_Y] = updated.hudLayout.climb.yFrac
            prefs[KEY_CLIMB_S] = updated.hudLayout.climb.scale
            prefs[KEY_EMOTE_X] = updated.hudLayout.emote.xFrac
            prefs[KEY_EMOTE_Y] = updated.hudLayout.emote.yFrac
            prefs[KEY_EMOTE_S] = updated.hudLayout.emote.scale
            prefs[KEY_SKILL_X] = updated.hudLayout.skill.xFrac
            prefs[KEY_SKILL_Y] = updated.hudLayout.skill.yFrac
            prefs[KEY_SKILL_S] = updated.hudLayout.skill.scale

            prefs[KEY_HERO_SKIN] = updated.heroLoadout.skinId
            prefs[KEY_HERO_VISOR] = updated.heroLoadout.visorId
            prefs[KEY_HERO_CAPE] = updated.heroLoadout.capeStyleId
            prefs[KEY_HERO_ARMOR] = updated.heroLoadout.equippedArmorId ?: ""
            prefs[KEY_HERO_WEAPON] = updated.heroLoadout.displayWeaponId
            prefs[KEY_HERO_SKILL] = updated.heroLoadout.skillId
            prefs[KEY_HERO_POWER] = updated.heroLoadout.powerId
        }
    }
}
