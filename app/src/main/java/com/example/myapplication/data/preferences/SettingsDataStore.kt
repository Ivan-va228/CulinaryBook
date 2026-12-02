
package com.example.myapplication.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "settings"
)

private val DARK_THEME = booleanPreferencesKey("dark_theme")
private val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
private val FAVORITE_IDS = stringSetPreferencesKey("favorite_ids")

class SettingsDataStore(private val context: Context) {

    val darkTheme: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[DARK_THEME] ?: false
        }

    val dailyReminder: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[DAILY_REMINDER] ?: false
        }

    val favoriteIds: Flow<Set<String>> = context.dataStore.data
        .map { preferences ->
            preferences[FAVORITE_IDS] ?: emptySet()
        }

    suspend fun saveDarkTheme(value: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[DARK_THEME] = value
        }
    }

    suspend fun saveDailyReminder(value: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[DAILY_REMINDER] = value
        }
    }

    suspend fun saveFavoriteIds(ids: Set<String>) {
        context.dataStore.edit { preferences ->
            preferences[FAVORITE_IDS] = ids
        }
    }
}
