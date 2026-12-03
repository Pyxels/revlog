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

/** The parked spots of the two vehicles after a ride moved between them; null: the vehicle has none. */
data class MovedSpots(
    val from: ParkedSpot?,
    val to: ParkedSpot?,
)

/**
 * The parked spots after the ride [rideId] moved from the vehicle with spot [from] to the vehicle [toVehicleId]
 * with spot [to]. The ride's spot is the one it saved, current or previous on the old vehicle. If it is the old
 * vehicle's current spot, its previous spot comes back (none without one); a previous spot from the ride is
 * dropped. The new vehicle takes the ride's spot when it has none or the ride's is newer, its own becoming the
 * previous one as with every save; otherwise it keeps its own.
 */
fun moveRideSpot(
    rideId: Long,
    from: ParkedSpot?,
    to: ParkedSpot?,
    toVehicleId: Long,
): MovedSpots {
    val ridePrevious = from?.previousRideId == rideId
    val rideSpot =
        when {
            from == null -> null
            from.rideId == rideId -> from.withoutPrevious()
            ridePrevious -> from.previous()
            else -> null
        }?.copy(vehicleId = toVehicleId)
    val newFrom =
        when {
            from == null -> null
            from.rideId == rideId -> from.previous()
            ridePrevious -> from.withoutPrevious()
            else -> from
        }
    val newTo = if (rideSpot != null && (to == null || rideSpot.parkedAt > to.parkedAt)) rideSpot.replacing(to) else to
    return MovedSpots(newFrom, newTo)
}

/** The previous spot as the current one, without a previous one of its own; null without a previous spot. */
private fun ParkedSpot.previous(): ParkedSpot? {
    val lat = previousLat ?: return null
    val lon = previousLon ?: return null
    val at = previousParkedAt ?: return null
    return ParkedSpot(
        vehicleId = vehicleId,
        lat = lat,
        lon = lon,
        accuracyMetres = previousAccuracyMetres,
        parkedAt = at,
        rideId = previousRideId,
    )
}

private fun ParkedSpot.withoutPrevious(): ParkedSpot = replacing(null)
