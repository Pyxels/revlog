package de.revlog.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class AllDataTest {
    private val at = Instant.parse("2026-12-01T09:30:00Z")

    private val data =
        AllData(
            vehicles =
                listOf(
                    Vehicle(
                        id = 1,
                        name = "Tracer",
                        type = VehicleType.Motorcycle,
                        startOdometerKm = 0,
                        photoFile = "p1.jpg",
                    ),
                    Vehicle(id = 2, name = "Golf", type = VehicleType.Car, startOdometerKm = 0, photoFile = "p2.jpg"),
                    Vehicle(id = 3, name = "Vespa", type = VehicleType.Motorcycle, startOdometerKm = 0),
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
