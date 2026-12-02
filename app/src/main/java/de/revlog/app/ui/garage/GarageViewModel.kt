package de.revlog.app.ui.garage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.Vehicle
import de.revlog.app.odometer.currentReading
import de.revlog.app.odometer.withTrackingStart
import de.revlog.app.reminder.TaskState
import de.revlog.app.service.TaskItem
import de.revlog.app.service.taskItems
import de.revlog.app.ui.vehicle.pickCurrentVehicle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class GarageCard(
    val vehicle: Vehicle,
    val currentReading: OdometerReading?,
    val isCurrent: Boolean,
    /** The vehicle's most urgent task with a status, null without any. */
    val mostUrgent: TaskItem?,
)

data class GarageState(
    val loaded: Boolean = false,
    val cards: List<GarageCard> = emptyList(),
    val archivedCount: Int = 0,
) {
    /** Vehicles whose most urgent task is overdue. */
    val overdueCount: Int get() = cards.count { it.mostUrgent?.status?.state == TaskState.Overdue }

    /** Vehicles whose most urgent task is due soon. */
    val dueSoonCount: Int get() = cards.count { it.mostUrgent?.status?.state == TaskState.DueSoon }
}

class GarageViewModel(
    private val container: AppContainer,
) : ViewModel() {
    val state: StateFlow<GarageState> =
        combine(
            container.vehicles.observeActive(),
            container.vehicles.observeArchived(),
            container.odometer.observeAll(),
            container.preferences.lastVehicleId,
            combine(container.service.observeAllTasks(), container.service.observeAllEntries(), ::Pair),
        ) { active, archived, readings, lastVehicleId, (tasks, entries) ->
            val currentId = pickCurrentVehicle(active, lastVehicleId)?.id
            val readingsByVehicle = readings.groupBy { it.vehicleId }
            val tasksByVehicle = tasks.groupBy { it.vehicleId }
            val entriesByVehicle = entries.groupBy { it.entry.vehicleId }
            val today = LocalDate.now()
            GarageState(
                loaded = true,
                cards =
                    active.map { vehicle ->
                        val vehicleReadings = readingsByVehicle[vehicle.id].orEmpty()
                        val items =
                            taskItems(
                                vehicle = vehicle,
                                tasks = tasksByVehicle[vehicle.id].orEmpty(),
                                entries = entriesByVehicle[vehicle.id].orEmpty(),
                                readings = vehicleReadings,
                                today = today,
                            )
                        GarageCard(
                            vehicle = vehicle,
                            currentReading = currentReading(withTrackingStart(vehicle, vehicleReadings)),
                            isCurrent = vehicle.id == currentId,
                            mostUrgent = items.firstOrNull { it.status != null },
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
