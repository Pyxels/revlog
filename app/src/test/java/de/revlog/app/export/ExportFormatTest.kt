package de.revlog.app.export

import de.revlog.app.attachment.FileKind
import de.revlog.app.costs.ExpenseCategory
import de.revlog.app.data.AllData
import de.revlog.app.data.Attachment
import de.revlog.app.data.Expense
import de.revlog.app.data.FuelEntry
import de.revlog.app.data.MAX_DEVICE_NAME_LENGTH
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
import de.revlog.app.data.fileNames
import de.revlog.app.format.parseCents
import de.revlog.app.format.parseMillilitres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ExportFormatTest {
    /** The data of the format 1 golden file: no fill-ups yet. */
    private val sampleV1 =
        AllData(
            vehicles =
                listOf(
                    Vehicle(
                        id = 1,
                        name = "Tracer",
                        type = VehicleType.Motorcycle,
                        make = "Yamaha",
                        model = "Tracer 9 GT",
                        year = 2022,
                        plate = "B-RL 900",
                        vin = "JYARN531000012345",
                        purchaseDate = LocalDate.parse("2022-04-09"),
                        startOdometerKm = 1200,
                        // No tracking start before format 6: the first record and the starting odometer
                        trackingStartDate = LocalDate.parse("2026-06-01"),
                        trackingStartKm = 1200,
                    ),
                    Vehicle(
                        id = 2,
                        name = "Golf",
                        type = VehicleType.Car,
                        startOdometerKm = 85_000,
                        archivedAt = Instant.parse("2026-03-12T17:45:10.250Z"),
                        saleDate = LocalDate.parse("2026-03-12"),
                        salePriceCents = 450_050,
                        trackingStartDate = LocalDate.parse("2026-01-20"),
                        trackingStartKm = 85_000,
                    ),
                ),
            odometerReadings =
                listOf(
                    OdometerReading(1, 1, LocalDate.parse("2026-06-01"), 18_250, OdometerSource.Manual),
                    OdometerReading(2, 1, LocalDate.parse("2026-06-14"), 18_900, OdometerSource.Service),
                    OdometerReading(3, 2, LocalDate.parse("2026-01-20"), 131_400, OdometerSource.Service),
                ),
            serviceTasks =
                listOf(
                    ServiceTask(1, 1, "Oil and filter", intervalKm = 10_000, intervalMonths = 12),
                    ServiceTask(
                        2,
                        1,
                        "Chain lube",
                        intervalKm = 500,
                        warnKm = 0,
                        warnDays = 14,
                        notes = "Motul chain paste",
                    ),
                    ServiceTask(3, 2, "Inspection", intervalKm = 30_000, intervalMonths = 24),
                ),
            serviceEntries =
                listOf(
                    ServiceEntry(1, 1, readingId = 2, costCents = 8990, diy = true, notes = "Oil 10W-40, Hiflo filter"),
                    ServiceEntry(2, 2, readingId = 3, diy = false, workshop = "Autohaus Nord"),
                ),
            serviceEntryTasks = listOf(ServiceEntryTask(1, 1), ServiceEntryTask(1, 2)),
            fuelEntries = emptyList(),
            expenses = emptyList(),
        )

    /** The data of the format 2 golden file: fill-ups, no expenses and no purchase price yet. */
    private val sampleV2 =
        sampleV1.copy(
            odometerReadings =
                sampleV1.odometerReadings +
                    listOf(
                        OdometerReading(4, 1, LocalDate.parse("2026-07-02"), 19_210, OdometerSource.Fuel),
                        OdometerReading(5, 1, LocalDate.parse("2026-07-19"), 19_480, OdometerSource.Fuel),
                    ),
            fuelEntries =
                listOf(
                    FuelEntry(
                        id = 1,
                        vehicleId = 1,
                        readingId = 4,
                        millilitres = 14_200,
                        totalPriceCents = 2485,
                        fullTank = true,
                        missedPrevious = false,
                        station = "Aral Hauptstraße",
                    ),
                    FuelEntry(
                        id = 2,
                        vehicleId = 1,
                        readingId = 5,
                        millilitres = 12_634,
                        totalPriceCents = 2205,
                        fullTank = false,
                        missedPrevious = true,
                        notes = "Half tank before the pass",
                    ),
                ),
        )

    /** The data of the format 3 golden file: expenses, no attachments and no vehicle photo yet. */
    private val sampleV3 =
        sampleV2.copy(
            // The expenses come before the first readings, so they move the default tracking start
            vehicles =
                sampleV2.vehicles.map {
                    if (it.id == 1L) {
                        it.copy(purchasePriceCents = 1_049_900, trackingStartDate = LocalDate.parse("2026-03-01"))
                    } else {
                        it.copy(trackingStartDate = LocalDate.parse("2026-01-10"))
                    }
                },
            expenses =
                listOf(
                    Expense(
                        id = 1,
                        vehicleId = 1,
                        date = LocalDate.parse("2026-03-01"),
                        category = ExpenseCategory.Insurance,
                        amountCents = 18_640,
                        notes = "Yearly, paid in March",
                    ),
                    Expense(2, 1, LocalDate.parse("2026-11-02"), ExpenseCategory.Other, 3990),
                    Expense(3, 2, LocalDate.parse("2026-01-10"), ExpenseCategory.Tax, 4600),
                ),
        )

    /** The data of the format 4 golden file: attachments and vehicle photos, no rides yet. */
    private val sampleV4 =
        sampleV3.copy(
            vehicles =
                sampleV3.vehicles.map {
                    if (it.id == 1L) it.copy(photoFile = "3f0c5a9e-2b7d-4c1a-9e8f-6d5b4a3c2e10.jpg") else it
                },
            attachments =
                listOf(
                    Attachment(
                        id = 1,
                        serviceEntryId = 1,
                        file = "8a41d2c7-5e3b-4f60-b9d1-0c7e2f4a6b58.pdf",
                        mimeType = "application/pdf",
                        createdAt = Instant.parse("2026-06-14T16:02:11Z"),
                    ),
                    Attachment(
                        id = 2,
                        fuelEntryId = 2,
                        file = "b7e9f310-4c2a-4d8e-a6f5-91d3c0b2e7a4.jpg",
                        mimeType = "image/jpeg",
                        createdAt = Instant.parse("2026-07-19T08:15:42.500Z"),
                    ),
                    Attachment(
                        id = 3,
                        expenseId = 1,
                        file = "e2c4a6b8-1d3f-4e5a-8b7c-9d0e1f2a3b4c.jpg",
                        mimeType = "image/jpeg",
                        createdAt = Instant.parse("2026-03-01T12:00:00Z"),
                    ),
                ),
        )

    /** The data of the format 5 golden file: rides, no tyre sizes and no tracking start yet. */
    private val sampleV5 =
        sampleV4.copy(
            odometerReadings =
                sampleV4.odometerReadings +
                    OdometerReading(6, 1, LocalDate.parse("2026-11-21"), 21_830, OdometerSource.Ride),
            rides =
                listOf(
                    Ride(
                        id = 1,
                        vehicleId = 1,
                        date = LocalDate.parse("2026-11-21"),
                        manual = false,
                        distanceMetres = 212_400,
                        startedAt = Instant.parse("2026-11-21T09:12:00Z"),
                        endedAt = Instant.parse("2026-11-21T14:04:30Z"),
                        durationSeconds = 17_550,
                        movingSeconds = 13_680,
                        averageSpeedMps = 15.5,
                        maxSpeedMps = 35.25,
                        elevationGainMetres = 2340,
                        title = "Harz loop",
                        notes = "First frost past Torfhaus.",
                        readingId = 6,
                    ),
                    Ride(
                        id = 2,
                        vehicleId = 2,
                        date = LocalDate.parse("2026-02-01"),
                        manual = true,
                        distanceMetres = 48_000,
                        notes = "Commute week",
                    ),
                ),
        )

    /** The data of the format 6 golden file: no parked spots yet. */
    private val sampleV6 =
        sampleV5.copy(
            vehicles =
                sampleV5.vehicles.map {
                    if (it.id == 1L) {
                        it.copy(
                            tyreFront = "120/70 ZR17",
                            tyreRear = "180/55 ZR17",
                            trackingStartDate = LocalDate.parse("2026-06-14"),
                            trackingStartKm = 18_900,
                        )
                    } else {
                        it.copy(
                            tyreFront = "205/55 R16",
                            tyreRear = "205/55 R16",
                            trackingStartDate = LocalDate.parse("2025-12-01"),
                        )
                    }
                },
        )

    /** The data of the format 7 golden file: no automatic rides, spot rides or ride triggers yet. */
    private val sampleV7 =
        sampleV6.copy(
            parkedSpots =
                listOf(
                    ParkedSpot(
                        vehicleId = 1,
                        lat = 51.8003512,
                        lon = 10.6157448,
                        accuracyMetres = 6.5,
                        parkedAt = Instant.parse("2026-11-30T17:12:45Z"),
                    ),
                ),
        )

    private val sample =
        sampleV7.copy(
            rides = sampleV7.rides.map { if (it.id == 1L) it.copy(automatic = true) else it },
            parkedSpots = sampleV7.parkedSpots.map { it.copy(rideId = 1) },
            rideTriggers =
                listOf(
                    RideTrigger(id = 1, address = "00:1A:7D:DA:71:13", name = "Helmet intercom", vehicleId = 1),
                    RideTrigger(id = 2, address = "F4:5C:89:0B:2E:61", name = "Car head unit"),
                ),
        )

    /**
     * The files under attachments/ and tracks/ of the sample's zip, with the kind their first bytes show (none for
     * a track).
     */
    private val sampleFiles: Map<String, FileKind?> =
        sample.fileNames().associateWith { FileKind.ofName(it) } + ("1.csv" to null)

    private val exportedAt = Instant.parse("2026-12-01T09:30:00Z")

    private fun golden(version: Int = FORMAT_VERSION): String =
        checkNotNull(javaClass.getResource("/export/format-v$version.json")).readText()

    private fun parseValid(
        text: String,
        files: Map<String, FileKind?> = sampleFiles,
    ): ImportPreview {
        val parsed = parseExport(text, files)
        assertTrue("expected a valid export, got $parsed", parsed is ParsedExport.Valid)
        return (parsed as ParsedExport.Valid).preview
    }

    private fun errorOf(
        text: String,
        files: Map<String, FileKind?> = sampleFiles,
    ): ImportError {
        val parsed = parseExport(text, files)
        assertTrue("expected an invalid export, got $parsed", parsed is ParsedExport.Invalid)
        return (parsed as ParsedExport.Invalid).error
    }

    /** The golden file with [find] replaced once by [replace]. */
    private fun goldenWith(
        find: String,
        replace: String,
    ): String {
        val text = golden()
        assertTrue("golden file lacks: $find", find in text)
        return text.replaceFirst(find, replace)
    }

    @Test
    fun `entities survive the round trip through JSON`() {
        val text = encodeExport(sample.toDocument("0.1.0", exportedAt))
        val preview = parseValid(text)
        assertEquals(sample, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
        assertEquals("0.1.0", preview.appVersion)
    }

    @Test
    fun `export is ordered by id whatever order the database returns`() {
        val shuffled =
            sample.copy(
                vehicles = sample.vehicles.reversed(),
                odometerReadings = sample.odometerReadings.reversed(),
                serviceTasks = sample.serviceTasks.reversed(),
                serviceEntries = sample.serviceEntries.reversed(),
                serviceEntryTasks = sample.serviceEntryTasks.reversed(),
                fuelEntries = sample.fuelEntries.reversed(),
                expenses = sample.expenses.reversed(),
                attachments = sample.attachments.reversed(),
                rides = sample.rides.reversed(),
                parkedSpots = sample.parkedSpots.reversed(),
                rideTriggers = sample.rideTriggers.reversed(),
            )
        assertEquals(
            encodeExport(sample.toDocument("0.1.0", exportedAt)),
            encodeExport(shuffled.toDocument("0.1.0", exportedAt)),
        )
    }

    @Test
    fun `format 1 golden file keeps importing`() {
        val preview = parseValid(golden(1))
        assertEquals(1, preview.formatVersion)
        assertEquals(sampleV1, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
    }

    @Test
    fun `format 2 golden file keeps importing`() {
        val preview = parseValid(golden(2))
        assertEquals(2, preview.formatVersion)
        assertEquals(sampleV2, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
    }

    @Test
    fun `format 3 golden file keeps importing`() {
        val preview = parseValid(golden(3), files = emptyMap())
        assertEquals(3, preview.formatVersion)
        assertEquals(sampleV3, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
    }

    @Test
    fun `format 4 golden file keeps importing`() {
        val preview = parseValid(golden(4))
        assertEquals(4, preview.formatVersion)
        assertEquals(sampleV4, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
    }

    @Test
    fun `format 5 golden file keeps importing`() {
        val preview = parseValid(golden(5))
        assertEquals(5, preview.formatVersion)
        assertEquals(sampleV5, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
    }

    @Test
    fun `format 6 golden file keeps importing`() {
        val preview = parseValid(golden(6))
        assertEquals(6, preview.formatVersion)
        assertEquals(sampleV6, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
    }

    @Test
    fun `format 7 golden file keeps importing`() {
        val preview = parseValid(golden(7))
        assertEquals(7, preview.formatVersion)
        assertEquals(sampleV7, preview.data)
        assertEquals(exportedAt, preview.exportedAt)
    }

    @Test
    fun `the current format writes the golden file`() {
        // Fails when the written format changes; then bump FORMAT_VERSION and keep the old golden file importing
        val written = encodeExport(sample.toDocument("0.1.0", exportedAt))
        assertEquals(normalize(golden()), normalize(written))
    }

    private fun normalize(text: String) = text.filterNot(Char::isWhitespace)

    @Test
    fun `a newer format version is refused`() {
        assertEquals(
            ImportError.NewerVersion(FORMAT_VERSION + 1),
            errorOf(goldenWith("\"formatVersion\": 8", "\"formatVersion\": ${FORMAT_VERSION + 1}")),
        )
    }

    @Test
    fun `a missing or impossible format version is refused`() {
        assertEquals(ImportError.UnknownVersion, errorOf(goldenWith("\"formatVersion\": 8,", "")))
        assertEquals(ImportError.UnknownVersion, errorOf(goldenWith("\"formatVersion\": 8", "\"formatVersion\": 0")))
        assertEquals(
            ImportError.UnknownVersion,
            errorOf(goldenWith("\"formatVersion\": 8", "\"formatVersion\": \"7\"")),
        )
    }

    @Test
    fun `broken JSON, missing fields and bad values are malformed`() {
        assertTrue(errorOf("{\"formatVersion\": 1, \"vehicles\": [") is ImportError.Malformed)
        assertTrue(errorOf(goldenWith("\"name\": \"Tracer\",", "")) is ImportError.Malformed)
        assertTrue(errorOf(goldenWith("\"2026-06-01\"", "\"2026-13-01\"")) is ImportError.Malformed)
        assertTrue(errorOf(goldenWith("\"motorcycle\"", "\"tractor\"")) is ImportError.Malformed)
        assertEquals(ImportError.NotAnExport, errorOf("[]"))
    }

    @Test
    fun `a reading of a missing vehicle is refused`() {
        assertEquals(
            ImportError.MissingReference(Section.OdometerReading, 3, Section.Vehicle, 9),
            errorOf(goldenWith("\"vehicleId\": 2,\n            \"date\"", "\"vehicleId\": 9,\n            \"date\"")),
        )
    }

    @Test
    fun `an entry with a missing reading or task is refused`() {
        assertEquals(
            ImportError.MissingReference(Section.ServiceEntry, 1, Section.OdometerReading, 7),
            errorOf(goldenWith("\"readingId\": 2", "\"readingId\": 7")),
        )
        assertEquals(
            ImportError.MissingReference(Section.ServiceEntry, 1, Section.ServiceTask, 5),
            errorOf(goldenWith("[1, 2]", "[1, 5]")),
        )
    }

    @Test
    fun `links that do not belong together are refused`() {
        // Reading of the other vehicle
        assertEquals(
            ImportError.Inconsistent(Section.ServiceEntry, 1),
            errorOf(goldenWith("\"readingId\": 2", "\"readingId\": 3")),
        )
        // A manual reading
        assertEquals(
            ImportError.Inconsistent(Section.ServiceEntry, 1),
            errorOf(goldenWith("\"readingId\": 2", "\"readingId\": 1")),
        )
        // Task of the other vehicle, and a task listed twice
        assertEquals(ImportError.Inconsistent(Section.ServiceEntry, 1), errorOf(goldenWith("[1, 2]", "[1, 3]")))
        assertEquals(ImportError.Inconsistent(Section.ServiceEntry, 1), errorOf(goldenWith("[1, 2]", "[1, 1]")))
    }

    @Test
    fun `duplicate and non-positive ids are refused`() {
        assertEquals(
            ImportError.BadId(Section.Vehicle, 1),
            errorOf(
                goldenWith("\"id\": 2,\n            \"name\": \"Golf\"", "\"id\": 1,\n            \"name\": \"Golf\""),
            ),
        )
        assertEquals(
            ImportError.BadId(Section.Vehicle, 0),
            errorOf(
                goldenWith(
                    "\"id\": 1,\n            \"name\": \"Tracer\"",
                    "\"id\": 0,\n            \"name\": \"Tracer\"",
                ),
            ),
        )
    }

    private fun errorOf(
        data: AllData,
        files: Map<String, FileKind?> = sampleFiles,
    ): ImportError = errorOf(encodeExport(data.toDocument("0.1.0", exportedAt)), files)

    @Test
    fun `an unknown field is refused`() {
        assertTrue(errorOf(goldenWith("\"km\": 18250,", "\"km\": 18250, \"miles\": 11340,")) is ImportError.Malformed)
    }

    @Test
    fun `a reading used by two entries is refused`() {
        val shared =
            sample.copy(
                serviceEntries = sample.serviceEntries + ServiceEntry(3, 1, readingId = 2, diy = true),
            )
        assertEquals(ImportError.Inconsistent(Section.ServiceEntry, 3), errorOf(shared))
    }

    @Test
    fun `dates and instants outside 1900 to 2200 are refused`() {
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"2022-04-09\"", "\"+999999999-06-01\"")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 2),
            errorOf(goldenWith("\"2026-03-12T17:45:10.250Z\"", "\"+100000-01-01T00:00:00Z\"")),
        )
        assertEquals(
            ImportError.BadValue(Section.OdometerReading, 1),
            errorOf(goldenWith("\"2026-06-01\"", "\"1899-12-31\"")),
        )
        val edges =
            sample.copy(
                odometerReadings =
                    sample.odometerReadings.mapIndexed { i, reading ->
                        reading.copy(date = if (i == 0) LocalDate.of(1900, 1, 1) else LocalDate.of(2200, 12, 31))
                    },
            )
        assertEquals(edges, parseValid(encodeExport(edges.toDocument("0.1.0", exportedAt))).data)
    }

    @Test
    fun `negative numbers and blank names are refused`() {
        assertEquals(
            ImportError.BadValue(Section.OdometerReading, 1),
            errorOf(goldenWith("\"km\": 18250", "\"km\": -1")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"startOdometerKm\": 1200", "\"startOdometerKm\": -5")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 2),
            errorOf(goldenWith("\"salePriceCents\": 450050", "\"salePriceCents\": -450050")),
        )
        assertEquals(
            ImportError.BadValue(Section.ServiceEntry, 1),
            errorOf(goldenWith("\"costCents\": 8990", "\"costCents\": -8990")),
        )
        assertEquals(
            ImportError.BadValue(Section.ServiceTask, 2),
            errorOf(goldenWith("\"warnDays\": 14", "\"warnDays\": -14")),
        )
        assertEquals(
            ImportError.BadValue(Section.ServiceTask, 1),
            errorOf(goldenWith("\"intervalKm\": 10000", "\"intervalKm\": -10000")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"name\": \"Tracer\"", "\"name\": \"  \"")),
        )
        assertEquals(
            ImportError.BadValue(Section.ServiceTask, 3),
            errorOf(goldenWith("\"name\": \"Inspection\"", "\"name\": \"\"")),
        )
    }

    @Test
    fun `an empty export is valid`() {
        val empty = AllData(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals(empty, parseValid(encodeExport(empty.toDocument("0.1.0", exportedAt))).data)
    }

    @Test
    fun `a format 1 file without fill-ups gains an empty fuel section`() {
        val preview = parseValid(golden(1))
        assertEquals(emptyList<FuelEntry>(), preview.data.fuelEntries)
        // A format 1 file cannot carry fill-ups: the section is unknown there
        val withFuel = golden(1).replaceFirst("\"serviceEntries\":", "\"fuelEntries\": [], \"serviceEntries\":")
        assertTrue(errorOf(withFuel) is ImportError.Malformed)
    }

    @Test
    fun `a fill-up with a missing or unfitting reading is refused`() {
        assertEquals(
            ImportError.MissingReference(Section.FuelEntry, 1, Section.OdometerReading, 9),
            errorOf(goldenWith("\"readingId\": 4", "\"readingId\": 9")),
        )
        // A service reading
        assertEquals(
            ImportError.Inconsistent(Section.FuelEntry, 1),
            errorOf(goldenWith("\"readingId\": 4", "\"readingId\": 2")),
        )
        // A reading of the other vehicle
        val otherVehicle =
            sample.copy(
                odometerReadings =
                    sample.odometerReadings.map { if (it.id == 4L) it.copy(vehicleId = 2) else it },
            )
        assertEquals(ImportError.Inconsistent(Section.FuelEntry, 1), errorOf(otherVehicle))
        // A reading shared with another fill-up
        assertEquals(
            ImportError.Inconsistent(Section.FuelEntry, 2),
            errorOf(goldenWith("\"readingId\": 5", "\"readingId\": 4")),
        )
    }

    @Test
    fun `a fill-up without litres or with a negative price is refused`() {
        assertEquals(
            ImportError.BadValue(Section.FuelEntry, 1),
            errorOf(goldenWith("\"millilitres\": 14200", "\"millilitres\": 0")),
        )
        assertEquals(
            ImportError.BadValue(Section.FuelEntry, 2),
            errorOf(goldenWith("\"totalPriceCents\": 2205", "\"totalPriceCents\": -2205")),
        )
        assertEquals(
            ImportError.MissingReference(Section.FuelEntry, 1, Section.Vehicle, 7),
            errorOf(
                goldenWith(
                    "\"vehicleId\": 1,\n            \"readingId\": 4",
                    "\"vehicleId\": 7,\n            \"readingId\": 4",
                ),
            ),
        )
    }

    @Test
    fun `amounts and litres above what the form takes are refused`() {
        assertEquals(
            ImportError.BadValue(Section.FuelEntry, 1),
            errorOf(goldenWith("\"millilitres\": 14200", "\"millilitres\": ${MAX_MILLILITRES + 1}")),
        )
        assertEquals(
            ImportError.BadValue(Section.FuelEntry, 2),
            errorOf(goldenWith("\"totalPriceCents\": 2205", "\"totalPriceCents\": ${MAX_CENTS + 1}")),
        )
        assertEquals(
            ImportError.BadValue(Section.ServiceEntry, 1),
            errorOf(goldenWith("\"costCents\": 8990", "\"costCents\": ${MAX_CENTS + 1}")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 2),
            errorOf(goldenWith("\"salePriceCents\": 450050", "\"salePriceCents\": ${MAX_CENTS + 1}")),
        )
        val edges =
            sample.copy(
                fuelEntries =
                    sample.fuelEntries.map { it.copy(millilitres = MAX_MILLILITRES, totalPriceCents = MAX_CENTS) },
            )
        assertEquals(edges, parseValid(encodeExport(edges.toDocument("0.1.0", exportedAt))).data)
    }

    @Test
    fun `the form maximums parse`() {
        assertEquals(MAX_CENTS, parseCents("999999999.99"))
        assertEquals(MAX_MILLILITRES, parseMillilitres("99999.999"))
    }

    @Test
    fun `a format 2 file gains no expenses and no purchase prices`() {
        val preview = parseValid(golden(2))
        assertEquals(emptyList<Expense>(), preview.data.expenses)
        assertTrue(preview.data.vehicles.all { it.purchasePriceCents == null })
        // Format 2 knows neither the section nor the field
        val withExpenses = golden(2).replaceFirst("\"fuelEntries\":", "\"expenses\": [], \"fuelEntries\":")
        assertTrue(errorOf(withExpenses) is ImportError.Malformed)
        val withPrice =
            golden(2).replaceFirst("\"startOdometerKm\": 1200", "\"purchasePriceCents\": 1, \"startOdometerKm\": 1200")
        assertTrue(errorOf(withPrice) is ImportError.Malformed)
    }

    @Test
    fun `an expense of a missing vehicle is refused`() {
        assertEquals(
            ImportError.MissingReference(Section.Expense, 3, Section.Vehicle, 9),
            errorOf(sample.copy(expenses = sample.expenses.map { if (it.id == 3L) it.copy(vehicleId = 9) else it })),
        )
    }

    @Test
    fun `expense amounts, dates and purchase prices out of range are refused`() {
        assertEquals(
            ImportError.BadValue(Section.Expense, 1),
            errorOf(goldenWith("\"amountCents\": 18640", "\"amountCents\": -18640")),
        )
        assertEquals(
            ImportError.BadValue(Section.Expense, 2),
            errorOf(goldenWith("\"amountCents\": 3990", "\"amountCents\": ${MAX_CENTS + 1}")),
        )
        assertEquals(
            ImportError.BadValue(Section.Expense, 3),
            errorOf(goldenWith("\"2026-01-10\"", "\"2201-01-01\"")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"purchasePriceCents\": 1049900", "\"purchasePriceCents\": -1")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"purchasePriceCents\": 1049900", "\"purchasePriceCents\": ${MAX_CENTS + 1}")),
        )
        assertTrue(errorOf(goldenWith("\"insurance\"", "\"fuel\"")) is ImportError.Malformed)
        val edges =
            sample.copy(
                vehicles = sample.vehicles.map { it.copy(purchasePriceCents = MAX_CENTS) },
                expenses = sample.expenses.mapIndexed { i, it -> it.copy(amountCents = if (i == 0) 0 else MAX_CENTS) },
            )
        assertEquals(edges, parseValid(encodeExport(edges.toDocument("0.1.0", exportedAt))).data)
    }

    @Test
    fun `duplicate expense ids are refused`() {
        assertEquals(
            ImportError.BadId(Section.Expense, 1),
            errorOf(sample.copy(expenses = sample.expenses + sample.expenses.first())),
        )
    }

    @Test
    fun `a format 3 file gains no attachments and no photos`() {
        val preview = parseValid(golden(3), files = emptyMap())
        assertEquals(emptyList<Attachment>(), preview.data.attachments)
        assertTrue(preview.data.vehicles.all { it.photoFile == null })
        // Format 3 knows neither the section nor the field
        val withAttachments = golden(3).replaceFirst("\"expenses\":", "\"attachments\": [], \"expenses\":")
        assertTrue(errorOf(withAttachments) is ImportError.Malformed)
        val withPhoto =
            golden(3).replaceFirst("\"startOdometerKm\": 1200", "\"photoFile\": null, \"startOdometerKm\": 1200")
        assertTrue(errorOf(withPhoto) is ImportError.Malformed)
    }

    private fun withAttachment(change: (Attachment) -> Attachment) =
        sample.copy(attachments = sample.attachments.map { if (it.id == 2L) change(it) else it })

    @Test
    fun `an attachment needs exactly one owner`() {
        assertEquals(
            ImportError.BadValue(Section.Attachment, 2),
            errorOf(withAttachment { it.copy(expenseId = 1) }),
        )
        assertEquals(
            ImportError.BadValue(Section.Attachment, 2),
            errorOf(withAttachment { it.copy(fuelEntryId = null) }),
        )
        assertEquals(
            ImportError.MissingReference(Section.Attachment, 2, Section.FuelEntry, 9),
            errorOf(withAttachment { it.copy(fuelEntryId = 9) }),
        )
        assertEquals(
            ImportError.MissingReference(Section.Attachment, 2, Section.Expense, 8),
            errorOf(withAttachment { it.copy(fuelEntryId = null, expenseId = 8) }),
        )
    }

    @Test
    fun `an attachment file name or type the app would not write is refused`() {
        listOf("../b7e9f310.jpg", "photo.png", "a.b.jpg", "", "x".repeat(65) + ".jpg").forEach { name ->
            assertEquals(
                name,
                ImportError.BadValue(Section.Attachment, 2),
                errorOf(withAttachment { it.copy(file = name) }, files = sampleFiles + (name to FileKind.Jpeg)),
            )
        }
        // The type must match the name
        assertEquals(
            ImportError.BadValue(Section.Attachment, 2),
            errorOf(withAttachment { it.copy(mimeType = "application/pdf") }),
        )
        assertEquals(
            ImportError.BadValue(Section.Attachment, 2),
            errorOf(withAttachment { it.copy(createdAt = Instant.parse("1899-12-31T23:59:59Z")) }),
        )
        // A vehicle photo is a JPEG
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(
                goldenWith(
                    "\"3f0c5a9e-2b7d-4c1a-9e8f-6d5b4a3c2e10.jpg\"",
                    "\"8a41d2c7-5e3b-4f60-b9d1-0c7e2f4a6b58.pdf\"",
                ),
            ),
        )
    }

    @Test
    fun `a file used by two records is refused`() {
        assertEquals(
            ImportError.Inconsistent(Section.Attachment, 3),
            errorOf(
                sample.copy(
                    attachments =
                        sample.attachments.map {
                            if (it.id == 3L) it.copy(file = "b7e9f310-4c2a-4d8e-a6f5-91d3c0b2e7a4.jpg") else it
                        },
                ),
            ),
        )
        assertEquals(
            ImportError.Inconsistent(Section.Attachment, 2),
            errorOf(withAttachment { it.copy(file = "3f0c5a9e-2b7d-4c1a-9e8f-6d5b4a3c2e10.jpg") }),
        )
    }

    @Test
    fun `a named file missing from the zip or of another kind is refused`() {
        assertEquals(
            ImportError.MissingFile(Section.Attachment, 1, "8a41d2c7-5e3b-4f60-b9d1-0c7e2f4a6b58.pdf"),
            errorOf(golden(), files = sampleFiles - "8a41d2c7-5e3b-4f60-b9d1-0c7e2f4a6b58.pdf"),
        )
        assertEquals(
            ImportError.MissingFile(Section.Vehicle, 1, "3f0c5a9e-2b7d-4c1a-9e8f-6d5b4a3c2e10.jpg"),
            errorOf(golden(), files = emptyMap()),
        )
        assertEquals(
            ImportError.BadFile("b7e9f310-4c2a-4d8e-a6f5-91d3c0b2e7a4.jpg"),
            errorOf(golden(), files = sampleFiles + ("b7e9f310-4c2a-4d8e-a6f5-91d3c0b2e7a4.jpg" to FileKind.Pdf)),
        )
        assertEquals(
            ImportError.BadFile("8a41d2c7-5e3b-4f60-b9d1-0c7e2f4a6b58.pdf"),
            errorOf(golden(), files = sampleFiles + ("8a41d2c7-5e3b-4f60-b9d1-0c7e2f4a6b58.pdf" to null)),
        )
        // Files no record names are ignored
        assertEquals(sample, parseValid(golden(), files = sampleFiles + ("0a1b2c3d.jpg" to FileKind.Jpeg)).data)
    }

    @Test
    fun `duplicate attachment ids are refused`() {
        assertEquals(
            ImportError.BadId(Section.Attachment, 1),
            errorOf(sample.copy(attachments = sample.attachments + sample.attachments.first().copy(file = "x.jpg"))),
        )
    }

    @Test
    fun `a format 4 file gains no rides`() {
        val preview = parseValid(golden(4))
        assertEquals(emptyList<Ride>(), preview.data.rides)
        assertEquals(emptyMap<Long, String>(), preview.trackFiles)
        // Format 4 knows no rides
        val withRides = golden(4).replaceFirst("\"attachments\":", "\"rides\": [], \"attachments\":")
        assertTrue(errorOf(withRides) is ImportError.Malformed)
    }

    @Test
    fun `a recorded ride names its track file`() {
        val preview = parseValid(golden())
        assertEquals(mapOf(1L to "1.csv"), preview.trackFiles)
        assertEquals(sample.fileNames() + "1.csv", preview.fileNames)
        assertEquals(
            ImportError.MissingFile(Section.Ride, 1, "1.csv"),
            errorOf(golden(), files = sampleFiles - "1.csv"),
        )
    }

    private fun withRide(change: (Ride) -> Ride) =
        sample.copy(
            rides =
                sample.rides.map {
                    if (it.id ==
                        1L
                    ) {
                        change(it)
                    } else {
                        it
                    }
                },
        )

    private fun rideDocument(change: (RideDto) -> RideDto): String {
        val document = sample.toDocument("0.1.0", exportedAt)
        return encodeExport(document.copy(rides = document.rides.map { if (it.id == 1L) change(it) else it }))
    }

    @Test
    fun `a ride with values the app never writes is refused`() {
        val bad =
            listOf<(RideDto) -> RideDto>(
                { it.copy(distanceMetres = -1) },
                { it.copy(startedAt = null) },
                { it.copy(endedAt = Instant.parse("2026-11-21T09:00:00Z")) },
                { it.copy(durationSeconds = -1) },
                { it.copy(movingSeconds = 20_000) },
                { it.copy(maxSpeedMps = -1.0) },
                { it.copy(elevationGainMetres = -5) },
                { it.copy(trackFile = null) },
                { it.copy(trackFile = "../1.csv") },
                { it.copy(trackFile = "1.jpg") },
                { it.copy(date = LocalDate.parse("2201-01-01")) },
                // A manual ride has date, distance and notes only
                { it.copy(manual = true) },
            )
        bad.forEachIndexed { i, change ->
            assertEquals("case $i", ImportError.BadValue(Section.Ride, 1), errorOf(rideDocument(change)))
        }
    }

    @Test
    fun `a ride of a missing vehicle or with an unfitting reading is refused`() {
        assertEquals(
            ImportError.MissingReference(Section.Ride, 1, Section.Vehicle, 9),
            errorOf(withRide { it.copy(vehicleId = 9) }),
        )
        assertEquals(
            ImportError.MissingReference(Section.Ride, 1, Section.OdometerReading, 9),
            errorOf(withRide { it.copy(readingId = 9) }),
        )
        // A manual reading, a fuel reading used by a fill-up, a reading of another vehicle
        listOf(1L, 4L, 3L).forEach { readingId ->
            assertEquals(
                "reading $readingId",
                ImportError.Inconsistent(Section.Ride, 1),
                errorOf(withRide { it.copy(readingId = readingId) }),
            )
        }
        // Two rides with one reading
        assertEquals(
            ImportError.Inconsistent(Section.Ride, 3),
            errorOf(sample.copy(rides = sample.rides + sample.rides.first().copy(id = 3))),
        )
        // A ride without a reading is fine
        val noReading = withRide { it.copy(readingId = null) }
        assertEquals(noReading, parseValid(encodeExport(noReading.toDocument("0.1.0", exportedAt))).data)
    }

    @Test
    fun `two rides naming one track file are refused`() {
        val document = sample.toDocument("0.1.0", exportedAt)
        val twice =
            document.copy(
                rides = document.rides + document.rides.first().copy(id = 3, readingId = null),
            )
        assertEquals(ImportError.Inconsistent(Section.Ride, 3), errorOf(encodeExport(twice)))
    }

    @Test
    fun `a manual ride with an odometer reading is refused`() {
        val document = sample.toDocument("0.1.0", exportedAt)
        val withReading =
            document.copy(
                rides =
                    document.rides.map {
                        if (it.id ==
                            2L
                        ) {
                            it.copy(readingId = 6)
                        } else {
                            it.copy(readingId = null)
                        }
                    },
            )
        assertEquals(ImportError.BadValue(Section.Ride, 2), errorOf(encodeExport(withReading)))
    }

    @Test
    fun `duplicate ride ids are refused`() {
        assertEquals(
            ImportError.BadId(Section.Ride, 2),
            errorOf(sample.copy(rides = sample.rides + sample.rides.last())),
        )
    }

    @Test
    fun `a format 5 file gains no tyre sizes and the default tracking start`() {
        val preview = parseValid(golden(5))
        assertEquals(listOf(null, null), preview.data.vehicles.map { it.tyreFront })
        assertEquals(listOf(1200, 85_000), preview.data.vehicles.map { it.trackingStartKm })
        val withTyres =
            golden(5).replaceFirst("\"startOdometerKm\": 1200", "\"tyreFront\": null, \"startOdometerKm\": 1200")
        assertTrue(errorOf(withTyres) is ImportError.Malformed)
    }

    @Test
    fun `a vehicle without a tracking start or any record starts tracking on the import day`() {
        val today = LocalDate.parse("2026-12-02")
        val text =
            encodeExport(sample.toDocument("0.1.0", exportedAt))
                .replaceFirst("\"trackingStartDate\": \"2025-12-01\"", "\"trackingStartDate\": null")
                .replaceFirst("\"trackingStartKm\": 85000", "\"trackingStartKm\": null")
        val withRecords = parseExport(text, sampleFiles, today) as ParsedExport.Valid
        val golf =
            withRecords.preview.data.vehicles
                .single { it.id == 2L }
        assertEquals(LocalDate.parse("2026-01-10"), golf.trackingStartDate)
        assertEquals(85_000, golf.trackingStartKm)
        val bare =
            AllData(
                vehicles = listOf(sample.vehicles.single { it.id == 2L }.copy(photoFile = null)),
                odometerReadings = emptyList(),
                serviceTasks = emptyList(),
                serviceEntries = emptyList(),
                serviceEntryTasks = emptyList(),
                fuelEntries = emptyList(),
                expenses = emptyList(),
            )
        val bareText =
            encodeExport(bare.toDocument("0.1.0", exportedAt))
                .replaceFirst("\"trackingStartDate\": \"2025-12-01\"", "\"trackingStartDate\": null")
        val parsed = parseExport(bareText, emptyMap(), today) as ParsedExport.Valid
        assertEquals(
            today,
            parsed.preview.data.vehicles
                .single()
                .trackingStartDate,
        )
    }

    @Test
    fun `blank or overlong tyre sizes and a negative tracking start are refused`() {
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"120/70 ZR17\"", "\"  \"")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"180/55 ZR17\"", "\"${"9".repeat(MAX_TYRE_SIZE_LENGTH + 1)}\"")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"trackingStartKm\": 18900", "\"trackingStartKm\": -1")),
        )
        assertEquals(
            ImportError.BadValue(Section.Vehicle, 1),
            errorOf(goldenWith("\"2026-06-14\"", "\"2201-01-01\"")),
        )
    }

    @Test
    fun `a format 6 file gains no parked spots`() {
        assertEquals(emptyList<ParkedSpot>(), parseValid(golden(6)).data.parkedSpots)
        val withSpots =
            golden(6).replaceFirst("\"formatVersion\": 6,", "\"formatVersion\": 6, \"parkedSpots\": [],")
        assertTrue(errorOf(withSpots) is ImportError.Malformed)
    }

    @Test
    fun `parked spots off the globe or out of range are refused`() {
        val bad =
            listOf(
                "\"latitude\": 51.8003512" to "\"latitude\": 90.5",
                "\"latitude\": 51.8003512" to "\"latitude\": -90.0000001",
                "\"longitude\": 10.6157448" to "\"longitude\": 180.5",
                "\"longitude\": 10.6157448" to "\"longitude\": -181",
                "\"accuracyMetres\": 6.5" to "\"accuracyMetres\": -1",
                "\"accuracyMetres\": 6.5" to "\"accuracyMetres\": ${MAX_SPOT_ACCURACY_METRES + 1}",
                "\"2026-11-30T17:12:45Z\"" to "\"2201-01-01T00:00:00Z\"",
            )
        bad.forEach { (find, replace) ->
            assertEquals(replace, ImportError.BadValue(Section.ParkedSpot, 1), errorOf(goldenWith(find, replace)))
        }
        // The poles, the antimeridian and an unknown accuracy fit
        val edges =
            goldenWith("\"latitude\": 51.8003512", "\"latitude\": -90")
                .replaceFirst("\"longitude\": 10.6157448", "\"longitude\": 180")
                .replaceFirst("\"accuracyMetres\": 6.5", "\"accuracyMetres\": null")
        val spot = parseValid(edges).data.parkedSpots.single()
        assertEquals(-90.0, spot.lat, 0.0)
        assertEquals(180.0, spot.lon, 0.0)
        assertEquals(null, spot.accuracyMetres)
    }

    @Test
    fun `a parked spot of a missing vehicle or a second spot of one vehicle is refused`() {
        assertEquals(
            ImportError.MissingReference(Section.ParkedSpot, 9, Section.Vehicle, 9),
            errorOf(sample.copy(parkedSpots = sample.parkedSpots.map { it.copy(vehicleId = 9) })),
        )
        assertEquals(
            ImportError.BadId(Section.ParkedSpot, 1),
            errorOf(sample.copy(parkedSpots = sample.parkedSpots + sample.parkedSpots.single().copy(lat = 1.0))),
        )
    }

    @Test
    fun `a format 7 file gains no automatic rides, spot rides or ride triggers`() {
        val data = parseValid(golden(7)).data
        assertTrue(data.rides.none { it.automatic })
        assertTrue(data.parkedSpots.all { it.rideId == null })
        assertEquals(emptyList<RideTrigger>(), data.rideTriggers)
        val withTriggers =
            golden(7).replaceFirst("\"formatVersion\": 7,", "\"formatVersion\": 7, \"rideTriggers\": [],")
        assertTrue(errorOf(withTriggers) is ImportError.Malformed)
        val withAutomatic = golden(7).replaceFirst("\"manual\": false,", "\"manual\": false, \"automatic\": false,")
        assertTrue(errorOf(withAutomatic) is ImportError.Malformed)
    }

    @Test
    fun `an automatic manual ride is refused`() {
        val manual = sample.rides.single { it.manual }
        assertEquals(
            ImportError.BadValue(Section.Ride, manual.id),
            errorOf(sample.copy(rides = sample.rides.map { if (it.manual) it.copy(automatic = true) else it })),
        )
    }

    @Test
    fun `a parked spot naming a missing, manual or other vehicle's ride is refused`() {
        fun withSpotRide(rideId: Long) = sample.copy(parkedSpots = sample.parkedSpots.map { it.copy(rideId = rideId) })
        assertEquals(
            ImportError.MissingReference(Section.ParkedSpot, 1, Section.Ride, 9),
            errorOf(withSpotRide(9)),
        )
        // Ride 2 is a manual ride of vehicle 2
        assertEquals(ImportError.Inconsistent(Section.ParkedSpot, 1), errorOf(withSpotRide(2)))
    }

    @Test
    fun `a ride trigger with a bad address, name, vehicle or a repeated address is refused`() {
        fun withTrigger(change: (RideTrigger) -> RideTrigger) =
            sample.copy(rideTriggers = sample.rideTriggers.map { if (it.id == 1L) change(it) else it })
        listOf<(RideTrigger) -> RideTrigger>(
            { it.copy(address = "00:1a:7d:da:71:13") },
            { it.copy(address = "00:1A:7D:DA:71") },
            { it.copy(address = "") },
            { it.copy(name = " ") },
            { it.copy(name = "x".repeat(MAX_DEVICE_NAME_LENGTH + 1)) },
        ).forEachIndexed { i, change ->
            assertEquals("case $i", ImportError.BadValue(Section.RideTrigger, 1), errorOf(withTrigger(change)))
        }
        assertEquals(
            ImportError.MissingReference(Section.RideTrigger, 1, Section.Vehicle, 9),
            errorOf(withTrigger { it.copy(vehicleId = 9) }),
        )
        assertEquals(
            ImportError.Inconsistent(Section.RideTrigger, 2),
            errorOf(sample.copy(rideTriggers = sample.rideTriggers.map { it.copy(address = "00:1A:7D:DA:71:13") })),
        )
        assertEquals(
            ImportError.BadId(Section.RideTrigger, 1),
            errorOf(sample.copy(rideTriggers = sample.rideTriggers.map { it.copy(id = 1) })),
        )
    }

    @Test
    fun `an import starts without a previous parked spot`() {
        val withPrevious =
            sample.copy(
                parkedSpots =
                    sample.parkedSpots.map {
                        it.copy(previousLat = 1.0, previousLon = 2.0, previousParkedAt = exportedAt, previousRideId = 1)
                    },
            )
        val spot = parseValid(encodeExport(withPrevious.toDocument("0.1.0", exportedAt))).data.parkedSpots.single()
        assertEquals(sample.parkedSpots.single(), spot)
    }
}
