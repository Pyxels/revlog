package de.revlog.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.feedback.FeedbackButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** Header of a screen outside the vehicle tabs: a leading navigation button, the title and the Feedback button. */
@Composable
fun ScreenHeader(
    title: String,
    navigationIcon: ImageVector,
    navigationLabel: String,
    onNavigate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 4.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevlogIconButton(icon = navigationIcon, contentDescription = navigationLabel, onClick = onNavigate)
        Text(
            text = title.uppercase(),
            style = RevlogTheme.typography.screenTitle,
            color = RevlogTheme.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        FeedbackButton()
    }
}

/**
 * Header of a detail screen: back, the title with a subtitle beside it, and the "more" menu with [actions] and
 * Settings last when [onOpenSettings] is given (no menu for a read-only view, which has no actions).
 */
@Composable
fun DetailHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: List<MenuAction>,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevlogIconButton(RevlogIcons.Back, stringResource(R.string.navigate_back), onBack)
        Text(
            text = title.uppercase(),
            style = RevlogTheme.typography.cardTitle,
            color = RevlogTheme.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        Text(
            text = subtitle.uppercase(),
            style = RevlogTheme.typography.labelWide,
            color = RevlogTheme.colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 6.dp),
        )
        if (actions.isNotEmpty()) {
            MoreMenu(if (onOpenSettings == null) actions else actions + settingsAction(onOpenSettings))
        }
        FeedbackButton()
    }
}
