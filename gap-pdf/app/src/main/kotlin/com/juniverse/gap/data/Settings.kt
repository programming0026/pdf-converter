package com.juniverse.gap.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

/**
 * Theme preference: absent = follow the system (same as `prefers-color-scheme` on the web).
 *
 * @param context the context used to reach the preferences store
 *
 * @author Java Universe
 */
class Settings(private val context: Context) {
    private val darkKey = booleanPreferencesKey("dark_theme")

    val darkTheme: Flow<Boolean?> = context.dataStore.data.map { it[darkKey] }

    private val notificationsAskedKey = booleanPreferencesKey("notifications_asked")

    /** Whether the user was already asked for the notification permission (it is asked only once). */
    val notificationsAsked: Flow<Boolean> = context.dataStore.data.map { it[notificationsAskedKey] ?: false }

    /** Remembers that the user was asked for the notification permission. */
    suspend fun markNotificationsAsked() {
        context.dataStore.edit { it[notificationsAskedKey] = true }
    }

    /**
     * Saves the theme chosen by the user.
     *
     * @param dark true for the dark theme, false for the light one
     */
    suspend fun setDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[darkKey] = dark }
    }
}
