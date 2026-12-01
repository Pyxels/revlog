package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OdometerReadingDao {
    @Query("SELECT * FROM odometer_reading WHERE vehicleId = :vehicleId")
    fun observeForVehicle(vehicleId: Long): Flow<List<OdometerReading>>

    @Query("SELECT * FROM odometer_reading")
    fun observeAll(): Flow<List<OdometerReading>>

    @Query("SELECT * FROM odometer_reading WHERE vehicleId = :vehicleId")
    suspend fun getForVehicle(vehicleId: Long): List<OdometerReading>

    @Query("SELECT * FROM odometer_reading WHERE id = :id")
    suspend fun get(id: Long): OdometerReading?

    @Insert
    suspend fun insert(reading: OdometerReading): Long

    @Update
    suspend fun update(reading: OdometerReading)

    /** Deletes a manual reading; readings of entries go with their entry. */
    @Query("DELETE FROM odometer_reading WHERE id = :id AND source = 'Manual'")
    suspend fun deleteManual(id: Long)
}
