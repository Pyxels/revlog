package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/** Where a reading was taken. Fuel, service and ride readings are linked to their entries in later slices. */
enum class OdometerSource { Manual, Fuel, Service, Ride }

@Entity(
    tableName = "odometer_reading",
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
data class OdometerReading(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val date: LocalDate,
    val km: Int,
    val source: OdometerSource,
)
