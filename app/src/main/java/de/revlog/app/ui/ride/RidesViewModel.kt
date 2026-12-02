package de.revlog.app.ui.ride

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Ride
import de.revlog.app.ride.trackOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap

/** The rides of one month, newest first, with their distance together. */
data class RideMonth(
    val month: YearMonth,
    val distanceMetres: Long,
    val rides: List<Ride>,
)

/** Newest first: by date, then start time (a manual ride, without one, last), then id. */
val NewestRideFirst: Comparator<Ride> =
    compareByDescending<Ride> { it.date }
        .thenByDescending { it.startedAt ?: Instant.MIN }
        .thenByDescending { it.id }

/** [rides] newest first, grouped by month. */
fun rideMonths(rides: List<Ride>): List<RideMonth> =
    rides
        .sortedWith(NewestRideFirst)
        .groupBy { YearMonth.from(it.date) }
        .map { (month, list) -> RideMonth(month, list.sumOf { it.distanceMetres }, list) }

/** The Rides tab of one vehicle. One instance per vehicle (keyed), since the tabs outlive a vehicle switch. */
class RidesViewModel(
    private val container: AppContainer,
    vehicleId: Long,
) : ViewModel() {
    /** Null until loaded. */
    val months: StateFlow<List<RideMonth>?> =
        container.rides
            .observeForVehicle(vehicleId)
            .map { list -> rideMonths(list.map { it.ride }) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Outlines loaded so far, by ride id and start (an import can reuse an id); a stored track never changes. */
    private val outlines = ConcurrentHashMap<Pair<Long, Instant?>, List<FloatArray>>()

    /** The [ride]'s track as a small outline (see [trackOutline]); empty for a ride without a track. */
    suspend fun outline(ride: Ride): List<FloatArray> {
        val key = ride.id to ride.startedAt
        outlines[key]?.let { return it }
        val track = container.rides.track(ride.id)
        val outline = withContext(Dispatchers.Default) { trackOutline(track).orEmpty() }
        outlines[key] = outline
        return outline
    }
}
