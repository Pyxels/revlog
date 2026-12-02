package de.revlog.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.theme.RevlogTheme

/** Asks before something is deleted for good. */
@Composable
fun ConfirmDeleteDialog(
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmDialog(title, text, stringResource(R.string.delete), onConfirm, onDismiss, modifier)
}

/** Asks before something saved is lost, e.g. replaced; [confirmLabel] names what confirming does. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = RevlogTheme.shapes.panel,
        containerColor = RevlogTheme.colors.panel,
        tonalElevation = 0.dp,
        title = { Text(title.uppercase(), style = RevlogTheme.typography.formTitle, color = RevlogTheme.colors.text) },
        text = { Text(text, style = RevlogTheme.typography.bodyLong, color = RevlogTheme.colors.muted) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel.uppercase(),
                    style = RevlogTheme.typography.button,
                    color = RevlogTheme.colors.overdue,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.cancel).uppercase(),
                    style = RevlogTheme.typography.button,
                    color = RevlogTheme.colors.accent,
                )
            }
        },
    )
}
