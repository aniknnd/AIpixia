package com.example.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.media.SortOrder
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.folioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "folio_settings"
)

enum class DefaultTab(val route: String, val label: String) {
    PHOTOS("photos", "Photos"),
    ALBUMS("albums", "Albums"),
    EDITOR("editor", "Editor"),
    TOOLS("tools", "Tools"),
    SETTINGS("settings", "Settings")
}

data class FolioSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val gridColumns: Int = 3,
    val compactThumbnails: Boolean = false,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val defaultTab: DefaultTab = DefaultTab.PHOTOS,
    val showVideoDurationBadges: Boolean = true,
    val biometricEnabled: Boolean = false,
    val hideVaultPreview: Boolean = true,
)

class AppSettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val COMPACT_THUMBNAILS = booleanPreferencesKey("compact_thumbnails")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val DEFAULT_TAB = stringPreferencesKey("default_tab")
        val SHOW_VIDEO_BADGES = booleanPreferencesKey("show_video_badges")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val HIDE_VAULT_PREVIEW = booleanPreferencesKey("hide_vault_preview")
    }

    val settings: Flow<FolioSettings> = context.folioDataStore.data.map { prefs ->
        FolioSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 3).coerceIn(2, 5),
            compactThumbnails = prefs[Keys.COMPACT_THUMBNAILS] ?: false,
            sortOrder = runCatching {
                SortOrder.valueOf(prefs[Keys.SORT_ORDER] ?: SortOrder.NEWEST.name)
            }.getOrDefault(SortOrder.NEWEST),
            defaultTab = runCatching {
                DefaultTab.valueOf(prefs[Keys.DEFAULT_TAB] ?: DefaultTab.PHOTOS.name)
            }.getOrDefault(DefaultTab.PHOTOS),
            showVideoDurationBadges = prefs[Keys.SHOW_VIDEO_BADGES] ?: true,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            hideVaultPreview = prefs[Keys.HIDE_VAULT_PREVIEW] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.folioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGridColumns(columns: Int) {
        context.folioDataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(2, 5) }
    }

    suspend fun setCompactThumbnails(compact: Boolean) {
        context.folioDataStore.edit { it[Keys.COMPACT_THUMBNAILS] = compact }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.folioDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setDefaultTab(tab: DefaultTab) {
        context.folioDataStore.edit { it[Keys.DEFAULT_TAB] = tab.name }
    }

    suspend fun setShowVideoBadges(show: Boolean) {
        context.folioDataStore.edit { it[Keys.SHOW_VIDEO_BADGES] = show }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.folioDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setHideVaultPreview(hide: Boolean) {
        context.folioDataStore.edit { it[Keys.HIDE_VAULT_PREVIEW] = hide }
    }
}
