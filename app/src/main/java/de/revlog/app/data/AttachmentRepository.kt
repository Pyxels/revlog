package de.revlog.app.data

import androidx.room.withTransaction
import de.revlog.app.attachment.AttachmentStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Attachment rows and their files together. Rows change in the same transaction as their entry; files are deleted
 * only after that transaction committed, so a row never points at a deleted file. A crash in between leaves an
 * orphan file, which the startup sweep removes.
 */
class AttachmentRepository(
    private val database: RevlogDatabase,
    private val dao: AttachmentDao,
    val files: AttachmentStore,
) {
    fun observe(owner: AttachmentOwner): Flow<List<Attachment>> = dao.observe(owner)

    suspend fun get(owner: AttachmentOwner): List<Attachment> = dao.get(owner)

    /**
     * Runs [write], which saves an entry and returns it as the owner, and applies [changes] to that entry's
     * attachments in one transaction; then deletes the files of removed attachments.
     */
    suspend fun saveWith(
        changes: AttachmentChanges,
        write: suspend () -> AttachmentOwner,
    ): AttachmentOwner {
        val owner =
            database.withTransaction {
                val owner = write()
                if (changes.added.isNotEmpty()) dao.insert(changes.added.map { it.toAttachment(owner) })
                if (changes.removed.isNotEmpty()) dao.delete(changes.removed.map { it.id })
                owner
            }
        files.delete(changes.removed.map { it.file })
        return owner
    }

    /** Runs [delete], which deletes [owner] (its attachment rows cascade), then deletes their files. */
    suspend fun deleteWith(
        owner: AttachmentOwner,
        delete: suspend () -> Unit,
    ) {
        val gone =
            database.withTransaction {
                val attachments = dao.get(owner)
                delete()
                attachments
            }
        files.delete(gone.map { it.file })
    }

    /** Deletes the files no record points to that are older than [startedAtMillis]; see [AttachmentStore.sweep]. */
    suspend fun sweep(startedAtMillis: Long) {
        files.sweep(dao.referencedFiles().toSet(), startedAtMillis)
    }

    /** Deletes files no record points to (a form closed without saving), in the background: it outlives the form. */
    fun discard(names: List<String>) {
        if (names.isNotEmpty()) background.launch { files.delete(names) }
    }

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Every file a record points to. */
    suspend fun referencedFiles(): Set<String> = dao.referencedFiles().toSet()
}
