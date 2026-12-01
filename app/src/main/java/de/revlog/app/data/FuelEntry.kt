package de.revlog.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import de.revlog.app.fuel.FillUp
import java.time.LocalDate

/**
 * A logged fill-up. Like a service entry, its date and odometer value live in its [OdometerReading] (source fuel,
 * [readingId]); saving, editing and deleting the fill-up does the same to the reading. Litres are stored as whole
 * [millilitres], so sums and the export stay exact.
 */
@Entity(
    tableName = "fuel_entry",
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
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId"), Index("readingId", unique = true)],
)
data class FuelEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val readingId: Long,
    val millilitres: Int,
    val totalPriceCents: Long,
    val fullTank: Boolean,
    /** A fill-up before this one was not logged, so the gap is left out of consumption. */
    val missedPrevious: Boolean,
    val station: String? = null,
    val notes: String? = null,
)

/** A fill-up with its reading. */
data class FuelEntryDetails(
    @Embedded val entry: FuelEntry,
    @Relation(parentColumn = "readingId", entityColumn = "id")
    val reading: OdometerReading,
) {
    val date: LocalDate get() = reading.date
    val km: Int get() = reading.km
}

/** The fill-up as the consumption logic sees it. */
fun FuelEntryDetails.toFillUp(): FillUp =
    FillUp(
        id = entry.id,
        date = reading.date,
        km = reading.km,
        litres = entry.millilitres / 1000.0,
        totalPriceCents = entry.totalPriceCents,
        fullTank = entry.fullTank,
        missedPrevious = entry.missedPrevious,
    )
