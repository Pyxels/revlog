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
    /** By ride id and start (an import can reuse an id); a stored track never changes. */
    private val loaded = ConcurrentHashMap<Pair<Long, Instant?>, List<FloatArray>>()

    /** The [ride]'s outline if it was loaded before, else null; does not load it. */
    fun cached(ride: Ride): List<FloatArray>? = loaded[ride.id to ride.startedAt]

    /** The [ride]'s track as a small outline (see [trackOutline]); empty for a ride without a track. */
    suspend fun of(ride: Ride): List<FloatArray> {
        cached(ride)?.let { return it }
        val key = ride.id to ride.startedAt
        val track = rides.track(ride.id)
        val outline = withContext(Dispatchers.Default) { trackOutline(track).orEmpty() }
        loaded[key] = outline
        return outline
    }
}
