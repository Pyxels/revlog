package de.revlog.app.ui.fuel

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
import de.revlog.app.data.FuelEntry
import de.revlog.app.data.FuelEntryDetails
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.Vehicle
import de.revlog.app.data.toFillUp
import de.revlog.app.format.centsInputText
import de.revlog.app.format.millilitresInputText
import de.revlog.app.format.parseCents
import de.revlog.app.format.parseMillilitres
import de.revlog.app.fuel.FillUp
import de.revlog.app.fuel.FillUpOrder
import de.revlog.app.fuel.fuelStats
import de.revlog.app.fuel.pricePerLitreCents
import de.revlog.app.ui.attachment.AttachmentDraft
import de.revlog.app.ui.components.trimmedOrNull
import de.revlog.app.ui.odometer.OdometerField
import de.revlog.app.ui.odometer.SaveOutcome
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Fields that can hold an error or warning, in form order. */
enum class FuelField { Odometer, Litres, Price }

/** Logs a fill-up ([entryId] null) or edits one. Its odometer value is checked like any reading. */
class FuelFormViewModel(
    private val container: AppContainer,
    state: SavedStateHandle,
    private val vehicleId: Long,
    private val entryId: Long?,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()
    val odometer = OdometerField()
    val litres = TextFieldState()
    val price = TextFieldState()
    val station = TextFieldState()
    val notes = TextFieldState()
    var fullTank by mutableStateOf(true)
    var missedPrevious by mutableStateOf(false)
    var showStation by mutableStateOf(false)
    var showNotes by mutableStateOf(false)
    var datePickerOpen by mutableStateOf(false)

    var vehicle by mutableStateOf<Vehicle?>(null)
        private set

    /** The vehicle's other fill-ups, for the live figures. */
    private var others by mutableStateOf(emptyList<FillUp>())
    private var original: FuelEntryDetails? = null
    val editing: Boolean get() = entryId != null

    private var attempted by mutableStateOf(false)
    private var saving = false
    var saved by mutableStateOf(false)
        private set

    /** Receipts; added files are copied at once, rows follow on save. */
    val attachments = AttachmentDraft(container.attachments, viewModelScope, state)

    init {
        viewModelScope.launch {
            if (entryId != null) attachments.load(AttachmentOwner.Fuel(entryId))
            odometer.readings = container.odometer.getForVehicle(vehicleId)
            others =
                container.fuel
                    .getEntries(vehicleId)
                    .filter { it.entry.id != entryId }
                    .map { it.toFillUp() }
            if (entryId != null) container.fuel.getEntry(entryId)?.let(::fill)
            vehicle = container.vehicles.get(vehicleId)?.also { odometer.startKm = it.startOdometerKm }
        }
    }

    private fun fill(details: FuelEntryDetails) {
        original = details
        odometer.editingId = details.reading.id
        odometer.fill(details.reading)
        val entry = details.entry
        litres.setTextAndPlaceCursorAtEnd(millilitresInputText(entry.millilitres))
        price.setTextAndPlaceCursorAtEnd(centsInputText(entry.totalPriceCents))
        fullTank = entry.fullTank
        missedPrevious = entry.missedPrevious
        station.setTextAndPlaceCursorAtEnd(entry.station.orEmpty())
        notes.setTextAndPlaceCursorAtEnd(entry.notes.orEmpty())
        showStation = entry.station != null
        showNotes = entry.notes != null
    }

    private val millilitres: Int? get() = parseMillilitres(litres.text.toString())?.takeIf { it > 0 }
    private val priceCents: Long? get() = parseCents(price.text.toString())

    val litresError: Boolean get() = attempted && millilitres == null
    val priceError: Boolean get() = attempted && priceCents == null

    /** This fill-up as typed so far; null until odometer, litres and price are filled. */
    private val candidate: FillUp?
        get() {
            val km = odometer.value ?: return null
            val ml = millilitres ?: return null
            val cents = priceCents ?: return null
            // A new fill-up counts as saved last on its date and km
            return FillUp(entryId ?: Long.MAX_VALUE, odometer.date, km, ml / 1000.0, cents, fullTank, missedPrevious)
        }

    /** Live price per litre in cents, once litres and price are filled. */
    val pricePerLitreCents: Double?
        get() {
            val ml = millilitres ?: return null
            val cents = priceCents ?: return null
            return pricePerLitreCents(FillUp(0, odometer.date, 0, ml / 1000.0, cents, fullTank, missedPrevious))
        }

    /** Km since the fill-up before this one, once the odometer is filled and there is one before it. */
    val kmSinceLast: Int?
        get() {
            val km = odometer.value ?: return null
            val position = FillUp(entryId ?: Long.MAX_VALUE, odometer.date, km, 0.0, 0, fullTank, missedPrevious)
            val previous = others.filter { FillUpOrder.compare(it, position) < 0 }.maxWithOrNull(FillUpOrder)
            return previous?.let { km - it.km }?.takeIf { it >= 0 }
        }

    /** Consumption in l/100 km when this fill-up closes a valid full-to-full segment. */
    val consumption: Double?
        get() {
            val fillUp = candidate ?: return null
            return fuelStats(others + fillUp).consumptionOf(fillUp.id)
        }

    /** Saves when nothing is wrong, or when only a confirmed odometer warning is left; else the field to focus. */
    fun save(): FuelField? {
        attempted = true
        if (odometer.attempt() != SaveOutcome.Saving) return FuelField.Odometer
        val ml = millilitres ?: return FuelField.Litres
        val cents = priceCents ?: return FuelField.Price
        val km = odometer.value ?: return FuelField.Odometer
        if (saving || vehicle == null) return null
        saving = true
        val base = original
        val entry =
            (
                base?.entry
                    ?: FuelEntry(
                        vehicleId = vehicleId,
                        readingId = 0,
                        millilitres = ml,
                        totalPriceCents = cents,
                        fullTank = fullTank,
                        missedPrevious = missedPrevious,
                    )
            ).copy(
                millilitres = ml,
                totalPriceCents = cents,
                fullTank = fullTank,
                missedPrevious = missedPrevious,
                station = station.trimmedOrNull(),
                notes = notes.trimmedOrNull(),
            )
        val reading =
            (
                base?.reading
                    ?: OdometerReading(
                        vehicleId = vehicleId,
                        date = odometer.date,
                        km = km,
                        source = OdometerSource.Fuel,
                    )
            ).copy(date = odometer.date, km = km)
        viewModelScope.launch {
            val changes = attachments.changes()
            attachments.commit()
            container.fuel.saveEntry(entry, reading, changes)
            saved = true
        }
        return null
    }

    override fun onCleared() {
        attachments.discard()
    }
}
