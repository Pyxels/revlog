package de.revlog.app.service

import de.revlog.app.data.ServiceEntryDetails
import java.time.LocalDate

/** When and at which odometer value a task was done last. */
data class LastService(
    val date: LocalDate,
    val km: Int,
)

/**
 * The last time each task was done, by task id. The latest entry is the one with the newest date; on the same
 * date the one whose reading was saved last, matching the order of odometer readings.
 */
fun lastServices(entries: List<ServiceEntryDetails>): Map<Long, LastService> =
    entries
        .sortedWith(compareBy({ it.date }, { it.reading.id }))
        .flatMap { entry -> entry.tasks.map { it.id to LastService(entry.date, entry.km) } }
        .toMap()
