package de.revlog.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** One entry of a [MoreMenu] or [PanelMenu]. */
data class MenuAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

/** The Settings entry, last in every "more" menu. */
@Composable
fun settingsAction(onOpenSettings: () -> Unit): MenuAction =
    MenuAction(RevlogIcons.Settings, stringResource(R.string.settings_title), onOpenSettings)

/** The "more" button of a header and the menu it opens. */
@Composable
fun MoreMenu(
    actions: List<MenuAction>,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        RevlogIconButton(RevlogIcons.More, stringResource(R.string.more_options), onClick = { open = true })
        PanelMenu(expanded = open, onDismiss = { open = false }, actions = actions)
    }
}

/** A dropdown menu in panel style, anchored to the enclosing box. Picking an entry closes it. */
@Composable
fun PanelMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    actions: List<MenuAction>,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RevlogTheme.shapes.panel,
        containerColor = RevlogTheme.colors.panel,
        border = BorderStroke(RevlogTheme.shapes.hairline, RevlogTheme.colors.line),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        actions.forEach { action ->
            DropdownMenuItem(
                text = { Text(action.label, style = RevlogTheme.typography.body, color = RevlogTheme.colors.text) },
                leadingIcon = {
                    Icon(
                        action.icon,
                        contentDescription = null,
                        tint = RevlogTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                },
                onClick = {
                    onDismiss()
                    action.onClick()
                },
            )
        }
    }
}
