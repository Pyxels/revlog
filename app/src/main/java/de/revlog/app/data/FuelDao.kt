package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FuelDao {
    @Transaction
    @Query("SELECT * FROM fuel_entry WHERE vehicleId = :vehicleId")
    abstract fun observeEntries(vehicleId: Long): Flow<List<FuelEntryDetails>>

    @Transaction
    @Query("SELECT * FROM fuel_entry WHERE vehicleId = :vehicleId")
    abstract suspend fun getEntries(vehicleId: Long): List<FuelEntryDetails>

    @Transaction
    @Query("SELECT * FROM fuel_entry WHERE id = :id")
    abstract fun observeEntry(id: Long): Flow<FuelEntryDetails?>

    @Transaction
    @Query("SELECT * FROM fuel_entry WHERE id = :id")
    abstract suspend fun getEntry(id: Long): FuelEntryDetails?

    @Insert
    protected abstract suspend fun insertReading(reading: OdometerReading): Long

    @Update
    protected abstract suspend fun updateReading(reading: OdometerReading)

    @Query("DELETE FROM odometer_reading WHERE id = :id")
    protected abstract suspend fun deleteReading(id: Long)

    @Insert
    protected abstract suspend fun insertEntry(entry: FuelEntry): Long

    @Update
    protected abstract suspend fun updateEntry(entry: FuelEntry)

    @Delete
    protected abstract suspend fun deleteEntry(entry: FuelEntry)

    /** Saves the reading first, then the fill-up pointing to it; returns the fill-up id. */
    @Transaction
    open suspend fun addEntry(
        reading: OdometerReading,
        entry: FuelEntry,
    ): Long {
        val readingId = insertReading(reading)
        return insertEntry(entry.copy(readingId = readingId))
    }

    /** Updates the fill-up and its reading together. */
    @Transaction
    open suspend fun changeEntry(
        reading: OdometerReading,
        entry: FuelEntry,
    ) {
        updateReading(reading)
        updateEntry(entry)
    }

    /** Removes the fill-up with its reading. */
    @Transaction
    open suspend fun removeEntry(entry: FuelEntry) {
        deleteEntry(entry)
        deleteReading(entry.readingId)
    }
}
