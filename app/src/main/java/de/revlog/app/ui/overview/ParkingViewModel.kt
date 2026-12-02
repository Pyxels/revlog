package de.revlog.app.ui.overview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.ParkedSpot
import de.revlog.app.parking.FixResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The vehicle's parked spot once loaded; [spot] null when none is saved. */
data class ParkedSpotState(
    val spot: ParkedSpot?,
)

/** What the parked spot panel says below its buttons. */
sealed interface ParkingStatus {
    data object Idle : ParkingStatus

    /** Waiting for an accurate fix. */
    data object Locating : ParkingStatus

    data class Failed(
        val reason: FixFailure,
    ) : ParkingStatus

    /** No app on the device opens a geo: link. */
    data object NoMapsApp : ParkingStatus
}

enum class FixFailure { NotAllowed, Off, TimedOut }

/** The overview's parked spot of [vehicleId]: "I parked here" takes one fix and replaces the spot with it. */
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

    /** Takes one fix and saves it as the spot; needs precise location, which the caller has checked. */
    fun parkHere() {
        if (fix?.isActive == true) return
        status = ParkingStatus.Locating
        fix =
            viewModelScope.launch {
                status =
                    when (val result = container.locationFixer.fix()) {
                        is FixResult.Found -> {
                            val found = result.fix
                            container.parking.save(
                                ParkedSpot(
                                    vehicleId = vehicleId,
                                    lat = found.lat,
                                    lon = found.lon,
                                    accuracyMetres = found.accuracyMetres,
                                    parkedAt = found.at,
                                ),
                            )
                            ParkingStatus.Idle
                        }

                        FixResult.NotAllowed -> {
                            ParkingStatus.Failed(FixFailure.NotAllowed)
                        }

                        FixResult.Off -> {
                            ParkingStatus.Failed(FixFailure.Off)
                        }

                        FixResult.TimedOut -> {
                            ParkingStatus.Failed(FixFailure.TimedOut)
                        }
                    }
            }
    }

    /** Forgets the spot (and stops a fix still running). */
    fun clear() {
        confirmClear = false
        fix?.cancel()
        status = ParkingStatus.Idle
        viewModelScope.launch { container.parking.clear(vehicleId) }
    }

    fun noMapsApp() {
        status = ParkingStatus.NoMapsApp
    }
}
