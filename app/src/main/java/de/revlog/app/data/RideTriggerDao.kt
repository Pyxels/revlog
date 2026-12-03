package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RideTriggerDao {
    @Query("SELECT * FROM ride_trigger ORDER BY id")
    abstract fun observeAll(): Flow<List<RideTrigger>>

    @Query("SELECT * FROM ride_trigger WHERE address = :address")
    abstract suspend fun get(address: String): RideTrigger?

    @Insert
    protected abstract suspend fun insert(trigger: RideTrigger): Long

    @Query("UPDATE ride_trigger SET name = :name, vehicleId = :vehicleId WHERE address = :address")
    protected abstract suspend fun update(
        address: String,
        name: String,
        vehicleId: Long?,
    )

    /** Switches the device on with [vehicleId] (null: last used vehicle), or changes the vehicle of one that is on. */
    @Transaction
    open suspend fun put(
        address: String,
        name: String,
        vehicleId: Long?,
    ) {
        if (get(address) == null) {
            insert(RideTrigger(address = address, name = name, vehicleId = vehicleId))
        } else {
            update(address, name, vehicleId)
        }
    }

    @Query("DELETE FROM ride_trigger WHERE address = :address")
    abstract suspend fun delete(address: String)
}
