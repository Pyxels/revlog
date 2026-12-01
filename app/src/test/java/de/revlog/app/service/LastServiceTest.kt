package de.revlog.app.service

import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.ServiceEntry
import de.revlog.app.data.ServiceEntryDetails
import de.revlog.app.data.ServiceTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LastServiceTest {
    private val oil = ServiceTask(id = 1, vehicleId = 1, name = "Oil")
    private val chain = ServiceTask(id = 2, vehicleId = 1, name = "Chain")
    private val tyres = ServiceTask(id = 3, vehicleId = 1, name = "Tyres")

    private fun entry(
        readingId: Long,
        date: String,
        km: Int,
        vararg tasks: ServiceTask,
    ) = ServiceEntryDetails(
        entry = ServiceEntry(id = readingId, vehicleId = 1, readingId = readingId, diy = true),
        reading =
            OdometerReading(
                id = readingId,
                vehicleId = 1,
                date = LocalDate.parse(date),
                km = km,
                source = OdometerSource.Service,
            ),
        tasks = tasks.toList(),
    )

    @Test
    fun `each task takes its newest entry by date, not by id`() {
        val entries =
            listOf(
                entry(1, "2026-06-01", 12_000, oil, chain),
                entry(2, "2026-09-01", 15_000, chain),
                entry(3, "2026-03-01", 10_000, oil, chain),
            )
        val last = lastServices(entries)
        assertEquals(LastService(LocalDate.parse("2026-06-01"), 12_000), last[oil.id])
        assertEquals(LastService(LocalDate.parse("2026-09-01"), 15_000), last[chain.id])
        assertNull(last[tyres.id])
    }

    @Test
    fun `on the same date the entry saved last wins`() {
        val entries =
            listOf(
                entry(5, "2026-06-01", 12_050, chain),
                entry(4, "2026-06-01", 12_000, chain),
            )
        assertEquals(12_050, lastServices(entries).getValue(chain.id).km)
    }
}
