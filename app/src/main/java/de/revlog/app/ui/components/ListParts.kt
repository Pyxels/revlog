package de.revlog.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** A list section heading with a hairline below, e.g. a month with its total on the right. */
@Composable
fun ListHeading(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingDescription: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(40.dp)
                .bottomHairline()
                .padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title.uppercase(),
            style = RevlogTheme.typography.section,
            color = RevlogTheme.colors.muted,
            modifier = Modifier.semantics { heading() },
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = RevlogTheme.typography.numberSmall,
                color = RevlogTheme.colors.muted,
                modifier =
                    if (trailingDescription != null) {
                        Modifier.semantics { contentDescription = trailingDescription }
                    } else {
                        Modifier
                    },
            )
        }
    }
}

/** A hairline along the bottom edge, between list rows. */
@Composable
fun Modifier.bottomHairline(): Modifier {
    val line = RevlogTheme.colors.line
    val hairline = RevlogTheme.shapes.hairline
    return drawBehind {
        drawRect(line, Offset(0f, size.height - hairline.toPx()), Size(size.width, hairline.toPx()))
    }
}

/** The accent button floating over the bottom right of a list, e.g. "add entry". */
@Composable
fun FloatingAddButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = RevlogIcons.Plus,
) {
    Row(
        modifier =
            modifier
                .height(48.dp)
                .clip(RevlogTheme.shapes.tile)
                .background(RevlogTheme.colors.accent)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 14.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = RevlogTheme.colors.onAccent, modifier = Modifier.size(20.dp))
        Text(text.uppercase(), style = RevlogTheme.typography.buttonBold, color = RevlogTheme.colors.onAccent)
    }
}
