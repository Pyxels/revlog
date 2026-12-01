package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A reusable thing done to a vehicle, with an optional interval by distance, by time, or both (whichever comes
 * first). [warnKm] and [warnDays] override the default "due soon" margin.
 */
@Entity(
    tableName = "service_task",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId")],
)
data class ServiceTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val name: String,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val warnKm: Int? = null,
    val warnDays: Int? = null,
    val notes: String? = null,
)
