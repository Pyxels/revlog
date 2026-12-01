package de.revlog.app.ui.garage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** The vehicle switcher. For now only the way into settings; the vehicle cards come with the vehicles. */
@Composable
fun GarageScreen(
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.garage_title),
            navigationIcon = RevlogIcons.Close,
            navigationLabel = stringResource(R.string.garage_close),
            onNavigate = onClose,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
        ) {
            Placeholder(stringResource(R.string.garage_title), Modifier.weight(1f))
            SettingsRow(onClick = onOpenSettings)
        }
    }
}

@Composable
private fun SettingsRow(onClick: () -> Unit) {
    val shape = RevlogTheme.shapes.panel
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .height(64.dp)
                .padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = RevlogIcons.Settings,
            contentDescription = null,
            tint = RevlogTheme.colors.text,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.settings_title),
                style = RevlogTheme.typography.body,
                color = RevlogTheme.colors.text,
            )
            Text(
                text = stringResource(R.string.settings_summary),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
            )
        }
        Icon(
            imageVector = RevlogIcons.ChevronRight,
            contentDescription = null,
            tint = RevlogTheme.colors.muted,
            modifier = Modifier.size(20.dp),
        )
    }
}
