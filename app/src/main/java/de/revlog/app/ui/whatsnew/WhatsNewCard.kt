package de.revlog.app.ui.whatsnew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.whatsnew.Release

/** The overview's card after an update: the notes of every version since the last one seen, newest first, and OK. */
@Composable
fun WhatsNewCard(
    releases: List<Release>,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = stringResource(R.string.whats_new_title).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.accent,
                modifier = Modifier.semantics { heading() },
            )
            releases.forEach { ReleaseNotes(it) }
            OutlineButton(text = stringResource(R.string.whats_new_ok), icon = RevlogIcons.Check, onClick = onOk)
        }
    }
}

/** One version's number, then its notes as a list. */
@Composable
fun ReleaseNotes(
    release: Release,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.whats_new_version, release.version.toString()).uppercase(),
            style = RevlogTheme.typography.label,
            color = RevlogTheme.colors.muted,
        )
        release.notes.forEach { note ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.bullet),
                    style = RevlogTheme.typography.bodyLong,
                    color = RevlogTheme.colors.muted,
                )
                Text(note, style = RevlogTheme.typography.bodyLong, color = RevlogTheme.colors.text)
            }
        }
    }
}
