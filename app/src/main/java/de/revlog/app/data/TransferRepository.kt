package de.revlog.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import de.revlog.app.attachment.FileKind
import de.revlog.app.attachment.newFileName
import de.revlog.app.export.ImportError
import de.revlog.app.export.ImportPreview
import de.revlog.app.export.ParsedExport
import de.revlog.app.export.ZipContent
import de.revlog.app.export.checkFiles
import de.revlog.app.export.encodeExport
import de.revlog.app.export.parseExport
import de.revlog.app.export.readExportZip
import de.revlog.app.export.toDocument
import de.revlog.app.export.trackFileName
import de.revlog.app.export.writeExportZip
import de.revlog.app.ride.readTrack
import de.revlog.app.ride.writeTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.Writer
import java.time.Instant

/** Export to and import from a zip the user picks through the system file picker. */
class TransferRepository(
    private val dao: TransferDao,
    private val attachments: AttachmentRepository,
    private val preferences: AppPreferences,
    private val resolver: ContentResolver,
    private val appVersion: String,
) {
    /**
     * Writes everything to [uri], with the files of attachments and vehicle photos; returns what was written. A
     * record whose file is missing (lost to a storage error) is left out, so the
     * export always imports. When writing fails, the document the picker created is deleted (best effort), so no
     * empty or partial zip remains, and the error is rethrown.
     */
    suspend fun export(uri: Uri): AllData =
        try {
            val all = dao.readAll()
            val present = attachments.files.existing(all.fileNames())
            val data = all.withoutMissingFiles(present)
            val text = encodeExport(data.toDocument(appVersion, Instant.now()))
            val files = data.fileNames().associateWith { attachments.files.file(it) }
            // Tracks go into the zip one ride at a time, so a long ride history never sits in memory at once
            val tracks =
                data.rides.filter { !it.manual }.associate { ride ->
                    trackFileName(ride.id) to { out: Writer ->
                        writeTrack(out, dao.trackPointsBlocking(ride.id).toTrack())
                    }
                }
            withContext(Dispatchers.IO) {
                val out = resolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException(uri.toString())
                out.use { writeExportZip(it, text, files, tracks) }
            }
            data
        } catch (e: Exception) {
            withContext(NonCancellable + Dispatchers.IO) {
                runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            }
            throw e
        }

    /**
     * Reads and checks the export at [uri] without touching the database or the stored files. data.json comes
     * first; the files it names stream into the import staging directory, where a valid export keeps them until
     * [replaceAll] or [discardStaged]. Anything else, an error or a cancellation included, leaves nothing staged.
     * Throws an IOException on read errors.
     */
    suspend fun read(uri: Uri): ParsedExport {
        var keep = false
        try {
            return withContext(Dispatchers.IO) {
                val staging = attachments.files.newStaging()
                val input = resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
                var document: ParsedExport? = null
                val content =
                    input.use {
                        readExportZip(it, staging) { json ->
                            // The data alone, to learn which files to stage; their check follows below
                            val parsed = parseExport(json, files = null).also { parsed -> document = parsed }
                            (parsed as? ParsedExport.Valid)?.preview?.fileNames.orEmpty()
                        }
                    }
                val parsed =
                    when (content) {
                        is ZipContent.Data -> {
                            when (val read = checkNotNull(document)) {
                                is ParsedExport.Valid -> {
                                    (checkFiles(read.preview, content.files) ?: checkTracks(read.preview, staging))
                                        ?.let { ParsedExport.Invalid(it) }
                                        ?: read
                                }

                                is ParsedExport.Invalid -> {
                                    read
                                }
                            }
                        }

                        ZipContent.Missing -> {
                            ParsedExport.Invalid(ImportError.NotAnExport)
                        }

                        ZipContent.TooLarge -> {
                            ParsedExport.Invalid(ImportError.TooLarge)
                        }

                        ZipContent.FilesBeforeData -> {
                            ParsedExport.Invalid(ImportError.FilesBeforeData)
                        }

                        ZipContent.TooManyFiles -> {
                            ParsedExport.Invalid(ImportError.TooManyFiles)
                        }

                        ZipContent.FilesTooLarge -> {
                            ParsedExport.Invalid(ImportError.FilesTooLarge)
                        }

                        is ZipContent.BadFile -> {
                            ParsedExport.Invalid(ImportError.BadFile(content.name))
                        }
                    }
                keep = parsed is ParsedExport.Valid
                parsed
            }
        } finally {
            if (!keep) withContext(NonCancellable) { attachments.files.clearStaging() }
        }
    }

    /** The first staged track file that is not one the app writes; see [readTrack]. */
    private fun checkTracks(
        preview: ImportPreview,
        staging: File,
    ): ImportError? {
        preview.trackFiles.values.forEach { name ->
            File(staging, name).bufferedReader().use { readTrack(it) } ?: return ImportError.BadFile(name)
        }
        return null
    }

    /** Drops the files a read export staged, when it is not imported. */
    suspend fun discardStaged() = withContext(NonCancellable) { attachments.files.clearStaging() }

    /**
     * Replaces all data with [preview] in one transaction, then points the last used vehicle at the first vehicle
     * of the imported garage (or clears it). Throws when the database write fails; nothing is changed then.
     *
     * Files first: the staged files move into the attachment directory under fresh names (so none collides with a
     * file in use), then the transaction points the records at them, and only after it committed the old files go.
     * The database never points at a missing file; a crash in between leaves orphans for the startup sweep. The
     * staged track files are read into the transaction one ride at a time.
     */
    suspend fun replaceAll(preview: ImportPreview) {
        val names = preview.data.fileNames().associateWith { newFileName(checkNotNull(FileKind.ofName(it))) }
        val old = attachments.referencedFiles()
        val staging = attachments.files.stagingDir
        try {
            attachments.files.moveFromStaging(names)
            dao.replaceAll(preview.data.withFileNames(names)) {
                preview.trackFiles.forEach { (rideId, name) ->
                    // On the transaction's background thread; checked when the export was read
                    val track =
                        File(staging, name).bufferedReader().use { readTrack(it) } ?: throw IOException("track $name")
                    dao.insertTrackPoints(track.toTrackPoints(rideId))
                }
            }
        } catch (e: Exception) {
            attachments.files.delete(names.values)
            throw e
        } finally {
            attachments.files.clearStaging()
        }
        attachments.files.delete(old)
        val first =
            preview.data.vehicles
                .filter { it.archivedAt == null }
                .minByOrNull { it.id }
        // The data is in; a failed preference write only leaves the shown vehicle to the garage fallback
        runCatching { preferences.setLastVehicleId(first?.id) }
    }
}
