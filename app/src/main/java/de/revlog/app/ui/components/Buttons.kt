package de.revlog.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.revlog.app.ui.theme.RevlogTheme

/** The accent-filled primary action at the bottom of a form. */
@Composable
fun PrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RevlogTheme.shapes.tile)
                .background(RevlogTheme.colors.accent)
                .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = RevlogTheme.colors.onAccent, modifier = Modifier.size(22.dp))
        Text(text.uppercase(), style = RevlogTheme.typography.buttonLarge, color = RevlogTheme.colors.onAccent)
    }
}

/** A secondary action outlined in the accent colour, e.g. "update reading" or "add vehicle". */
@Composable
fun OutlineButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    enabled: Boolean = true,
) {
    val shape = RevlogTheme.shapes.button
    val color = if (enabled) RevlogTheme.colors.accent else RevlogTheme.colors.muted
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .border(RevlogTheme.shapes.hairline, if (enabled) color else RevlogTheme.colors.line, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text.uppercase(), style = RevlogTheme.typography.button, color = color)
    }
}

/** A panel-coloured button, e.g. the ones that open a collapsed optional field. */
@Composable
fun PanelButton(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RevlogTheme.shapes.button
    val color = if (enabled) RevlogTheme.colors.text else RevlogTheme.colors.muted
    Row(
        modifier =
            modifier
                .height(48.dp)
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Text(text.uppercase(), style = RevlogTheme.typography.button, color = color)
    }
}
