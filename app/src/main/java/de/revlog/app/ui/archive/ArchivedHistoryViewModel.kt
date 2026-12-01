package de.revlog.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Vehicle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** The archived vehicle whose history is shown. */
class ArchivedHistoryViewModel(
    container: AppContainer,
    vehicleId: Long,
) : ViewModel() {
    val vehicle: StateFlow<Vehicle?> =
        container.vehicles.observe(vehicleId).stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
