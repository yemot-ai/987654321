package com.yemot.offlinemusic.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "offline_music_prefs")

enum class BackgroundMode { DARK, AMOLED, LIGHT, SYSTEM }
enum class TranscriptionSpeedMode { FAST, BALANCED, ACCURATE }

data class AppSettings(
    val accentColorHex: Long = 0xFFFF7A00,
    val backgroundMode: BackgroundMode = BackgroundMode.DARK,
    val dynamicCoverColor: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lyricsFontSizeSp: Float = 22f,
    val autoTranscribeNewSongs: Boolean = false,
    val transcribeChargingOnly: Boolean = false,
    val defaultLanguage: String = "auto",
    val speedMode: TranscriptionSpeedMode = TranscriptionSpeedMode.BALANCED,
    val vocalSeparationEnabled: Boolean = false
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ACCENT_HEX = longPreferencesKey("accent_hex")
        val BG_MODE = stringPreferencesKey("bg_mode")
        val DYNAMIC_COVER = booleanPreferencesKey("dynamic_cover")
        val HAPTICS = booleanPreferencesKey("haptics")
        val LYRICS_FONT = floatPreferencesKey("lyrics_font")
        val AUTO_TRANSCRIBE = booleanPreferencesKey("auto_transcribe")
        val CHARGING_ONLY = booleanPreferencesKey("charging_only")
        val DEFAULT_LANG = stringPreferencesKey("default_lang")
        val SPEED_MODE = stringPreferencesKey("speed_mode")
        val VOCAL_SEP = booleanPreferencesKey("vocal_sep")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            accentColorHex = prefs[Keys.ACCENT_HEX] ?: 0xFFFF7A00,
            backgroundMode = runCatching {
                BackgroundMode.valueOf(prefs[Keys.BG_MODE] ?: BackgroundMode.DARK.name)
            }.getOrDefault(BackgroundMode.DARK),
            dynamicCoverColor = prefs[Keys.DYNAMIC_COVER] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            lyricsFontSizeSp = prefs[Keys.LYRICS_FONT] ?: 22f,
            autoTranscribeNewSongs = prefs[Keys.AUTO_TRANSCRIBE] ?: false,
            transcribeChargingOnly = prefs[Keys.CHARGING_ONLY] ?: false,
            defaultLanguage = prefs[Keys.DEFAULT_LANG] ?: "auto",
            speedMode = runCatching {
                TranscriptionSpeedMode.valueOf(prefs[Keys.SPEED_MODE] ?: TranscriptionSpeedMode.BALANCED.name)
            }.getOrDefault(TranscriptionSpeedMode.BALANCED),
            vocalSeparationEnabled = prefs[Keys.VOCAL_SEP] ?: false
        )
    }

    suspend fun setAccentColor(hex: Long) = update { it[Keys.ACCENT_HEX] = hex }
    suspend fun setBackgroundMode(mode: BackgroundMode) = update { it[Keys.BG_MODE] = mode.name }
    suspend fun setDynamicCoverColor(enabled: Boolean) = update { it[Keys.DYNAMIC_COVER] = enabled }
    suspend fun setHapticsEnabled(enabled: Boolean) = update { it[Keys.HAPTICS] = enabled }
    suspend fun setLyricsFontSize(sp: Float) = update { it[Keys.LYRICS_FONT] = sp.coerceIn(14f, 34f) }
    suspend fun setAutoTranscribe(enabled: Boolean) = update { it[Keys.AUTO_TRANSCRIBE] = enabled }
    suspend fun setChargingOnly(enabled: Boolean) = update { it[Keys.CHARGING_ONLY] = enabled }
    suspend fun setDefaultLanguage(lang: String) = update { it[Keys.DEFAULT_LANG] = lang }
    suspend fun setSpeedMode(mode: TranscriptionSpeedMode) = update { it[Keys.SPEED_MODE] = mode.name }
    suspend fun setVocalSeparation(enabled: Boolean) = update { it[Keys.VOCAL_SEP] = enabled }

    private suspend fun update(block: (MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(block)
    }
}
