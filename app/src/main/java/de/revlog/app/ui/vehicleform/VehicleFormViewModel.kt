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

/** Fields that can hold an error or a warning, in form order. */
enum class VehicleField { Name, Year, StartOdometer, PurchasePrice, TrackingKm }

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
    val tyreFront = TextFieldState()
    val tyreRear = TextFieldState()

    /** Odometer at the tracking start; empty means the starting odometer. */
    val trackingKm = TextFieldState()
    var type by mutableStateOf(VehicleType.Motorcycle)

    /** A new car only: whether it gets the seasonal tyre change task (off for all-season tyres). */
    var seasonalTyres by mutableStateOf(true)
    var purchaseDate by mutableStateOf<LocalDate?>(null)
    var showVin by mutableStateOf(false)
    var showPurchasePrice by mutableStateOf(false)
    var datePickerOpen by mutableStateOf(false)
    var showPhoto by mutableStateOf(false)
    var showTyres by mutableStateOf(false)
    var showTracking by mutableStateOf(false)
    var trackingDate by mutableStateOf(today)
    var trackingPickerOpen by mutableStateOf(false)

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
        tyreFront.setTextAndPlaceCursorAtEnd(vehicle.tyreFront.orEmpty())
        tyreRear.setTextAndPlaceCursorAtEnd(vehicle.tyreRear.orEmpty())
        showTyres = vehicle.tyreFront != null || vehicle.tyreRear != null
        trackingDate = vehicle.trackingStartDate
        if (vehicle.trackingStartKm != vehicle.startOdometerKm) {
            trackingKm.setTextAndPlaceCursorAtEnd(vehicle.trackingStartKm.toString())
        }
        showTracking = vehicle.trackingStartKm != vehicle.startOdometerKm
    }

    /** Whether the tracking start odometer warning showed, so the next save confirms it. */
    private var trackingWarned = false

    /** A tracking start odometer below the starting odometer: warned once saving was tried, then confirmed. */
    val trackingKmBelowStart: Boolean
        get() {
            val tracking = trackingKm.text.toString().toIntOrNull() ?: return false
            val start = startOdometer.text.toString().toIntOrNull() ?: return false
            return attempted && tracking < start
        }

    fun hasError(field: VehicleField): Boolean =
        attempted &&
            when (field) {
                VehicleField.Name -> name.trimmedOrNull() == null
                VehicleField.Year -> year.text.isNotEmpty() && year.text.toString().toIntOrNull() !in MIN_YEAR..maxYear
                VehicleField.StartOdometer -> startOdometer.text.toString().toIntOrNull() == null
                VehicleField.PurchasePrice -> purchasePrice.trimmedOrNull()?.let { parseCents(it) == null } == true
                VehicleField.TrackingKm -> false
            }

    /** Saves when every field is valid; otherwise returns the first field with an error. */
    fun save(): VehicleField? {
        // A warning already shown (with "Save anyway") is confirmed by this tap
        if (trackingKmBelowStart) trackingWarned = true
        attempted = true
        VehicleField.entries.firstOrNull(::hasError)?.let { return it }
        if (trackingKmBelowStart && !trackingWarned) {
            trackingWarned = true
            return VehicleField.TrackingKm
        }
        if (saving) return null
        saving = true
        val startKm = startOdometer.text.toString().toInt()
        val base =
            original ?: Vehicle(
                name = "",
                type = type,
                startOdometerKm = 0,
                trackingStartDate = today,
                trackingStartKm = 0,
            )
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
                startOdometerKm = startKm,
                tyreFront = tyreFront.trimmedOrNull(),
                tyreRear = tyreRear.trimmedOrNull(),
                trackingStartDate = trackingDate,
                trackingStartKm = trackingKm.text.toString().toIntOrNull() ?: startKm,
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
