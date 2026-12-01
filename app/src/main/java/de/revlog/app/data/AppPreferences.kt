package de.revlog.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "preferences")

private val LastVehicleId = longPreferencesKey("last_vehicle_id")

/** Small app settings kept in DataStore. */
class AppPreferences(
    private val context: Context,
) {
    /** The vehicle used last; the app opens on its dashboard. */
    val lastVehicleId: Flow<Long?> = context.dataStore.data.map { it[LastVehicleId] }

    suspend fun setLastVehicleId(id: Long) {
        context.dataStore.edit { it[LastVehicleId] = id }
    }

    /** Forgets [id] as the vehicle used last, e.g. once it is archived. */
    suspend fun forgetLastVehicleId(id: Long) {
        context.dataStore.edit { if (it[LastVehicleId] == id) it.remove(LastVehicleId) }
    }
}
