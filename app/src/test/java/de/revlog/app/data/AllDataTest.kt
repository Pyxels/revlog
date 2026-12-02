package de.revlog.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class AllDataTest {
    private val at = Instant.parse("2026-12-01T09:30:00Z")

    private fun vehicle(
        id: Long,
        name: String,
        photoFile: String?,
    ) = Vehicle(
        id = id,
        name = name,
        type = VehicleType.Motorcycle,
        startOdometerKm = 0,
        photoFile = photoFile,
        trackingStartDate = LocalDate.parse("2026-01-01"),
        trackingStartKm = 0,
    )

    private val data =
        AllData(
            vehicles =
                listOf(
                    vehicle(1, "Tracer", "p1.jpg"),
                    vehicle(2, "Golf", "p2.jpg"),
                    vehicle(3, "Vespa", null),
                ),
            odometerReadings = emptyList(),
            serviceTasks = emptyList(),
            serviceEntries = emptyList(),
            serviceEntryTasks = emptyList(),
            fuelEntries = emptyList(),
            expenses = emptyList(),
            attachments =
                listOf(
                    Attachment(1, serviceEntryId = 1, file = "a1.pdf", mimeType = "application/pdf", createdAt = at),
                    Attachment(2, fuelEntryId = 1, file = "a2.jpg", mimeType = "image/jpeg", createdAt = at),
                ),
        )

    @Test
    fun `records whose file is missing are left out`() {
        val kept = data.withoutMissingFiles(setOf("p1.jpg", "a2.jpg"))
        assertEquals(listOf("p1.jpg", null, null), kept.vehicles.map { it.photoFile })
        assertEquals(listOf(2L), kept.attachments.map { it.id })
        // Everything else stays as it is
        assertEquals(data.vehicles.map { it.copy(photoFile = null) }, kept.vehicles.map { it.copy(photoFile = null) })
    }

    @Test
    fun `with every file present nothing changes`() {
        assertEquals(data, data.withoutMissingFiles(data.fileNames()))
    }

    @Test
    fun `without files no photo or attachment is left`() {
        val kept = data.withoutMissingFiles(emptySet())
        assertEquals(emptySet<String>(), kept.fileNames())
        assertEquals(3, kept.vehicles.size)
    }
}
