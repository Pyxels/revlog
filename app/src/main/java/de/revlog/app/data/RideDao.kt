package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import de.revlog.app.ride.MAX_TRACK_POINTS
import kotlinx.coroutines.flow.Flow
import java.time.Instant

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

    /** The rides of the vehicle [vehicleId], or of every vehicle (archived ones too) when null, for the ride map. */
    @Query(
        "SELECT ride.*, vehicle.archivedAt IS NOT NULL AS archived FROM ride " +
            "JOIN vehicle ON vehicle.id = ride.vehicleId WHERE :vehicleId IS NULL OR ride.vehicleId = :vehicleId",
    )
    abstract fun observeForMap(vehicleId: Long?): Flow<List<MapRideRow>>

    /** Every recorded ride with its start and its vehicle's type, archived vehicles included, for new road counting. */
    @Query(
        "SELECT ride.id AS rideId, ride.startedAt AS startedAt, vehicle.type AS type FROM ride " +
            "JOIN vehicle ON vehicle.id = ride.vehicleId WHERE ride.manual = 0 AND ride.startedAt IS NOT NULL",
    )
    abstract fun observeRoadRides(): Flow<List<RoadRideRow>>

    /** Only the position of each track point of the ride, in order, for the ride map. */
    @Query("SELECT segment, lat, lon FROM track_point WHERE rideId = :rideId ORDER BY id")
    abstract suspend fun trackCoordinates(rideId: Long): List<TrackCoordinate>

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

    @Upsert
    protected abstract suspend fun upsertParkedSpot(spot: ParkedSpot)

    @Query("SELECT * FROM parked_spot WHERE vehicleId = :vehicleId")
    protected abstract suspend fun parkedSpot(vehicleId: Long): ParkedSpot?

    @Query("SELECT COUNT(*) FROM vehicle WHERE id = :id AND archivedAt IS NULL")
    protected abstract suspend fun activeVehicleCount(id: Long): Int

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

    @Query("SELECT COUNT(*) FROM vehicle WHERE id = :id")
    protected abstract suspend fun vehicleCount(id: Long): Int

    @Query("SELECT id FROM ride WHERE vehicleId = :vehicleId AND startedAt = :startedAt AND manual = 0 LIMIT 1")
    protected abstract suspend fun recordedRideId(
        vehicleId: Long,
        startedAt: Instant,
    ): Long?

    /**
     * Saves a finished recording like [addRide], once: when a recorded ride of the vehicle with the same start is
     * already there (saved before the recording could be cleared), returns its id instead. Null, and nothing saved,
     * when the vehicle is gone (replaced by an import). A [spot] replaces the vehicle's parked spot with the ride's
     * save (the old one becomes the previous spot, the new one remembers the ride), unless the vehicle was archived
     * meanwhile.
     */
    @Transaction
    open suspend fun addRecordedRide(
        ride: Ride,
        reading: OdometerReading?,
        track: List<TrackPoint>,
        spot: ParkedSpot?,
    ): Long? {
        if (vehicleCount(ride.vehicleId) == 0) return null
        recordedRideId(ride.vehicleId, checkNotNull(ride.startedAt))?.let { return it }
        val id = addRide(ride, reading, track)
        if (spot != null && activeVehicleCount(ride.vehicleId) > 0) {
            upsertParkedSpot(spot.copy(vehicleId = ride.vehicleId, rideId = id).replacing(parkedSpot(ride.vehicleId)))
        }
        return id
    }

    @Query("SELECT vehicleId FROM ride WHERE id = :id")
    protected abstract suspend fun rideVehicleId(id: Long): Long?

    @Query("DELETE FROM parked_spot WHERE vehicleId = :vehicleId")
    protected abstract suspend fun deleteParkedSpot(vehicleId: Long)

    /**
     * Updates the ride and its odometer reading: [reading] null removes one, a new one ([OdometerReading.id] 0) is
     * added, an existing one is updated in place. A ride of another vehicle than before moves with its reading to
     * [Ride.vehicleId], and the parked spots follow (see [moveRideSpot]). False, and nothing changed, when the ride
     * is gone or it would move to a vehicle that is archived or gone.
     */
    @Transaction
    open suspend fun changeRide(
        ride: Ride,
        reading: OdometerReading?,
    ): Boolean {
        val from = rideVehicleId(ride.id) ?: return false
        val moved = from != ride.vehicleId
        if (moved && activeVehicleCount(ride.vehicleId) == 0) return false
        val old = ride.readingId
        val readingId =
            when {
                reading == null -> null
                reading.id == 0L -> insertReading(reading.copy(vehicleId = ride.vehicleId))
                else -> reading.id.also { updateReading(reading.copy(vehicleId = ride.vehicleId)) }
            }
        updateRide(ride.copy(readingId = readingId))
        if (old != null && old != readingId) deleteReading(old)
        if (moved) {
            val spots = moveRideSpot(ride.id, parkedSpot(from), parkedSpot(ride.vehicleId), ride.vehicleId)
            spots.from?.let { upsertParkedSpot(it) } ?: deleteParkedSpot(from)
            spots.to?.let { upsertParkedSpot(it) }
        }
        return true
    }

    @Query("SELECT * FROM ride WHERE vehicleId = :vehicleId")
    protected abstract suspend fun ridesOf(vehicleId: Long): List<Ride>

    @Query("DELETE FROM track_point WHERE rideId = :rideId")
    protected abstract suspend fun deleteTrackPoints(rideId: Long)

    /**
     * Combines the recorded ride [firstId] with [secondId], the next ride of its vehicle and recorded too (see
     * [combinedRide]): the first keeps its id and takes the joined track, the second goes, and so does the odometer
     * reading [choice] did not pick. The vehicle's parked spot names the combined ride where it named the second
     * (see [combinedRideSpot]). Nothing changes when either ride is gone or changed so they no longer follow each
     * other or the vehicle is archived ([CombineResult.Changed]), or the joined track would be too long to export
     * ([CombineResult.TooLong]).
     */
    @Transaction
    open suspend fun combineRides(
        firstId: Long,
        secondId: Long,
        choice: CombineChoice,
    ): CombineResult {
        val first = get(firstId)?.ride ?: return CombineResult.Changed
        if (activeVehicleCount(first.vehicleId) == 0) return CombineResult.Changed
        val second =
            nextCombinable(ridesOf(first.vehicleId), first)?.takeIf { it.id == secondId }
                ?: return CombineResult.Changed
        val firstTrack = trackPoints(firstId).toTrack()
        val combined = combinedRide(first, second, firstTrack, trackPoints(secondId).toTrack(), choice)
        val points = combined.track.toTrackPoints(firstId)
        if (points.size > MAX_TRACK_POINTS) return CombineResult.TooLong
        parkedSpot(first.vehicleId)?.let { upsertParkedSpot(combinedRideSpot(it, firstId, secondId)) }
        deleteRide(secondId)
        listOfNotNull(first.readingId, second.readingId)
            .filter { it != combined.ride.readingId }
            .forEach { deleteReading(it) }
        deleteTrackPoints(firstId)
        updateRide(combined.ride)
        if (points.isNotEmpty()) insertTrackPoints(points)
        return CombineResult.Done
    }

    /** Removes the ride with its track and its reading. */
    @Transaction
    open suspend fun removeRide(ride: Ride) {
        deleteRide(ride.id)
        ride.readingId?.let { deleteReading(it) }
    }
}
