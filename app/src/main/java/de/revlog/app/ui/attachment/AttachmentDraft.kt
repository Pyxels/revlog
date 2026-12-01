package de.revlog.app.ui.attachment

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import de.revlog.app.attachment.AddFailure
import de.revlog.app.attachment.AddResult
import de.revlog.app.attachment.AttachmentStore
import de.revlog.app.attachment.FileKind
import de.revlog.app.data.Attachment
import de.revlog.app.data.AttachmentChanges
import de.revlog.app.data.AttachmentOwner
import de.revlog.app.data.AttachmentRepository
import de.revlog.app.data.NewAttachment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant

/** An attachment as a form shows it: one stored with the entry ([saved]), or one added since the form opened. */
data class DraftAttachment(
    val file: String,
    val kind: FileKind,
    val saved: Attachment? = null,
    val createdAt: Instant = saved?.createdAt ?: Instant.now(),
)

/**
 * The file a camera app is writing to, kept in the form's [SavedStateHandle] under [key]: if the process dies
 * while the camera app is open, the restored form still finds the photo.
 */
private class CaptureSlot(
    private val state: SavedStateHandle,
    private val key: String,
    private val files: AttachmentStore,
) {
    fun new(): Uri {
        val (file, uri) = files.newCapture()
        state[key] = file.name
        return uri
    }

    /** The pending capture, which is no longer pending afterwards. */
    fun take(): File? = state.remove<String>(key)?.let(files::capture)
}

/**
 * The attachments of an entry form. Picked or captured files are copied into the attachment directory at once;
 * rows follow on save ([changes], then [commit]). Once saving started ([saving]) new picks are ignored. Removing
 * a stored one takes effect on save, so closing the form undoes it. A form closed without saving deletes the files
 * it added ([discard]); a crash leaves them to the startup sweep.
 */
class AttachmentDraft(
    private val repository: AttachmentRepository,
    private val scope: CoroutineScope,
    state: SavedStateHandle,
) {
    var items by mutableStateOf(emptyList<DraftAttachment>())
        private set

    /** Why the last pick was not added; null once the next one starts. */
    var failure by mutableStateOf<DraftFailure?>(null)
        private set

    /** Picks being copied or downscaled. */
    var adding by mutableIntStateOf(0)
        private set

    /** The save started: the attachments are final, adding is off. */
    var saving by mutableStateOf(false)
        private set

    private val removed = mutableListOf<Attachment>()
    private val jobs = mutableListOf<Job>()
    private val capture = CaptureSlot(state, "attachmentCapture", repository.files)
    private var committed = false

    /** Shows the stored attachments of [owner]. */
    suspend fun load(owner: AttachmentOwner) {
        val stored =
            repository.get(owner).mapNotNull { attachment ->
                FileKind.ofMimeType(attachment.mimeType)?.let { DraftAttachment(attachment.file, it, attachment) }
            }
        // Anything picked while loading stays, after the stored ones
        items = stored + items
    }

    /** A file for the camera app to write to; [captured] picks it up. */
    fun newCapture(): Uri = capture.new()

    /** The camera app returned; [success] when it wrote a photo. */
    fun captured(success: Boolean) {
        val file = capture.take() ?: return
        if (success && !saving) {
            add { repository.files.addCapture(file) }
        } else {
            scope.launch { file.delete() }
        }
    }

    fun addImage(uri: Uri) = add { repository.files.addImage(uri) }

    fun addPdf(uri: Uri) = add { repository.files.addPdf(uri) }

    /** No app takes the capture or picker intent. */
    fun noApp() {
        capture.take()?.delete()
        failure = DraftFailure.NoApp
    }

    private fun add(store: suspend () -> AddResult) {
        if (saving) return
        failure = null
        adding++
        jobs +=
            scope.launch {
                try {
                    when (val result = store()) {
                        is AddResult.Added -> items = items + DraftAttachment(result.file, result.kind)
                        is AddResult.Failed -> failure = result.failure.toDraftFailure()
                    }
                } finally {
                    adding--
                }
            }
    }

    fun remove(item: DraftAttachment) {
        if (saving) return
        items = items - item
        if (item.saved != null) {
            removed += item.saved
        } else {
            scope.launch { repository.files.delete(listOf(item.file)) }
        }
    }

    /**
     * What saving does to the entry's attachments. Turns adding off, then waits for picks still being copied, so
     * the result is final.
     */
    suspend fun changes(): AttachmentChanges {
        saving = true
        jobs.toList().joinAll()
        return AttachmentChanges(
            added =
                items
                    .filter { it.saved == null }
                    .map { NewAttachment(it.file, it.kind.mimeType, it.createdAt) },
            removed = removed.toList(),
        )
    }

    /** The save starts: from now on the added files may be in use, so [discard] keeps them. */
    fun commit() {
        committed = true
    }

    /** The form closes; without a save the files it added go. */
    fun discard() {
        capture.take()?.delete()
        if (committed) return
        repository.discard(items.filter { it.saved == null }.map { it.file })
    }
}

