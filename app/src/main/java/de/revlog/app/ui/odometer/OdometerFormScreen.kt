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
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/**
 * Date and odometer value; a value that does not fit its neighbours warns and is saved on confirmation. An edited
 * reading can also be deleted.
 */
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
    val field = viewModel.field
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
                        if (viewModel.editing) R.string.odometer_edit_title else R.string.odometer_update_title,
                    ),
                subtitle = vehicle?.let { vehicleFormSubtitle(it) },
                onClose = onClose,
                onDelete = if (viewModel.editing) ({ viewModel.confirmDelete = true }) else null,
                deleteLabel = stringResource(R.string.odometer_delete),
            )
        },
        action = {
            PrimaryButton(
                text = stringResource(if (field.warning != null) R.string.form_save_anyway else R.string.form_save),
                icon = RevlogIcons.Check,
                onClick = { if (viewModel.save() != SaveOutcome.Saving) kmFocus.requestFocus() },
            )
        },
    ) {
        if (vehicle == null) return@FormScaffold
        DateWell(
            label = stringResource(R.string.form_date),
            date = field.date,
            today = viewModel.today,
            pickerOpen = viewModel.datePickerOpen,
            onOpenPicker = { viewModel.datePickerOpen = it },
            onPick = { field.date = it },
        )
        TextWell(
            label = stringResource(R.string.odometer_title),
            state = field.km,
            input = WellInput.Digits,
            large = true,
            maxLength = 7,
            unit = stringResource(R.string.unit_km),
            note = odometerNote(field.missingValue, field.warning, field.lastReading, vehicle.startOdometerKm),
            focusRequester = kmFocus,
        )
        LaunchedEffect(Unit) { if (!viewModel.editing) kmFocus.requestFocus() }
    }
    if (viewModel.confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.odometer_delete),
            text = stringResource(R.string.odometer_delete_text),
            onConfirm = viewModel::delete,
            onDismiss = { viewModel.confirmDelete = false },
        )
    }
}
