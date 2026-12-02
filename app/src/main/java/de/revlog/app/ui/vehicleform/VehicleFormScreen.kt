package de.revlog.app.ui.vehicleform

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.data.VehicleType
import de.revlog.app.export.MAX_TYRE_SIZE_LENGTH
import de.revlog.app.format.formatKm
import de.revlog.app.ui.components.ChoiceField
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.RevlogDatePicker
import de.revlog.app.ui.components.SwitchRow
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle
import de.revlog.app.ui.vehicle.vehicleTypeLabel

/**
 * Add or edit a vehicle. Optional VIN, purchase date, purchase price, photo, tyre sizes and the tracking start
 * start collapsed.
 */
@Composable
fun VehicleFormScreen(
    viewModel: VehicleFormViewModel,
    onClose: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.saved) { if (viewModel.saved) currentOnDone() }
    val focus = remember { VehicleField.entries.associateWith { FocusRequester() } }
    val vinFocus = remember { FocusRequester() }
    val original = viewModel.original
    FormScaffold(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
        header = {
            FormHeader(
                title = stringResource(if (original == null) R.string.vehicle_add else R.string.vehicle_edit),
                subtitle = original?.let { vehicleFormSubtitle(it) },
                onClose = onClose,
            )
        },
        action = {
            PrimaryButton(
                text =
                    stringResource(
                        if (viewModel.trackingKmBelowStart) R.string.form_save_anyway else R.string.form_save,
                    ),
                icon = RevlogIcons.Check,
                onClick = { viewModel.save()?.let { focus.getValue(it).requestFocus() } },
            )
        },
    ) {
        if (!viewModel.loaded) return@FormScaffold
        TextWell(
            label = stringResource(R.string.vehicle_name),
            state = viewModel.name,
            note = errorNote(viewModel.hasError(VehicleField.Name), R.string.vehicle_name_error),
            focusRequester = focus.getValue(VehicleField.Name),
        )
        ChoiceField(
            label = stringResource(R.string.vehicle_type),
            options = VehicleType.entries,
            selected = viewModel.type,
            optionLabel = { vehicleTypeLabel(it) },
            onSelect = { viewModel.type = it },
        )
        if (original == null && viewModel.type == VehicleType.Car) {
            Panel {
                SwitchRow(
                    title = stringResource(R.string.vehicle_seasonal_tyres),
                    help = stringResource(R.string.vehicle_seasonal_tyres_help),
                    checked = viewModel.seasonalTyres,
                    onCheckedChange = { viewModel.seasonalTyres = it },
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextWell(stringResource(R.string.vehicle_make), viewModel.make, Modifier.weight(1f))
            TextWell(stringResource(R.string.vehicle_model), viewModel.model, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextWell(
                label = stringResource(R.string.vehicle_year),
                state = viewModel.year,
                modifier = Modifier.weight(1f),
                input = WellInput.Digits,
                maxLength = 4,
                note =
                    if (viewModel.hasError(VehicleField.Year)) {
                        FieldNote.Error(stringResource(R.string.vehicle_year_error, MIN_YEAR, viewModel.maxYear))
                    } else {
                        null
                    },
                focusRequester = focus.getValue(VehicleField.Year),
            )
            TextWell(
                label = stringResource(R.string.vehicle_plate),
                state = viewModel.plate,
                modifier = Modifier.weight(1f),
                input = WellInput.Code,
                maxLength = 16,
            )
        }
        TextWell(
            label = stringResource(R.string.vehicle_start_odometer),
            state = viewModel.startOdometer,
            input = WellInput.Digits,
            large = true,
            maxLength = 7,
            unit = stringResource(R.string.unit_km),
            note =
                if (viewModel.hasError(VehicleField.StartOdometer)) {
                    FieldNote.Error(stringResource(R.string.vehicle_start_odometer_error))
                } else {
                    FieldNote.Hint(stringResource(R.string.vehicle_start_odometer_hint))
                },
            focusRequester = focus.getValue(VehicleField.StartOdometer),
        )
        if (viewModel.showVin) {
            TextWell(
                label = stringResource(R.string.vehicle_vin),
                state = viewModel.vin,
                input = WellInput.Code,
                maxLength = 17,
                focusRequester = vinFocus,
            )
            LaunchedEffect(Unit) { if (viewModel.vin.text.isEmpty()) vinFocus.requestFocus() }
        }
        val purchaseDate = viewModel.purchaseDate
        if (purchaseDate != null) {
            DateWell(
                label = stringResource(R.string.vehicle_purchase_date),
                date = purchaseDate,
                today = viewModel.today,
                pickerOpen = viewModel.datePickerOpen,
                onOpenPicker = { viewModel.datePickerOpen = it },
                onPick = { viewModel.purchaseDate = it },
                onClear = { viewModel.purchaseDate = null },
            )
        }
        if (viewModel.showPurchasePrice) {
            TextWell(
                label = stringResource(R.string.vehicle_purchase_price),
                state = viewModel.purchasePrice,
                input = WellInput.Decimal,
                large = true,
                maxLength = 12,
                unit = stringResource(R.string.unit_eur),
                note = errorNote(viewModel.hasError(VehicleField.PurchasePrice), R.string.vehicle_purchase_price_error),
                focusRequester = focus.getValue(VehicleField.PurchasePrice),
            )
            LaunchedEffect(Unit) {
                if (viewModel.purchasePrice.text.isEmpty()) focus.getValue(VehicleField.PurchasePrice).requestFocus()
            }
        }
        if (viewModel.showPhoto) PhotoField(viewModel.photo)
        if (viewModel.showTyres) TyreFields(viewModel.tyreFront, viewModel.tyreRear)
        if (viewModel.showTracking) {
            // When tracking in revlog started; an empty odometer is the starting odometer
            DateWell(
                label = stringResource(R.string.vehicle_tracking_date),
                date = viewModel.trackingDate,
                today = viewModel.today,
                pickerOpen = viewModel.trackingPickerOpen,
                onOpenPicker = { viewModel.trackingPickerOpen = it },
                onPick = { viewModel.trackingDate = it },
            )
            val start =
                viewModel.startOdometer.text
                    .toString()
                    .toIntOrNull()
            TextWell(
                label = stringResource(R.string.vehicle_tracking_km),
                state = viewModel.trackingKm,
                input = WellInput.Digits,
                maxLength = 7,
                unit = stringResource(R.string.unit_km),
                note =
                    if (viewModel.trackingKmBelowStart && start != null) {
                        FieldNote.Warning(stringResource(R.string.odometer_warning_below_start, formatKm(start)))
                    } else {
                        FieldNote.Hint(stringResource(R.string.vehicle_tracking_hint))
                    },
                focusRequester = focus.getValue(VehicleField.TrackingKm),
            )
        }
        // The optional fields still collapsed, two buttons per row
        val collapsed =
            listOfNotNull(
                (R.string.vehicle_vin to { viewModel.showVin = true }).takeIf { !viewModel.showVin },
                (R.string.vehicle_purchase_date to { viewModel.datePickerOpen = true }).takeIf { purchaseDate == null },
                (R.string.vehicle_purchase_price to { viewModel.showPurchasePrice = true })
                    .takeIf { !viewModel.showPurchasePrice },
                (R.string.vehicle_photo to { viewModel.showPhoto = true }).takeIf { !viewModel.showPhoto },
                (R.string.vehicle_tyres to { viewModel.showTyres = true }).takeIf { !viewModel.showTyres },
                (R.string.vehicle_tracking to { viewModel.showTracking = true }).takeIf { !viewModel.showTracking },
            )
        collapsed.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, open) ->
                    PanelButton(
                        text = stringResource(label),
                        icon = RevlogIcons.Plus,
                        onClick = open,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1 && collapsed.size > 1) Spacer(Modifier.weight(1f))
            }
        }
        if (purchaseDate == null && viewModel.datePickerOpen) {
            RevlogDatePicker(
                initial = null,
                today = viewModel.today,
                onDismiss = { viewModel.datePickerOpen = false },
                onPick = {
                    viewModel.purchaseDate = it
                    viewModel.datePickerOpen = false
                },
            )
        }
    }
}

/** Front and rear tyre size side by side, free text; the front is focused when the fields open empty. */
@Composable
private fun TyreFields(
    front: TextFieldState,
    rear: TextFieldState,
) {
    val frontFocus = remember { FocusRequester() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextWell(
            label = stringResource(R.string.vehicle_tyre_front),
            state = front,
            modifier = Modifier.weight(1f),
            input = WellInput.Code,
            maxLength = MAX_TYRE_SIZE_LENGTH,
            note = FieldNote.Hint(stringResource(R.string.vehicle_tyre_hint)),
            focusRequester = frontFocus,
        )
        TextWell(
            label = stringResource(R.string.vehicle_tyre_rear),
            state = rear,
            modifier = Modifier.weight(1f),
            input = WellInput.Code,
            maxLength = MAX_TYRE_SIZE_LENGTH,
        )
    }
    LaunchedEffect(Unit) {
        if (front.text.isEmpty() && rear.text.isEmpty()) frontFocus.requestFocus()
    }
}

@Composable
private fun errorNote(
    show: Boolean,
    @StringRes text: Int,
): FieldNote? = if (show) FieldNote.Error(stringResource(text)) else null
