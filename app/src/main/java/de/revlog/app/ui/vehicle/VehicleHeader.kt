package de.revlog.app.ui.vehicle

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.MoreMenu
import de.revlog.app.ui.components.settingsAction
import de.revlog.app.ui.feedback.FeedbackButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** Vehicle header: the name opens the garage, the "more" button the vehicle actions and Settings. */
@Composable
fun VehicleHeader(
    name: String,
    subtitle: String,
    onOpenGarage: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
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
        MoreMenu(
            listOf(
                MenuAction(RevlogIcons.Edit, stringResource(R.string.vehicle_edit), onEdit),
                MenuAction(RevlogIcons.Archive, stringResource(R.string.vehicle_archive), onArchive),
                settingsAction(onOpenSettings),
            ),
        )
        FeedbackButton()
    }
}
