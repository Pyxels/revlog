package de.revlog.app.export

import de.revlog.app.costs.ExpenseCategory
import de.revlog.app.data.AllData
import de.revlog.app.data.Attachment
import de.revlog.app.data.Expense
import de.revlog.app.data.FuelEntry
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.ParkedSpot
import de.revlog.app.data.Ride
import de.revlog.app.data.RideTrigger
import de.revlog.app.data.ServiceEntry
import de.revlog.app.data.ServiceEntryTask
import de.revlog.app.data.ServiceTask
import de.revlog.app.data.Vehicle
import de.revlog.app.data.VehicleType
import de.revlog.app.data.defaultTrackingStartDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/*
 * The export file format (data.json in the export zip). These DTOs are the format: their serial names are
 * stable and independent of Room. Every change bumps FORMAT_VERSION and adds an upgrade from the previous
 * version in ExportCodec, so older files stay importable. New sections and fields need defaults.
 */

/** The format this app writes. Files with a higher version are refused. */
const val FORMAT_VERSION = 8

@Serializable
data class ExportDocument(
    val formatVersion: Int,
    /** The app version that wrote the file, for information only. */
    val appVersion: String,
    @Serializable(InstantSerializer::class) val exportedAt: Instant,
    val vehicles: List<VehicleDto>,
    val odometerReadings: List<OdometerReadingDto>,
    val serviceTasks: List<ServiceTaskDto>,
    val serviceEntries: List<ServiceEntryDto>,
    /** Since format 2. */
    val fuelEntries: List<FuelEntryDto> = emptyList(),
    /** Since format 3. */
    val expenses: List<ExpenseDto> = emptyList(),
    /** Since format 4. */
    val attachments: List<AttachmentDto> = emptyList(),
    /** Since format 5. */
    val rides: List<RideDto> = emptyList(),
    /** Since format 7. */
    val parkedSpots: List<ParkedSpotDto> = emptyList(),
    /** Since format 8. */
    val rideTriggers: List<RideTriggerDto> = emptyList(),
)

@Serializable
enum class VehicleTypeDto {
    @SerialName("motorcycle")
    Motorcycle,

    @SerialName("car")
    Car,
}

@Serializable
data class VehicleDto(
    val id: Long,
    val name: String,
    val type: VehicleTypeDto,
    val make: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val plate: String? = null,
    val vin: String? = null,
    @Serializable(LocalDateSerializer::class) val purchaseDate: LocalDate? = null,
    /** Since format 3. */
    val purchasePriceCents: Long? = null,
    val startOdometerKm: Int,
    @Serializable(InstantSerializer::class) val archivedAt: Instant? = null,
    @Serializable(LocalDateSerializer::class) val saleDate: LocalDate? = null,
    val salePriceCents: Long? = null,
    /** Since format 4: the photo's file name under `attachments/` in the zip. */
    val photoFile: String? = null,
    /** Since format 6. */
    val tyreFront: String? = null,
    val tyreRear: String? = null,
    /**
     * Since format 6; always written. Null (a file upgraded from an older format) means the default: the vehicle's
     * first dated record (at the latest the import day) and its starting odometer.
     */
    @Serializable(LocalDateSerializer::class) val trackingStartDate: LocalDate? = null,
    val trackingStartKm: Int? = null,
)

@Serializable
enum class OdometerSourceDto {
    @SerialName("manual")
    Manual,

    @SerialName("fuel")
    Fuel,

    @SerialName("service")
    Service,

    @SerialName("ride")
    Ride,
}

@Serializable
data class OdometerReadingDto(
    val id: Long,
    val vehicleId: Long,
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val km: Int,
    val source: OdometerSourceDto,
)

@Serializable
data class ServiceTaskDto(
    val id: Long,
    val vehicleId: Long,
    val name: String,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val warnKm: Int? = null,
    val warnDays: Int? = null,
    val notes: String? = null,
)

