package de.revlog.app.ui.vehicleform

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.attachment.FileKind
import de.revlog.app.ui.attachment.AttachmentTile
import de.revlog.app.ui.attachment.DraftFailure
import de.revlog.app.ui.attachment.PhotoDraft
import de.revlog.app.ui.attachment.RemoveButton
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.FormField
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.icons.RevlogIcons

/** The vehicle photo: its thumbnail with a remove mark, and buttons to take or choose one (replacing it). */
@Composable
fun PhotoField(
    draft: PhotoDraft,
    modifier: Modifier = Modifier,
) {
    val takePicture =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { draft.captured(it) }
    val pickImage =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(draft::pick) }
    val note =
        when {
            draft.adding -> {
                FieldNote.Hint(stringResource(R.string.attachment_adding))
            }

            draft.failure == DraftFailure.NoApp -> {
                FieldNote.Error(stringResource(R.string.attachment_no_app))
            }

            draft.failure != null -> {
                FieldNote.Error(stringResource(R.string.vehicle_photo_unreadable))
            }

            else -> {
                null
            }
        }
    FormField(label = stringResource(R.string.vehicle_photo), focused = false, note = note, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val file = draft.file
            if (file != null) {
                Box {
                    AttachmentTile(file, FileKind.Jpeg)
                    RemoveButton(
                        label = stringResource(R.string.vehicle_photo_remove),
                        onClick = draft::remove,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelButton(
                    text = stringResource(R.string.attachment_take_photo),
                    icon = RevlogIcons.Camera,
                    onClick = {
                        try {
                            takePicture.launch(draft.newCapture())
                        } catch (_: ActivityNotFoundException) {
                            draft.noApp()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !draft.saving,
                )
                PanelButton(
                    text = stringResource(R.string.attachment_choose_photo),
                    icon = RevlogIcons.Image,
                    onClick = {
                        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !draft.saving,
                )
            }
        }
    }
}
