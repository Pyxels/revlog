package de.revlog.app.export

import de.revlog.app.attachment.FileKind
import de.revlog.app.data.AllData
import de.revlog.app.data.fileNames
import de.revlog.app.ride.isValidTrackFileName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** A kind of record in the export, named in import errors. */
enum class Section {
    Vehicle,
    OdometerReading,
    ServiceTask,
    ServiceEntry,
    FuelEntry,
    Expense,
    Attachment,
    Ride,

    /** Named by its vehicle's id. */
    ParkedSpot,
    RideTrigger,
}

/** Why a file cannot be imported. */
sealed interface ImportError {
    /** Not a zip, or no data.json in it. */
    data object NotAnExport : ImportError

    /** data.json is larger than the import reads. */
    data object TooLarge : ImportError

    /** data.json is not valid JSON of the format, e.g. a missing field or a bad date. */
    data class Malformed(
        val detail: String,
    ) : ImportError

    /** Written by a newer app version; refused rather than guessed. */
    data class NewerVersion(
        val version: Int,
    ) : ImportError

    /** No format version, or one that never existed. */
    data object UnknownVersion : ImportError

    /** An id that is 0, negative or used twice within its section. */
    data class BadId(
        val section: Section,
        val id: Long,
    ) : ImportError

    /**
     * [section] [id] has a blank name, a negative number, an amount or litres out of range, or a date outside [EarliestDate]..[LatestDate].
     */
    data class BadValue(
        val section: Section,
        val id: Long,
    ) : ImportError

    /** [section] [id] points to [target] [targetId], which is not in the file. */
    data class MissingReference(
        val section: Section,
        val id: Long,
        val target: Section,
        val targetId: Long,
    ) : ImportError

    /** [section] [id] links to records that do not belong together (other vehicle, reading used twice, ...). */
    data class Inconsistent(
        val section: Section,
        val id: Long,
    ) : ImportError

    /** [section] [id] names the file [file], which is not under attachments/ or tracks/ in the zip. */
    data class MissingFile(
        val section: Section,
        val id: Long,
        val file: String,
    ) : ImportError

    /** The file [file] is empty, too large, in the zip twice or not what its record says (a broken track). */
    data class BadFile(
        val file: String,
    ) : ImportError

    /** A file under attachments/ or tracks/ comes before data.json in the zip. */
    data object FilesBeforeData : ImportError

    /** data.json names more files than one import takes ([MAX_STAGED_FILES]). */
    data object TooManyFiles : ImportError

    /** The named files together are larger than one import takes ([MAX_STAGED_BYTES]). */
    data object FilesTooLarge : ImportError
}

/** A fully read and checked export, ready to replace the database. */
data class ImportPreview(
    val formatVersion: Int,
    val appVersion: String,
    val exportedAt: Instant,
    val data: AllData,
    /** The track file of each recorded ride, by ride id; their points join the rides on import. */
    val trackFiles: Map<Long, String> = emptyMap(),
) {
    /** Every file the export names: attachments, vehicle photos and tracks. */
    val fileNames: Set<String> get() = data.fileNames() + trackFiles.values
}

sealed interface ParsedExport {
    data class Valid(
        val preview: ImportPreview,
    ) : ParsedExport

    data class Invalid(
        val error: ImportError,
    ) : ParsedExport
}

private val json =
    Json {
        prettyPrint = true
        encodeDefaults = true
    }

/**
 * Upgrades of older documents, keyed by the version they read; each returns a document of the next version
 * (formatVersion included).
 */
