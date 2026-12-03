package de.revlog.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "preferences")

private val LastVehicleId = longPreferencesKey("last_vehicle_id")
private val RemindersEnabled = booleanPreferencesKey("reminders_enabled")
private val NotificationPermissionAsked = booleanPreferencesKey("notification_permission_asked")
private val WhatsNewSeen = stringPreferencesKey("whats_new_seen")
private val FeedbackMode = booleanPreferencesKey("feedback_mode")
private val AutoRidesEnabled = booleanPreferencesKey("auto_rides_enabled")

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

    /** The app version whose notes were seen last (`X.Y.Z`); null until the app's first start stored one. */
    val whatsNewSeen: Flow<String?> = context.dataStore.data.map { it[WhatsNewSeen] }

    suspend fun setWhatsNewSeen(version: String) {
        context.dataStore.edit { it[WhatsNewSeen] = version }
    }

    /** Stores [version] as seen only while none is stored. */
    suspend fun initWhatsNewSeen(version: String) {
        context.dataStore.edit { if (it[WhatsNewSeen] == null) it[WhatsNewSeen] = version }
    }

    /** Whether feedback mode (a Feedback button on every screen) is on; off by default. */
    val feedbackMode: Flow<Boolean> = context.dataStore.data.map { it[FeedbackMode] ?: false }

    suspend fun setFeedbackMode(enabled: Boolean) {
        context.dataStore.edit { it[FeedbackMode] = enabled }
    }

    /** Whether paired Bluetooth devices start and save rides; off by default. */
    val autoRidesEnabled: Flow<Boolean> = context.dataStore.data.map { it[AutoRidesEnabled] ?: false }

    suspend fun setAutoRidesEnabled(enabled: Boolean) {
        context.dataStore.edit { it[AutoRidesEnabled] = enabled }
    }
}
