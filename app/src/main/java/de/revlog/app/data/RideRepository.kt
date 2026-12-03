package de.revlog.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import de.revlog.app.ride.Track
import de.revlog.app.ride.writeGpx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.time.Instant

class RideRepository(
    private val dao: RideDao,
    private val resolver: ContentResolver,
) {
    fun observeForVehicle(vehicleId: Long): Flow<List<RideDetails>> = dao.observeForVehicle(vehicleId)

    fun observe(id: Long): Flow<RideDetails?> = dao.observe(id)

    suspend fun get(id: Long): RideDetails? = dao.get(id)

    /** The stored track of the ride; empty for a manual ride. */
    suspend fun track(rideId: Long): Track = dao.trackPoints(rideId).toTrack()

    /** The rides of the vehicle [vehicleId], or of every vehicle (archived ones too) when null. */
    fun observeForMap(vehicleId: Long?): Flow<List<MapRideRow>> = dao.observeForMap(vehicleId)

    /** Every recorded ride with its start and its vehicle's type, archived vehicles included. */
    fun observeRoadRides(): Flow<List<RoadRideRow>> = dao.observeRoadRides()

    /**
     * The stored track of the ride as latitude, longitude pairs per segment, in segment order; empty for a manual
     * ride. Lighter than [track] for drawing many rides.
     */
    suspend fun trackCoordinates(rideId: Long): List<DoubleArray> =
        dao
            .trackCoordinates(rideId)
            .groupBy { it.segment }
            .toSortedMap()
            .values
            .map { points ->
                DoubleArray(points.size * 2).also { latLon ->
                    points.forEachIndexed { i, point ->
                        latLon[2 * i] = point.lat
                        latLon[2 * i + 1] = point.lon
                    }
                }
            }

    /** Inserts a new ride ([Ride.id] 0) with its [track] and [reading] (none: null); returns its id. */
    suspend fun add(
        ride: Ride,
        reading: OdometerReading?,
        track: Track = emptyList(),
    ): Long = dao.addRide(ride, reading, track.toTrackPoints(rideId = 0))

    /**
     * Saves a finished recording with its [track], [reading] and the vehicle's new parked [spot]; returns its id, the id of the same recording saved
     * before, or null when its vehicle is gone. See [RideDao.addRecordedRide].
     */
    suspend fun addRecorded(
        ride: Ride,
        reading: OdometerReading?,
        track: Track,
        spot: ParkedSpot? = null,
    ): Long? = dao.addRecordedRide(ride, reading, track.toTrackPoints(rideId = 0), spot)

    /**
     * Updates the ride and its odometer [reading]: null removes it, one with id 0 is added, else it is updated in
     * place (keeping its place among the readings of its date). The track never changes. A changed
     * [Ride.vehicleId] moves the ride, its reading and its parked spot to that vehicle. False, and nothing changed,
     * when the ride is gone or the new vehicle is archived or gone.
     */
    suspend fun change(
        ride: Ride,
        reading: OdometerReading?,
    ): Boolean = dao.changeRide(ride, reading)

    /**
     * Combines the ride [firstId] with the next one, [secondId], as [choice] picks; the combined ride keeps
     * [firstId]. False, and nothing changed, when they cannot be combined (any more). See [RideDao.combineRides].
     */
    suspend fun combine(
        firstId: Long,
        secondId: Long,
        choice: CombineChoice,
    ): Boolean = dao.combineRides(firstId, secondId, choice)

    /** Deletes the ride with its track and its reading. */
    suspend fun delete(ride: Ride) = dao.removeRide(ride)

    /**
     * Writes the ride's track as GPX to [uri], named [title]. A failure deletes the document the picker created
     * (best effort) and is rethrown.
     */
    suspend fun exportGpx(
        ride: Ride,
        title: String,
        uri: Uri,
    ) {
        try {
            val track = track(ride.id)
            withContext(Dispatchers.IO) {
                val out = resolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException(uri.toString())
                out.bufferedWriter().use { writeGpx(it, title, ride.startedAt ?: Instant.now(), track) }
            }
        } catch (e: Exception) {
            withContext(
                NonCancellable + Dispatchers.IO,
            ) { runCatching { DocumentsContract.deleteDocument(resolver, uri) } }
            throw e
        }
    }
}
