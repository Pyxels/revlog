package de.revlog.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import de.revlog.app.ride.GpsPoint
import de.revlog.app.ride.Track
import java.time.Instant
import java.time.LocalDate

/**
 * A ride of a vehicle: recorded by GPS, or entered by hand ([manual]: only [date], [distanceMetres] and [notes]).
 * [date] is the local day the ride started. A recorded ride keeps its stats as computed from the full recording;
 * its simplified track lives in [TrackPoint]s. The odometer read at the finish is an optional [readingId] (source
 * ride); editing or deleting the ride does the same to that reading.
 */
@Entity(
    tableName = "ride",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = OdometerReading::class,
            parentColumns = ["id"],
            childColumns = ["readingId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("vehicleId"), Index("readingId", unique = true)],
)
data class Ride(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val date: LocalDate,
    val manual: Boolean,
    val distanceMetres: Long,
    /** Started by a paired Bluetooth device rather than by hand; only a recorded ride. */
    @ColumnInfo(defaultValue = "0") val automatic: Boolean = false,
    /** First and last fix of a recorded ride; null for a manual one. */
    val startedAt: Instant? = null,
    val endedAt: Instant? = null,
    /** From the first to the last fix, pauses included. */
    val durationSeconds: Long? = null,
    val movingSeconds: Long? = null,
    /** Over the moving time; null without one. */
    val averageSpeedMps: Double? = null,
    val maxSpeedMps: Double? = null,
    val elevationGainMetres: Int? = null,
    val title: String? = null,
    val notes: String? = null,
    val readingId: Long? = null,
)

/**
 * One point of a ride's stored (simplified) track. Points of a ride are ordered by [id], their insertion order;
 * [segment] numbers the stretches between pauses from 0.
 */
@Entity(
    tableName = "track_point",
    foreignKeys = [
        ForeignKey(
            entity = Ride::class,
            parentColumns = ["id"],
            childColumns = ["rideId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("rideId")],
)
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rideId: Long,
    val segment: Int,
    val time: Instant,
    val lat: Double,
    val lon: Double,
    val elevation: Double? = null,
    /** m/s, as the receiver reported it; null when it did not. */
    val speed: Double? = null,
)

/** A ride with its odometer reading at the finish, if one was taken. */
data class RideDetails(
    @Embedded val ride: Ride,
    @Relation(parentColumn = "readingId", entityColumn = "id")
    val reading: OdometerReading?,
)

/** A ride for the ride map, with whether its vehicle is archived. */
data class MapRideRow(
    @Embedded val ride: Ride,
    val archived: Boolean,
)

/** A recorded ride for new road counting: its start and the type of its vehicle. */
data class RoadRideRow(
    val rideId: Long,
    val startedAt: Instant,
    val type: VehicleType,
)

/** The position of a track point, without the rest of it. */
data class TrackCoordinate(
    val segment: Int,
    val lat: Double,
    val lon: Double,
)

/** The points of one ride as a track, segment by segment. */
fun List<TrackPoint>.toTrack(): Track =
    groupBy { it.segment }
        .toSortedMap()
        .values
        .map { points -> points.map { GpsPoint(it.time, it.lat, it.lon, it.elevation, it.speed) } }

/** The rows of [track] for the ride [rideId]; empty segments are left out, segments numbered from 0. */
fun Track.toTrackPoints(rideId: Long): List<TrackPoint> =
    filter { it.isNotEmpty() }.flatMapIndexed { segment, points ->
        points.map {
            TrackPoint(
                rideId = rideId,
                segment = segment,
                time = it.time,
                lat = it.lat,
                lon = it.lon,
                elevation = it.elevation,
                speed = it.speed,
            )
        }
    }
