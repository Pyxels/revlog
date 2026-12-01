package de.revlog.app.ui.fuel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.format.formatConsumption
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatPricePerLitre
import de.revlog.app.ui.attachment.AttachmentsField
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.Figure
import de.revlog.app.ui.components.FiguresPanel
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PanelDivider
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.SwitchRow
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.odometer.odometerNote
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/**
 * Log or edit a fill-up: date, odometer with the neighbour check, litres and total price with the figures they
 * give, full tank and missed fill-up switches, and station and note that start collapsed.
 */
@Composable
fun FuelFormScreen(
    viewModel: FuelFormViewModel,
    onClose: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.saved) { if (viewModel.saved) currentOnDone() }
    val focus = remember { FuelField.entries.associateWith { FocusRequester() } }
    val stationFocus = remember { FocusRequester() }
    val notesFocus = remember { FocusRequester() }
    val vehicle = viewModel.vehicle
    val odometer = viewModel.odometer
    FormScaffold(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
        header = {
            FormHeader(
                title = stringResource(if (viewModel.editing) R.string.fuel_edit else R.string.fuel_add),
                subtitle = vehicle?.let { vehicleFormSubtitle(it) },
                onClose = onClose,
            )
        },
        action = {
            PrimaryButton(
                text = stringResource(if (odometer.warning != null) R.string.form_save_anyway else R.string.form_save),
                icon = RevlogIcons.Check,
                onClick = { viewModel.save()?.let { focus.getValue(it).requestFocus() } },
            )
        },
    ) {
        if (vehicle == null) return@FormScaffold
        DateWell(
            label = stringResource(R.string.form_date),
            date = odometer.date,
            today = viewModel.today,
            pickerOpen = viewModel.datePickerOpen,
            onOpenPicker = { viewModel.datePickerOpen = it },
            onPick = { odometer.date = it },
        )
        TextWell(
            label = stringResource(R.string.odometer_title),
            state = odometer.km,
            input = WellInput.Digits,
            large = true,
            maxLength = 7,
            unit = stringResource(R.string.unit_km),
            note = odometerNote(odometer.missingValue, odometer.warning, odometer.lastReading, vehicle.startOdometerKm),
            focusRequester = focus.getValue(FuelField.Odometer),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                TextWell(
                    label = stringResource(R.string.fuel_litres),
                    state = viewModel.litres,
                    input = WellInput.Decimal,
                    large = true,
                    maxLength = 9,
                    unit = stringResource(R.string.unit_litres),
                    note =
                        if (viewModel.litresError) {
                            FieldNote.Error(
                                stringResource(R.string.fuel_litres_error),
                            )
                        } else {
                            null
                        },
                    focusRequester = focus.getValue(FuelField.Litres),
                    modifier = Modifier.weight(1f),
                )
                TextWell(
                    label = stringResource(R.string.fuel_price),
                    state = viewModel.price,
                    input = WellInput.Decimal,
                    large = true,
                    maxLength = 12,
                    unit = stringResource(R.string.unit_eur),
                    note =
                        if (viewModel.priceError) {
                            FieldNote.Error(
                                stringResource(R.string.fuel_price_error),
                            )
                        } else {
                            null
                        },
                    focusRequester = focus.getValue(FuelField.Price),
                    modifier = Modifier.weight(1f),
                )
            }
            FiguresPanel(
                figures =
                    listOf(
                        Figure(
                            viewModel.pricePerLitreCents?.let { formatPricePerLitre(it) },
                            stringResource(R.string.fuel_eur_per_litre),
                        ),
                        Figure(
                            viewModel.kmSinceLast?.let { formatKm(it) },
                            stringResource(R.string.fuel_km_since_last),
                        ),
                        Figure(
                            viewModel.consumption?.let { formatConsumption(it) },
                            stringResource(R.string.unit_consumption),
                        ),
                    ),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Panel {
            SwitchRow(
                title = stringResource(R.string.fuel_full_tank),
                checked = viewModel.fullTank,
                onCheckedChange = { viewModel.fullTank = it },
            )
            PanelDivider()
            SwitchRow(
                title = stringResource(R.string.fuel_missed_previous),
                help = stringResource(R.string.fuel_missed_previous_help),
                checked = viewModel.missedPrevious,
                onCheckedChange = { viewModel.missedPrevious = it },
            )
        }
        if (viewModel.showStation) {
            TextWell(
                label = stringResource(R.string.fuel_station),
                state = viewModel.station,
                focusRequester = stationFocus,
            )
            LaunchedEffect(Unit) { if (viewModel.station.text.isEmpty()) stationFocus.requestFocus() }
        }
        if (viewModel.showNotes) {
            TextWell(
                label = stringResource(R.string.form_notes),
                state = viewModel.notes,
                multiLine = true,
                maxLength = 2_000,
                focusRequester = notesFocus,
            )
            LaunchedEffect(Unit) { if (viewModel.notes.text.isEmpty()) notesFocus.requestFocus() }
        }
        if (!viewModel.showStation || !viewModel.showNotes) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!viewModel.showStation) {
                    PanelButton(
                        text = stringResource(R.string.fuel_station),
                        icon = RevlogIcons.Plus,
                        onClick = { viewModel.showStation = true },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!viewModel.showNotes) {
                    PanelButton(
                        text = stringResource(R.string.form_notes),
                        icon = RevlogIcons.Plus,
                        onClick = { viewModel.showNotes = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        AttachmentsField(viewModel.attachments)
        LaunchedEffect(Unit) { if (!viewModel.editing) focus.getValue(FuelField.Odometer).requestFocus() }
    }
}
