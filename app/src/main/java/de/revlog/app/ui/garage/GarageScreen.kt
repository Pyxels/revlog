package de.revlog.app.ui.garage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.attachment.FileKind
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatKm
import de.revlog.app.service.TaskItem
import de.revlog.app.ui.attachment.AttachmentTile
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelDivider
import de.revlog.app.ui.components.PanelRow
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.feedback.FeedbackButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.service.TaskRow
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleSubtitle
import de.revlog.app.ui.vehicle.vehicleTyres

/**
 * The vehicle switcher: a card per vehicle of the garage, adding a vehicle, settings and the archived vehicles.
 * Tapping a card makes that vehicle the current one, then calls [onSelect]. Without [onClose] it is the
 * first-run screen of an empty garage.
 */
@Composable
fun GarageScreen(
    viewModel: GarageViewModel,
    onClose: (() -> Unit)?,
    onSelect: () -> Unit,
    onAddVehicle: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        if (onClose != null) {
            ScreenHeader(
                title = stringResource(R.string.garage_title),
                navigationIcon = RevlogIcons.Close,
                navigationLabel = stringResource(R.string.garage_close),
                onNavigate = onClose,
            )
        } else {
            // First run: nothing to close, so the title takes the place of the close button
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.garage_title).uppercase(),
                    style = RevlogTheme.typography.screenTitle,
                    color = RevlogTheme.colors.text,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                FeedbackButton()
            }
        }
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.loaded) {
                    if (state.cards.isEmpty()) {
                        EmptyGarage()
                    } else {
                        VehiclesHeading(state.overdueCount, state.dueSoonCount)
                        state.cards.forEach { card ->
                            VehicleCard(card, onClick = { viewModel.select(card.vehicle.id, onSelect) })
                        }
                    }
                    OutlineButton(
                        text = stringResource(R.string.garage_add_vehicle),
                        icon = RevlogIcons.Plus,
                        onClick = onAddVehicle,
                    )
                }
            }
            SettingsPanel(
                archivedCount = state.archivedCount,
                onOpenSettings = onOpenSettings,
                onOpenArchive = onOpenArchive,
            )
        }
    }
}

/** "Vehicles", and on the right how many vehicles have an overdue or due soon task as their most urgent. */
@Composable
private fun VehiclesHeading(
    overdue: Int,
    dueSoon: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.garage_vehicles).uppercase(),
            style = RevlogTheme.typography.section,
            color = RevlogTheme.colors.muted,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (overdue > 0) {
            Text(
                text = pluralStringResource(R.plurals.garage_overdue, overdue, overdue).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.overdue,
            )
        }
        if (overdue > 0 && dueSoon > 0) {
            Text(
                text = stringResource(R.string.separator_dot),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        if (dueSoon > 0) {
            Text(
                text = pluralStringResource(R.plurals.garage_due_soon, dueSoon, dueSoon).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.accent,
            )
        }
    }
}

@Composable
private fun EmptyGarage(modifier: Modifier = Modifier) {
    val shape = RevlogTheme.shapes.panel
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.garage_empty_title).uppercase(),
            style = RevlogTheme.typography.section,
            color = RevlogTheme.colors.muted,
        )
        Text(
            text = stringResource(R.string.garage_empty_body),
            style = RevlogTheme.typography.bodyLong,
            color = RevlogTheme.colors.text,
        )
    }
}

@Composable
private fun VehicleCard(
    card: GarageCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RevlogTheme.shapes.panel
    val vehicle = card.vehicle
    val currentLabel = stringResource(R.string.garage_current)
    val switchLabel = stringResource(R.string.garage_switch_to)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(
                    RevlogTheme.shapes.hairline,
                    if (card.isCurrent) RevlogTheme.colors.accent else RevlogTheme.colors.line,
                    shape,
                ).clickable(role = Role.Button, onClickLabel = switchLabel, onClick = onClick)
                .semantics { if (card.isCurrent) stateDescription = currentLabel }
                .padding(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            vehicle.photoFile?.let { AttachmentTile(it, FileKind.Jpeg, size = 56.dp) }
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(32.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = vehicle.name,
                        style = RevlogTheme.typography.cardTitle,
                        color = RevlogTheme.colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (card.isCurrent) {
                        CurrentBadge()
                    } else {
                        Icon(
                            RevlogIcons.ChevronRight,
                            contentDescription = null,
                            tint = RevlogTheme.colors.muted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Text(
                    text = vehicleSubtitle(vehicle).uppercase(),
                    style = RevlogTheme.typography.labelWide,
                    color = RevlogTheme.colors.muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
                vehicleTyres(vehicle)?.let {
                    Text(
                        text = it,
                        style = RevlogTheme.typography.bodySmall,
                        color = RevlogTheme.colors.muted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = formatKm(card.currentReading?.km ?: vehicle.startOdometerKm),
                style = RevlogTheme.typography.numberMedium,
                color = RevlogTheme.colors.text,
            )
            Text(
                text = stringResource(R.string.unit_km).uppercase(),
                style = RevlogTheme.typography.labelWide,
                color = RevlogTheme.colors.muted,
                modifier = Modifier.padding(start = 6.dp, bottom = 3.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text =
                    card.currentReading
                        ?.let { stringResource(R.string.odometer_read_on, formatDate(it.date)) }
                        ?: stringResource(R.string.odometer_starting_value),
                style = RevlogTheme.typography.labelWide,
                color = RevlogTheme.colors.muted,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        card.mostUrgent?.let { MostUrgent(it) }
    }
}

/** The slot below the odometer: the vehicle's most urgent task as a compact task row. */
@Composable
private fun MostUrgent(
    item: TaskItem,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Spacer(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .height(RevlogTheme.shapes.hairline)
                .background(RevlogTheme.colors.line),
        )
        Text(
            text = stringResource(R.string.garage_most_urgent).uppercase(),
            style = RevlogTheme.typography.labelWide,
            color = RevlogTheme.colors.muted,
            modifier = Modifier.padding(top = 14.dp),
        )
        TaskRow(item, Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun CurrentBadge(modifier: Modifier = Modifier) {
    val shape = RevlogTheme.shapes.well
    Row(
        modifier =
            modifier
                .height(24.dp)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.accent, shape)
                .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            RevlogIcons.Check,
            contentDescription = null,
            tint = RevlogTheme.colors.accent,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.garage_current).uppercase(),
            style = RevlogTheme.typography.labelWide,
            color = RevlogTheme.colors.accent,
        )
    }
}

/** Settings, and the archived vehicles once there are any. */
@Composable
private fun SettingsPanel(
    archivedCount: Int,
    onOpenSettings: () -> Unit,
    onOpenArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(modifier) {
        PanelRow(
            icon = RevlogIcons.Settings,
            title = stringResource(R.string.settings_title),
            summary = stringResource(R.string.settings_summary),
            onClick = onOpenSettings,
        )
        if (archivedCount > 0) {
            PanelDivider()
            PanelRow(
                icon = RevlogIcons.Archive,
                title = stringResource(R.string.archived_title),
                summary = stringResource(R.string.archived_summary),
                count = archivedCount,
                onClick = onOpenArchive,
            )
        }
    }
}
