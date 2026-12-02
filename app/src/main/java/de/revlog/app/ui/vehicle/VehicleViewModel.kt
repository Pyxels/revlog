package de.revlog.app.ui.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.Vehicle
import de.revlog.app.odometer.currentReading
import de.revlog.app.odometer.withTrackingStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface VehicleState {
    data object Loading : VehicleState

    /** The garage is empty: first run, or every vehicle archived. */
    data object NoVehicle : VehicleState

    data class Ready(
        val vehicle: Vehicle,
        /** Null while the vehicle has no reading; the starting odometer stands in. */
        val currentReading: OdometerReading?,
    ) : VehicleState
}

/** The vehicle shown by the tabs, see [pickCurrentVehicle]. */
@OptIn(ExperimentalCoroutinesApi::class)
class VehicleViewModel(
    container: AppContainer,
) : ViewModel() {
    val state: StateFlow<VehicleState> =
        combine(container.vehicles.observeActive(), container.preferences.lastVehicleId, ::pickCurrentVehicle)
            .distinctUntilChanged()
            .flatMapLatest { vehicle ->
                if (vehicle == null) {
                    flowOf(VehicleState.NoVehicle)
                } else {
                    container.odometer
                        .observeForVehicle(vehicle.id)
                        .map { VehicleState.Ready(vehicle, currentReading(withTrackingStart(vehicle, it))) }
                }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, VehicleState.Loading)
}
