package de.revlog.app.ui.ride

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.CombineChoice
import de.revlog.app.data.CombinePick
import de.revlog.app.data.RIDE_NOTE_MAX_LENGTH
import de.revlog.app.data.RideDetails
import de.revlog.app.data.Vehicle
import de.revlog.app.data.joinedNotes
import de.revlog.app.data.nextCombinable
import de.revlog.app.ride.NewRoad
import de.revlog.app.ride.RideProfile
import de.revlog.app.ride.Track
import de.revlog.app.ride.rideProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RideDetailState(
    val details: RideDetails,
    val vehicle: Vehicle,
)

/** One ride with its track, kept current while it is edited; deleting it ends the screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class RideDetailViewModel(
    private val container: AppContainer,
    private val rideId: Long,
) : ViewModel() {
    /** Null while loading, and once the ride is gone. */
    val state: StateFlow<RideDetailState?> =
        container.rides
            .observe(rideId)
            .filterNotNull()
            .flatMapLatest { details ->
                container.vehicles
                    .observe(details.ride.vehicleId)
                    .filterNotNull()
                    .map { RideDetailState(details, it) }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * The ride's new road; null while it is counted and for a ride without a line (manual, no track). Kept current
     * when other rides change it (an earlier one added or deleted).
     */
    val newRoad: StateFlow<NewRoad?> =
        container.newRoads.byRide
            .map { it[rideId] }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), null)

    /**
     * The next ride of the vehicle with its reading when this ride can be combined with it (both recorded, see
     * [nextCombinable]); else null.
     */
    val next: StateFlow<RideDetails?> =
        container.rides
            .observe(rideId)
            .map { it?.ride?.vehicleId }
            .distinctUntilChanged()
            .flatMapLatest { vehicleId ->
                if (vehicleId == null) {
                    flowOf(null)
                } else {
                    container.rides.observeForVehicle(vehicleId).map { all ->
                        val ride = all.find { it.ride.id == rideId }?.ride ?: return@map null
                        val next = nextCombinable(all.map { it.ride }, ride) ?: return@map null
                        all.find { it.ride.id == next.id }
                    }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), null)

    /** What combining with the [next] ride takes from which ride; null while the combine sheet is closed. */
    var combineChoice by mutableStateOf<CombineChoice?>(null)
    private var combining = false

    /** Whether the last combine was refused, the rides having changed meanwhile. */
    var combineFailed by mutableStateOf(false)
        private set

    /** The stored track; it changes only when the ride is combined with the next. Null while loading. */
    var track by mutableStateOf<Track?>(null)
        private set

    /** Elevation and speed against distance of the track; null while loading and for a track without distance. */
    var profile by mutableStateOf<RideProfile?>(null)
        private set

    var confirmDelete by mutableStateOf(false)
    private var deleting = false
    var deleted by mutableStateOf(false)
        private set

    /** Whether the last GPX export failed. */
    var gpxFailed by mutableStateOf(false)
        private set

    init {
        loadTrack()
    }

    private fun loadTrack() {
        viewModelScope.launch {
            val loaded = container.rides.track(rideId)
            profile = withContext(Dispatchers.Default) { rideProfile(loaded) }
            track = loaded
        }
    }

    /** Opens the combine sheet with the choices it starts from (see [initialCombineChoice]). */
    fun openCombine() {
        val first = state.value?.details ?: return
        val second = next.value ?: return
        combineFailed = false
        combineChoice = initialCombineChoice(first, second)
    }

    fun closeCombine() {
        if (!combining) combineChoice = null
    }

    /** Combines the ride with the [next] one as [combineChoice] picks; runs to the end even if the screen is left. */
    fun combine() {
        val choice = combineChoice ?: return
        val second = next.value?.ride ?: return
        if (combining) return
        combining = true
        combineFailed = false
        viewModelScope.launch {
            val done = withContext(NonCancellable) { container.rides.combine(rideId, second.id, choice) }
            combining = false
            if (done) {
                combineChoice = null
                loadTrack()
            } else {
                combineFailed = true
            }
        }
    }

    fun delete() {
        confirmDelete = false
        val ride = state.value?.details?.ride ?: return
        if (deleting) return
        deleting = true
        viewModelScope.launch {
            container.rides.delete(ride)
            deleted = true
        }
    }

    /** Writes the GPX file to [uri]; runs to the end even if the screen is left. */
    fun exportGpx(
        uri: Uri,
        title: String,
    ) {
        val ride = state.value?.details?.ride ?: return
        gpxFailed = false
        viewModelScope.launch {
            gpxFailed =
                withContext(NonCancellable) {
                    try {
                        container.rides.exportGpx(ride, title, uri)
                        false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        true
                    }
                }
        }
    }

    fun pickerUnavailable() {
        gpxFailed = true
    }
}

/**
 * The choices the combine sheet opens with: the first ride's title, both notes (only the first's when joined they
 * would be too long) and the second's odometer reading, the one at the finish (the first's when only it has one).
 */
fun initialCombineChoice(
    first: RideDetails,
    second: RideDetails,
): CombineChoice {
    val joined = joinedNotes(first.ride.notes, second.ride.notes)
    return CombineChoice(
        title = CombinePick.First,
        note = if (joined != null && joined.length > RIDE_NOTE_MAX_LENGTH) CombinePick.First else CombinePick.Both,
        reading = if (second.reading == null && first.reading != null) CombinePick.First else CombinePick.Second,
    )
}

/** How long the new road stays watched after the screen stops showing, e.g. across a rotation. */
private const val STOP_MILLIS = 5_000L
