package de.revlog.app.ui.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.feedback.FeedbackKind
import de.revlog.app.ui.components.ChoiceField
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.SwitchRow
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** The longest text a report takes. */
const val MAX_WORDS = 4_000

/**
 * The sheet a Feedback tap opens: kind, words, whether the picture of the screen goes with the report and its
 * marks, then Save or Cancel. Back or a tap outside hides it and keeps what was entered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackSheet(
    viewModel: FeedbackViewModel,
    modifier: Modifier = Modifier,
) {
    val taken = viewModel.taken ?: return
    val capture = taken.capture
    var markup by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = viewModel::hide,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
        shape = RevlogTheme.shapes.panel,
        containerColor = RevlogTheme.colors.panel,
        contentColor = RevlogTheme.colors.text,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = RevlogTheme.colors.line) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.feedback_title).uppercase(),
                style = RevlogTheme.typography.formTitle,
                color = RevlogTheme.colors.text,
            )
            ChoiceField(
                label = stringResource(R.string.feedback_kind),
                options = FeedbackKind.entries,
                selected = viewModel.kind,
                optionLabel = { feedbackKindLabel(it) },
                onSelect = { viewModel.kind = it },
            )
            TextWell(
                label = stringResource(R.string.feedback_words),
                state = viewModel.words,
                multiLine = true,
                maxLength = MAX_WORDS,
            )
            Panel {
                SwitchRow(
                    title = stringResource(R.string.feedback_include_picture),
                    help = stringResource(R.string.feedback_include_picture_help),
                    checked = viewModel.includePicture,
                    onCheckedChange = { viewModel.includePicture = it },
                )
            }
            if (viewModel.includePicture) {
                if (capture == null) {
                    Text(
                        stringResource(R.string.feedback_picture_failed),
                        style = RevlogTheme.typography.bodySmall,
                        color = RevlogTheme.colors.overdue,
                    )
                } else {
                    MarkedPicture(
                        image = capture.image,
                        strokes = viewModel.strokes,
                        contentDescription = stringResource(R.string.feedback_picture),
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    )
                    val markupLabel =
                        if (viewModel.strokes.isEmpty()) R.string.feedback_markup else R.string.feedback_markup_change
                    PanelButton(
                        text = stringResource(markupLabel),
                        icon = RevlogIcons.Edit,
                        onClick = { markup = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Text(
                stringResource(R.string.feedback_keeps),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
            )
            if (viewModel.saveFailed) {
                Text(
                    stringResource(R.string.feedback_save_failed),
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.overdue,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            PrimaryButton(
                text = stringResource(R.string.feedback_save),
                icon = RevlogIcons.Check,
                onClick = viewModel::save,
            )
            PanelButton(
                text = stringResource(R.string.cancel),
                icon = null,
                onClick = viewModel::cancel,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (markup && capture != null) {
        MarkupDialog(
            image = capture.image,
            initial = viewModel.strokes,
            onDone = {
                viewModel.strokes = it
                markup = false
            },
            onCancel = { markup = false },
        )
    }
}

@Composable
fun feedbackKindLabel(kind: FeedbackKind): String =
    stringResource(
        when (kind) {
            FeedbackKind.Bug -> R.string.feedback_kind_bug
            FeedbackKind.Idea -> R.string.feedback_kind_idea
            FeedbackKind.Other -> R.string.feedback_kind_other
        },
    )