/** Why a pick was not added, as the form says it. */
enum class DraftFailure { TooLarge, Unreadable, NoApp }

private fun AddFailure.toDraftFailure() =
    when (this) {
        AddFailure.TooLarge -> DraftFailure.TooLarge
        AddFailure.Unreadable -> DraftFailure.Unreadable
    }

/**
 * The photo of a vehicle form: the stored one, a new one, or none. A new photo is copied (downscaled) at once and
 * replaces the stored one on save, which deletes the old file; a form closed without saving deletes the files it
 * added ([discard]). The latest choice wins: a pick that finishes after a newer pick or a remove is dropped.
 */
class PhotoDraft(
    private val repository: AttachmentRepository,
    private val scope: CoroutineScope,
    state: SavedStateHandle,
) {
    var file by mutableStateOf<String?>(null)
        private set

    var failure by mutableStateOf<DraftFailure?>(null)
        private set

    private var running by mutableIntStateOf(0)

    /** A pick is being copied. */
    val adding: Boolean get() = running > 0

    /** The save started: the photo is final, changing it is off. */
    var saving by mutableStateOf(false)
        private set

    private val added = mutableSetOf<String>()
    private val jobs = mutableListOf<Job>()

    /** Counts the picks and removes; a pick only applies while it is the latest. */
    private var generation = 0
    private val capture = CaptureSlot(state, "photoCapture", repository.files)
    private var committed = false

    /** Starts from the stored photo [stored]. */
    fun load(stored: String?) {
        if (file == null && generation == 0) file = stored
    }

    fun newCapture(): Uri = capture.new()

    fun captured(success: Boolean) {
        val target = capture.take() ?: return
        if (success && !saving) {
            set { repository.files.addCapture(target) }
        } else {
            scope.launch { target.delete() }
        }
    }

    fun pick(uri: Uri) = set { repository.files.addImage(uri) }

    fun noApp() {
        capture.take()?.delete()
        failure = DraftFailure.NoApp
    }

    private fun set(store: suspend () -> AddResult) {
        if (saving) return
        failure = null
        val mine = ++generation
        running++
        jobs +=
            scope.launch {
                try {
                    when (val result = store()) {
                        is AddResult.Added -> {
                            added += result.file
                            if (mine == generation) {
                                replace(result.file)
                            } else {
                                drop(result.file)
                            }
                        }

                        is AddResult.Failed -> {
                            if (mine == generation) failure = result.failure.toDraftFailure()
                        }
                    }
                } finally {
                    running--
                }
            }
    }

    private fun replace(new: String?) {
        val old = file
        file = new
        // A photo added in this form and replaced again is not needed by anything
        if (old != null && old in added) drop(old)
    }

    private fun drop(name: String) {
        added -= name
        scope.launch { repository.files.delete(listOf(name)) }
    }

    /** Removes the photo; a pick still running is dropped when it finishes. */
    fun remove() {
        if (saving) return
        generation++
        failure = null
        replace(null)
    }

    /** The photo to save; turns changes off and waits for picks still running. [discard] keeps it from now on. */
    suspend fun commit(): String? {
        saving = true
        jobs.toList().joinAll()
        committed = true
        return file
    }

    fun discard() {
        capture.take()?.delete()
        val keep = if (committed) file else null
        repository.discard(added.filter { it != keep })
    }
}
