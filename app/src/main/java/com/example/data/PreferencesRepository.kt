package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.NoteNotation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "armonia_prefs")

data class UserSettings(
    val onboardingDone: Boolean = false,
    val darkMode: Boolean = true,
    val notation: NoteNotation = NoteNotation.BOTH,
    val volume: Float = 0.85f,
    val baseOctave: Int = 4,
    val twoHandMode: Boolean = false,
    val whiteKeysMap: String = "ASDFGHJKLÑ",
    val blackKeysMap: String = "WETYUIO"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val NOTATION = stringPreferencesKey("notation")
        val VOLUME = floatPreferencesKey("volume")
        val BASE_OCTAVE = intPreferencesKey("base_octave")
        val TWO_HAND_MODE = booleanPreferencesKey("two_hand_mode")
        val WHITE_KEYS_MAP = stringPreferencesKey("white_keys_map")
        val BLACK_KEYS_MAP = stringPreferencesKey("black_keys_map")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val rawNotation = prefs[Keys.NOTATION]
        val notation = NoteNotation.entries.firstOrNull { it.name == rawNotation } ?: NoteNotation.BOTH
        UserSettings(
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            notation = notation,
            volume = prefs[Keys.VOLUME] ?: 0.85f,
            baseOctave = (prefs[Keys.BASE_OCTAVE] ?: 4).coerceIn(2, 6),
            twoHandMode = prefs[Keys.TWO_HAND_MODE] ?: false,
            whiteKeysMap = prefs[Keys.WHITE_KEYS_MAP]?.takeIf { it.length >= 7 } ?: "ASDFGHJKLÑ",
            blackKeysMap = prefs[Keys.BLACK_KEYS_MAP]?.takeIf { it.length >= 5 } ?: "WETYUIO"
        )
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setDarkMode(dark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = dark }
    }

    suspend fun setNotation(notation: NoteNotation) {
        context.dataStore.edit { it[Keys.NOTATION] = notation.name }
    }

    suspend fun setVolume(volume: Float) {
        context.dataStore.edit { it[Keys.VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setBaseOctave(octave: Int) {
        context.dataStore.edit { it[Keys.BASE_OCTAVE] = octave.coerceIn(2, 6) }
    }

    suspend fun setTwoHandMode(twoHand: Boolean) {
        context.dataStore.edit { it[Keys.TWO_HAND_MODE] = twoHand }
    }

    suspend fun setKeyboardMapping(whiteKeys: String, blackKeys: String) {
        context.dataStore.edit {
            it[Keys.WHITE_KEYS_MAP] = whiteKeys.uppercase().ifBlank { "ASDFGHJKLÑ" }
            it[Keys.BLACK_KEYS_MAP] = blackKeys.uppercase().ifBlank { "WETYUIO" }
        }
    }
}
