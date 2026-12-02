package de.revlog.app.ui.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.feedback.FeedbackReport
import de.revlog.app.format.formatTimeOfDay
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.DetailHeader
import de.revlog.app.ui.components.FactPanel
import de.revlog.app.ui.components.FactRow
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import java.time.Instant

/**
 * One report: its picture as it shows with "Mark up the picture", the words to change (saved with Save or on
 * leaving), what it keeps, and delete behind "more". Its kind and what was captured stay as they are.
 */
@Composable
fun ReportScreen(
    viewModel: ReportViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val report by viewModel.report.collectAsStateWithLifecycle()
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.deleted) { if (viewModel.deleted) currentOnDone() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var markup by rememberSaveable { mutableStateOf(false) }
    val current = report
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        DetailHeader(
            title = current?.let { feedbackKindLabel(it.kind) }.orEmpty(),
            subtitle = stringResource(R.string.feedback_report),
            onBack = onBack,
            actions =
                listOf(
                    MenuAction(RevlogIcons.Trash, stringResource(R.string.feedback_delete_report)) {
                        confirmDelete = true
                    },
                ),
            // A Settings sub-page itself, so its menu has no Settings entry
            onOpenSettings = null,
        )
        if (current == null) return@Column
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                reportTime(current),
                style = RevlogTheme.typography.body,
                color = RevlogTheme.colors.muted,
            )
            val picture = viewModel.picture
            if (current.picture && picture != null) {
                MarkedPicture(
                    image = picture,
                    strokes = viewModel.strokes(current),
                    contentDescription = stringResource(R.string.feedback_picture),
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                )
                PanelButton(
                    text =
                        stringResource(
                            if (current.marks.isEmpty()) R.string.feedback_markup else R.string.feedback_markup_change,
                        ),
                    icon = RevlogIcons.Edit,
                    onClick = { markup = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (viewModel.markFailed) {
                    Text(
                        stringResource(R.string.feedback_marks_failed),
                        style = RevlogTheme.typography.bodySmall,
                        color = RevlogTheme.colors.overdue,
                    )
                }
            }
            TextWell(
                label = stringResource(R.string.feedback_words),
                state = viewModel.words,
                multiLine = true,
                maxLength = MAX_WORDS,
            )
            PrimaryButton(
                text = stringResource(R.string.feedback_save_words),
                icon = RevlogIcons.Check,
                onClick = viewModel::saveWords,
            )
            ReportFacts(current)
        }
    }
    val picture = viewModel.picture
    if (markup && current != null && picture != null) {
        MarkupDialog(
            image = picture,
            initial = viewModel.strokes(current),
            onDone = {
                viewModel.saveMarks(it)
                markup = false
            },
            onCancel = { markup = false },
        )
    }
    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.feedback_delete_report_title),
            text = stringResource(R.string.feedback_delete_report_text),
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** What the report keeps besides the words and the picture, and its trail. */
@Composable
private fun ReportFacts(
    report: FeedbackReport,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FactPanel {
            FactRow(stringResource(R.string.feedback_fact_screen), report.screen)
            FactRow(stringResource(R.string.feedback_fact_app), report.appVersion.ifBlank { null })
            FactRow(stringResource(R.string.feedback_fact_android), report.androidVersion)
            FactRow(stringResource(R.string.feedback_fact_device), report.device)
            FactRow(stringResource(R.string.feedback_fact_screen_size), report.screenSize)
        }
        Text(
            stringResource(R.string.feedback_trail).uppercase(),
            style = RevlogTheme.typography.section,
            color = RevlogTheme.colors.muted,
            modifier = Modifier.semantics { heading() },
        )
        FactPanel {
            if (report.trail.isEmpty()) {
                Text(
                    stringResource(R.string.feedback_trail_empty),
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.muted,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            report.trail.forEach { line ->
                val time = runCatching { formatTimeOfDay(Instant.parse(line.at)) }.getOrDefault(line.at)
                FactRow(time, line.what)
            }
        }
    }
}
