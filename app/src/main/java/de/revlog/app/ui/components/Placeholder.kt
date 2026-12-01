package de.revlog.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.theme.RevlogTheme

/** A centred title and line: an empty list, or a screen that a later slice builds. */
@Composable
fun Placeholder(
    title: String,
    modifier: Modifier = Modifier,
    body: String = stringResource(R.string.placeholder_body),
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title.uppercase(),
            style = RevlogTheme.typography.section,
            color = RevlogTheme.colors.muted,
        )
        Text(
            text = body,
            style = RevlogTheme.typography.bodySmall,
            color = RevlogTheme.colors.dim,
        )
    }
}
