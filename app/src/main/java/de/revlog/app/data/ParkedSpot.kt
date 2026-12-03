package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * Where a vehicle was parked last: one spot per vehicle, replaced by every save. [parkedAt] is the time of the fix
 * it came from, [accuracyMetres] that fix's horizontal accuracy when known, [rideId] the ride whose save stored it.
 * The spot it replaced stays in the `previous` fields, only to come back when that ride moves to another vehicle;
 * it is not exported. Archiving the vehicle clears both.
 */
@Entity(
    tableName = "parked_spot",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Ride::class,
            parentColumns = ["id"],
            childColumns = ["rideId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = Ride::class,
            parentColumns = ["id"],
            childColumns = ["previousRideId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("rideId"), Index("previousRideId")],
)
data class ParkedSpot(
    @PrimaryKey val vehicleId: Long,
    val lat: Double,
    val lon: Double,
    val accuracyMetres: Double? = null,
    val parkedAt: Instant,
    val rideId: Long? = null,
    val previousLat: Double? = null,
    val previousLon: Double? = null,
    val previousAccuracyMetres: Double? = null,
    val previousParkedAt: Instant? = null,
    val previousRideId: Long? = null,
)

/** [this] spot as the vehicle's new one, keeping [current] (without its own previous one) as the previous spot. */
fun ParkedSpot.replacing(current: ParkedSpot?): ParkedSpot =
    copy(
        previousLat = current?.lat,
        previousLon = current?.lon,
        previousAccuracyMetres = current?.accuracyMetres,
        previousParkedAt = current?.parkedAt,
        previousRideId = current?.rideId,
    )
