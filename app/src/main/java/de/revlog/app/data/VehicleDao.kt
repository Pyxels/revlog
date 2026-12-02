package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
abstract class VehicleDao {
    @Query("SELECT * FROM vehicle WHERE archivedAt IS NULL ORDER BY id")
    abstract fun observeActive(): Flow<List<Vehicle>>

    @Query("SELECT * FROM vehicle WHERE archivedAt IS NOT NULL ORDER BY archivedAt DESC")
    abstract fun observeArchived(): Flow<List<Vehicle>>

    @Query("SELECT * FROM vehicle WHERE id = :id")
    abstract suspend fun get(id: Long): Vehicle?

    @Query("SELECT * FROM vehicle WHERE id = :id")
    abstract fun observe(id: Long): Flow<Vehicle?>

    @Insert
    protected abstract suspend fun insert(vehicle: Vehicle): Long

    @Insert
    protected abstract suspend fun insertTasks(tasks: List<ServiceTask>)

    /** Inserts a vehicle together with the tasks [tasks] builds for its new id; returns the id. */
    @Transaction
    open suspend fun insertWithTasks(
        vehicle: Vehicle,
        tasks: (vehicleId: Long) -> List<ServiceTask>,
    ): Long {
        val id = insert(vehicle)
        insertTasks(tasks(id))
        return id
    }

    @Update
    protected abstract suspend fun update(vehicle: Vehicle)

    /**
     * Updates a vehicle. A changed purchase date or starting odometer moves the start of never-done tasks, so their
     * reminder states go and the next check seeds them silently instead of notifying what the edit caused.
     */
    @Transaction
    open suspend fun change(vehicle: Vehicle) {
        val before = get(vehicle.id)
        update(vehicle)
        if (before?.purchaseDate != vehicle.purchaseDate || before?.startOdometerKm != vehicle.startOdometerKm) {
            deleteReminders(vehicle.id)
        }
    }

    @Query("UPDATE vehicle SET archivedAt = NULL WHERE id = :id")
    protected abstract suspend fun clearArchived(id: Long)

    @Query("DELETE FROM task_reminder WHERE taskId IN (SELECT id FROM service_task WHERE vehicleId = :vehicleId)")
    protected abstract suspend fun deleteReminders(vehicleId: Long)

    /** Brings a vehicle back; its tasks start without reminder state, so the next check seeds them silently. */
    @Transaction
    open suspend fun restore(id: Long) {
        clearArchived(id)
        deleteReminders(id)
    }

    @Query("UPDATE vehicle SET archivedAt = :at, saleDate = :saleDate, salePriceCents = :salePriceCents WHERE id = :id")
    protected abstract suspend fun setArchived(
        id: Long,
        at: Instant,
        saleDate: LocalDate?,
        salePriceCents: Long?,
    )

    @Query("DELETE FROM parked_spot WHERE vehicleId = :vehicleId")
    protected abstract suspend fun deleteParkedSpot(vehicleId: Long)

    /** Archives a vehicle with its sale data; its parked spot goes, since it no longer stands there for the user. */
    @Transaction
    open suspend fun archive(
        id: Long,
        at: Instant,
        saleDate: LocalDate?,
        salePriceCents: Long?,
    ) {
        setArchived(id, at, saleDate, salePriceCents)
        deleteParkedSpot(id)
    }
}
