package com.northfield.horocaliper.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.ReferenceObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.horoDataStore: DataStore<Preferences> by preferencesDataStore(name = "horocaliper_prefs")

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
}

data class UserPreferences(
    val wristWidthMm: Double = CaliperEngine.DEFAULT_WRIST_WIDTH_MM,
    val preferredReferenceId: String = ReferenceObject.ISO_CARD.id,
    val useDynamicColor: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val proPreviewEnabled: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val rotationWatchId: String = "",
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val WRIST_WIDTH_MM = doublePreferencesKey("wrist_width_mm")
        val PREFERRED_REF_ID = stringPreferencesKey("preferred_ref_id")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PRO_PREVIEW_ENABLED = booleanPreferencesKey("pro_preview_enabled")
        val LAST_SYNC_EPOCH_MS = longPreferencesKey("last_sync_epoch_ms")
        val ROTATION_WATCH_ID = stringPreferencesKey("rotation_watch_id")
    }

    val preferencesFlow: Flow<UserPreferences> =
        context.horoDataStore.data.map { prefs ->
            UserPreferences(
                wristWidthMm = prefs[Keys.WRIST_WIDTH_MM] ?: CaliperEngine.DEFAULT_WRIST_WIDTH_MM,
                preferredReferenceId = prefs[Keys.PREFERRED_REF_ID] ?: ReferenceObject.ISO_CARD.id,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                themeMode = ThemeMode.entries.firstOrNull { it.id == prefs[Keys.THEME_MODE] } ?: ThemeMode.SYSTEM,
                proPreviewEnabled = prefs[Keys.PRO_PREVIEW_ENABLED] ?: false,
                lastSyncEpochMs = prefs[Keys.LAST_SYNC_EPOCH_MS] ?: 0L,
                rotationWatchId = prefs[Keys.ROTATION_WATCH_ID].orEmpty(),
            )
        }

    suspend fun getSnapshot(): UserPreferences =
        withContext(Dispatchers.IO) {
            preferencesFlow.first()
        }

    suspend fun setWristWidthMm(widthMm: Double) =
        withContext(Dispatchers.IO) {
            context.horoDataStore.edit { it[Keys.WRIST_WIDTH_MM] = widthMm.coerceIn(38.0, 85.0) }
        }

    suspend fun setPreferredReference(referenceId: String) =
        withContext(Dispatchers.IO) {
            context.horoDataStore.edit { it[Keys.PREFERRED_REF_ID] = referenceId }
        }

    suspend fun setUseDynamicColor(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            context.horoDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
        }

    suspend fun setThemeMode(mode: ThemeMode) =
        withContext(Dispatchers.IO) {
            context.horoDataStore.edit { it[Keys.THEME_MODE] = mode.id }
        }

    suspend fun setProPreviewEnabled(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            context.horoDataStore.edit { it[Keys.PRO_PREVIEW_ENABLED] = enabled }
        }

    suspend fun setLastSyncEpochMs(epochMs: Long) =
        withContext(Dispatchers.IO) {
            context.horoDataStore.edit { it[Keys.LAST_SYNC_EPOCH_MS] = epochMs }
        }

    suspend fun setRotationWatchId(watchId: String) =
        withContext(Dispatchers.IO) {
            context.horoDataStore.edit { it[Keys.ROTATION_WATCH_ID] = watchId }
        }
}
