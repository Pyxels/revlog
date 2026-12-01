package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ServiceDao {
    @Query("SELECT * FROM service_task WHERE vehicleId = :vehicleId ORDER BY id")
    abstract fun observeTasks(vehicleId: Long): Flow<List<ServiceTask>>

    @Query("SELECT * FROM service_task WHERE id = :id")
    abstract suspend fun getTask(id: Long): ServiceTask?

    @Insert
    abstract suspend fun insertTask(task: ServiceTask): Long

    @Update
    abstract suspend fun updateTask(task: ServiceTask)

    @Query("DELETE FROM service_task WHERE id = :id")
    abstract suspend fun deleteTask(id: Long)

    @Transaction
    @Query("SELECT * FROM service_entry WHERE vehicleId = :vehicleId")
    abstract fun observeEntries(vehicleId: Long): Flow<List<ServiceEntryDetails>>

    @Transaction
    @Query("SELECT * FROM service_entry WHERE id = :id")
    abstract fun observeEntry(id: Long): Flow<ServiceEntryDetails?>

    @Transaction
    @Query("SELECT * FROM service_entry WHERE id = :id")
    abstract suspend fun getEntry(id: Long): ServiceEntryDetails?

    @Insert
    protected abstract suspend fun insertReading(reading: OdometerReading): Long

    @Update
    protected abstract suspend fun updateReading(reading: OdometerReading)

    @Query("DELETE FROM odometer_reading WHERE id = :id")
    protected abstract suspend fun deleteReading(id: Long)

    @Insert
    protected abstract suspend fun insertEntry(entry: ServiceEntry): Long

    @Update
    protected abstract suspend fun updateEntry(entry: ServiceEntry)

    @Delete
    protected abstract suspend fun deleteEntry(entry: ServiceEntry)

    @Insert
    protected abstract suspend fun insertEntryTasks(links: List<ServiceEntryTask>)

    @Query("DELETE FROM service_entry_task WHERE entryId = :entryId")
    protected abstract suspend fun deleteEntryTasks(entryId: Long)

    /** Saves the reading first, then the entry pointing to it and its tasks; returns the entry id. */
    @Transaction
    open suspend fun addEntry(
        reading: OdometerReading,
        entry: ServiceEntry,
        taskIds: Set<Long>,
    ): Long {
        val readingId = insertReading(reading)
        val entryId = insertEntry(entry.copy(readingId = readingId))
        insertEntryTasks(taskIds.map { ServiceEntryTask(entryId, it) })
        return entryId
    }

    /** Updates the entry, its reading and its tasks together. */
    @Transaction
    open suspend fun changeEntry(
        reading: OdometerReading,
        entry: ServiceEntry,
        taskIds: Set<Long>,
    ) {
        updateReading(reading)
        updateEntry(entry)
        deleteEntryTasks(entry.id)
        insertEntryTasks(taskIds.map { ServiceEntryTask(entry.id, it) })
    }

    /** Removes the entry with its reading; the task links go with the entry. */
    @Transaction
    open suspend fun removeEntry(entry: ServiceEntry) {
        deleteEntry(entry)
        deleteReading(entry.readingId)
    }
}
