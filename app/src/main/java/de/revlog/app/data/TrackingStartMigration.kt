package de.revlog.app.data

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import java.time.LocalDate

/**
 * Version 7 to 8 adds the tyre sizes and the tracking start. revlog keeps no creation time of a vehicle, so the
 * tracking start of an existing one is its first dated record (odometer reading, expense or ride), or [today]
 * without any, at its starting odometer: the same rule as [defaultTrackingStartDate], so per-km figures and
 * consumption stay as they were.
 */
class TrackingStartMigration(
    private val today: () -> LocalDate = LocalDate::now,
) : Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE vehicle ADD COLUMN tyreFront TEXT")
        connection.execSQL("ALTER TABLE vehicle ADD COLUMN tyreRear TEXT")
        connection.execSQL("ALTER TABLE vehicle ADD COLUMN trackingStartDate INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE vehicle ADD COLUMN trackingStartKm INTEGER NOT NULL DEFAULT 0")
        val day = today().toEpochDay()
        connection.execSQL(
            """
            UPDATE vehicle SET trackingStartKm = startOdometerKm, trackingStartDate = MIN(
                $day,
                COALESCE((SELECT MIN(date) FROM odometer_reading WHERE vehicleId = vehicle.id), $day),
                COALESCE((SELECT MIN(date) FROM expense WHERE vehicleId = vehicle.id), $day),
                COALESCE((SELECT MIN(date) FROM ride WHERE vehicleId = vehicle.id), $day)
            )
            """.trimIndent(),
        )
    }
}

/**
 * The tracking start date of a vehicle that has none (one from before the field existed): its first dated record
 * ([recordDates]: odometer readings, expenses, rides), at the latest [today].
 */
fun defaultTrackingStartDate(
    recordDates: List<LocalDate>,
    today: LocalDate,
): LocalDate = recordDates.fold(today) { first, date -> minOf(first, date) }
