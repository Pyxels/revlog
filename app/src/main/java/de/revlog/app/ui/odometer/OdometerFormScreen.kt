package de.revlog.app.ui.odometer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import de.revlog.app.R
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatKm
import de.revlog.app.odometer.ReadingCheck
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/** Date and odometer value; a value that does not fit its neighbours warns and is saved on confirmation. */
@Composable
fun OdometerFormScreen(
    viewModel: OdometerFormViewModel,
    onClose: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.saved) { if (viewModel.saved) currentOnDone() }
    val kmFocus = remember { FocusRequester() }
    val vehicle = viewModel.vehicle
    FormScaffold(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
        header = {
            FormHeader(
                title = stringResource(R.string.odometer_update_title),
                subtitle = vehicle?.let { vehicleFormSubtitle(it) },
                onClose = onClose,
            )
        },
        action = {
            PrimaryButton(
                text = stringResource(if (viewModel.warningShown) R.string.form_save_anyway else R.string.form_save),
                icon = RevlogIcons.Check,
                onClick = { if (viewModel.save() != SaveOutcome.Saving) kmFocus.requestFocus() },
            )
        },
    ) {
        if (vehicle == null) return@FormScaffold
        DateWell(
            label = stringResource(R.string.form_date),
            date = viewModel.date,
            today = viewModel.today,
            pickerOpen = viewModel.datePickerOpen,
            onOpenPicker = { viewModel.datePickerOpen = it },
            onPick = { viewModel.date = it },
        )
        TextWell(
            label = stringResource(R.string.odometer_title),
            state = viewModel.km,
            input = WellInput.Digits,
            large = true,
            maxLength = 7,
            unit = stringResource(R.string.unit_km),
            note = odometerNote(viewModel, vehicle.startOdometerKm),
            focusRequester = kmFocus,
        )
        LaunchedEffect(Unit) { kmFocus.requestFocus() }
    }
}

@Composable
private fun odometerNote(
    viewModel: OdometerFormViewModel,
    startKm: Int,
): FieldNote {
    if (viewModel.missingValue) return FieldNote.Error(stringResource(R.string.odometer_missing))
    if (viewModel.warningShown) {
        return FieldNote.Warning(
            when (val check = viewModel.check) {
                is ReadingCheck.BelowPrevious -> {
                    stringResource(
                        R.string.odometer_warning_below_previous,
                        formatKm(check.previous.km),
                        formatDate(check.previous.date),
                    )
                }

                is ReadingCheck.AboveNext -> {
                    stringResource(
                        R.string.odometer_warning_above_next,
                        formatKm(check.next.km),
                        formatDate(check.next.date),
                    )
                }

                is ReadingCheck.BelowStart -> {
                    stringResource(R.string.odometer_warning_below_start, formatKm(check.startKm))
                }

                ReadingCheck.Fits -> {
                    ""
                }
            },
        )
    }
    val current = viewModel.current
    return FieldNote.Hint(
        if (current != null) {
            stringResource(R.string.odometer_last_reading, formatKm(current.km), formatDate(current.date))
        } else {
            stringResource(R.string.odometer_start_reading, formatKm(startKm))
        },
    )
}
