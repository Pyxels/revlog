package de.revlog.app.ui.vehicle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.components.RevlogIconButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** Vehicle header: the name opens the garage, the "more" button the vehicle actions. */
@Composable
fun VehicleHeader(
    name: String,
    subtitle: String,
    onOpenGarage: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 8.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val switchLabel = stringResource(R.string.vehicle_switch, name)
        Row(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .height(48.dp)
                    .clip(RevlogTheme.shapes.button)
                    .clickable(role = Role.Button, onClick = onOpenGarage)
                    .semantics(mergeDescendants = true) {
                        contentDescription = switchLabel
                        heading()
                    }.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = RevlogTheme.typography.vehicleName,
                color = RevlogTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = RevlogIcons.ChevronDown,
                contentDescription = null,
                tint = RevlogTheme.colors.accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = subtitle.uppercase(),
            style = RevlogTheme.typography.labelWide,
            color = RevlogTheme.colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        VehicleMenu(onEdit = onEdit, onArchive = onArchive)
    }
}

@Composable
private fun VehicleMenu(
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        RevlogIconButton(RevlogIcons.More, stringResource(R.string.more_options), onClick = { open = true })
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RevlogTheme.shapes.panel,
            containerColor = RevlogTheme.colors.panel,
            border = BorderStroke(RevlogTheme.shapes.hairline, RevlogTheme.colors.line),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            MenuItem(RevlogIcons.Edit, stringResource(R.string.vehicle_edit)) {
                open = false
                onEdit()
            }
            MenuItem(RevlogIcons.Archive, stringResource(R.string.vehicle_archive)) {
                open = false
                onArchive()
            }
        }
    }
}

@Composable
private fun MenuItem(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text, style = RevlogTheme.typography.body, color = RevlogTheme.colors.text) },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = RevlogTheme.colors.text, modifier = Modifier.size(20.dp))
        },
        onClick = onClick,
    )
}
