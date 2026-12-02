package de.revlog.app.ui.expense

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.format.formatCents
import de.revlog.app.format.formatWeekdayDate
import de.revlog.app.ui.attachment.AttachmentsSection
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.DetailHeader
import de.revlog.app.ui.components.FactPanel
import de.revlog.app.ui.components.FactRow
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.NoteBlock
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/**
 * An expense: date, category and amount as label and value rows, the note as a block. Edit, duplicate (a copy dated
 * today) and delete sit behind "more", which a read-only view (archived vehicle) leaves out. [onDone] follows a
 * delete.
 */
@Composable
fun ExpenseDetailScreen(
    viewModel: ExpenseDetailViewModel,
    readOnly: Boolean,
    onBack: () -> Unit,
    onEdit: (vehicleId: Long, entryId: Long) -> Unit,
    onDuplicate: (vehicleId: Long, entryId: Long) -> Unit,
    onDone: () -> Unit,
    onOpenPhoto: (file: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.deleted) { if (viewModel.deleted) currentOnDone() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        val current = state ?: return@Column
        val expense = current.expense
        DetailHeader(
            title = stringResource(expense.category.label),
            subtitle =
                stringResource(
                    R.string.joined_pair,
                    stringResource(R.string.entry_kind_expense),
                    current.vehicle.name,
                ),
            onBack = onBack,
            actions =
                if (readOnly) {
                    emptyList()
                } else {
                    listOf(
                        MenuAction(RevlogIcons.Edit, stringResource(R.string.entry_edit)) {
                            onEdit(expense.vehicleId, expense.id)
                        },
                        MenuAction(RevlogIcons.Duplicate, stringResource(R.string.expense_duplicate)) {
                            onDuplicate(expense.vehicleId, expense.id)
                        },
                        MenuAction(RevlogIcons.Trash, stringResource(R.string.entry_delete)) {
                            viewModel.confirmDelete = true
                        },
                    )
                },
            onOpenSettings = onOpenSettings,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                formatWeekdayDate(expense.date),
                style = RevlogTheme.typography.body,
                color = RevlogTheme.colors.text,
            )
            FactPanel {
                FactRow(
                    label = stringResource(R.string.expense_category),
                    value = stringResource(expense.category.label),
                )
                FactRow(
                    label = stringResource(R.string.expense_amount),
                    value = stringResource(R.string.money_eur, formatCents(expense.amountCents)),
                    numeric = true,
                )
                NoteBlock(expense.notes)
            }
            AttachmentsSection(attachments, onOpenPhoto)
        }
    }
    if (viewModel.confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.entry_delete),
            text = stringResource(R.string.expense_delete_text),
            onConfirm = viewModel::delete,
            onDismiss = { viewModel.confirmDelete = false },
        )
    }
}
