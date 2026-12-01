package de.revlog.app.ui.attachment

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.RevlogApplication
import de.revlog.app.attachment.AttachmentStore
import de.revlog.app.attachment.FileKind
import de.revlog.app.attachment.MAX_FILE_BYTES
import de.revlog.app.data.Attachment
import de.revlog.app.ui.components.FormField
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.PanelMenu
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** The app's attachment files, for thumbnails and the viewer. */
@Composable
fun rememberAttachmentStore(): AttachmentStore {
    val context = LocalContext.current
    return remember(context) { (context.applicationContext as RevlogApplication).container.attachments.files }
}

/** Size of an attachment thumbnail. */
val TileSize = 72.dp

/** What a thumbnail shows while and after it loads. */
internal sealed interface Thumb {
    data object Loading : Thumb

    data class Loaded(
        val bitmap: Bitmap,
    ) : Thumb

    /** The file is missing or cannot be read. */
    data object Failed : Thumb
}

/**
 * A square preview of an attachment file: the photo, or a PDF's first page with a "PDF" tag. A file that is missing
 * or unreadable shows its kind's icon.
 */
@Composable
fun AttachmentTile(
    file: String,
    kind: FileKind,
    modifier: Modifier = Modifier,
    size: Dp = TileSize,
) {
    val store = rememberAttachmentStore()
    val edgePx = with(LocalDensity.current) { size.roundToPx() } * 2
    val thumb by produceState<Thumb>(Thumb.Loading, file) {
        value = store.thumbnail(file, edgePx)?.let { Thumb.Loaded(it) } ?: Thumb.Failed
    }
    val shape = RevlogTheme.shapes.well
    Box(
        modifier =
            modifier
                .size(size)
                .clip(shape)
                .background(RevlogTheme.colors.ground)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        when (val current = thumb) {
            is Thumb.Loaded -> {
                Image(
                    bitmap = current.bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Thumb.Failed -> {
                Icon(
                    if (kind == FileKind.Pdf) RevlogIcons.Document else RevlogIcons.Image,
                    contentDescription = null,
                    tint = RevlogTheme.colors.muted,
                    modifier = Modifier.size(24.dp),
                )
            }

            Thumb.Loading -> {}
        }
        if (kind == FileKind.Pdf) {
            Text(
                text = stringResource(R.string.attachment_pdf_tag),
                style = RevlogTheme.typography.label,
                color = RevlogTheme.colors.text,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .background(RevlogTheme.colors.panel, RevlogTheme.shapes.well)
                        .padding(horizontal = 4.dp),
            )
        }
    }
}

/** "Photo 2" or "PDF 1": how a tile is read out. */
@Composable
private fun tileLabel(
    kind: FileKind,
    position: Int,
): String =
    stringResource(
        if (kind == FileKind.Pdf) R.string.attachment_pdf else R.string.attachment_photo,
        position,
    )

/**
 * The attachments of an entry form: the files added so far, each with a remove button, and the "add receipt" button
 * (as designed for the fill-up form) that offers the camera, the photo picker and the document picker for PDFs.
 */
@Composable
fun AttachmentsField(
    draft: AttachmentDraft,
    modifier: Modifier = Modifier,
) {
    val takePicture =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { draft.captured(it) }
    val pickImage =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let(draft::addImage)
        }
    val pickPdf =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(draft::addPdf) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (draft.items.isNotEmpty()) {
            FormField(label = stringResource(R.string.attachments), focused = false, note = null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    draft.items.forEachIndexed { index, item ->
                        val label = tileLabel(item.kind, index + 1)
                        Box(Modifier.semantics(mergeDescendants = true) { contentDescription = label }) {
                            AttachmentTile(item.file, item.kind)
                            RemoveButton(
                                label = stringResource(R.string.attachment_remove, label),
                                onClick = { draft.remove(item) },
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                }
            }
        }
        Box {
            AddReceiptButton(onClick = { menuOpen = true }, enabled = !draft.saving)
            PanelMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                actions =
                    listOf(
                        MenuAction(RevlogIcons.Camera, stringResource(R.string.attachment_take_photo)) {
                            try {
                                takePicture.launch(draft.newCapture())
                            } catch (_: ActivityNotFoundException) {
                                draft.noApp()
                            }
                        },
                        MenuAction(RevlogIcons.Image, stringResource(R.string.attachment_choose_photo)) {
                            pickImage.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        MenuAction(RevlogIcons.Document, stringResource(R.string.attachment_choose_pdf)) {
                            try {
                                pickPdf.launch(arrayOf(FileKind.Pdf.mimeType))
                            } catch (_: ActivityNotFoundException) {
                                draft.noApp()
                            }
                        },
                    ),
            )
        }
        val failure = draft.failure
        when {
            draft.adding > 0 -> {
                Text(
                    stringResource(R.string.attachment_adding),
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.muted,
                )
            }

            failure != null -> {
                Text(
                    text =
                        when (failure) {
                            DraftFailure.TooLarge -> {
                                stringResource(R.string.attachment_too_large, "${MAX_FILE_BYTES / (1024 * 1024)} MB")
                            }

                            DraftFailure.Unreadable -> {
                                stringResource(R.string.attachment_unreadable)
                            }

                            DraftFailure.NoApp -> {
                                stringResource(R.string.attachment_no_app)
                            }
                        },
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.overdue,
                )
            }
        }
    }
}

/** A round remove mark in the corner of a tile, with a 48 dp touch target. */
@Composable
fun RemoveButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.TopEnd,
    ) {
        Box(
            modifier =
                Modifier
                    .padding(4.dp)
                    .size(24.dp)
                    .background(RevlogTheme.colors.panel, CircleShape)
                    .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                RevlogIcons.Close,
                contentDescription = null,
                tint = RevlogTheme.colors.text,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** "Add receipt · photo or PDF", as on the fill-up design. */
@Composable
private fun AddReceiptButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // Off once saving started: the attachments are final then
    val main = if (enabled) RevlogTheme.colors.text else RevlogTheme.colors.muted
    val secondary = if (enabled) RevlogTheme.colors.muted else RevlogTheme.colors.dim
    val shape = RevlogTheme.shapes.button
    val description = stringResource(R.string.attachment_add_description)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            RevlogIcons.Paperclip,
            contentDescription = null,
            tint = main,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = stringResource(R.string.attachment_add).uppercase(),
            style = RevlogTheme.typography.button,
            color = main,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.attachment_add_hint).uppercase(),
            style = RevlogTheme.typography.labelWide,
            color = secondary,
        )
    }
}

