package de.revlog.app.ui.ride

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import de.revlog.app.R
import de.revlog.app.data.RIDE_NOTE_MAX_LENGTH
import de.revlog.app.format.formatRideKm
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.Figure
import de.revlog.app.ui.components.FiguresPanel
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.SwitchRow
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.components.WrappingChoiceField
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.odometer.odometerNote
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/**
 * Finish a recorded ride (its figures, title, note, an optional odometer and whether its end becomes the parked
 * spot), edit one, or add or edit a manual ride (date, distance, note). Editing a saved ride can also move it to
 * another vehicle. [onDone] gets the ride's id; [onClose] leaves without saving (a stopped recording stays and can
 * be finished later) and also follows a discard.
 */
@Composable
fun RideFormScreen(
    viewModel: RideFormViewModel,
    onClose: () -> Unit,
    onDone: (rideId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    val currentOnClose by rememberUpdatedState(onClose)
    LaunchedEffect(viewModel.savedId) { viewModel.savedId?.let { currentOnDone(it) } }
    LaunchedEffect(viewModel.gone) { if (viewModel.gone) currentOnClose() }
    // While saving, closing would leave a finished ride half done; back waits like the close button
    BackHandler(enabled = viewModel.saving) {}
    val focus = remember { RideField.entries.associateWith { FocusRequester() } }
    val notesFocus = remember { FocusRequester() }
    val vehicle = viewModel.vehicle
    val finishing = viewModel.mode == RideFormMode.Finish
    val start = viewModel.startedAt
    if (start != null) {
        val title = defaultRideTitle(start)
        LaunchedEffect(title) { viewModel.prefillTitle(title) }
    }
    FormScaffold(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
        header = {
            FormHeader(
                title =
                    stringResource(
                        when {
                            finishing -> R.string.ride_finish
                            viewModel.editing -> R.string.ride_edit
                            else -> R.string.ride_add
                        },
                    ),
                subtitle = vehicle?.let { vehicleFormSubtitle(it) },
                onClose = { if (!viewModel.saving) onClose() },
                onDelete = if (finishing) ({ viewModel.confirmDiscard = true }) else null,
                deleteLabel = stringResource(R.string.ride_discard),
            )
        },
        action = {
            PrimaryButton(
                text =
                    stringResource(
                        when {
                            viewModel.odometer.warning != null -> R.string.form_save_anyway
                            finishing -> R.string.ride_save
                            else -> R.string.form_save
                        },
                    ),
                icon = RevlogIcons.Check,
                onClick = { viewModel.save()?.let { focus.getValue(it).requestFocus() } },
            )
        },
    ) {
        if (vehicle == null) return@FormScaffold
        // Only a saved ride moves, and only with somewhere to move it
        if (viewModel.vehicleOptions.size > 1) {
            WrappingChoiceField(
                label = stringResource(R.string.ride_vehicle),
                options = viewModel.vehicleOptions,
                selected = viewModel.vehicleOptions.firstOrNull { it.id == vehicle.id },
                optionLabel = { it.name },
                onSelect = viewModel::selectVehicle,
            )
        }
        if (viewModel.manual) {
            DateWell(
                label = stringResource(R.string.form_date),
                date = viewModel.date,
                today = viewModel.today,
                pickerOpen = viewModel.datePickerOpen,
                onOpenPicker = { viewModel.datePickerOpen = it },
                onPick = { viewModel.date = it },
            )
            TextWell(
                label = stringResource(R.string.ride_distance),
                state = viewModel.distance,
                input = WellInput.Decimal,
                large = true,
                maxLength = 7,
                unit = stringResource(R.string.unit_km),
                note =
                    if (viewModel.distanceError) {
                        FieldNote.Error(stringResource(R.string.ride_distance_error))
                    } else {
                        null
                    },
                focusRequester = focus.getValue(RideField.Distance),
            )
            LaunchedEffect(Unit) { if (!viewModel.editing) focus.getValue(RideField.Distance).requestFocus() }
        } else {
            viewModel.stats?.let { stats ->
                FiguresPanel(
                    listOf(
                        Figure(
                            stringResource(R.string.km_value, formatRideKm(stats.distanceMetres)),
                            stringResource(R.string.ride_distance),
                        ),
                        Figure(durationText(stats.movingTime.seconds), stringResource(R.string.ride_moving_time)),
                        Figure(durationText(stats.duration.seconds), stringResource(R.string.ride_total_duration)),
                    ),
                )
            }
            TextWell(
                label = stringResource(R.string.ride_title),
                state = viewModel.title,
                maxLength = 80,
            )
            val field = viewModel.odometer
            val odometerNote = odometerNote(false, field.warning, field.lastReading, vehicle.startOdometerKm)
            TextWell(
                label = stringResource(R.string.ride_odometer_at_finish),
                state = field.km,
                input = WellInput.Digits,
                large = true,
                maxLength = 7,
                unit = stringResource(R.string.unit_km),
                // Optional, so the hint says so before the last reading
                note =
                    if (odometerNote is FieldNote.Hint) {
                        FieldNote.Hint(
                            stringResource(
                                R.string.joined_pair,
                                stringResource(R.string.ride_odometer_optional),
                                odometerNote.text,
                            ),
                        )
                    } else {
                        odometerNote
                    },
                focusRequester = focus.getValue(RideField.Odometer),
            )
            if (finishing && viewModel.endFix != null) {
                Panel {
                    SwitchRow(
                        title = stringResource(R.string.ride_save_parked),
                        help = stringResource(R.string.ride_save_parked_help),
                        checked = viewModel.saveParked,
                        onCheckedChange = { viewModel.saveParked = it },
                    )
                }
            }
        }
        if (viewModel.showNotes) {
            TextWell(
                label = stringResource(R.string.form_notes),
                state = viewModel.notes,
                multiLine = true,
                maxLength = RIDE_NOTE_MAX_LENGTH,
                focusRequester = notesFocus,
            )
            LaunchedEffect(Unit) { if (viewModel.notes.text.isEmpty()) notesFocus.requestFocus() }
        } else {
            PanelButton(
                text = stringResource(R.string.form_notes),
                icon = RevlogIcons.Plus,
                onClick = { viewModel.showNotes = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (viewModel.vehicleGone || viewModel.vehicleUnavailable) {
            Text(
                stringResource(
                    if (viewModel.vehicleGone) R.string.ride_vehicle_gone else R.string.ride_vehicle_unavailable,
                ),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.overdue,
            )
        }
    }
    if (viewModel.confirmDiscard) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.ride_discard),
            text = stringResource(R.string.ride_discard_text),
            onConfirm = viewModel::discard,
            onDismiss = { viewModel.confirmDiscard = false },
        )
    }
}