/** A service entry; its date and km are those of its reading ([readingId]). */
@Serializable
data class ServiceEntryDto(
    val id: Long,
    val vehicleId: Long,
    val readingId: Long,
    val costCents: Long? = null,
    val diy: Boolean,
    val workshop: String? = null,
    val notes: String? = null,
    /** The tasks performed, ascending. */
    val taskIds: List<Long>,
)

/** A fill-up; its date and km are those of its reading ([readingId]). Litres as whole millilitres. */
@Serializable
data class FuelEntryDto(
    val id: Long,
    val vehicleId: Long,
    val readingId: Long,
    val millilitres: Int,
    val totalPriceCents: Long,
    val fullTank: Boolean,
    val missedPrevious: Boolean,
    val station: String? = null,
    val notes: String? = null,
)

@Serializable
enum class ExpenseCategoryDto {
    @SerialName("insurance")
    Insurance,

    @SerialName("tax")
    Tax,

    @SerialName("parts")
    Parts,

    @SerialName("gear")
    Gear,

    @SerialName("parking")
    Parking,

    @SerialName("other")
    Other,
}

/** A standalone expense; it has no odometer reading. */
@Serializable
data class ExpenseDto(
    val id: Long,
    val vehicleId: Long,
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val category: ExpenseCategoryDto,
    val amountCents: Long,
    val notes: String? = null,
)

/**
 * A photo or PDF of exactly one service entry, fill-up or expense (the other two owner ids are null). [file] names
 * its entry under `attachments/` in the zip.
 */
@Serializable
data class AttachmentDto(
    val id: Long,
    val serviceEntryId: Long? = null,
    val fuelEntryId: Long? = null,
    val expenseId: Long? = null,
    val file: String,
    val mimeType: String,
    @Serializable(InstantSerializer::class) val createdAt: Instant,
)

/**
 * A ride. A recorded one carries its stats and names its track file under `tracks/` in the zip ([trackFile]); a
 * manual one ([manual]) has only date, distance and notes. [readingId] is the odometer read at the finish, if any.
 */
@Serializable
data class RideDto(
    val id: Long,
    val vehicleId: Long,
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val manual: Boolean,
    /** Since format 8: started by a paired Bluetooth device; only a recorded ride. */
    val automatic: Boolean = false,
    val distanceMetres: Long,
    @Serializable(InstantSerializer::class) val startedAt: Instant? = null,
    @Serializable(InstantSerializer::class) val endedAt: Instant? = null,
    val durationSeconds: Long? = null,
    val movingSeconds: Long? = null,
    val averageSpeedMps: Double? = null,
    val maxSpeedMps: Double? = null,
    val elevationGainMetres: Int? = null,
    val title: String? = null,
    val notes: String? = null,
    val readingId: Long? = null,
    val trackFile: String? = null,
)

/**
 * Where a vehicle was parked last, at most one per vehicle: WGS84 degrees, the fix's horizontal accuracy in metres
 * when known, the time of the fix and, since format 8, the recorded ride of the vehicle whose save stored it.
 */
@Serializable
data class ParkedSpotDto(
    val vehicleId: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracyMetres: Double? = null,
    @Serializable(InstantSerializer::class) val parkedAt: Instant,
    val rideId: Long? = null,
)

/**
 * A paired Bluetooth device that starts and saves rides by itself: its hardware address ("00:11:22:AA:BB:CC"),
 * name, and the vehicle it records for (null: the last used vehicle).
 */
@Serializable
data class RideTriggerDto(
    val id: Long,
    val address: String,
    val name: String,
    val vehicleId: Long? = null,
)

/** The name of a recorded ride's track file under `tracks/` in the export zip. */
fun trackFileName(rideId: Long): String = "$rideId.csv"

/** Calendar dates as ISO-8601 `2026-12-01`. */
object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("revlog.LocalDate", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: LocalDate,
    ) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalDate = parsing { LocalDate.parse(decoder.decodeString()) }
}

