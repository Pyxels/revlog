package de.revlog.app.ui.odometer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What tapping save did. */
enum class SaveOutcome { Saving, MissingValue, NeedsConfirmation }

/** The quick odometer update of the overview. */
class OdometerFormViewModel(
    private val container: AppContainer,
    private val vehicleId: Long,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()

    var vehicle by mutableStateOf<Vehicle?>(null)
        private set
    private var readings by mutableStateOf(emptyList<OdometerReading>())
    val current: OdometerReading? get() = currentReading(readings)

    var date by mutableStateOf(today)
    var datePickerOpen by mutableStateOf(false)
    val km = TextFieldState()

    /** Errors and warnings show once saving was tried. */
    var attempted by mutableStateOf(false)
        private set
    private var saving = false
    var saved by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            readings = container.odometer.getForVehicle(vehicleId)
            vehicle = container.vehicles.get(vehicleId)
        }
    }

    val missingValue: Boolean get() = attempted && km.text.isEmpty()

    /** The neighbour check of the typed value; shown, and to be confirmed, once saving was tried. */
    val check: ReadingCheck
        get() {
            val value = km.text.toString().toIntOrNull()
            val vehicle = vehicle
            if (value == null || vehicle == null) return ReadingCheck.Fits
            return checkReading(value, date, readings, vehicle.startOdometerKm)
        }

    val warningShown: Boolean get() = attempted && check != ReadingCheck.Fits

    /**
     * The first tap on save shows a warning if the value does not fit its neighbours; saving with the warning
     * shown confirms it.
     */
    fun save(): SaveOutcome {
        val wasAttempted = attempted
        attempted = true
        val value = km.text.toString().toIntOrNull() ?: return SaveOutcome.MissingValue
        if (check != ReadingCheck.Fits && !wasAttempted) return SaveOutcome.NeedsConfirmation
        if (!saving && vehicle != null) {
            saving = true
            viewModelScope.launch {
                container.odometer.add(
                    OdometerReading(vehicleId = vehicleId, date = date, km = value, source = OdometerSource.Manual),
                )
                saved = true
            }
        }
        return SaveOutcome.Saving
    }
}
