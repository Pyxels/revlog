package de.revlog.app.ui.service

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.ServiceTask
import de.revlog.app.service.LastService
import de.revlog.app.service.lastServices
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** A task with the last time it was done, null if never. */
data class TaskItem(
    val task: ServiceTask,
    val last: LastService?,
)

/** The tasks of one vehicle. One instance per vehicle (keyed), since the tabs outlive a vehicle switch. */
class ServiceTasksViewModel(
    container: AppContainer,
    vehicleId: Long,
) : ViewModel() {
    /** Null until loaded. */
    val tasks: StateFlow<List<TaskItem>?> =
        combine(
            container.service.observeTasks(vehicleId),
            container.service.observeEntries(vehicleId),
        ) { tasks, entries ->
            val last = lastServices(entries)
            tasks.map { TaskItem(it, last[it.id]) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
