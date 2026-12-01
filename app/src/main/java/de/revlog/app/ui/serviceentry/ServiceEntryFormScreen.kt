package de.revlog.app.ui.serviceentry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import de.revlog.app.ui.attachment.AttachmentsField
import de.revlog.app.ui.components.ChoiceField
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.MultiChoiceField
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.odometer.odometerNote
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/**
 * Log or edit a service: date, odometer with the neighbour check, the tasks performed, cost, workshop or DIY, and
 * a note that starts collapsed.
 */
@Composable
fun ServiceEntryFormScreen(
    viewModel: ServiceEntryFormViewModel,
    onClose: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.saved) { if (viewModel.saved) currentOnDone() }
    val focus = remember { EntryField.entries.associateWith { FocusRequester() } }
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
                title =
                    stringResource(
                        if (viewModel.editing) R.string.entry_edit_service else R.string.entry_add_service,
                    ),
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
            focusRequester = focus.getValue(EntryField.Odometer),
        )
        MultiChoiceField(
            label = stringResource(R.string.entry_tasks),
            options = viewModel.tasks,
            selected = viewModel.tasks.filterTo(mutableSetOf()) { it.id in viewModel.selected },
            optionLabel = { it.name },
            onToggle = { viewModel.toggle(it.id) },
            note = if (viewModel.tasks.isEmpty()) FieldNote.Hint(stringResource(R.string.entry_tasks_none)) else null,
        )
        TextWell(
            label = stringResource(R.string.entry_cost),
            state = viewModel.cost,
            input = WellInput.Decimal,
            large = true,
            maxLength = 12,
            unit = stringResource(R.string.unit_eur),
            note = if (viewModel.costError) FieldNote.Error(stringResource(R.string.entry_cost_error)) else null,
            focusRequester = focus.getValue(EntryField.Cost),
        )
        ChoiceField(
            label = stringResource(R.string.entry_done_by),
            options = listOf(false, true),
            selected = viewModel.diy,
            optionLabel = { stringResource(if (it) R.string.entry_diy else R.string.entry_workshop) },
            onSelect = { viewModel.diy = it },
        )
        if (!viewModel.diy) {
            TextWell(label = stringResource(R.string.entry_workshop_name), state = viewModel.workshop)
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
        } else {
            PanelButton(
                text = stringResource(R.string.form_notes),
                icon = RevlogIcons.Plus,
                onClick = { viewModel.showNotes = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AttachmentsField(viewModel.attachments)
        LaunchedEffect(Unit) { if (!viewModel.editing) focus.getValue(EntryField.Odometer).requestFocus() }
    }
}
