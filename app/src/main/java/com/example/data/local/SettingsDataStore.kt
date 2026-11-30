package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ExportImageFormat
import com.example.data.model.ThemePreference
import com.example.data.model.VaultSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "qrvault_preferences"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val SCAN_SOUND = booleanPreferencesKey("scan_sound_enabled")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_history")
        val EXPORT_FORMAT = stringPreferencesKey("default_export_format")
    }

    val settingsFlow: Flow<VaultSettings> = context.vaultDataStore.data.map { prefs ->
        VaultSettings(
            themePreference = ThemePreference.fromNameOrDefault(
                prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
            ),
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            scanSoundEnabled = prefs[Keys.SCAN_SOUND] ?: true,
            autoSaveHistory = prefs[Keys.AUTO_SAVE] ?: true,
            defaultExportFormat = ExportImageFormat.fromNameOrDefault(
                prefs[Keys.EXPORT_FORMAT] ?: ExportImageFormat.PNG.name
            )
        )
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.vaultDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.VIBRATION] = enabled }
    }

    suspend fun setScanSoundEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.SCAN_SOUND] = enabled }
    }

    suspend fun setAutoSaveHistory(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setDefaultExportFormat(format: ExportImageFormat) {
        context.vaultDataStore.edit { it[Keys.EXPORT_FORMAT] = format.name }
    }
}
