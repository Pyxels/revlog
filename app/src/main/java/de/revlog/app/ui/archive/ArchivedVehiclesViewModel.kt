package de.revlog.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Vehicle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ArchivedVehiclesViewModel(
    private val container: AppContainer,
) : ViewModel() {
    /** Null until loaded. */
    val vehicles: StateFlow<List<Vehicle>?> =
        container.vehicles.observeArchived().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun restore(vehicleId: Long) {
        viewModelScope.launch { container.vehicles.restore(vehicleId) }
    }
}
