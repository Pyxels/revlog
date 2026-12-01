package de.revlog.app.ui.expense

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
import de.revlog.app.costs.ExpenseCategory
import de.revlog.app.ui.attachment.AttachmentsField
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.components.WrappingChoiceField
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/** Log or edit an expense: date, category, amount, and a note that starts collapsed. [onDone] gets its id. */
@Composable
fun ExpenseFormScreen(
    viewModel: ExpenseFormViewModel,
    onClose: () -> Unit,
    onDone: (expenseId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.savedId) { viewModel.savedId?.let { currentOnDone(it) } }
    val focus = remember { ExpenseField.entries.associateWith { FocusRequester() } }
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
                title = stringResource(if (viewModel.editing) R.string.expense_edit else R.string.expense_add),
                subtitle = vehicle?.let { vehicleFormSubtitle(it) },
                onClose = onClose,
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
        DateWell(
            label = stringResource(R.string.form_date),
            date = viewModel.date,
            today = viewModel.today,
            pickerOpen = viewModel.datePickerOpen,
            onOpenPicker = { viewModel.datePickerOpen = it },
            onPick = { viewModel.date = it },
        )
        WrappingChoiceField(
            label = stringResource(R.string.expense_category),
            options = ExpenseCategory.entries,
            selected = viewModel.category,
            optionLabel = { stringResource(it.label) },
            onSelect = { viewModel.category = it },
            note =
                if (viewModel.hasError(ExpenseField.Category)) {
                    FieldNote.Error(stringResource(R.string.expense_category_error))
                } else {
                    null
                },
            focusRequester = focus.getValue(ExpenseField.Category),
        )
        TextWell(
            label = stringResource(R.string.expense_amount),
            state = viewModel.amount,
            input = WellInput.Decimal,
            large = true,
            maxLength = 12,
            unit = stringResource(R.string.unit_eur),
            note =
                if (viewModel.hasError(ExpenseField.Amount)) {
                    FieldNote.Error(stringResource(R.string.expense_amount_error))
                } else {
                    null
                },
            focusRequester = focus.getValue(ExpenseField.Amount),
        )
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
    }
}