private val upgrades: Map<Int, (JsonObject) -> JsonObject> =
    mapOf(
        // Format 2 adds fill-ups
        1 to { document ->
            require("fuelEntries" !in document) { "Unexpected field fuelEntries in format 1" }
            JsonObject(document + mapOf("formatVersion" to JsonPrimitive(2), "fuelEntries" to JsonArray(emptyList())))
        },
        // Format 3 adds expenses and the vehicle purchase price
        2 to { document ->
            require("expenses" !in document) { "Unexpected field expenses in format 2" }
            val vehicles =
                (document["vehicles"] as? JsonArray)?.map { vehicle ->
                    require(vehicle is JsonObject) { "Vehicle is not an object" }
                    require("purchasePriceCents" !in vehicle) { "Unexpected field purchasePriceCents in format 2" }
                    JsonObject(vehicle + ("purchasePriceCents" to JsonNull))
                }
            val added =
                mapOf("formatVersion" to JsonPrimitive(3), "expenses" to JsonArray(emptyList())) +
                    (vehicles?.let { mapOf("vehicles" to JsonArray(it)) } ?: emptyMap())
            JsonObject(document + added)
        },
        // Format 4 adds attachments and the vehicle photo
        3 to { document ->
            require("attachments" !in document) { "Unexpected field attachments in format 3" }
            val vehicles =
                (document["vehicles"] as? JsonArray)?.map { vehicle ->
                    require(vehicle is JsonObject) { "Vehicle is not an object" }
                    require("photoFile" !in vehicle) { "Unexpected field photoFile in format 3" }
                    JsonObject(vehicle + ("photoFile" to JsonNull))
                }
            val added =
                mapOf("formatVersion" to JsonPrimitive(4), "attachments" to JsonArray(emptyList())) +
                    (vehicles?.let { mapOf("vehicles" to JsonArray(it)) } ?: emptyMap())
            JsonObject(document + added)
        },
        // Format 5 adds rides
        4 to { document ->
            require("rides" !in document) { "Unexpected field rides in format 4" }
            JsonObject(document + mapOf("formatVersion" to JsonPrimitive(5), "rides" to JsonArray(emptyList())))
        },
        // Format 6 adds the vehicle tyre sizes and tracking start; null takes the default on import
        5 to { document ->
            val added = listOf("tyreFront", "tyreRear", "trackingStartDate", "trackingStartKm")
            val vehicles =
                (document["vehicles"] as? JsonArray)?.map { vehicle ->
                    require(vehicle is JsonObject) { "Vehicle is not an object" }
                    added.forEach { require(it !in vehicle) { "Unexpected field $it in format 5" } }
                    JsonObject(vehicle + added.associateWith { JsonNull })
                }
            JsonObject(
                document + mapOf("formatVersion" to JsonPrimitive(6)) +
                    (vehicles?.let { mapOf("vehicles" to JsonArray(it)) } ?: emptyMap()),
            )
        },
        // Format 7 adds the parked spots
        6 to { document ->
            require("parkedSpots" !in document) { "Unexpected field parkedSpots in format 6" }
            JsonObject(
                document + mapOf("formatVersion" to JsonPrimitive(7), "parkedSpots" to JsonArray(emptyList())),
            )
        },
        // Format 8 adds automatic rides, the ride that saved a parked spot and the ride triggers
        7 to { document ->
            require("rideTriggers" !in document) { "Unexpected field rideTriggers in format 7" }
            val rides = document.withField("rides", "automatic", JsonPrimitive(false), 7)
            val spots = document.withField("parkedSpots", "rideId", JsonNull, 7)
            JsonObject(
                document + mapOf("formatVersion" to JsonPrimitive(8), "rideTriggers" to JsonArray(emptyList())) +
                    rides + spots,
            )
        },
    )

/**
 * The section [section] of [this] document with [field] set to [value] in each record, as a map to add to the
 * document (empty without the section); a record that already has the field was not written by format [version].
 */
private fun JsonObject.withField(
    section: String,
    field: String,
    value: JsonElement,
    version: Int,
): Map<String, JsonArray> {
    val records = this[section] as? JsonArray ?: return emptyMap()
    val changed =
        records.map { record ->
            require(record is JsonObject) { "A record of $section is not an object" }
            require(field !in record) { "Unexpected field $field in format $version" }
            JsonObject(record + (field to value))
        }
    return mapOf(section to JsonArray(changed))
}

/** The data.json of an export. */
fun encodeExport(document: ExportDocument): String = json.encodeToString(ExportDocument.serializer(), document)

