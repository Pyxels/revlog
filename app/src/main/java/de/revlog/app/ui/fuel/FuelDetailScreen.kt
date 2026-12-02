package de.revlog.app.ui.fuel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.data.toFillUp
import de.revlog.app.format.formatCents
import de.revlog.app.format.formatConsumption
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatLitres
import de.revlog.app.format.formatPricePerLitre
import de.revlog.app.format.formatWeekdayDate
import de.revlog.app.fuel.pricePerLitreCents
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
 * A fill-up: its facts as label and value rows (consumption only when it closes a full-to-full segment), the note
 * as a block. Edit and delete sit behind "more", which a read-only view (archived vehicle) leaves out. [onDone]
 * follows a delete.
 */
@Composable
fun FuelDetailScreen(
    viewModel: FuelDetailViewModel,
    readOnly: Boolean,
    onBack: () -> Unit,
    onEdit: (vehicleId: Long, entryId: Long) -> Unit,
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
        val details = current.details
        val entry = details.entry
        DetailHeader(
            title = stringResource(R.string.fuel_fill_up),
            subtitle =
                stringResource(
                    R.string.joined_pair,
                    stringResource(R.string.entry_kind_fuel),
                    current.vehicle.name,
                ),
            onBack = onBack,
            actions =
                if (readOnly) {
                    emptyList()
                } else {
                    listOf(
                        MenuAction(RevlogIcons.Edit, stringResource(R.string.entry_edit)) {
                            onEdit(entry.vehicleId, entry.id)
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
                    label = stringResource(R.string.fuel_litres),
                    value = stringResource(R.string.litres_value, formatLitres(entry.millilitres)),
                    numeric = true,
                )
                FactRow(
                    label = stringResource(R.string.fuel_price),
                    value = stringResource(R.string.money_eur, formatCents(entry.totalPriceCents)),
                    numeric = true,
                )
                FactRow(
                    label = stringResource(R.string.fuel_eur_per_litre),
                    value = pricePerLitreCents(details.toFillUp())?.let { formatPricePerLitre(it) },
                    numeric = true,
                )
                FactRow(
                    label = stringResource(R.string.fuel_tank),
                    value = stringResource(if (entry.fullTank) R.string.fuel_tank_full else R.string.fuel_tank_partial),
                )
                if (entry.missedPrevious) {
                    FactRow(
                        label = stringResource(R.string.fuel_gap),
                        value = stringResource(R.string.fuel_gap_missed),
                    )
                }
                current.consumption?.let {
                    FactRow(
                        label = stringResource(R.string.fuel_consumption),
                        value = stringResource(R.string.consumption_value, formatConsumption(it)),
                        numeric = true,
                    )
                }
                FactRow(label = stringResource(R.string.fuel_station), value = entry.station)
                NoteBlock(entry.notes)
            }
            AttachmentsSection(attachments, onOpenPhoto)
        }
    }
    if (viewModel.confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.entry_delete),
            text = stringResource(R.string.fuel_delete_text),
            onConfirm = viewModel::delete,
            onDismiss = { viewModel.confirmDelete = false },
        )
    }
}