/** Instants as ISO-8601 UTC `2026-12-01T09:30:00Z`. */
object InstantSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("revlog.Instant", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: Instant,
    ) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): Instant = parsing { Instant.parse(decoder.decodeString()) }
}

private inline fun <T> parsing(block: () -> T): T =
    try {
        block()
    } catch (e: DateTimeParseException) {
        throw SerializationException(e.message, e)
    }

/** Builds the current-format document from the database contents. */
fun AllData.toDocument(
    appVersion: String,
    exportedAt: Instant,
): ExportDocument {
    val tasksByEntry = serviceEntryTasks.groupBy({ it.entryId }, { it.taskId })
    return ExportDocument(
        formatVersion = FORMAT_VERSION,
        appVersion = appVersion,
        exportedAt = exportedAt,
        vehicles = vehicles.sortedBy { it.id }.map { it.toDto() },
        odometerReadings = odometerReadings.sortedBy { it.id }.map { it.toDto() },
        serviceTasks = serviceTasks.sortedBy { it.id }.map { it.toDto() },
        serviceEntries =
            serviceEntries.sortedBy { it.id }.map { it.toDto(tasksByEntry[it.id].orEmpty().sorted()) },
        fuelEntries = fuelEntries.sortedBy { it.id }.map { it.toDto() },
        expenses = expenses.sortedBy { it.id }.map { it.toDto() },
        attachments = attachments.sortedBy { it.id }.map { it.toDto() },
        rides = rides.sortedBy { it.id }.map { it.toDto() },
        parkedSpots = parkedSpots.sortedBy { it.vehicleId }.map { it.toDto() },
        rideTriggers = rideTriggers.sortedBy { it.id }.map { it.toDto() },
    )
}

/**
 * The database contents of a document; assumes it passed [validate]. A vehicle without a tracking start gets the
 * default (see [defaultTrackingStartDate], with [today]).
 */
fun ExportDocument.toAllData(today: LocalDate = LocalDate.now()): AllData {
    val recordDates =
        (
            odometerReadings.map { it.vehicleId to it.date } + expenses.map { it.vehicleId to it.date } +
                rides.map { it.vehicleId to it.date }
        ).groupBy({ it.first }, { it.second })
    return AllData(
        vehicles =
            vehicles.map {
                it.toEntity(
                    it.trackingStartDate ?: defaultTrackingStartDate(recordDates[it.id].orEmpty(), today),
                )
            },
        odometerReadings = odometerReadings.map { it.toEntity() },
        serviceTasks = serviceTasks.map { it.toEntity() },
        serviceEntries = serviceEntries.map { it.toEntity() },
        serviceEntryTasks = serviceEntries.flatMap { entry -> entry.taskIds.map { ServiceEntryTask(entry.id, it) } },
        fuelEntries = fuelEntries.map { it.toEntity() },
        expenses = expenses.map { it.toEntity() },
        attachments = attachments.map { it.toEntity() },
        rides = rides.map { it.toEntity() },
        parkedSpots = parkedSpots.map { it.toEntity() },
        rideTriggers = rideTriggers.map { it.toEntity() },
    )
}

/** The track file each recorded ride names, by ride id. */
fun ExportDocument.trackFiles(): Map<Long, String> =
    rides.mapNotNull { ride -> ride.trackFile?.let { ride.id to it } }.toMap()

private fun Vehicle.toDto() =
    VehicleDto(
        id = id,
        name = name,
        type =
            when (type) {
                VehicleType.Motorcycle -> VehicleTypeDto.Motorcycle
                VehicleType.Car -> VehicleTypeDto.Car
            },
        make = make,
        model = model,
        year = year,
        plate = plate,
        vin = vin,
        purchaseDate = purchaseDate,
        purchasePriceCents = purchasePriceCents,
        startOdometerKm = startOdometerKm,
        archivedAt = archivedAt,
        saleDate = saleDate,
        salePriceCents = salePriceCents,
        photoFile = photoFile,
        tyreFront = tyreFront,
        tyreRear = tyreRear,
        trackingStartDate = trackingStartDate,
        trackingStartKm = trackingStartKm,
    )

