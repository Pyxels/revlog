package de.revlog.app.ui.ride

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Ride
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.YearMonth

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
    container: AppContainer,
    vehicleId: Long,
) : ViewModel() {
    /** Null until loaded. */
    val months: StateFlow<List<RideMonth>?> =
        container.rides
            .observeForVehicle(vehicleId)
            .map { list -> rideMonths(list.map { it.ride }) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)


    val outlines = RideOutlines(container.rides)
}
