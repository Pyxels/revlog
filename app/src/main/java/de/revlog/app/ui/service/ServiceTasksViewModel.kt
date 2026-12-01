package de.revlog.app.ui.service

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.service.TaskItem
import de.revlog.app.service.taskItems
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/**
 * The tasks of one vehicle with their status, most urgent first. One instance per vehicle (keyed), since the tabs
 * outlive a vehicle switch.
 */
class ServiceTasksViewModel(
    container: AppContainer,
    vehicleId: Long,
) : ViewModel() {
    /** Null until loaded. */
    val tasks: StateFlow<List<TaskItem>?> =
        combine(
            container.vehicles.observe(vehicleId),
            container.service.observeTasks(vehicleId),
            container.service.observeEntries(vehicleId),
            container.odometer.observeForVehicle(vehicleId),
        ) { vehicle, tasks, entries, readings ->
            vehicle?.let { taskItems(it, tasks, entries, readings, LocalDate.now()) }.orEmpty()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
