package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * Where a vehicle was parked last: one spot per vehicle, replaced by every save. [parkedAt] is the time of the fix
 * it came from, [accuracyMetres] that fix's horizontal accuracy when known. Archiving the vehicle clears it.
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
    ],
)
data class ParkedSpot(
    @PrimaryKey val vehicleId: Long,
    val lat: Double,
    val lon: Double,
    val accuracyMetres: Double? = null,
    val parkedAt: Instant,
)
