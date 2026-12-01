package de.revlog.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import de.revlog.app.export.ImportError
import de.revlog.app.export.ImportPreview
import de.revlog.app.export.ParsedExport
import de.revlog.app.export.ZipContent
import de.revlog.app.export.encodeExport
import de.revlog.app.export.parseExport
import de.revlog.app.export.readExportZip
import de.revlog.app.export.toDocument
import de.revlog.app.export.writeExportZip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.time.Instant

/** Export to and import from a zip the user picks through the system file picker. */
class TransferRepository(
    private val dao: TransferDao,
    private val preferences: AppPreferences,
    private val resolver: ContentResolver,
    private val appVersion: String,
) {
    /**
     * Writes everything to [uri]; returns what was written. When that fails, the document the picker created is
     * deleted (best effort), so no empty or partial zip remains, and the error is rethrown.
     */
    suspend fun export(uri: Uri): AllData =
        try {
            val data = dao.readAll()
            val text = encodeExport(data.toDocument(appVersion, Instant.now()))
            withContext(Dispatchers.IO) {
                val out = resolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException(uri.toString())
                out.use { writeExportZip(it, text) }
            }
            data
        } catch (e: Exception) {
            withContext(NonCancellable + Dispatchers.IO) {
                runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            }
            throw e
        }

    /** Reads and checks the export at [uri] without touching the database. Throws an IOException on read errors. */
    suspend fun read(uri: Uri): ParsedExport =
        withContext(Dispatchers.IO) {
            val input = resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
            when (val content = input.use { readExportZip(it) }) {
                is ZipContent.Data -> parseExport(content.json)
                ZipContent.Missing -> ParsedExport.Invalid(ImportError.NotAnExport)
                ZipContent.TooLarge -> ParsedExport.Invalid(ImportError.TooLarge)
            }
        }

    /**
     * Replaces all data with [preview] in one transaction, then points the last used vehicle at the first vehicle
     * of the imported garage (or clears it). Throws when the database write fails; nothing is changed then.
     */
    suspend fun replaceAll(preview: ImportPreview) {
        dao.replaceAll(preview.data)
        val first =
            preview.data.vehicles
                .filter { it.archivedAt == null }
                .minByOrNull { it.id }
        // The data is in; a failed preference write only leaves the shown vehicle to the garage fallback
        runCatching { preferences.setLastVehicleId(first?.id) }
    }
}
