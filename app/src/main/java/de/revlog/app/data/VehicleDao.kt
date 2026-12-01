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
    abstract suspend fun update(vehicle: Vehicle)

    @Query("UPDATE vehicle SET archivedAt = NULL WHERE id = :id")
    abstract suspend fun restore(id: Long)

    @Query("UPDATE vehicle SET archivedAt = :at, saleDate = :saleDate, salePriceCents = :salePriceCents WHERE id = :id")
    abstract suspend fun setArchived(
        id: Long,
        at: Instant,
        saleDate: LocalDate?,
        salePriceCents: Long?,
    )
}
