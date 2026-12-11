package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kovaraDataStore: DataStore<Preferences> by preferencesDataStore(name = "kovara_settings")

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class AccentTheme {
    EMERALD,
    VIOLET,
    CORAL,
    OCEAN
}

data class UserPreferences(
    val languageCode: String = "tr",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: AccentTheme = AccentTheme.EMERALD,
    val adBlockerEnabled: Boolean = true,
    val offlineModeEnabled: Boolean = false,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val gaplessPlayback: Boolean = true,
    val blockedAdsCount: Int = 12
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val AD_BLOCKER_ENABLED = booleanPreferencesKey("ad_blocker_enabled")
        val OFFLINE_MODE_ENABLED = booleanPreferencesKey("offline_mode_enabled")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val BLOCKED_ADS_COUNT = intPreferencesKey("blocked_ads_count")
    }

    val preferencesFlow: Flow<UserPreferences> = context.kovaraDataStore.data.map { prefs ->
        UserPreferences(
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "tr",
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            accentTheme = runCatching {
                AccentTheme.valueOf(prefs[Keys.ACCENT_THEME] ?: AccentTheme.EMERALD.name)
            }.getOrDefault(AccentTheme.EMERALD),
            adBlockerEnabled = prefs[Keys.AD_BLOCKER_ENABLED] ?: true,
            offlineModeEnabled = prefs[Keys.OFFLINE_MODE_ENABLED] ?: false,
            audioQuality = runCatching {
                AudioQuality.valueOf(prefs[Keys.AUDIO_QUALITY] ?: AudioQuality.HIGH.name)
            }.getOrDefault(AudioQuality.HIGH),
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            blockedAdsCount = prefs[Keys.BLOCKED_ADS_COUNT] ?: 12
        )
    }

    suspend fun setLanguageCode(code: String) {
        context.kovaraDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.kovaraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentTheme(accent: AccentTheme) {
        context.kovaraDataStore.edit { it[Keys.ACCENT_THEME] = accent.name }
    }

    suspend fun setAdBlockerEnabled(enabled: Boolean) {
        context.kovaraDataStore.edit { it[Keys.AD_BLOCKER_ENABLED] = enabled }
    }

    suspend fun setOfflineModeEnabled(enabled: Boolean) {
        context.kovaraDataStore.edit { it[Keys.OFFLINE_MODE_ENABLED] = enabled }
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.kovaraDataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.kovaraDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun incrementBlockedAds(delta: Int = 1) {
        context.kovaraDataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_ADS_COUNT] ?: 12
            prefs[Keys.BLOCKED_ADS_COUNT] = current + delta
        }
    }
}
