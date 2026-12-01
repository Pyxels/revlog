package de.revlog.app.export

import de.revlog.app.data.AllData
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** A kind of record in the export, named in import errors. */
enum class Section { Vehicle, OdometerReading, ServiceTask, ServiceEntry, FuelEntry, Expense }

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
}

/** A fully read and checked export, ready to replace the database. */
data class ImportPreview(
    val formatVersion: Int,
    val appVersion: String,
    val exportedAt: Instant,
    val data: AllData,
)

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
    )

/** The data.json of an export. */
fun encodeExport(document: ExportDocument): String = json.encodeToString(ExportDocument.serializer(), document)

/** Reads, upgrades and validates a data.json without touching anything; the result is all or nothing. */
fun parseExport(text: String): ParsedExport {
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
    return ParsedExport.Valid(ImportPreview(version, decoded.appVersion, decoded.exportedAt, decoded.toAllData()))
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
        startOdometerKm.notNegative() && purchasePriceCents.isAmount() && salePriceCents.isAmount()

private fun OdometerReadingDto.valuesFit() = date.inRange() && km.notNegative()

private fun ServiceTaskDto.valuesFit() =
    name.isNotBlank() && intervalKm.notNegative() && intervalMonths.notNegative() && warnKm.notNegative() &&
        warnDays.notNegative()

private fun ServiceEntryDto.valuesFit() = costCents.isAmount()

private fun FuelEntryDto.valuesFit() = millilitres in 1..MAX_MILLILITRES && totalPriceCents.isAmount()

private fun ExpenseDto.valuesFit() = date.inRange() && amountCents.isAmount()

/** The first bad value, broken id or link of [document], or null when every record fits. */
fun validate(document: ExportDocument): ImportError? {
    badId(Section.Vehicle, document.vehicles.map { it.id })?.let { return it }
    badId(Section.OdometerReading, document.odometerReadings.map { it.id })?.let { return it }
    badId(Section.ServiceTask, document.serviceTasks.map { it.id })?.let { return it }
    badId(Section.ServiceEntry, document.serviceEntries.map { it.id })?.let { return it }
    badId(Section.FuelEntry, document.fuelEntries.map { it.id })?.let { return it }
    badId(Section.Expense, document.expenses.map { it.id })?.let { return it }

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
