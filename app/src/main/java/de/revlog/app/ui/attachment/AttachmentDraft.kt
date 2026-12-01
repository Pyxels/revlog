package de.revlog.app.ui.attachment

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.revlog.app.attachment.AddFailure
import de.revlog.app.attachment.AddResult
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
 * The attachments of an entry form. Picked or captured files are copied into the attachment directory at once;
 * rows follow on save ([changes], then [commit]). Removing a stored one takes effect on save, so closing the form
 * undoes it. A form closed without saving deletes the files it added ([discard]); a crash leaves them to the
 * startup sweep.
 */
class AttachmentDraft(
    private val repository: AttachmentRepository,
    private val scope: CoroutineScope,
) {
    var items by mutableStateOf(emptyList<DraftAttachment>())
        private set

    /** Why the last pick was not added; null once the next one starts. */
    var failure by mutableStateOf<DraftFailure?>(null)
        private set

    /** Picks being copied or downscaled. */
    var adding by mutableIntStateOf(0)
        private set

    private val removed = mutableListOf<Attachment>()
    private val jobs = mutableListOf<Job>()
    private var capture: File? = null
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
    fun newCapture(): Uri {
        val (file, uri) = repository.files.newCapture()
        capture = file
        return uri
    }

    /** The camera app returned; [success] when it wrote a photo. */
    fun captured(success: Boolean) {
        val file = capture ?: return
        capture = null
        if (success) {
            add { repository.files.addCapture(file) }
        } else {
            scope.launch { file.delete() }
        }
    }

    fun addImage(uri: Uri) = add { repository.files.addImage(uri) }

    fun addPdf(uri: Uri) = add { repository.files.addPdf(uri) }

    /** No app takes the capture or picker intent. */
    fun noApp() {
        capture?.delete()
        capture = null
        failure = DraftFailure.NoApp
    }

    private fun add(store: suspend () -> AddResult) {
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
        items = items - item
        if (item.saved != null) {
            removed += item.saved
        } else {
            scope.launch { repository.files.delete(listOf(item.file)) }
        }
    }

    /** What saving does to the entry's attachments; waits for picks still being copied. */
    suspend fun changes(): AttachmentChanges {
        jobs.joinAll()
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
        if (committed) return
        val added = items.filter { it.saved == null }.map { it.file }
        capture?.delete()
        repository.discard(added)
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
 * added ([discard]).
 */
class PhotoDraft(
    private val repository: AttachmentRepository,
    private val scope: CoroutineScope,
) {
    var file by mutableStateOf<String?>(null)
        private set

    var failure by mutableStateOf<DraftFailure?>(null)
        private set

    var adding by mutableStateOf(false)
        private set

    private val added = mutableSetOf<String>()
    private var job: Job? = null
    private var capture: File? = null
    private var committed = false

    /** Starts from the stored photo [stored]. */
    fun load(stored: String?) {
        if (file == null) file = stored
    }

    fun newCapture(): Uri {
        val (target, uri) = repository.files.newCapture()
        capture = target
        return uri
    }

    fun captured(success: Boolean) {
        val target = capture ?: return
        capture = null
        if (success) {
            set { repository.files.addCapture(target) }
        } else {
            scope.launch { target.delete() }
        }
    }

    fun pick(uri: Uri) = set { repository.files.addImage(uri) }

    fun noApp() {
        capture?.delete()
        capture = null
        failure = DraftFailure.NoApp
    }

    private fun set(store: suspend () -> AddResult) {
        failure = null
        adding = true
        val previous = job
        job =
            scope.launch {
                previous?.join()
                try {
                    when (val result = store()) {
                        is AddResult.Added -> replace(result.file)
                        is AddResult.Failed -> failure = result.failure.toDraftFailure()
                    }
                } finally {
                    adding = false
                }
            }
    }

    private fun replace(new: String?) {
        val old = file
        file = new
        new?.let(added::add)
        // A photo added in this form and replaced again is not needed by anything
        if (old != null && old in added) {
            added -= old
            scope.launch { repository.files.delete(listOf(old)) }
        }
    }

    fun remove() = replace(null)

    /** The photo to save; waits for one still being copied. From now on [discard] keeps the added file. */
    suspend fun commit(): String? {
        job?.join()
        committed = true
        return file
    }

    fun discard() {
        if (committed) return
        capture?.delete()
        repository.discard(added.toList())
    }
}
