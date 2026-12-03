package de.revlog.app.ui.odometer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.Vehicle
import de.revlog.app.odometer.ReadingCheck
import de.revlog.app.odometer.checkReading
import de.revlog.app.odometer.currentReading
import de.revlog.app.odometer.withTrackingStart
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What tapping save did. */
enum class SaveOutcome { Saving, MissingValue, NeedsConfirmation }

/**
 * The odometer value of a form, checked against its neighbours: the first tap on save shows a warning if the
 * value does not fit, saving with the warning shown confirms it. [editingId] is the reading being edited.
 */
class OdometerField(
    var editingId: Long? = null,
) {
    val km = TextFieldState()
    var date by mutableStateOf(LocalDate.now())
    var readings by mutableStateOf(emptyList<OdometerReading>())
    var startKm by mutableIntStateOf(0)

    /** Errors and warnings show once saving was tried. */
    var attempted by mutableStateOf(false)
        private set

    /** The current reading apart from the one being edited, for the live hint. */
    val lastReading: OdometerReading? get() = currentReading(readings.filter { it.id != editingId })

    val value: Int? get() = km.text.toString().toIntOrNull()

    val missingValue: Boolean get() = attempted && km.text.isEmpty()

    val check: ReadingCheck
        get() = value?.let { checkReading(it, date, readings, startKm, editingId) } ?: ReadingCheck.Fits

    /** The neighbour warning, once saving was tried. */
    val warning: ReadingCheck? get() = check.takeIf { attempted && it != ReadingCheck.Fits }

    /** Checks against the [readings] of [vehicle], its tracking start included, and its starting odometer. */
    fun load(
        vehicle: Vehicle,
        readings: List<OdometerReading>,
    ) {
        this.readings = withTrackingStart(vehicle, readings)
        startKm = vehicle.startOdometerKm
    }

    /** Forgets that saving was tried, so the next save checks the value afresh (another vehicle's readings). */
    fun resetAttempt() {
        attempted = false
    }

    fun fill(reading: OdometerReading) {
        date = reading.date
        km.setTextAndPlaceCursorAtEnd(reading.km.toString())
    }

    /** Marks saving as tried; tells whether the value may be saved now. */
    fun attempt(): SaveOutcome {
        val wasAttempted = attempted
        attempted = true
        if (value == null) return SaveOutcome.MissingValue
        if (check != ReadingCheck.Fits && !wasAttempted) return SaveOutcome.NeedsConfirmation
        return SaveOutcome.Saving
    }
}

/** The quick odometer update of the overview ([readingId] null), or editing a manual reading. */
class OdometerFormViewModel(
    private val container: AppContainer,
    private val vehicleId: Long,
    private val readingId: Long?,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()
    val field = OdometerField(editingId = readingId)

    var vehicle by mutableStateOf<Vehicle?>(null)
        private set
    private var original: OdometerReading? = null
    val editing: Boolean get() = readingId != null

    var datePickerOpen by mutableStateOf(false)
    var confirmDelete by mutableStateOf(false)
    private var saving = false
    var saved by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val readings = container.odometer.getForVehicle(vehicleId)
            if (readingId != null) {
                original = container.odometer.get(readingId)?.also(field::fill)
            }
            vehicle = container.vehicles.get(vehicleId)?.also { field.load(it, readings) }
        }
    }

    fun save(): SaveOutcome {
        val outcome = field.attempt()
        val value = field.value
        if (outcome == SaveOutcome.Saving && value != null && !saving && vehicle != null) {
            saving = true
            val reading =
                original?.copy(date = field.date, km = value)
                    ?: OdometerReading(
                        vehicleId = vehicleId,
                        date = field.date,
                        km = value,
                        source = OdometerSource.Manual,
                    )
            viewModelScope.launch {
                container.odometer.save(reading)
                saved = true
            }
        }
        return outcome
    }

    fun delete() {
        confirmDelete = false
        val id = readingId ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            container.odometer.deleteManual(id)
            saved = true
        }
    }
}
