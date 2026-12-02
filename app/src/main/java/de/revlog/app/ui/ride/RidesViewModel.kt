package de.revlog.app.ui.ride

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.MapRideRow
import de.revlog.app.data.Ride
import de.revlog.app.ride.NewRoad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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

/**
 * The Rides tab of one vehicle: its list, or the map with its filter. One instance per vehicle (keyed), since the
 * tabs outlive a vehicle switch; the view and the map filter last while the app runs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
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

    /** New road by ride id for the ride rows and the map; null while it is counted. */
    val newRoad: StateFlow<Map<Long, NewRoad>?> =
        container.newRoads.byRide.stateIn(viewModelScope, SharingStarted.WhileSubscribed(NEW_ROAD_STOP_MILLIS), null)

    private val shownView = MutableStateFlow(RidesView.List)

    val view: StateFlow<RidesView> = shownView.asStateFlow()

    fun showView(view: RidesView) {
        shownView.value = view
    }

    private val requested = MutableStateFlow(MapFilter())

    /** The map's filter as asked for; the shown map follows once loaded. */
    val filter: StateFlow<MapFilter> = requested.asStateFlow()

    /** The map's view and selection, reset whenever the filter changes. */
    val camera = MapCamera()

    private val mapTracks = MapTracks(container.rides)

    /** The rows and the state last built from them, reused when the same rows come again for the same filter. */
    @Volatile
    private var last: Pair<List<MapRideRow>, RideMapState>? = null

    /**
     * The map for the current filter; null until loaded. Loaded only while the map is shown, and built again (off the
     * main thread) only when the filter or the rides in its scope change. A year the scope has no rides in falls back
     * to all time, in the filter too.
     */
    val map: StateFlow<RideMapState?> =
        requested
            .flatMapLatest { shown ->
                container.rides
                    .observeForMap(if (shown.allVehicles) null else vehicleId)
                    .distinctUntilChanged()
                    .mapLatest { rows ->
                        last?.takeIf { (lastRows, state) -> lastRows == rows && state.filter == shown }?.second
                            ?: rideMapState(rows, shown, mapTracks).also { last = rows to it }
                    }.flowOn(Dispatchers.Default)
                    .onEach { state ->
                        if (state.filter !=
                            shown
                        ) {
                            changeFilter { if (it == shown) state.filter else it }
                        }
                    }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MAP_MILLIS), null)

    fun toggleAllVehicles() {
        changeFilter { it.copy(allVehicles = !it.allVehicles) }
    }

    /** Steps to the next period ([forward]) or the previous one, among those of the map last loaded. */
    fun stepPeriod(forward: Boolean) {
        val periods = mapPeriods(map.value?.years ?: return)
        changeFilter { filter ->
            val next = periodIndex(periods, filter.year) + if (forward) 1 else -1
            if (next in periods.indices) filter.copy(year = periods[next]) else filter
        }
    }

    private fun changeFilter(change: (MapFilter) -> MapFilter) {
        val before = requested.value
        requested.update(change)
        if (requested.value != before) camera.reset()
    }
}

/** How long the new road stays watched after the tab stops showing, e.g. across a rotation. */
private const val NEW_ROAD_STOP_MILLIS = 5_000L

/** How long the map stays subscribed after it is left; coming back later reuses the last state if nothing changed. */
private const val KEEP_MAP_MILLIS = 5_000L
