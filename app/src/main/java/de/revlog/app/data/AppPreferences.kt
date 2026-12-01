package de.revlog.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "preferences")

private val LastVehicleId = longPreferencesKey("last_vehicle_id")
private val RemindersEnabled = booleanPreferencesKey("reminders_enabled")
private val NotificationPermissionAsked = booleanPreferencesKey("notification_permission_asked")

/** Small app settings kept in DataStore. */
class AppPreferences(
    private val context: Context,
) {
    /** The vehicle used last; the app opens on its dashboard. */
    val lastVehicleId: Flow<Long?> = context.dataStore.data.map { it[LastVehicleId] }

    /** Sets the vehicle used last; null removes it (no vehicle left). */
    suspend fun setLastVehicleId(id: Long?) {
        context.dataStore.edit { if (id == null) it.remove(LastVehicleId) else it[LastVehicleId] = id }
    }

    /** Whether reminder notifications are posted; on by default. Statuses are checked and stored either way. */
    val remindersEnabled: Flow<Boolean> = context.dataStore.data.map { it[RemindersEnabled] ?: true }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[RemindersEnabled] = enabled }
    }

    /** Whether the app asked for the notification permission once on its own (it does so only once). */
    val notificationPermissionAsked: Flow<Boolean> =
        context.dataStore.data.map { it[NotificationPermissionAsked] ?: false }

    suspend fun setNotificationPermissionAsked() {
        context.dataStore.edit { it[NotificationPermissionAsked] = true }
    }
}
