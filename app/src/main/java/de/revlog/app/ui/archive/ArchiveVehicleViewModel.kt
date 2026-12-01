package de.revlog.app.ui.archive

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Vehicle
import de.revlog.app.format.parseCents
import de.revlog.app.ui.components.trimmedOrNull
import de.revlog.app.ui.vehicle.pickCurrentVehicle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

/** Archives a vehicle, with an optional sale date and price. */
class ArchiveVehicleViewModel(
    private val container: AppContainer,
    private val vehicleId: Long,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()

    var vehicle by mutableStateOf<Vehicle?>(null)
        private set
    var saleDate by mutableStateOf<LocalDate?>(null)
    var datePickerOpen by mutableStateOf(false)
    var showPrice by mutableStateOf(false)
    val salePrice = TextFieldState()

    private var attempted by mutableStateOf(false)
    private var saving = false
    var archived by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val loaded = container.vehicles.get(vehicleId)
            // A vehicle archived before and restored again starts from its earlier sale data
            saleDate = loaded?.saleDate
            loaded?.salePriceCents?.let {
                salePrice.setTextAndPlaceCursorAtEnd("%d.%02d".format(Locale.ROOT, it / 100, it % 100))
                showPrice = true
            }
            vehicle = loaded
        }
    }

    val priceError: Boolean
        get() {
            val text = salePrice.trimmedOrNull()
            return attempted && text != null && parseCents(text) == null
        }

    /** Archives unless the price cannot be read; returns false then. */
    fun archive(): Boolean {
        attempted = true
        if (priceError) return false
        if (!saving) {
            saving = true
            viewModelScope.launch {
                container.vehicles.archive(
                    id = vehicleId,
                    at = Instant.now(),
                    saleDate = saleDate,
                    salePriceCents = salePrice.trimmedOrNull()?.let(::parseCents),
                )
                // Pin the vehicle now shown as last used, so restoring this one later does not take over the dashboard
                val shown =
                    pickCurrentVehicle(
                        container.vehicles.observeActive().first(),
                        container.preferences.lastVehicleId.first(),
                    )
                container.preferences.setLastVehicleId(shown?.id)
                archived = true
            }
        }
        return true
    }
}