/**
 * The attachments of an entry detail, below its facts; nothing while there are none. A photo opens in the in-app
 * viewer ([onOpenPhoto]), a PDF in the system viewer.
 */
@Composable
fun AttachmentsSection(
    attachments: List<Attachment>,
    onOpenPhoto: (file: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (attachments.isEmpty()) return
    val context = LocalContext.current
    val store = rememberAttachmentStore()
    var noViewer by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.attachments).uppercase(),
            style = RevlogTheme.typography.section,
            color = RevlogTheme.colors.muted,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            attachments.forEachIndexed { index, attachment ->
                val kind = FileKind.ofMimeType(attachment.mimeType) ?: return@forEachIndexed
                val label = tileLabel(kind, index + 1)
                AttachmentTile(
                    file = attachment.file,
                    kind = kind,
                    modifier =
                        Modifier
                            .clip(RevlogTheme.shapes.well)
                            .clickable(role = Role.Button) {
                                if (kind == FileKind.Jpeg) {
                                    onOpenPhoto(attachment.file)
                                } else {
                                    val intent =
                                        Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(store.uri(attachment.file), kind.mimeType)
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    noViewer =
                                        try {
                                            context.startActivity(intent)
                                            false
                                        } catch (_: ActivityNotFoundException) {
                                            true
                                        }
                                }
                            }.semantics { contentDescription = label },
                )
            }
        }
        if (noViewer) {
            Text(
                stringResource(R.string.attachment_no_pdf_viewer),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.overdue,
            )
        }
    }
}
