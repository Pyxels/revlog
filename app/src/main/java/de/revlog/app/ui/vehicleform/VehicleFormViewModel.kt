package de.revlog.app.ui.vehicleform

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Vehicle
import de.revlog.app.data.VehicleType
import de.revlog.app.format.centsInputText
import de.revlog.app.format.parseCents
import de.revlog.app.ui.attachment.PhotoDraft
import de.revlog.app.ui.components.trimmedOrNull
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Fields that can hold an error, in form order. */
enum class VehicleField { Name, Year, StartOdometer, PurchasePrice }

const val MIN_YEAR = 1900

/** Adds a vehicle ([vehicleId] null) or edits one. */
class VehicleFormViewModel(
    private val container: AppContainer,
    state: SavedStateHandle,
    private val vehicleId: Long?,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()
    val maxYear = today.year + 1

    val name = TextFieldState()
    val make = TextFieldState()
    val model = TextFieldState()
    val year = TextFieldState()
    val plate = TextFieldState()
    val vin = TextFieldState()
    val startOdometer = TextFieldState()
    val purchasePrice = TextFieldState()
    var type by mutableStateOf(VehicleType.Motorcycle)

    /** A new car only: whether it gets the seasonal tyre change task (off for all-season tyres). */
    var seasonalTyres by mutableStateOf(true)
    var purchaseDate by mutableStateOf<LocalDate?>(null)
    var showVin by mutableStateOf(false)
    var showPurchasePrice by mutableStateOf(false)
    var datePickerOpen by mutableStateOf(false)
    var showPhoto by mutableStateOf(false)

    /** The vehicle's photo; a new one is copied at once and replaces the stored one on save. */
    val photo = PhotoDraft(container.attachments, viewModelScope, state)

    /** The vehicle being edited; null while loading and when adding. */
    var original by mutableStateOf<Vehicle?>(null)
        private set
    var loaded by mutableStateOf(vehicleId == null)
        private set

    /** Errors show once saving was tried. */
    private var attempted by mutableStateOf(false)
    private var saving = false
    var saved by mutableStateOf(false)
        private set

    init {
        if (vehicleId != null) {
            viewModelScope.launch {
                container.vehicles.get(vehicleId)?.let(::fill)
                loaded = true
            }
        }
    }

    private fun fill(vehicle: Vehicle) {
        original = vehicle
        name.setTextAndPlaceCursorAtEnd(vehicle.name)
        make.setTextAndPlaceCursorAtEnd(vehicle.make.orEmpty())
        model.setTextAndPlaceCursorAtEnd(vehicle.model.orEmpty())
        year.setTextAndPlaceCursorAtEnd(vehicle.year?.toString().orEmpty())
        plate.setTextAndPlaceCursorAtEnd(vehicle.plate.orEmpty())
        vin.setTextAndPlaceCursorAtEnd(vehicle.vin.orEmpty())
        startOdometer.setTextAndPlaceCursorAtEnd(vehicle.startOdometerKm.toString())
        type = vehicle.type
        purchaseDate = vehicle.purchaseDate
        showVin = vehicle.vin != null
        vehicle.purchasePriceCents?.let { purchasePrice.setTextAndPlaceCursorAtEnd(centsInputText(it)) }
        showPurchasePrice = vehicle.purchasePriceCents != null
        photo.load(vehicle.photoFile)
        showPhoto = vehicle.photoFile != null
    }

    fun hasError(field: VehicleField): Boolean =
        attempted &&
            when (field) {
                VehicleField.Name -> name.trimmedOrNull() == null
                VehicleField.Year -> year.text.isNotEmpty() && year.text.toString().toIntOrNull() !in MIN_YEAR..maxYear
                VehicleField.StartOdometer -> startOdometer.text.toString().toIntOrNull() == null
                VehicleField.PurchasePrice -> purchasePrice.trimmedOrNull()?.let { parseCents(it) == null } == true
            }

    /** Saves when every field is valid; otherwise returns the first field with an error. */
    fun save(): VehicleField? {
        attempted = true
        VehicleField.entries.firstOrNull(::hasError)?.let { return it }
        if (saving) return null
        saving = true
        val base = original ?: Vehicle(name = "", type = type, startOdometerKm = 0)
        val vehicle =
            base.copy(
                name = name.text.trim().toString(),
                type = type,
                make = make.trimmedOrNull(),
                model = model.trimmedOrNull(),
                year = year.text.toString().toIntOrNull(),
                plate = plate.trimmedOrNull(),
                vin = vin.trimmedOrNull()?.uppercase(),
                purchaseDate = purchaseDate,
                purchasePriceCents = purchasePrice.trimmedOrNull()?.let(::parseCents),
                startOdometerKm = startOdometer.text.toString().toInt(),
            )
        viewModelScope.launch {
            val id = container.vehicles.save(vehicle.copy(photoFile = photo.commit()), seasonalTyres)
            // A new vehicle becomes the current one
            if (vehicleId == null) container.preferences.setLastVehicleId(id)
            saved = true
        }
        return null
    }

    override fun onCleared() {
        photo.discard()
    }
}
