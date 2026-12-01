package de.revlog.app.ui.serviceentry

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Attachment
import de.revlog.app.data.AttachmentOwner
import de.revlog.app.data.ServiceEntryDetails
import de.revlog.app.data.Vehicle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EntryDetailState(
    val details: ServiceEntryDetails,
    val vehicle: Vehicle,
)

/** One service entry, kept current while it is edited; deleting it ends the screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class ServiceEntryDetailViewModel(
    private val container: AppContainer,
    entryId: Long,
) : ViewModel() {
    /** Null while loading, and once the entry is gone. */
    val state: StateFlow<EntryDetailState?> =
        container.service
            .observeEntry(entryId)
            .filterNotNull()
            .flatMapLatest { details ->
                container.vehicles
                    .observe(details.entry.vehicleId)
                    .filterNotNull()
                    .map { EntryDetailState(details, it) }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val attachments: StateFlow<List<Attachment>> =
        container.attachments
            .observe(AttachmentOwner.Service(entryId))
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
            container.service.deleteEntry(entry)
            deleted = true
        }
    }
}
