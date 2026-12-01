package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RideDao {
    @Transaction
    @Query("SELECT * FROM ride WHERE vehicleId = :vehicleId")
    abstract fun observeForVehicle(vehicleId: Long): Flow<List<RideDetails>>

    @Transaction
    @Query("SELECT * FROM ride WHERE id = :id")
    abstract fun observe(id: Long): Flow<RideDetails?>

    @Transaction
    @Query("SELECT * FROM ride WHERE id = :id")
    abstract suspend fun get(id: Long): RideDetails?

    @Query("SELECT * FROM track_point WHERE rideId = :rideId ORDER BY id")
    abstract suspend fun trackPoints(rideId: Long): List<TrackPoint>

    @Insert
    protected abstract suspend fun insertRide(ride: Ride): Long

    @Update
    protected abstract suspend fun updateRide(ride: Ride)

    @Query("DELETE FROM ride WHERE id = :id")
    protected abstract suspend fun deleteRide(id: Long)

    @Insert
    protected abstract suspend fun insertReading(reading: OdometerReading): Long

    @Update
    protected abstract suspend fun updateReading(reading: OdometerReading)

    @Query("DELETE FROM odometer_reading WHERE id = :id")
    protected abstract suspend fun deleteReading(id: Long)

    @Insert
    protected abstract suspend fun insertTrackPoints(points: List<TrackPoint>)

    /** Saves a recorded or manual ride with its track and its odometer [reading], if any; returns the ride id. */
    @Transaction
    open suspend fun addRide(
        ride: Ride,
        reading: OdometerReading?,
        track: List<TrackPoint>,
    ): Long {
        val readingId = reading?.let { insertReading(it) }
        val id = insertRide(ride.copy(readingId = readingId))
        if (track.isNotEmpty()) insertTrackPoints(track.map { it.copy(rideId = id) })
        return id
    }

    /**
     * Updates the ride and its odometer reading: [reading] null removes one, a new one ([OdometerReading.id] 0) is
     * added, an existing one is updated in place.
     */
    @Transaction
    open suspend fun changeRide(
        ride: Ride,
        reading: OdometerReading?,
    ) {
        val old = ride.readingId
        val readingId =
            when {
                reading == null -> null
                reading.id == 0L -> insertReading(reading)
                else -> reading.id.also { updateReading(reading) }
            }
        updateRide(ride.copy(readingId = readingId))
        if (old != null && old != readingId) deleteReading(old)
    }

    /** Removes the ride with its track and its reading. */
    @Transaction
    open suspend fun removeRide(ride: Ride) {
        deleteRide(ride.id)
        ride.readingId?.let { deleteReading(it) }
    }
}
