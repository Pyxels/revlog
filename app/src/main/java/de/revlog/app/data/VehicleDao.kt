package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicle WHERE archivedAt IS NULL ORDER BY id")
    fun observeActive(): Flow<List<Vehicle>>

    @Query("SELECT * FROM vehicle WHERE archivedAt IS NOT NULL ORDER BY archivedAt DESC")
    fun observeArchived(): Flow<List<Vehicle>>

    @Query("SELECT * FROM vehicle WHERE id = :id")
    suspend fun get(id: Long): Vehicle?

    @Insert
    suspend fun insert(vehicle: Vehicle): Long

    @Update
    suspend fun update(vehicle: Vehicle)

    @Query("UPDATE vehicle SET archivedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("UPDATE vehicle SET archivedAt = :at, saleDate = :saleDate, salePriceCents = :salePriceCents WHERE id = :id")
    suspend fun setArchived(
        id: Long,
        at: Instant,
        saleDate: LocalDate?,
        salePriceCents: Long?,
    )
}
