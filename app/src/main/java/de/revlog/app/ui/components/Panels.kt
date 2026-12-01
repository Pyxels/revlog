package de.revlog.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** A panel-coloured box with a hairline border, holding rows. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RevlogTheme.shapes.panel
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape),
        content = content,
    )
}

/** The hairline between two [PanelRow]s, inset like the row content. */
@Composable
fun PanelDivider(modifier: Modifier = Modifier) {
    Spacer(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(RevlogTheme.shapes.hairline)
            .background(RevlogTheme.colors.line),
    )
}

/** A tappable row of a [Panel]: icon, title with a summary below, an optional count and a chevron. */
@Composable
fun PanelRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .height(64.dp)
                .padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Disabled (e.g. while an export runs): the title drops to muted, everything else to dim
        val main = if (enabled) RevlogTheme.colors.text else RevlogTheme.colors.muted
        val secondary = if (enabled) RevlogTheme.colors.muted else RevlogTheme.colors.dim
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = main,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = RevlogTheme.typography.body, color = main)
            Text(text = summary, style = RevlogTheme.typography.bodySmall, color = secondary)
        }
        if (count != null) {
            Text(text = count.toString(), style = RevlogTheme.typography.numberSmall, color = secondary)
        }
        Icon(
            imageVector = RevlogIcons.ChevronRight,
            contentDescription = null,
            tint = secondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** A [Panel] row with a switch: icon, title with a summary below; the whole row toggles. */
@Composable
fun PanelSwitchRow(
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .height(64.dp)
                .padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RevlogTheme.colors.text,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = RevlogTheme.typography.body, color = RevlogTheme.colors.text)
            Text(text = summary, style = RevlogTheme.typography.bodySmall, color = RevlogTheme.colors.muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = RevlogTheme.colors.onAccent,
                    checkedTrackColor = RevlogTheme.colors.accent,
                    checkedBorderColor = RevlogTheme.colors.accent,
                    uncheckedThumbColor = RevlogTheme.colors.muted,
                    uncheckedTrackColor = RevlogTheme.colors.ground,
                    uncheckedBorderColor = RevlogTheme.colors.line,
                ),
        )
    }
}

/** A panel of [FactRow]s, padded at the sides. */
@Composable
fun FactPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RevlogTheme.shapes.panel
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(RevlogTheme.colors.panel, shape)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .padding(horizontal = 16.dp),
        content = content,
    )
}

/** A label and its value; an empty value reads "Not recorded". */
@Composable
fun FactRow(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    numeric: Boolean = false,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .bottomHairline()
                .padding(vertical = 12.dp)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), style = RevlogTheme.typography.label, color = RevlogTheme.colors.muted)
        Text(
            text = value ?: stringResource(R.string.not_recorded),
            style =
                when {
                    value == null -> RevlogTheme.typography.bodySmall
                    numeric -> RevlogTheme.typography.numberSmall
                    else -> RevlogTheme.typography.body
                },
            color = if (value == null) RevlogTheme.colors.muted else RevlogTheme.colors.text,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}
