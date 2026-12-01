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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.components.RevlogIconButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** Vehicle header: the name opens the garage, the "more" button holds the vehicle actions. */
@Composable
fun VehicleHeader(
    name: String,
    subtitle: String,
    onOpenGarage: () -> Unit,
    onOpenSettings: () -> Unit,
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
            Text(text = name, style = RevlogTheme.typography.vehicleName, color = RevlogTheme.colors.text)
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
            modifier = Modifier.weight(1f),
        )
        MoreMenu(onOpenSettings = onOpenSettings)
    }
}

@Composable
private fun MoreMenu(onOpenSettings: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        RevlogIconButton(
            icon = RevlogIcons.More,
            contentDescription = stringResource(R.string.more_options),
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RevlogTheme.shapes.panel,
            containerColor = RevlogTheme.colors.panel,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(RevlogTheme.shapes.hairline, RevlogTheme.colors.line),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_title), style = RevlogTheme.typography.body) },
                leadingIcon = { Icon(RevlogIcons.Settings, contentDescription = null) },
                onClick = {
                    expanded = false
                    onOpenSettings()
                },
            )
        }
    }
}
