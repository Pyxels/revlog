package de.revlog.app.ui.serviceentry

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.AttachmentOwner
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.ServiceEntry
import de.revlog.app.data.ServiceEntryDetails
import de.revlog.app.data.ServiceTask
import de.revlog.app.data.Vehicle
import de.revlog.app.format.centsInputText
import de.revlog.app.format.parseCents
import de.revlog.app.ui.attachment.AttachmentDraft
import de.revlog.app.ui.components.trimmedOrNull
import de.revlog.app.ui.odometer.OdometerField
import de.revlog.app.ui.odometer.SaveOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Fields that can hold an error or warning, in form order. */
enum class EntryField { Odometer, Cost }

/** Logs a service ([entryId] null) or edits one. Its odometer value is checked like any reading. */
class ServiceEntryFormViewModel(
    private val container: AppContainer,
    state: SavedStateHandle,
    private val vehicleId: Long,
    private val entryId: Long?,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()
    val odometer = OdometerField()
    val cost = TextFieldState()
    val workshop = TextFieldState()
    val notes = TextFieldState()
    var diy by mutableStateOf(true)
    var selected by mutableStateOf(emptySet<Long>())
    var showNotes by mutableStateOf(false)
    var datePickerOpen by mutableStateOf(false)

    var tasks by mutableStateOf(emptyList<ServiceTask>())
        private set
    var vehicle by mutableStateOf<Vehicle?>(null)
        private set
    private var original: ServiceEntryDetails? = null
    val editing: Boolean get() = entryId != null

    private var attempted by mutableStateOf(false)
    private var saving = false
    var saved by mutableStateOf(false)
        private set

    /** Receipts and invoices; added files are copied at once, rows follow on save. */
    val attachments = AttachmentDraft(container.attachments, viewModelScope, state)

    init {
        viewModelScope.launch {
            if (entryId != null) attachments.load(AttachmentOwner.Service(entryId))
            tasks = container.service.observeTasks(vehicleId).first()
            odometer.readings = container.odometer.getForVehicle(vehicleId)
            if (entryId != null) container.service.getEntry(entryId)?.let(::fill)
            vehicle = container.vehicles.get(vehicleId)?.also { odometer.startKm = it.startOdometerKm }
        }
    }

    private fun fill(details: ServiceEntryDetails) {
        original = details
        odometer.editingId = details.reading.id
        odometer.fill(details.reading)
        val entry = details.entry
        cost.setTextAndPlaceCursorAtEnd(entry.costCents?.let { centsInputText(it) }.orEmpty())
        diy = entry.diy
        workshop.setTextAndPlaceCursorAtEnd(entry.workshop.orEmpty())
        notes.setTextAndPlaceCursorAtEnd(entry.notes.orEmpty())
        showNotes = entry.notes != null
        selected = details.tasks.map { it.id }.toSet()
    }

    fun toggle(taskId: Long) {
        selected = if (taskId in selected) selected - taskId else selected + taskId
    }

    val costError: Boolean get() = attempted && cost.text.isNotEmpty() && parseCents(cost.text.toString()) == null

    /** Saves when nothing is wrong, or when only a confirmed odometer warning is left; else the field to focus. */
    fun save(): EntryField? {
        attempted = true
        val reading = odometer.attempt()
        if (reading != SaveOutcome.Saving) return EntryField.Odometer
        if (costError) return EntryField.Cost
        val km = odometer.value ?: return EntryField.Odometer
        if (saving || vehicle == null) return null
        saving = true
        val base = original
        val entry =
            (base?.entry ?: ServiceEntry(vehicleId = vehicleId, readingId = 0, diy = diy)).copy(
                costCents = cost.trimmedOrNull()?.let(::parseCents),
                diy = diy,
                workshop = if (diy) null else workshop.trimmedOrNull(),
                notes = notes.trimmedOrNull(),
            )
        val odometerReading =
            (
                base?.reading
                    ?: OdometerReading(
                        vehicleId = vehicleId,
                        date = odometer.date,
                        km = km,
                        source = OdometerSource.Service,
                    )
            ).copy(date = odometer.date, km = km)
        viewModelScope.launch {
            val changes = attachments.changes()
            attachments.commit()
            container.service.saveEntry(entry, odometerReading, selected, changes)
            saved = true
        }
        return null
    }

    override fun onCleared() {
        attachments.discard()
    }
}
