package de.revlog.app.ui.service

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.ServiceTask
import de.revlog.app.data.Vehicle
import de.revlog.app.ui.components.trimmedOrNull
import kotlinx.coroutines.launch

/** Fields that can hold an error, in form order. */
enum class TaskField { Name, IntervalKm, IntervalMonths, WarnKm, WarnDays }

/** Adds a task to a vehicle ([taskId] null) or edits or deletes one. */
class TaskFormViewModel(
    private val container: AppContainer,
    private val vehicleId: Long,
    private val taskId: Long?,
) : ViewModel() {
    val name = TextFieldState()
    val intervalKm = TextFieldState()
    val intervalMonths = TextFieldState()
    val warnKm = TextFieldState()
    val warnDays = TextFieldState()
    val notes = TextFieldState()
    var showMargin by mutableStateOf(false)
    var showNotes by mutableStateOf(false)
    var confirmDelete by mutableStateOf(false)

    var vehicle by mutableStateOf<Vehicle?>(null)
        private set
    private var original: ServiceTask? = null
    val editing: Boolean get() = taskId != null

    private var attempted by mutableStateOf(false)
    private var saving = false
    var saved by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            if (taskId != null) container.service.getTask(taskId)?.let(::fill)
            vehicle = container.vehicles.get(vehicleId)
        }
    }

    private fun fill(task: ServiceTask) {
        original = task
        name.setTextAndPlaceCursorAtEnd(task.name)
        intervalKm.setTextAndPlaceCursorAtEnd(task.intervalKm?.toString().orEmpty())
        intervalMonths.setTextAndPlaceCursorAtEnd(task.intervalMonths?.toString().orEmpty())
        warnKm.setTextAndPlaceCursorAtEnd(task.warnKm?.toString().orEmpty())
        warnDays.setTextAndPlaceCursorAtEnd(task.warnDays?.toString().orEmpty())
        notes.setTextAndPlaceCursorAtEnd(task.notes.orEmpty())
        showMargin = task.warnKm != null || task.warnDays != null
        showNotes = task.notes != null
    }

    fun text(field: TaskField): TextFieldState =
        when (field) {
            TaskField.Name -> name
            TaskField.IntervalKm -> intervalKm
            TaskField.IntervalMonths -> intervalMonths
            TaskField.WarnKm -> warnKm
            TaskField.WarnDays -> warnDays
        }

    /**
     * Every number is optional. An interval, when given, is above zero; a margin may be zero (due soon only at the
     * due point).
     */
    fun hasError(field: TaskField): Boolean {
        if (!attempted) return false
        val text = text(field).text
        if (field == TaskField.Name) return text.isBlank()
        if (text.isEmpty()) return false
        val value = text.toString().toIntOrNull() ?: return true
        return when (field) {
            TaskField.IntervalKm, TaskField.IntervalMonths -> value <= 0
            else -> value < 0
        }
    }

    /** Saves when every field is valid; otherwise returns the first field with an error. */
    fun save(): TaskField? {
        attempted = true
        TaskField.entries.firstOrNull(::hasError)?.let { return it }
        if (saving) return null
        saving = true
        val task =
            (original ?: ServiceTask(vehicleId = vehicleId, name = "")).copy(
                name = name.text.trim().toString(),
                intervalKm = intervalKm.number(),
                intervalMonths = intervalMonths.number(),
                warnKm = warnKm.number(),
                warnDays = warnDays.number(),
                notes = notes.trimmedOrNull(),
            )
        viewModelScope.launch {
            container.service.saveTask(task)
            saved = true
        }
        return null
    }

    fun delete() {
        confirmDelete = false
        val id = taskId ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            container.service.deleteTask(id)
            saved = true
        }
    }

    private fun TextFieldState.number(): Int? = text.toString().toIntOrNull()
}
