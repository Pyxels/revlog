package de.revlog.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate

enum class VehicleType { Motorcycle, Car }

/** A vehicle of the garage. Archived vehicles ([archivedAt] set) leave the garage but keep their history. */
@Entity(tableName = "vehicle")
data class Vehicle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: VehicleType,
    val make: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val plate: String? = null,
    val vin: String? = null,
    val purchaseDate: LocalDate? = null,
    /** What the vehicle cost; total cost of ownership counts it (and the sale price) only when it is set. */
    val purchasePriceCents: Long? = null,
    /** Odometer when the vehicle was got or its history starts; the lower bound for the first reading. */
    val startOdometerKm: Int,
    val archivedAt: Instant? = null,
    val saleDate: LocalDate? = null,
    val salePriceCents: Long? = null,
    /** The vehicle's photo, a JPEG in the attachment directory; null without one. */
    val photoFile: String? = null,
    /** Front and rear tyre size as written on the tyre ("120/70 ZR17"); free text, null when not recorded. */
    val tyreFront: String? = null,
    val tyreRear: String? = null,
    /**
     * When tracking in revlog started ([trackingStartDate] at [trackingStartKm]): cost per km and consumption count
     * from here, totals count everything. Entries before it are kept and shown.
     */
    val trackingStartDate: LocalDate,
    val trackingStartKm: Int,
)
