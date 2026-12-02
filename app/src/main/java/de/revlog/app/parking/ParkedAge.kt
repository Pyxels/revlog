package de.revlog.app.parking

import java.time.Duration
import java.time.Instant

/** How long ago a vehicle was parked, as the overview says it. */
sealed interface ParkedAge {
    /** Under a minute, or a time after now (clock changed). */
    data object JustNow : ParkedAge

    data class Minutes(
        val minutes: Long,
    ) : ParkedAge

    data class Hours(
        val hours: Long,
    ) : ParkedAge

    data class Days(
        val days: Long,
    ) : ParkedAge
}

/** The age of a spot parked [at], rounded down: minutes under an hour, hours under a day, else days. */
fun parkedAge(
    at: Instant,
    now: Instant,
): ParkedAge {
    val age = Duration.between(at, now)
    return when {
        age < Duration.ofMinutes(1) -> ParkedAge.JustNow
        age < Duration.ofHours(1) -> ParkedAge.Minutes(age.toMinutes())
        age < Duration.ofDays(1) -> ParkedAge.Hours(age.toHours())
        else -> ParkedAge.Days(age.toDays())
    }
}
