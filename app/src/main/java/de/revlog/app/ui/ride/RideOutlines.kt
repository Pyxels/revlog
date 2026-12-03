package de.revlog.app.ui.ride

import de.revlog.app.data.Ride
import de.revlog.app.data.RideRepository
import de.revlog.app.ride.trackOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/** The track outlines of the rides in a list, loaded on demand and kept; one per list's view model. */
class RideOutlines(
    private val rides: RideRepository,
) {
    /** By [trackKey]. */
    private val loaded = ConcurrentHashMap<TrackKey, List<FloatArray>>()

    /** The [ride]'s outline if it was loaded before, else null; does not load it. */
    fun cached(ride: Ride): List<FloatArray>? = loaded[trackKey(ride)]

    /** The [ride]'s track as a small outline (see [trackOutline]); empty for a ride without a track. */
    suspend fun of(ride: Ride): List<FloatArray> {
        cached(ride)?.let { return it }
        val key = trackKey(ride)
        val track = rides.track(ride.id)
        val outline = withContext(Dispatchers.Default) { trackOutline(track).orEmpty() }
        loaded[key] = outline
        return outline
    }
}

/** What a ride's stored track is cached by: one per ride id and time span. */
typealias TrackKey = Triple<Long, Instant?, Instant?>

/**
 * The cache key of the [ride]'s stored track: its id, start and end. An import can reuse an id and combining with the
 * next ride changes the track of a kept one (and its end); otherwise a stored track never changes.
 */
fun trackKey(ride: Ride): TrackKey = Triple(ride.id, ride.startedAt, ride.endedAt)
