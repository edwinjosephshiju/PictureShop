package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ExportFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pictureshop_prefs")

data class WorkspaceSettings(
    val isDarkTheme: Boolean = true,
    val showGridGuides: Boolean = false,
    val lastExportFormat: ExportFormat = ExportFormat.JPEG,
    val lastExportQuality: Int = 92,
)

class WorkspacePrefs(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val GRID_GUIDES = booleanPreferencesKey("grid_guides")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val EXPORT_QUALITY = intPreferencesKey("export_quality")
    }

    val settings: Flow<WorkspaceSettings> = context.dataStore.data.map { prefs ->
        val fmtName = prefs[Keys.EXPORT_FORMAT] ?: ExportFormat.JPEG.name
        WorkspaceSettings(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            showGridGuides = prefs[Keys.GRID_GUIDES] ?: false,
            lastExportFormat = runCatching { ExportFormat.valueOf(fmtName) }.getOrDefault(ExportFormat.JPEG),
            lastExportQuality = (prefs[Keys.EXPORT_QUALITY] ?: 92).coerceIn(50, 100),
        )
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setGridGuides(show: Boolean) {
        context.dataStore.edit { it[Keys.GRID_GUIDES] = show }
    }

    suspend fun setExportDefaults(format: ExportFormat, quality: Int) {
        context.dataStore.edit {
            it[Keys.EXPORT_FORMAT] = format.name
            it[Keys.EXPORT_QUALITY] = quality.coerceIn(50, 100)
        }
    }
}
