package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ParkedSpotDao {
    @Query("SELECT * FROM parked_spot WHERE vehicleId = :vehicleId")
    abstract fun observe(vehicleId: Long): Flow<ParkedSpot?>

    @Upsert
    protected abstract suspend fun upsert(spot: ParkedSpot)

    @Query("SELECT * FROM parked_spot WHERE vehicleId = :vehicleId")
    protected abstract suspend fun get(vehicleId: Long): ParkedSpot?

    @Query("SELECT COUNT(*) FROM vehicle WHERE id = :id AND archivedAt IS NULL")
    protected abstract suspend fun activeVehicleCount(id: Long): Int

    /**
     * Replaces the vehicle's spot, which becomes its previous one; false, and nothing saved, when the vehicle is
     * archived or gone.
     */
    @Transaction
    open suspend fun save(spot: ParkedSpot): Boolean {
        if (activeVehicleCount(spot.vehicleId) == 0) return false
        upsert(spot.replacing(get(spot.vehicleId)))
        return true
    }

    @Query("DELETE FROM parked_spot WHERE vehicleId = :vehicleId")
    abstract suspend fun delete(vehicleId: Long)
}
