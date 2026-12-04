package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nakshatra_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val BACKGROUND_MODE = booleanPreferencesKey("background_mode_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val source = AppLanguage.fromCode(prefs[Keys.SOURCE_LANG] ?: AppLanguage.TELUGU.code)
        val rawTarget = AppLanguage.fromCode(prefs[Keys.TARGET_LANG] ?: AppLanguage.ENGLISH.code)
        val target = if (rawTarget == source) {
            if (source == AppLanguage.TELUGU) AppLanguage.ENGLISH else AppLanguage.TELUGU
        } else {
            rawTarget
        }
        UserPreferences(
            sourceLanguage = source,
            targetLanguage = target,
            backgroundModeEnabled = prefs[Keys.BACKGROUND_MODE] ?: true,
            autoSpeakEnabled = prefs[Keys.AUTO_SPEAK] ?: true,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 0.95f).coerceIn(0.65f, 1.35f),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.04f).coerceIn(0.85f, 1.25f)
        )
    }

    suspend fun setSourceAndTarget(source: AppLanguage, target: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOURCE_LANG] = source.code
            prefs[Keys.TARGET_LANG] = target.code
        }
    }

    suspend fun setBackgroundModeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_MODE] = enabled
        }
    }

    suspend fun setAutoSpeakEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK] = enabled
        }
    }

    suspend fun setVoiceTuning(speechRate: Float, voicePitch: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SPEECH_RATE] = speechRate.coerceIn(0.65f, 1.35f)
            prefs[Keys.VOICE_PITCH] = voicePitch.coerceIn(0.85f, 1.25f)
        }
    }
}
