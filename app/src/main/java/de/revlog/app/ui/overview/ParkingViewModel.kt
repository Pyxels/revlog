package de.revlog.app.ui.overview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.ParkedSpot
import de.revlog.app.parking.FIX_LISTEN_LIMIT
import de.revlog.app.parking.FixEvent
import de.revlog.app.parking.LocationFix
import de.revlog.app.parking.betterFix
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The vehicle's parked spot once loaded; [spot] null when none is saved. */
data class ParkedSpotState(
    val spot: ParkedSpot?,
)

/** What the parked spot panel says below its buttons. */
sealed interface ParkingStatus {
    data object Idle : ParkingStatus

    /**
     * Watching the location: [best] is the most accurate fix so far (null before the first), saved only when the
     * user taps save. [listening] turns false after [FIX_LISTEN_LIMIT], leaving [best] to save or cancel.
     */
    data class Locating(
        val best: LocationFix?,
        val listening: Boolean = true,
    ) : ParkingStatus

    data class Failed(
        val reason: FixFailure,
    ) : ParkingStatus

    /** No app on the device opens a geo: link. */
    data object NoMapsApp : ParkingStatus
}

enum class FixFailure { NotAllowed, Off, TimedOut }

/**
 * The overview's parked spot of [vehicleId]: "I parked here" watches the location and replaces the spot with the
 * best fix once the user saves it.
 */
class ParkingViewModel(
    private val container: AppContainer,
    private val vehicleId: Long,
) : ViewModel() {
    /** Null while loading. */
    val spot: StateFlow<ParkedSpotState?> =
        container.parking
            .observe(vehicleId)
            .map { ParkedSpotState(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var status by mutableStateOf<ParkingStatus>(ParkingStatus.Idle)
        private set

    var confirmClear by mutableStateOf(false)

    /** "I parked here" with a spot saved asks before replacing it. */
    var confirmReplace by mutableStateOf(false)

    private var fix: Job? = null

    /**
     * Watches the location and keeps the most accurate fix, until [saveFix], [cancelFix] or [FIX_LISTEN_LIMIT];
     * needs precise location, which the caller has checked.
     */
    fun parkHere() {
        if (fix?.isActive == true) return
        status = ParkingStatus.Locating(best = null)
        fix =
            viewModelScope.launch {
                var best: LocationFix? = null
                val ended =
                    withTimeoutOrNull(FIX_LISTEN_LIMIT.toMillis()) {
                        container.locationFixer.watch().collect { event ->
                            status =
                                when (event) {
                                    is FixEvent.Found -> {
                                        best = betterFix(best, event.fix)
                                        ParkingStatus.Locating(best)
                                    }

                                    FixEvent.NotAllowed -> {
                                        ParkingStatus.Failed(FixFailure.NotAllowed)
                                    }

                                    FixEvent.Off -> {
                                        ParkingStatus.Failed(FixFailure.Off)
                                    }
                                }
                        }
                    }
                if (ended == null) {
                    status = best?.let { ParkingStatus.Locating(it, listening = false) }
                        ?: ParkingStatus.Failed(FixFailure.TimedOut)
                } else if (status is ParkingStatus.Locating) {
                    // The watch ended without a failure of its own
                    status = ParkingStatus.Failed(FixFailure.Off)
                }
            }
    }

    /** Saves the best fix so far as the spot and stops watching. */
    fun saveFix() {
        val best = (status as? ParkingStatus.Locating)?.best ?: return
        fix?.cancel()
        status = ParkingStatus.Idle
        viewModelScope.launch {
            container.parking.save(
                ParkedSpot(
                    vehicleId = vehicleId,
                    lat = best.lat,
                    lon = best.lon,
                    accuracyMetres = best.accuracyMetres,
                    parkedAt = best.at,
                ),
            )
        }
    }

    /** Stops watching without saving. */
    fun cancelFix() {
        fix?.cancel()
        if (status is ParkingStatus.Locating) status = ParkingStatus.Idle
    }

    /** Forgets the spot (and stops a fix still running). */
    fun clear() {
        confirmClear = false
        fix?.cancel()
        status = ParkingStatus.Idle
        viewModelScope.launch { container.parking.clear(vehicleId) }
    }

    fun noMapsApp() {
        // Locating keeps its controls
        if (status !is ParkingStatus.Locating) status = ParkingStatus.NoMapsApp
    }
}
