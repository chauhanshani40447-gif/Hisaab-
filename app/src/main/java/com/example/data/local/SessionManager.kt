package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisab_session")

class SessionManager(private val context: Context) {
    private val keyActiveUserId = longPreferencesKey("active_user_id")

    val activeUserId: Flow<Long?> = context.sessionDataStore.data.map { prefs ->
        prefs[keyActiveUserId]?.takeIf { it > 0L }
    }

    suspend fun setActiveUser(userId: Long) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyActiveUserId] = userId
        }
    }

    suspend fun clearSession() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyActiveUserId)
        }
    }
}
