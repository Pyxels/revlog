package de.revlog.app.ui.service

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/** Add or edit a service task: name, interval by distance and time, optional due-soon margin and notes. */
@Composable
fun TaskFormScreen(
    viewModel: TaskFormViewModel,
    onClose: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.saved) { if (viewModel.saved) currentOnDone() }
    val focus = remember { TaskField.entries.associateWith { FocusRequester() } }
    val notesFocus = remember { FocusRequester() }
    val vehicle = viewModel.vehicle
    FormScaffold(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
        header = {
            FormHeader(
                title = stringResource(if (viewModel.editing) R.string.task_edit else R.string.task_add),
                subtitle = vehicle?.let { vehicleFormSubtitle(it) },
                onClose = onClose,
                onDelete = if (viewModel.editing) ({ viewModel.confirmDelete = true }) else null,
                deleteLabel = stringResource(R.string.task_delete),
            )
        },
        action = {
            PrimaryButton(
                text = stringResource(R.string.form_save),
                icon = RevlogIcons.Check,
                onClick = { viewModel.save()?.let { focus.getValue(it).requestFocus() } },
            )
        },
    ) {
        if (vehicle == null) return@FormScaffold
        TextWell(
            label = stringResource(R.string.task_name),
            state = viewModel.name,
            note =
                if (viewModel.hasError(
                        TaskField.Name,
                    )
                ) {
                    FieldNote.Error(stringResource(R.string.task_name_error))
                } else {
                    null
                },
            focusRequester = focus.getValue(TaskField.Name),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberWell(
                state = viewModel.text(TaskField.IntervalKm),
                error = viewModel.hasError(TaskField.IntervalKm),
                errorText = R.string.task_interval_error,
                label = R.string.task_interval_km,
                unit = R.string.unit_km,
                focusRequester = focus.getValue(TaskField.IntervalKm),
                modifier = Modifier.weight(1f),
            )
            NumberWell(
                state = viewModel.text(TaskField.IntervalMonths),
                error = viewModel.hasError(TaskField.IntervalMonths),
                errorText = R.string.task_interval_error,
                label = R.string.task_interval_months,
                unit = R.string.unit_months,
                focusRequester = focus.getValue(TaskField.IntervalMonths),
                modifier = Modifier.weight(1f),
            )
        }
        if (viewModel.showMargin) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberWell(
                    state = viewModel.text(TaskField.WarnKm),
                    error = viewModel.hasError(TaskField.WarnKm),
                    errorText = R.string.task_warn_error,
                    label = R.string.task_warn_km,
                    unit = R.string.unit_km,
                    focusRequester = focus.getValue(TaskField.WarnKm),
                    modifier = Modifier.weight(1f),
                )
                NumberWell(
                    state = viewModel.text(TaskField.WarnDays),
                    error = viewModel.hasError(TaskField.WarnDays),
                    errorText = R.string.task_warn_error,
                    label = R.string.task_warn_days,
                    unit = R.string.unit_days,
                    focusRequester = focus.getValue(TaskField.WarnDays),
                    modifier = Modifier.weight(1f),
                )
            }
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
        if (!viewModel.showMargin || !viewModel.showNotes) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!viewModel.showMargin) {
                    PanelButton(
                        text = stringResource(R.string.task_margin),
                        icon = RevlogIcons.Plus,
                        onClick = { viewModel.showMargin = true },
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
    }
    if (viewModel.confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.task_delete),
            text = stringResource(R.string.task_delete_text),
            onConfirm = viewModel::delete,
            onDismiss = { viewModel.confirmDelete = false },
        )
    }
}

@Composable
private fun NumberWell(
    state: TextFieldState,
    error: Boolean,
    @StringRes errorText: Int,
    @StringRes label: Int,
    @StringRes unit: Int,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    TextWell(
        label = stringResource(label),
        state = state,
        modifier = modifier,
        input = WellInput.Digits,
        maxLength = 6,
        unit = stringResource(unit),
        note = if (error) FieldNote.Error(stringResource(errorText)) else null,
        focusRequester = focusRequester,
    )
}
