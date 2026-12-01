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
    /** Odometer when tracking starts; the lower bound for the first reading. */
    val startOdometerKm: Int,
    val archivedAt: Instant? = null,
    val saleDate: LocalDate? = null,
    val salePriceCents: Long? = null,
    /** The vehicle's photo, a JPEG in the attachment directory; null without one. */
    val photoFile: String? = null,
)
