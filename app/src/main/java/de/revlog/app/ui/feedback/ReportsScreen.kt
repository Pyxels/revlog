package de.revlog.app.ui.feedback

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.feedback.FeedbackReport
import de.revlog.app.feedback.decodePicture
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatTimeOfDay
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PanelDivider
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Settings, Feedback, Reports: every report newest first (picture, time, kind and screen, the start of the words),
 * "Save all" as one zip through the system file picker, and "Delete all" after an inline confirmation.
 */
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val saveLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) viewModel.saveAll(uri)
        }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.feedback_reports),
            navigationIcon = RevlogIcons.Back,
            navigationLabel = stringResource(R.string.navigate_back),
            onNavigate = onBack,
        )
        val list = reports ?: return@Column
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (list.isEmpty()) {
                Text(
                    stringResource(R.string.feedback_reports_empty),
                    style = RevlogTheme.typography.bodyLong,
                    color = RevlogTheme.colors.muted,
                )
                return@Column
            }
            Panel {
                list.forEachIndexed { index, report ->
                    if (index > 0) PanelDivider()
                    ReportRow(report, viewModel.shown(report), onClick = { onOpen(report.id) })
                }
            }
            OutlineButton(
                text = stringResource(R.string.feedback_save_all),
                icon = RevlogIcons.Download,
                onClick = {
                    try {
                        saveLauncher.launch(viewModel.fileName(LocalDate.now()))
                    } catch (_: ActivityNotFoundException) {
                        viewModel.pickerUnavailable()
                    }
                },
            )
            SaveStatus(viewModel.save)
            if (viewModel.confirmDelete) {
                Panel(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            pluralStringResource(R.plurals.feedback_delete_all_confirm, list.size, list.size),
                            style = RevlogTheme.typography.bodyLong,
                            color = RevlogTheme.colors.text,
                        )
                        PanelButton(
                            text = stringResource(R.string.delete),
                            icon = RevlogIcons.Trash,
                            onClick = viewModel::deleteAll,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        PanelButton(
                            text = stringResource(R.string.cancel),
                            icon = null,
                            onClick = { viewModel.confirmDelete = false },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                PanelButton(
                    text = stringResource(R.string.feedback_delete_all),
                    icon = RevlogIcons.Trash,
                    onClick = { viewModel.confirmDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SaveStatus(
    save: ReportsSave,
    modifier: Modifier = Modifier,
) {
    val (text, color) =
        when (save) {
            ReportsSave.Idle -> {
                return
            }

            ReportsSave.Saving -> {
                stringResource(R.string.feedback_saving_all) to RevlogTheme.colors.muted
            }

            is ReportsSave.Saved -> {
                pluralStringResource(R.plurals.feedback_saved_all, save.count, save.count) to RevlogTheme.colors.muted
            }

            ReportsSave.Failed -> {
                stringResource(R.string.feedback_save_all_failed) to RevlogTheme.colors.overdue
            }
        }
    Text(
        text = text,
        style = RevlogTheme.typography.bodySmall,
        color = color,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** One report in the list: its picture, time, kind and screen, and the start of its words. */
@Composable
private fun ReportRow(
    report: FeedbackReport,
    picture: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReportThumbnail(picture, report.marks, 52.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                reportTime(report),
                style = RevlogTheme.typography.body,
                color = RevlogTheme.colors.text,
            )
            Text(
                "${feedbackKindLabel(report.kind)} · ${report.screen}".uppercase(),
                style = RevlogTheme.typography.label,
                color = RevlogTheme.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (report.words.isNotBlank()) {
                Text(
                    report.words.lineSequence().first(),
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            RevlogIcons.ChevronRight,
            contentDescription = null,
            tint = RevlogTheme.colors.muted,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** A small picture of a report as it shows (with its marks); the feedback icon when it has none. */
@Composable
private fun ReportThumbnail(
    file: File?,
    // The marks, so a change of them reads the marked picture again
    marks: List<List<Float>>,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RevlogTheme.shapes.well
    val image by produceState<ImageBitmap?>(null, file, marks) {
        value = file?.let { decodePicture(it, 256)?.asImageBitmap() }
    }
    Box(
        modifier =
            modifier
                .size(size)
                .clip(shape)
                .background(RevlogTheme.colors.ground)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        val current = image
        if (current != null) {
            Image(current, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            Icon(
                RevlogIcons.Feedback,
                contentDescription = null,
                tint = RevlogTheme.colors.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** A report's time in the device locale, e.g. "1 Dec 2026 18:05". */
fun reportTime(report: FeedbackReport): String {
    val at = runCatching { Instant.parse(report.createdAt) }.getOrNull() ?: return report.createdAt
    return "${formatDate(at.atZone(ZoneId.systemDefault()).toLocalDate())} ${formatTimeOfDay(at)}"
}
