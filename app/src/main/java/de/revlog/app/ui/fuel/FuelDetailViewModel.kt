package de.revlog.app.ui.fuel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Attachment
import de.revlog.app.data.AttachmentOwner
import de.revlog.app.data.FuelEntryDetails
import de.revlog.app.data.Vehicle
import de.revlog.app.data.toFillUp
import de.revlog.app.fuel.fuelStats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FuelDetailState(
    val details: FuelEntryDetails,
    val vehicle: Vehicle,
    /** l/100 km of the segment this fill-up closes, if it closes a valid one. */
    val consumption: Double?,
)

/** One fill-up, kept current while it is edited; deleting it ends the screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class FuelDetailViewModel(
    private val container: AppContainer,
    entryId: Long,
) : ViewModel() {
    /** Null while loading, and once the fill-up is gone. */
    val state: StateFlow<FuelDetailState?> =
        container.fuel
            .observeEntry(entryId)
            .filterNotNull()
            .flatMapLatest { details ->
                val vehicleId = details.entry.vehicleId
                combine(
                    container.vehicles.observe(vehicleId).filterNotNull(),
                    container.fuel.observeEntries(vehicleId),
                ) { vehicle, entries ->
                    val consumption = fuelStats(entries.map { it.toFillUp() }).consumptionOf(details.entry.id)
                    FuelDetailState(details, vehicle, consumption)
                }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val attachments: StateFlow<List<Attachment>> =
        container.attachments
            .observe(AttachmentOwner.Fuel(entryId))
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var confirmDelete by mutableStateOf(false)
    private var deleting = false
    var deleted by mutableStateOf(false)
        private set

    fun delete() {
        confirmDelete = false
        val entry = state.value?.details?.entry ?: return
        if (deleting) return
        deleting = true
        viewModelScope.launch {
            container.fuel.deleteEntry(entry)
            deleted = true
        }
    }
}
