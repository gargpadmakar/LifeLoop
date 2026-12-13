package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.LifeLoopThemeId
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "lifeloop_theme_prefs")

data class ThemePreferences(
    val themeId: LifeLoopThemeId = LifeLoopThemeId.MIDNIGHT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reducedMotion: Boolean = false
)

class ThemePreferencesStore(private val context: Context) {
    private val appContext = context.applicationContext
    private val syncPrefs = appContext.getSharedPreferences("lifeloop_theme_sync_cache", Context.MODE_PRIVATE)

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }

    fun getCachedThemeSync(): ThemePreferences {
        val themeIdRaw = syncPrefs.getString("theme_id", null)
        val themeModeRaw = syncPrefs.getString("theme_mode", null)
        val reducedMotion = syncPrefs.getBoolean("reduced_motion", false)
        return ThemePreferences(
            themeId = LifeLoopThemeId.fromId(themeIdRaw),
            themeMode = ThemeMode.fromId(themeModeRaw),
            reducedMotion = reducedMotion
        )
    }

    fun cacheSync(prefs: ThemePreferences) {
        syncPrefs.edit()
            .putString("theme_id", prefs.themeId.id)
            .putString("theme_mode", prefs.themeMode.id)
            .putBoolean("reduced_motion", prefs.reducedMotion)
            .apply()
    }

    val preferencesFlow: Flow<ThemePreferences> = appContext.themeDataStore.data.map { prefs ->
        ThemePreferences(
            themeId = LifeLoopThemeId.fromId(prefs[Keys.THEME_ID]),
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false
        )
    }

    suspend fun saveTheme(
        themeId: LifeLoopThemeId,
        themeMode: ThemeMode,
        reducedMotion: Boolean
    ) {
        cacheSync(ThemePreferences(themeId, themeMode, reducedMotion))
        appContext.themeDataStore.edit { prefs ->
            prefs[Keys.THEME_ID] = themeId.id
            prefs[Keys.THEME_MODE] = themeMode.id
            prefs[Keys.REDUCED_MOTION] = reducedMotion
        }
    }
}