private fun VehicleDto.toEntity(trackingStartDate: LocalDate) =
    Vehicle(
        id = id,
        name = name,
        type =
            when (type) {
                VehicleTypeDto.Motorcycle -> VehicleType.Motorcycle
                VehicleTypeDto.Car -> VehicleType.Car
            },
        make = make,
        model = model,
        year = year,
        plate = plate,
        vin = vin,
        purchaseDate = purchaseDate,
        purchasePriceCents = purchasePriceCents,
        startOdometerKm = startOdometerKm,
        archivedAt = archivedAt,
        saleDate = saleDate,
        salePriceCents = salePriceCents,
        photoFile = photoFile,
        tyreFront = tyreFront,
        tyreRear = tyreRear,
        trackingStartDate = trackingStartDate,
        trackingStartKm = trackingStartKm ?: startOdometerKm,
    )

private fun OdometerReading.toDto() =
    OdometerReadingDto(
        id = id,
        vehicleId = vehicleId,
        date = date,
        km = km,
        source =
            when (source) {
                OdometerSource.Manual -> OdometerSourceDto.Manual
                OdometerSource.Fuel -> OdometerSourceDto.Fuel
                OdometerSource.Service -> OdometerSourceDto.Service
                OdometerSource.Ride -> OdometerSourceDto.Ride
            },
    )

private fun OdometerReadingDto.toEntity() =
    OdometerReading(
        id = id,
        vehicleId = vehicleId,
        date = date,
        km = km,
        source =
            when (source) {
                OdometerSourceDto.Manual -> OdometerSource.Manual
                OdometerSourceDto.Fuel -> OdometerSource.Fuel
                OdometerSourceDto.Service -> OdometerSource.Service
                OdometerSourceDto.Ride -> OdometerSource.Ride
            },
    )

private fun ServiceTask.toDto() =
    ServiceTaskDto(
        id = id,
        vehicleId = vehicleId,
        name = name,
        intervalKm = intervalKm,
        intervalMonths = intervalMonths,
        warnKm = warnKm,
        warnDays = warnDays,
        notes = notes,
    )

private fun ServiceTaskDto.toEntity() =
    ServiceTask(
        id = id,
        vehicleId = vehicleId,
        name = name,
        intervalKm = intervalKm,
        intervalMonths = intervalMonths,
        warnKm = warnKm,
        warnDays = warnDays,
        notes = notes,
    )

private fun ServiceEntry.toDto(taskIds: List<Long>) =
    ServiceEntryDto(
        id = id,
        vehicleId = vehicleId,
        readingId = readingId,
        costCents = costCents,
        diy = diy,
        workshop = workshop,
        notes = notes,
        taskIds = taskIds,
    )

private fun ServiceEntryDto.toEntity() =
    ServiceEntry(
        id = id,
        vehicleId = vehicleId,
        readingId = readingId,
        costCents = costCents,
        diy = diy,
        workshop = workshop,
        notes = notes,
    )

private fun FuelEntry.toDto() =
    FuelEntryDto(
        id = id,
        vehicleId = vehicleId,
        readingId = readingId,
        millilitres = millilitres,
        totalPriceCents = totalPriceCents,
        fullTank = fullTank,
        missedPrevious = missedPrevious,
        station = station,
        notes = notes,
    )

private fun FuelEntryDto.toEntity() =
    FuelEntry(
        id = id,
        vehicleId = vehicleId,
        readingId = readingId,
        millilitres = millilitres,
        totalPriceCents = totalPriceCents,
        fullTank = fullTank,
        missedPrevious = missedPrevious,
        station = station,
        notes = notes,
    )

