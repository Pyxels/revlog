package de.revlog.app.ui.garage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.Vehicle
import de.revlog.app.odometer.currentReading
import de.revlog.app.ui.vehicle.pickCurrentVehicle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GarageCard(
    val vehicle: Vehicle,
    val currentReading: OdometerReading?,
    val isCurrent: Boolean,
)

data class GarageState(
    val loaded: Boolean = false,
    val cards: List<GarageCard> = emptyList(),
    val archivedCount: Int = 0,
)

class GarageViewModel(
    private val container: AppContainer,
) : ViewModel() {
    val state: StateFlow<GarageState> =
        combine(
            container.vehicles.observeActive(),
            container.vehicles.observeArchived(),
            container.odometer.observeAll(),
            container.preferences.lastVehicleId,
        ) { active, archived, readings, lastVehicleId ->
            val currentId = pickCurrentVehicle(active, lastVehicleId)?.id
            val readingsByVehicle = readings.groupBy { it.vehicleId }
            GarageState(
                loaded = true,
                cards =
                    active.map { vehicle ->
                        GarageCard(
                            vehicle = vehicle,
                            currentReading = currentReading(readingsByVehicle[vehicle.id].orEmpty()),
                            isCurrent = vehicle.id == currentId,
                        )
                    },
                archivedCount = archived.size,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GarageState())

    /** Makes [vehicleId] the current vehicle, then calls [then]. */
    fun select(
        vehicleId: Long,
        then: () -> Unit,
    ) {
        viewModelScope.launch {
            container.preferences.setLastVehicleId(vehicleId)
            then()
        }
    }
}
