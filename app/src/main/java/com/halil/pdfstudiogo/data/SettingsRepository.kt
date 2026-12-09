package com.halil.pdfstudiogo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.halil.pdfstudiogo.model.AppLanguage
import com.halil.pdfstudiogo.model.AppSettings
import com.halil.pdfstudiogo.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pdfstudio_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DEFAULT_EXPORT_DPI = intPreferencesKey("default_export_dpi")
        val PRESERVE_ASPECT_RATIO = booleanPreferencesKey("preserve_aspect_ratio")
        val AUTO_SAVE_TO_DOWNLOADS = booleanPreferencesKey("auto_save_to_downloads")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.DARK

        val langName = prefs[Keys.APP_LANGUAGE] ?: AppLanguage.SYSTEM.name
        val language = AppLanguage.entries.firstOrNull { it.name == langName } ?: AppLanguage.SYSTEM

        val dpi = prefs[Keys.DEFAULT_EXPORT_DPI]?.takeIf { it in listOf(150, 200, 300) } ?: 200
        AppSettings(
            themeMode = themeMode,
            language = language,
            defaultExportDpi = dpi,
            preserveAspectRatio = prefs[Keys.PRESERVE_ASPECT_RATIO] ?: true,
            autoSaveToDownloads = prefs[Keys.AUTO_SAVE_TO_DOWNLOADS] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setDefaultExportDpi(dpi: Int) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_EXPORT_DPI] = dpi }
    }

    suspend fun setPreserveAspectRatio(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PRESERVE_ASPECT_RATIO] = enabled }
    }

    suspend fun setAutoSaveToDownloads(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SAVE_TO_DOWNLOADS] = enabled }
    }
}