/**
 * Reads, upgrades and validates a data.json without touching anything; the result is all or nothing. [files] are
 * the files under attachments/ and tracks/ in the zip with the kind their first bytes show; null skips that check
 * (see [checkFiles]), for finding out which files to stage. The content of track files is checked by the caller.
 */
fun parseExport(
    text: String,
    files: Map<String, FileKind?>? = emptyMap(),
    today: LocalDate = LocalDate.now(),
): ParsedExport {
    val document =
        try {
            val root = json.parseToJsonElement(text) as? JsonObject ?: return invalid(ImportError.NotAnExport)
            val version =
                (root["formatVersion"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
                    ?: return invalid(ImportError.UnknownVersion)
            when {
                version > FORMAT_VERSION -> return invalid(ImportError.NewerVersion(version))
                version < 1 -> return invalid(ImportError.UnknownVersion)
            }
            var upgraded = root
            for (from in version until FORMAT_VERSION) {
                upgraded = upgrades.getValue(from)(upgraded)
                check(upgraded["formatVersion"]?.jsonPrimitive?.intOrNull == from + 1)
            }
            json.decodeFromJsonElement(ExportDocument.serializer(), upgraded) to version
        } catch (e: SerializationException) {
            return invalid(
                ImportError.Malformed(
                    e.message
                        .orEmpty()
                        .lineSequence()
                        .first(),
                ),
            )
        } catch (e: IllegalArgumentException) {
            return invalid(
                ImportError.Malformed(
                    e.message
                        .orEmpty()
                        .lineSequence()
                        .first(),
                ),
            )
        }
    val (decoded, version) = document
    validate(decoded)?.let { return invalid(it) }
    val preview =
        ImportPreview(version, decoded.appVersion, decoded.exportedAt, decoded.toAllData(today), decoded.trackFiles())
    if (files != null) checkFiles(preview, files)?.let { return invalid(it) }
    return ParsedExport.Valid(preview)
}

private fun invalid(error: ImportError) = ParsedExport.Invalid(error)

/** Dates and instants outside this range are refused, so date arithmetic and epoch conversions cannot overflow. */
val EarliestDate: LocalDate = LocalDate.of(1900, 1, 1)
val LatestDate: LocalDate = LocalDate.of(2200, 12, 31)

private val EarliestInstant: Instant = EarliestDate.atStartOfDay(ZoneOffset.UTC).toInstant()
private val LatestInstant: Instant = LatestDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()

private fun LocalDate?.inRange() = this == null || this in EarliestDate..LatestDate

private fun Instant?.inRange() = this == null || (this >= EarliestInstant && this < LatestInstant)

private fun Number?.notNegative() = this == null || toLong() >= 0

/** The largest amount the money inputs take (999,999,999.99 EUR), so imported amounts stay editable. */
const val MAX_CENTS = 99_999_999_999L

/** The most litres the litres input takes (99,999.999 l). */
const val MAX_MILLILITRES = 99_999_999

private fun Long?.isAmount() = this == null || this in 0..MAX_CENTS

private fun VehicleDto.valuesFit() =
    name.isNotBlank() && purchaseDate.inRange() && archivedAt.inRange() && saleDate.inRange() &&
        startOdometerKm.notNegative() && purchasePriceCents.isAmount() && salePriceCents.isAmount() &&
        (photoFile == null || FileKind.ofName(photoFile) == FileKind.Jpeg) && tyreFront.isTyreSize() &&
        tyreRear.isTyreSize() && trackingStartDate.inRange() && trackingStartKm.notNegative()

/** The longest tyre size the vehicle form takes. */
const val MAX_TYRE_SIZE_LENGTH = 32

private fun String?.isTyreSize() = this == null || (isNotBlank() && length <= MAX_TYRE_SIZE_LENGTH)

private fun OdometerReadingDto.valuesFit() = date.inRange() && km.notNegative()

private fun ServiceTaskDto.valuesFit() =
    name.isNotBlank() && intervalKm.notNegative() && intervalMonths.notNegative() && warnKm.notNegative() &&
        warnDays.notNegative()

private fun ServiceEntryDto.valuesFit() = costCents.isAmount()

private fun FuelEntryDto.valuesFit() = millilitres in 1..MAX_MILLILITRES && totalPriceCents.isAmount()

private fun ExpenseDto.valuesFit() = date.inRange() && amountCents.isAmount()

private fun Double?.fitsSpeed() = this == null || (isFinite() && this >= 0)

private fun RideDto.valuesFit(): Boolean {
    val common = date.inRange() && distanceMetres >= 0
    return if (manual) {
        common && !automatic && startedAt == null && endedAt == null && durationSeconds == null &&
            movingSeconds == null && averageSpeedMps == null && maxSpeedMps == null && elevationGainMetres == null &&
            trackFile == null &&
            readingId == null
    } else {
        common && startedAt != null && endedAt != null && startedAt.inRange() && endedAt.inRange() &&
            startedAt <= endedAt && durationSeconds != null && durationSeconds >= 0 && movingSeconds != null &&
            movingSeconds in 0..durationSeconds && averageSpeedMps.fitsSpeed() && maxSpeedMps.fitsSpeed() &&
            elevationGainMetres.notNegative() && trackFile != null && isValidTrackFileName(trackFile)
    }
}

/** The largest accuracy a parked spot may carry; anything worse is no position worth keeping. */
const val MAX_SPOT_ACCURACY_METRES = 10_000.0

private fun ParkedSpotDto.valuesFit() =
    latitude.isFinite() && latitude in -90.0..90.0 && longitude.isFinite() && longitude in -180.0..180.0 &&
        (accuracyMetres == null || (accuracyMetres.isFinite() && accuracyMetres in 0.0..MAX_SPOT_ACCURACY_METRES)) &&
        parkedAt.inRange()

/** A Bluetooth hardware address as Android reports it: six hex pairs, upper case, colons between. */
private val BluetoothAddress = Regex("[0-9A-F]{2}(:[0-9A-F]{2}){5}")

/** The longest Bluetooth device name (248 bytes in the specification). */
const val MAX_DEVICE_NAME_LENGTH = 248

private fun RideTriggerDto.valuesFit() =
    BluetoothAddress.matches(address) && name.isNotBlank() && name.length <= MAX_DEVICE_NAME_LENGTH

private fun AttachmentDto.valuesFit() =
    listOfNotNull(serviceEntryId, fuelEntryId, expenseId).size == 1 && createdAt.inRange() &&
        FileKind.ofName(file)?.let { it.mimeType == mimeType } == true

/** The first bad value, broken id or link of [document], or null when every record fits. */
fun validate(document: ExportDocument): ImportError? {
    badId(Section.Vehicle, document.vehicles.map { it.id })?.let { return it }
    badId(Section.OdometerReading, document.odometerReadings.map { it.id })?.let { return it }
    badId(Section.ServiceTask, document.serviceTasks.map { it.id })?.let { return it }
    badId(Section.ServiceEntry, document.serviceEntries.map { it.id })?.let { return it }
    badId(Section.FuelEntry, document.fuelEntries.map { it.id })?.let { return it }
    badId(Section.Expense, document.expenses.map { it.id })?.let { return it }
    badId(Section.Attachment, document.attachments.map { it.id })?.let { return it }
    badId(Section.Ride, document.rides.map { it.id })?.let { return it }
    // One spot per vehicle, named by the vehicle's id
    badId(Section.ParkedSpot, document.parkedSpots.map { it.vehicleId })?.let { return it }
    badId(Section.RideTrigger, document.rideTriggers.map { it.id })?.let { return it }

    document.vehicles.firstOrNull { !it.valuesFit() }?.let { return ImportError.BadValue(Section.Vehicle, it.id) }
    document.odometerReadings.firstOrNull { !it.valuesFit() }?.let {
        return ImportError.BadValue(Section.OdometerReading, it.id)
    }
    document.serviceTasks.firstOrNull { !it.valuesFit() }?.let {
        return ImportError.BadValue(Section.ServiceTask, it.id)
    }
    document.serviceEntries.firstOrNull { !it.valuesFit() }?.let {
        return ImportError.BadValue(Section.ServiceEntry, it.id)
    }
    document.fuelEntries.firstOrNull { !it.valuesFit() }?.let { return ImportError.BadValue(Section.FuelEntry, it.id) }
    document.expenses.firstOrNull { !it.valuesFit() }?.let { return ImportError.BadValue(Section.Expense, it.id) }
    document.attachments.firstOrNull { !it.valuesFit() }?.let {
        return ImportError.BadValue(Section.Attachment, it.id)
    }
    document.rides.firstOrNull { !it.valuesFit() }?.let { return ImportError.BadValue(Section.Ride, it.id) }
    document.parkedSpots.firstOrNull { !it.valuesFit() }?.let {
        return ImportError.BadValue(Section.ParkedSpot, it.vehicleId)
    }
    document.rideTriggers.firstOrNull { !it.valuesFit() }?.let {
        return ImportError.BadValue(Section.RideTrigger, it.id)
    }

    val vehicleIds = document.vehicles.mapTo(HashSet()) { it.id }
    val readings = document.odometerReadings.associateBy { it.id }
    val tasks = document.serviceTasks.associateBy { it.id }

    fun missingVehicle(
        section: Section,
        id: Long,
        vehicleId: Long,
    ) = if (vehicleId in vehicleIds) null else ImportError.MissingReference(section, id, Section.Vehicle, vehicleId)

    document.odometerReadings.forEach { reading ->
        missingVehicle(Section.OdometerReading, reading.id, reading.vehicleId)?.let { return it }
    }
    document.serviceTasks.forEach { task ->
        missingVehicle(Section.ServiceTask, task.id, task.vehicleId)?.let { return it }
    }
    val usedReadings = HashSet<Long>()
    document.serviceEntries.forEach { entry ->
        missingVehicle(Section.ServiceEntry, entry.id, entry.vehicleId)?.let { return it }
        val reading =
            readings[entry.readingId]
                ?: return ImportError.MissingReference(
                    Section.ServiceEntry,
                    entry.id,
                    Section.OdometerReading,
                    entry.readingId,
                )
        val fits =
            reading.vehicleId == entry.vehicleId &&
                reading.source == OdometerSourceDto.Service &&
                usedReadings.add(reading.id) &&
                entry.taskIds.size == entry.taskIds.toSet().size
        if (!fits) return ImportError.Inconsistent(Section.ServiceEntry, entry.id)
        entry.taskIds.forEach { taskId ->
            val task =
                tasks[taskId]
                    ?: return ImportError.MissingReference(Section.ServiceEntry, entry.id, Section.ServiceTask, taskId)
            if (task.vehicleId != entry.vehicleId) return ImportError.Inconsistent(Section.ServiceEntry, entry.id)
        }
    }
    document.fuelEntries.forEach { entry ->
        missingVehicle(Section.FuelEntry, entry.id, entry.vehicleId)?.let { return it }
        val reading =
            readings[entry.readingId]
                ?: return ImportError.MissingReference(
                    Section.FuelEntry,
                    entry.id,
                    Section.OdometerReading,
                    entry.readingId,
                )
        val fits =
            reading.vehicleId == entry.vehicleId &&
                reading.source == OdometerSourceDto.Fuel &&
                usedReadings.add(reading.id)
        if (!fits) return ImportError.Inconsistent(Section.FuelEntry, entry.id)
    }
    document.expenses.forEach { expense ->
        missingVehicle(Section.Expense, expense.id, expense.vehicleId)?.let { return it }
    }
    val usedTracks = HashSet<String>()
    document.rides.forEach { ride ->
        missingVehicle(Section.Ride, ride.id, ride.vehicleId)?.let { return it }
        if (ride.readingId != null) {
            val reading =
                readings[ride.readingId]
                    ?: return ImportError.MissingReference(
                        Section.Ride,
                        ride.id,
                        Section.OdometerReading,
                        ride.readingId,
                    )
            val fits =
                reading.vehicleId == ride.vehicleId &&
                    reading.source == OdometerSourceDto.Ride &&
                    usedReadings.add(reading.id)
            if (!fits) return ImportError.Inconsistent(Section.Ride, ride.id)
        }
        if (ride.trackFile != null && !usedTracks.add(ride.trackFile)) {
            return ImportError.Inconsistent(Section.Ride, ride.id)
        }
    }
    val rides = document.rides.associateBy { it.id }
    document.parkedSpots.forEach { spot ->
        missingVehicle(Section.ParkedSpot, spot.vehicleId, spot.vehicleId)?.let { return it }
        if (spot.rideId != null) {
            val ride =
                rides[spot.rideId]
                    ?: return ImportError.MissingReference(
                        Section.ParkedSpot,
                        spot.vehicleId,
                        Section.Ride,
                        spot.rideId,
                    )
            // Only a recorded ride of the spot's own vehicle saves its spot
            if (ride.vehicleId != spot.vehicleId || ride.manual) {
                return ImportError.Inconsistent(Section.ParkedSpot, spot.vehicleId)
            }
        }
    }
    val addresses = HashSet<String>()
    document.rideTriggers.forEach { trigger ->
        trigger.vehicleId?.let { missingVehicle(Section.RideTrigger, trigger.id, it) }?.let { return it }
        if (!addresses.add(trigger.address)) return ImportError.Inconsistent(Section.RideTrigger, trigger.id)
    }
    val serviceEntryIds = document.serviceEntries.mapTo(HashSet()) { it.id }
    val fuelEntryIds = document.fuelEntries.mapTo(HashSet()) { it.id }
    val expenseIds = document.expenses.mapTo(HashSet()) { it.id }
    // Every file belongs to one record: vehicle photos first, then attachments
    val usedFiles = HashSet<String>()
    document.vehicles.forEach { vehicle ->
        if (vehicle.photoFile != null && !usedFiles.add(vehicle.photoFile)) {
            return ImportError.Inconsistent(Section.Vehicle, vehicle.id)
        }
    }
    document.attachments.forEach { attachment ->
        val (target, targetId, present) =
            when {
                attachment.serviceEntryId != null -> {
                    Triple(
                        Section.ServiceEntry,
                        attachment.serviceEntryId,
                        attachment.serviceEntryId in serviceEntryIds,
                    )
                }

                attachment.fuelEntryId != null -> {
                    Triple(Section.FuelEntry, attachment.fuelEntryId, attachment.fuelEntryId in fuelEntryIds)
                }

                else -> {
                    val expenseId = checkNotNull(attachment.expenseId)
                    Triple(Section.Expense, expenseId, expenseId in expenseIds)
                }
            }
        if (!present) return ImportError.MissingReference(Section.Attachment, attachment.id, target, targetId)
        if (!usedFiles.add(attachment.file)) return ImportError.Inconsistent(Section.Attachment, attachment.id)
    }
    return null
}

/**
 * The first file [preview] names that [files] (the zip's attachments/ and tracks/ with the kind each one's first
 * bytes show) lacks or that is not of the named kind; null when all are there. A track file only has to be there;
 * its content is read later. Files no record names are ignored.
 */
fun checkFiles(
    preview: ImportPreview,
    files: Map<String, FileKind?>,
): ImportError? {
    val data = preview.data
    val named =
        data.vehicles.mapNotNull { vehicle -> vehicle.photoFile?.let { Triple(Section.Vehicle, vehicle.id, it) } } +
            data.attachments.map { Triple(Section.Attachment, it.id, it.file) }
    named.forEach { (section, id, file) ->
        if (file !in files) return ImportError.MissingFile(section, id, file)
        if (files[file] != FileKind.ofName(file)) return ImportError.BadFile(file)
    }
    preview.trackFiles.forEach { (rideId, file) ->
        if (file !in files) return ImportError.MissingFile(Section.Ride, rideId, file)
    }
    return null
}

private fun badId(
    section: Section,
    ids: List<Long>,
): ImportError? {
    val seen = HashSet<Long>()
    // Ids are kept as they are, so 0 (Room's "new row") and negatives are refused
    ids.forEach { id -> if (id <= 0 || !seen.add(id)) return ImportError.BadId(section, id) }
    return null
}
