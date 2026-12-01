package de.revlog.app.ui.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.data.Vehicle
import de.revlog.app.format.formatCents
import de.revlog.app.format.formatDate
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.components.bottomHairline
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleSubtitle
import java.time.ZoneId

/** Sold or replaced vehicles, each with a way back into the garage. */
@Composable
fun ArchivedVehiclesScreen(
    viewModel: ArchivedVehiclesViewModel,
    onBack: () -> Unit,
    onOpenHistory: (vehicleId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.archived_title),
            navigationIcon = RevlogIcons.Back,
            navigationLabel = stringResource(R.string.navigate_back),
            onNavigate = onBack,
        )
        val list = vehicles ?: return@Column
        if (list.isEmpty()) {
            Placeholder(
                title = stringResource(R.string.archived_title),
                body = stringResource(R.string.archived_empty),
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
                items(list, key = { it.id }) { vehicle ->
                    ArchivedRow(
                        vehicle = vehicle,
                        onOpen = { onOpenHistory(vehicle.id) },
                        onRestore = { viewModel.restore(vehicle.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchivedRow(
    vehicle: Vehicle,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val line = RevlogTheme.colors.line
    val hairline = RevlogTheme.shapes.hairline
    val openLabel = stringResource(R.string.archived_open_history, vehicle.name)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
                .bottomHairline()
                .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .background(RevlogTheme.colors.panel, RevlogTheme.shapes.tile)
                    .border(hairline, line, RevlogTheme.shapes.tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                RevlogIcons.Archive,
                contentDescription = null,
                tint = RevlogTheme.colors.text,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = vehicle.name,
                style = RevlogTheme.typography.body,
                color = RevlogTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = vehicleSubtitle(vehicle).uppercase(),
                style = RevlogTheme.typography.label,
                color = RevlogTheme.colors.muted,
            )
            Text(
                text = archiveSummary(vehicle),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
            )
        }
        RestoreButton(name = vehicle.name, onClick = onRestore)
    }
}

/** "Sold 12 Mar 2026 for 4,500.00 EUR", or when it was archived if no sale was recorded. */
@Composable
private fun archiveSummary(vehicle: Vehicle): String {
    val price = vehicle.salePriceCents?.let { stringResource(R.string.money_eur, formatCents(it)) }
    return when {
        vehicle.saleDate != null && price != null -> {
            stringResource(R.string.archived_sold_on_for, formatDate(vehicle.saleDate), price)
        }

        vehicle.saleDate != null -> {
            stringResource(R.string.archived_sold_on, formatDate(vehicle.saleDate))
        }

        price != null -> {
            stringResource(R.string.archived_sold_for, price)
        }

        else -> {
            val archivedOn = vehicle.archivedAt?.atZone(ZoneId.systemDefault())?.toLocalDate()
            archivedOn?.let { stringResource(R.string.archived_on, formatDate(it)) }.orEmpty()
        }
    }
}

@Composable
private fun RestoreButton(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.archived_restore_label, name)
    PanelButton(
        text = stringResource(R.string.archived_restore),
        icon = null,
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = label },
    )
}
