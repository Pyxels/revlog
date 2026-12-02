package de.revlog.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/**
 * The shown period ([text], e.g. a year) between a previous and a next button; a button without a period to go to
 * ([onPrevious] or [onNext] null) is dimmed and disabled. The descriptions are what a screen reader says for them.
 */
@Composable
fun PeriodSwitcher(
    text: String,
    previousDescription: String,
    nextDescription: String,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = RevlogTheme.typography.numberMedium,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(icon = RevlogIcons.ChevronLeft, description = previousDescription, onClick = onPrevious)
        Text(
            text = text,
            style = textStyle,
            color = RevlogTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        StepButton(icon = RevlogIcons.ChevronRight, description = nextDescription, onClick = onNext)
    }
}

@Composable
private fun StepButton(
    icon: ImageVector,
    description: String,
    onClick: (() -> Unit)?,
) {
    val shape = RevlogTheme.shapes.button
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(shape)
                .then(
                    if (onClick != null) {
                        Modifier
                            .background(RevlogTheme.colors.panel)
                            .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                            .clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ).clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    if (onClick == null) disabled()
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (onClick != null) RevlogTheme.colors.text else RevlogTheme.colors.dim,
            modifier = Modifier.size(20.dp),
        )
    }
}