private fun Expense.toDto() =
    ExpenseDto(
        id = id,
        vehicleId = vehicleId,
        date = date,
        category =
            when (category) {
                ExpenseCategory.Insurance -> ExpenseCategoryDto.Insurance
                ExpenseCategory.Tax -> ExpenseCategoryDto.Tax
                ExpenseCategory.Parts -> ExpenseCategoryDto.Parts
                ExpenseCategory.Gear -> ExpenseCategoryDto.Gear
                ExpenseCategory.Parking -> ExpenseCategoryDto.Parking
                ExpenseCategory.Other -> ExpenseCategoryDto.Other
            },
        amountCents = amountCents,
        notes = notes,
    )

private fun ExpenseDto.toEntity() =
    Expense(
        id = id,
        vehicleId = vehicleId,
        date = date,
        category =
            when (category) {
                ExpenseCategoryDto.Insurance -> ExpenseCategory.Insurance
                ExpenseCategoryDto.Tax -> ExpenseCategory.Tax
                ExpenseCategoryDto.Parts -> ExpenseCategory.Parts
                ExpenseCategoryDto.Gear -> ExpenseCategory.Gear
                ExpenseCategoryDto.Parking -> ExpenseCategory.Parking
                ExpenseCategoryDto.Other -> ExpenseCategory.Other
            },
        amountCents = amountCents,
        notes = notes,
    )

private fun Attachment.toDto() =
    AttachmentDto(
        id = id,
        serviceEntryId = serviceEntryId,
        fuelEntryId = fuelEntryId,
        expenseId = expenseId,
        file = file,
        mimeType = mimeType,
        createdAt = createdAt,
    )

private fun AttachmentDto.toEntity() =
    Attachment(
        id = id,
        serviceEntryId = serviceEntryId,
        fuelEntryId = fuelEntryId,
        expenseId = expenseId,
        file = file,
        mimeType = mimeType,
        createdAt = createdAt,
    )

private fun Ride.toDto() =
    RideDto(
        id = id,
        vehicleId = vehicleId,
        date = date,
        manual = manual,
        automatic = automatic,
        distanceMetres = distanceMetres,
        startedAt = startedAt,
        endedAt = endedAt,
        durationSeconds = durationSeconds,
        movingSeconds = movingSeconds,
        averageSpeedMps = averageSpeedMps,
        maxSpeedMps = maxSpeedMps,
        elevationGainMetres = elevationGainMetres,
        title = title,
        notes = notes,
        readingId = readingId,
        trackFile = if (manual) null else trackFileName(id),
    )

private fun RideDto.toEntity() =
    Ride(
        id = id,
        vehicleId = vehicleId,
        date = date,
        manual = manual,
        automatic = automatic,
        distanceMetres = distanceMetres,
        startedAt = startedAt,
        endedAt = endedAt,
        durationSeconds = durationSeconds,
        movingSeconds = movingSeconds,
        averageSpeedMps = averageSpeedMps,
        maxSpeedMps = maxSpeedMps,
        elevationGainMetres = elevationGainMetres,
        title = title,
        notes = notes,
        readingId = readingId,
    )

private fun ParkedSpot.toDto() =
    ParkedSpotDto(
        vehicleId = vehicleId,
        latitude = lat,
        longitude = lon,
        accuracyMetres = accuracyMetres,
        parkedAt = parkedAt,
        rideId = rideId,
    )

/** Without a previous spot: it is not exported, so an import starts without one. */
private fun ParkedSpotDto.toEntity() =
    ParkedSpot(
        vehicleId = vehicleId,
        lat = latitude,
        lon = longitude,
        accuracyMetres = accuracyMetres,
        parkedAt = parkedAt,
        rideId = rideId,
    )

private fun RideTrigger.toDto() = RideTriggerDto(id = id, address = address, name = name, vehicleId = vehicleId)

private fun RideTriggerDto.toEntity() = RideTrigger(id = id, address = address, name = name, vehicleId = vehicleId)
