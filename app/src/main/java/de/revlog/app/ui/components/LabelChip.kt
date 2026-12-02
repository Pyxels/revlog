package de.revlog.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/**
 * A 48 dp chip with an uppercase condensed label, filled with a check mark while [selected]: a tab of a filter or
 * view switch, or with [toggle] a switch of its own (a checkbox).
 */
@Composable
fun LabelChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    toggle: Boolean = false,
) {
    val shape = RevlogTheme.shapes.button
    Row(
        modifier =
            modifier
                .widthIn(min = 64.dp)
                .height(48.dp)
                .clip(shape)
                .background(if (selected) RevlogTheme.colors.accent else RevlogTheme.colors.panel)
                .border(
                    RevlogTheme.shapes.hairline,
                    if (selected) RevlogTheme.colors.accent else RevlogTheme.colors.line,
                    shape,
                ).then(
                    if (toggle) {
                        Modifier.toggleable(value = selected, role = Role.Checkbox) { onClick() }
                    } else {
                        Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick)
                    },
                ).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (selected) RevlogTheme.colors.onAccent else RevlogTheme.colors.text
        if (selected) {
            Icon(RevlogIcons.Check, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        }
        Text(
            text = text.uppercase(),
            style = RevlogTheme.typography.label,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}
