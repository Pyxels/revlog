package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A paired Bluetooth device switched on for automatic rides: connecting it starts a recording for [vehicleId], or
 * for the last used vehicle when that is null, archived or gone. [address] is the device's hardware address as
 * Android reports it ("00:11:22:AA:BB:CC"), [name] its name when it was switched on. A device switched off has no
 * row.
 */
@Entity(
    tableName = "ride_trigger",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("address", unique = true), Index("vehicleId")],
)
data class RideTrigger(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val address: String,
    val name: String,
    val vehicleId: Long? = null,
)

/** The longest Bluetooth device name (248 bytes in the specification); longer ones are cut. */
const val MAX_DEVICE_NAME_LENGTH = 248

/** The name a device is stored under: its own, trimmed and cut to fit, or its address when it has none. */
fun deviceName(
    name: String?,
    address: String,
): String =
    name
        ?.trim()
        ?.take(MAX_DEVICE_NAME_LENGTH)
        ?.trim()
        ?.takeIf { it.isNotEmpty() } ?: address
