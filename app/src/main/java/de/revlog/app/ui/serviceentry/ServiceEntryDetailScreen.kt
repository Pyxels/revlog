package de.revlog.app.ui.serviceentry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.format.formatCents
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatWeekdayDate
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.DetailHeader
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.bottomHairline
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/**
 * A service entry: its facts as label and value rows, the note as a block. Edit and delete sit behind "more",
 * which a read-only view (archived vehicle) leaves out. [onDone] follows a delete.
 */
@Composable
fun ServiceEntryDetailScreen(
    viewModel: ServiceEntryDetailViewModel,
    readOnly: Boolean,
    onBack: () -> Unit,
    onEdit: (vehicleId: Long, entryId: Long) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.deleted) { if (viewModel.deleted) currentOnDone() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        val current = state ?: return@Column
        val details = current.details
        val entry = details.entry
        DetailHeader(
            title = entryTitle(details),
            subtitle =
                stringResource(
                    R.string.joined_pair,
                    stringResource(R.string.entry_kind_service),
                    current.vehicle.name,
                ),
            onBack = onBack,
            actions =
                if (readOnly) {
                    emptyList()
                } else {
                    listOf(
                        MenuAction(
                            RevlogIcons.Edit,
                            stringResource(R.string.entry_edit),
                        ) { onEdit(entry.vehicleId, entry.id) },
                        MenuAction(RevlogIcons.Trash, stringResource(R.string.entry_delete)) {
                            viewModel.confirmDelete =
                                true
                        },
                    )
                },
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    formatWeekdayDate(details.date),
                    style = RevlogTheme.typography.body,
                    color = RevlogTheme.colors.text,
                )
                Text(
                    stringResource(R.string.km_value, formatKm(details.km)),
                    style = RevlogTheme.typography.numberSmall,
                    color = RevlogTheme.colors.muted,
                )
            }
            FactPanel {
                FactRow(
                    label = stringResource(R.string.entry_tasks),
                    value = details.tasks.joinToString("\n") { it.name }.ifEmpty { null },
                )
                FactRow(
                    label = stringResource(R.string.entry_cost),
                    value = entry.costCents?.let { stringResource(R.string.money_eur, formatCents(it)) },
                    numeric = true,
                )
                FactRow(label = stringResource(R.string.entry_done_by), value = doneByText(entry))
                NoteBlock(entry.notes)
            }
        }
    }
    if (viewModel.confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.entry_delete),
            text = stringResource(R.string.entry_delete_text),
            onConfirm = viewModel::delete,
            onDismiss = { viewModel.confirmDelete = false },
        )
    }
}

@Composable
private fun FactPanel(content: @Composable ColumnScope.() -> Unit) {
    val shape = RevlogTheme.shapes.panel
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(RevlogTheme.colors.panel, shape)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .padding(horizontal = 16.dp),
        content = content,
    )
}

/** A label and its value; an empty value reads "Not recorded". */
@Composable
private fun FactRow(
    label: String,
    value: String?,
    numeric: Boolean = false,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .bottomHairline()
                .padding(vertical = 12.dp)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), style = RevlogTheme.typography.label, color = RevlogTheme.colors.muted)
        Text(
            text = value ?: stringResource(R.string.not_recorded),
            style =
                when {
                    value == null -> RevlogTheme.typography.bodySmall
                    numeric -> RevlogTheme.typography.numberSmall
                    else -> RevlogTheme.typography.body
                },
            color = if (value == null) RevlogTheme.colors.muted else RevlogTheme.colors.text,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NoteBlock(note: String?) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 14.dp)
                .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.form_notes).uppercase(),
            style = RevlogTheme.typography.label,
            color = RevlogTheme.colors.muted,
        )
        Text(
            text = note ?: stringResource(R.string.not_recorded),
            style = if (note == null) RevlogTheme.typography.bodySmall else RevlogTheme.typography.bodyLong,
            color = if (note == null) RevlogTheme.colors.muted else RevlogTheme.colors.text,
        )
    }
}
