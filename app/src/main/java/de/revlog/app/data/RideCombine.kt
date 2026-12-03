package de.revlog.app.data

import de.revlog.app.ride.Track
import java.time.Duration
import java.time.Instant

/** The longest note a ride takes. */
const val RIDE_NOTE_MAX_LENGTH = 2_000

/** Oldest first: by date, then start time (a manual ride, without one, first), then id. The rides list's order. */
val OldestRideFirst: Comparator<Ride> =
    compareBy<Ride> { it.date }
        .thenBy { it.startedAt ?: Instant.MIN }
        .thenBy { it.id }

/**
 * The ride [ride] can be combined with: the next of [rides] (its vehicle's, in [OldestRideFirst] order), when both
 * are recorded; null when [ride] is manual, is the last, or the next is manual.
 */
fun nextCombinable(
    rides: List<Ride>,
    ride: Ride,
): Ride? {
    if (ride.manual) return null
    val next = rides.filter { it.id != ride.id && OldestRideFirst.compare(it, ride) > 0 }.minWithOrNull(OldestRideFirst)
    return next?.takeIf { !it.manual && it.vehicleId == ride.vehicleId }
}

/** How combining two rides ended. */
enum class CombineResult {
    Done,

    /** Either ride is gone or changed so they no longer follow each other, or the vehicle was archived. */
    Changed,

    /** The joined track would have more points than a track file takes ([de.revlog.app.ride.MAX_TRACK_POINTS]). */
    TooLong,
}

/** Which of two rides a combined ride takes a title, note or odometer from; [Both] only for the note. */
enum class CombinePick { First, Second, Both }

/** What the combined ride takes from which ride. */
data class CombineChoice(
    val title: CombinePick = CombinePick.First,
    val note: CombinePick = CombinePick.Both,
    val reading: CombinePick = CombinePick.Second,
)

/** The note of two rides' notes, one after the other with a blank line between; null when both are blank. */
fun joinedNotes(
    first: String?,
    second: String?,
): String? =
    listOfNotNull(first?.takeIf { it.isNotBlank() }, second?.takeIf { it.isNotBlank() })
        .joinToString("\n\n")
        .ifEmpty { null }

/** A combined ride and its track. */
data class CombinedRide(
    val ride: Ride,
    val track: Track,
)

/**
 * The [first] ride (it keeps its id, vehicle and date) combined with the [second], the next one of the vehicle, both
 * recorded. Distance, moving time and elevation gain add up (an unknown gain counts as none unless both are
 * unknown), max speed is the larger, the average is distance over moving time; start is the first start, end the
 * last end, the duration between them, the moving time capped at it. The tracks join with the second's segments
 * after the first's, so the gap between them is a pause. Automatic when either is. Title, note and odometer
 * reading as [choice] picks ([CombinePick.Both] joins the notes, see [joinedNotes], or takes the first's when
 * joined they would be longer than [RIDE_NOTE_MAX_LENGTH]); a picked note or reading that is not there falls back to
 * the other ride's.
 */
fun combinedRide(
    first: Ride,
    second: Ride,
    firstTrack: Track,
    secondTrack: Track,
    choice: CombineChoice,
): CombinedRide {
    val start = listOfNotNull(first.startedAt, second.startedAt).minOrNull()
    val end = listOfNotNull(first.endedAt, second.endedAt).maxOrNull()
    val duration = if (start != null && end != null) Duration.between(start, end).seconds.coerceAtLeast(0) else null
    val distance = first.distanceMetres + second.distanceMetres
    val moving =
        if (first.movingSeconds == null && second.movingSeconds == null) {
            null
        } else {
            val sum = (first.movingSeconds ?: 0) + (second.movingSeconds ?: 0)
            if (duration != null) sum.coerceAtMost(duration) else sum
        }
    val gain =
        if (first.elevationGainMetres == null && second.elevationGainMetres == null) {
            null
        } else {
            (first.elevationGainMetres ?: 0) + (second.elevationGainMetres ?: 0)
        }
    val title =
        when (choice.title) {
            CombinePick.Second -> second.title
            else -> first.title
        }
    val notes =
        when (choice.note) {
            CombinePick.First -> {
                first.notes?.takeIf { it.isNotBlank() } ?: second.notes
            }

            CombinePick.Second -> {
                second.notes?.takeIf { it.isNotBlank() } ?: first.notes
            }

            CombinePick.Both -> {
                joinedNotes(first.notes, second.notes)?.takeIf { it.length <= RIDE_NOTE_MAX_LENGTH }
                    ?: first.notes?.takeIf { it.isNotBlank() }
                    ?: second.notes
            }
        }?.takeIf { it.isNotBlank() }
    val ride =
        first.copy(
            automatic = first.automatic || second.automatic,
            distanceMetres = distance,
            startedAt = start,
            endedAt = end,
            durationSeconds = duration,
            movingSeconds = moving,
            averageSpeedMps = moving?.takeIf { it > 0 }?.let { distance.toDouble() / it },
            maxSpeedMps = listOfNotNull(first.maxSpeedMps, second.maxSpeedMps).maxOrNull(),
            elevationGainMetres = gain,
            title = title,
            notes = notes,
            readingId =
                when (choice.reading) {
                    CombinePick.First -> first.readingId ?: second.readingId
                    else -> second.readingId ?: first.readingId
                },
        )
    val track = (firstTrack + secondTrack).filter { it.isNotEmpty() }
    return CombinedRide(ride, track)
}

/**
 * The vehicle's parked [spot] after the ride [secondId] was combined into [firstId]: a spot or previous spot of the
 * second ride now names the first; a previous spot of the combined ride under its current spot is dropped, since
 * it was only a stop within the ride.
 */
fun combinedRideSpot(
    spot: ParkedSpot,
    firstId: Long,
    secondId: Long,
): ParkedSpot {
    val rideId = if (spot.rideId == secondId) firstId else spot.rideId
    val previousRideId = if (spot.previousRideId == secondId) firstId else spot.previousRideId
    val repointed = spot.copy(rideId = rideId, previousRideId = previousRideId)
    return if (rideId == firstId && previousRideId == firstId) repointed.replacing(null) else repointed
}
