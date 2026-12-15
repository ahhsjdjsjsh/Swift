package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.SpeedMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.swiftAskDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swiftask_prefs"
)

data class UserPreferences(
    val autoSpeakAnswers: Boolean = false,
    val speedMode: SpeedMode = SpeedMode.TURBO_3S
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_answers")
        val SPEED_MODE = stringPreferencesKey("speed_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.swiftAskDataStore.data.map { prefs ->
        val modeName = prefs[Keys.SPEED_MODE] ?: SpeedMode.TURBO_3S.name
        val mode = runCatching { SpeedMode.valueOf(modeName) }.getOrDefault(SpeedMode.TURBO_3S)
        UserPreferences(
            autoSpeakAnswers = prefs[Keys.AUTO_SPEAK] ?: false,
            speedMode = mode
        )
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.swiftAskDataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK] = enabled
        }
    }

    suspend fun setSpeedMode(mode: SpeedMode) {
        context.swiftAskDataStore.edit { prefs ->
            prefs[Keys.SPEED_MODE] = mode.name
        }
    }
}
