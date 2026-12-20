package ru.hameleonlab.reminders.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val defaultGatherEnabled: Boolean = true,
    val defaultGatherMinutes: Int = 30,
    val defaultLeaveEnabled: Boolean = true,
    val defaultLeaveMinutes: Int = 10,
    val defaultGatherSoundUri: String? = null,
    val defaultLeaveSoundUri: String? = null,
    val defaultColorArgb: Long = DEFAULT_EVENT_COLOR
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val gatherEnabled: Preferences.Key<Boolean> = booleanPreferencesKey("default_gather_enabled")
        val gatherMinutes: Preferences.Key<Int> = intPreferencesKey("default_gather_minutes")
        val leaveEnabled: Preferences.Key<Boolean> = booleanPreferencesKey("default_leave_enabled")
        val leaveMinutes: Preferences.Key<Int> = intPreferencesKey("default_leave_minutes")
        val gatherSound: Preferences.Key<String> = stringPreferencesKey("default_gather_sound")
        val leaveSound: Preferences.Key<String> = stringPreferencesKey("default_leave_sound")
        val color: Preferences.Key<Long> = longPreferencesKey("default_color")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            defaultGatherEnabled = p[Keys.gatherEnabled] ?: true,
            defaultGatherMinutes = p[Keys.gatherMinutes] ?: 30,
            defaultLeaveEnabled = p[Keys.leaveEnabled] ?: true,
            defaultLeaveMinutes = p[Keys.leaveMinutes] ?: 10,
            defaultGatherSoundUri = p[Keys.gatherSound]?.takeIf { it.isNotBlank() },
            defaultLeaveSoundUri = p[Keys.leaveSound]?.takeIf { it.isNotBlank() },
            defaultColorArgb = p[Keys.color] ?: DEFAULT_EVENT_COLOR
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val current = AppSettings(
                defaultGatherEnabled = p[Keys.gatherEnabled] ?: true,
                defaultGatherMinutes = p[Keys.gatherMinutes] ?: 30,
                defaultLeaveEnabled = p[Keys.leaveEnabled] ?: true,
                defaultLeaveMinutes = p[Keys.leaveMinutes] ?: 10,
                defaultGatherSoundUri = p[Keys.gatherSound]?.takeIf { it.isNotBlank() },
                defaultLeaveSoundUri = p[Keys.leaveSound]?.takeIf { it.isNotBlank() },
                defaultColorArgb = p[Keys.color] ?: DEFAULT_EVENT_COLOR
            )
            val updated = transform(current)
            p[Keys.gatherEnabled] = updated.defaultGatherEnabled
            p[Keys.gatherMinutes] = updated.defaultGatherMinutes
            p[Keys.leaveEnabled] = updated.defaultLeaveEnabled
            p[Keys.leaveMinutes] = updated.defaultLeaveMinutes
            p[Keys.gatherSound] = updated.defaultGatherSoundUri.orEmpty()
            p[Keys.leaveSound] = updated.defaultLeaveSoundUri.orEmpty()
            p[Keys.color] = updated.defaultColorArgb
        }
    }
}
