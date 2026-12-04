package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "voxelquest_settings")

data class GameSettings(
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val renderDistance: Int = 3,
    val lookSensitivity: Float = 1.0f,
    val invertY: Boolean = false
)

class SettingsRepository(private val context: Context) {
    private val KEY_SFX = booleanPreferencesKey("sfx_enabled")
    private val KEY_MUSIC = booleanPreferencesKey("music_enabled")
    private val KEY_RENDER_DIST = intPreferencesKey("render_distance")
    private val KEY_SENSITIVITY = floatPreferencesKey("look_sensitivity")
    private val KEY_INVERT_Y = booleanPreferencesKey("invert_y")

    val settings: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            sfxEnabled = prefs[KEY_SFX] ?: true,
            musicEnabled = prefs[KEY_MUSIC] ?: true,
            renderDistance = (prefs[KEY_RENDER_DIST] ?: 3).coerceIn(2, 5),
            lookSensitivity = (prefs[KEY_SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.2f),
            invertY = prefs[KEY_INVERT_Y] ?: false
        )
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                sfxEnabled = prefs[KEY_SFX] ?: true,
                musicEnabled = prefs[KEY_MUSIC] ?: true,
                renderDistance = prefs[KEY_RENDER_DIST] ?: 3,
                lookSensitivity = prefs[KEY_SENSITIVITY] ?: 1.0f,
                invertY = prefs[KEY_INVERT_Y] ?: false
            )
            val updated = transform(current)
            prefs[KEY_SFX] = updated.sfxEnabled
            prefs[KEY_MUSIC] = updated.musicEnabled
            prefs[KEY_RENDER_DIST] = updated.renderDistance
            prefs[KEY_SENSITIVITY] = updated.lookSensitivity
            prefs[KEY_INVERT_Y] = updated.invertY
        }
    }
}
