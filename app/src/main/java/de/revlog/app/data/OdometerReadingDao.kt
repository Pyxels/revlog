package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OdometerReadingDao {
    @Query("SELECT * FROM odometer_reading WHERE vehicleId = :vehicleId")
    fun observeForVehicle(vehicleId: Long): Flow<List<OdometerReading>>

    @Query("SELECT * FROM odometer_reading")
    fun observeAll(): Flow<List<OdometerReading>>

    @Query("SELECT * FROM odometer_reading WHERE vehicleId = :vehicleId")
    suspend fun getForVehicle(vehicleId: Long): List<OdometerReading>

    @Insert
    suspend fun insert(reading: OdometerReading): Long
}
