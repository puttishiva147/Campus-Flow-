package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.CommunicationStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

/**
 * DataStore Preference Manager to persist 'HErO' language mode selection and other user preferences.
 * Ensures the communication style is loaded on app startup and accessible across all UI components.
 */
class UserPreferencesRepository(private val context: Context) {

    companion object {
        val COMMUNICATION_STYLE_KEY = stringPreferencesKey("communication_style")
    }

    val communicationStyleFlow: Flow<CommunicationStyle> = context.dataStore.data
        .map { preferences ->
            val styleName = preferences[COMMUNICATION_STYLE_KEY]
            if (styleName != null) {
                try {
                    CommunicationStyle.valueOf(styleName)
                } catch (e: Exception) {
                    CommunicationStyle.DEFAULT
                }
            } else {
                // Fallback to legacy SharedPreferences for seamless backward compatibility
                val legacyPrefs = context.getSharedPreferences("campusflow_secure_prefs", Context.MODE_PRIVATE)
                val legacyStyle = legacyPrefs.getString("communication_style", "DEFAULT")
                try {
                    CommunicationStyle.valueOf(legacyStyle ?: "DEFAULT")
                } catch (e: Exception) {
                    CommunicationStyle.DEFAULT
                }
            }
        }

    suspend fun setCommunicationStyle(style: CommunicationStyle) {
        context.dataStore.edit { preferences ->
            preferences[COMMUNICATION_STYLE_KEY] = style.name
        }
        // Sync synchronously with SharedPreferences so it is guaranteed across process restarts/refreshes
        val legacyPrefs = context.getSharedPreferences("campusflow_secure_prefs", Context.MODE_PRIVATE)
        legacyPrefs.edit().putString("communication_style", style.name).commit()
    }
}
