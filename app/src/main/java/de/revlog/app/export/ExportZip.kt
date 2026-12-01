package de.revlog.app.export

import de.revlog.app.attachment.FileKind
import de.revlog.app.attachment.HEADER_BYTES
import de.revlog.app.attachment.MAX_FILE_BYTES
import de.revlog.app.attachment.isValidFileName
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/*
 * The export zip: data.json at the root, the files of attachments and vehicle photos under attachments/ beside
 * it; tracks/ is reserved for rides. Other entries are ignored on import.
 */

const val DATA_ENTRY = "data.json"

/** The directory of attachment and photo files in the zip. */
const val ATTACHMENTS_DIR = "attachments/"

/**
 * data.json larger than this is not read, so a wrong file cannot exhaust memory. Tracks and attachments get their
 * own entries, so data.json stays small.
 */
const val MAX_DATA_BYTES = 16 * 1024 * 1024

/** What an export zip holds. */
sealed interface ZipContent {
    /** data.json, and the files staged from attachments/ with the kind their first bytes show. */
    data class Data(
        val json: String,
        val files: Map<String, FileKind?> = emptyMap(),
    ) : ZipContent

    /** Not a zip, or no data.json in it. */
    data object Missing : ZipContent

    /** data.json is larger than [MAX_DATA_BYTES]. */
    data object TooLarge : ZipContent

    /** A file under attachments/ is empty, larger than allowed or in the zip twice. */
    data class BadFile(
        val name: String,
    ) : ZipContent
}

/** The suggested file name, e.g. `revlog-export-2026-12-01.zip`. */
fun exportFileName(date: LocalDate): String = "revlog-export-$date.zip"

/** Writes the export zip to [out], data.json first, then [files] (zip name to file) under attachments/. */
fun writeExportZip(
    out: OutputStream,
    dataJson: String,
    files: Map<String, File> = emptyMap(),
) {
    val zip = ZipOutputStream(out)
    zip.putNextEntry(ZipEntry(DATA_ENTRY))
    zip.write(dataJson.toByteArray(Charsets.UTF_8))
    zip.closeEntry()
    files.forEach { (name, file) ->
        zip.putNextEntry(ZipEntry(ATTACHMENTS_DIR + name))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }
    zip.finish()
}

/**
 * Reads data.json of an export zip into memory, stopping as soon as it exceeds [maxBytes]. Files under
 * attachments/ with a name the app could have written stream into [stagingDir] (skipped without one), each up to
 * [maxFileBytes]; the caller cleans the directory up.
 */
fun readExportZip(
    input: InputStream,
    stagingDir: File? = null,
    maxBytes: Int = MAX_DATA_BYTES,
    maxFileBytes: Long = MAX_FILE_BYTES,
): ZipContent =
    try {
        val zip = ZipInputStream(input)
        var json: String? = null
        val files = HashMap<String, FileKind?>()
        for (entry in generateSequence { zip.nextEntry }) {
            if (entry.isDirectory) continue
            val name = entry.name
            when {
                name == DATA_ENTRY && json == null -> {
                    json = zip.readCapped(maxBytes)?.toString(Charsets.UTF_8) ?: return ZipContent.TooLarge
                }

                name.startsWith(ATTACHMENTS_DIR) && stagingDir != null -> {
                    val fileName = name.removePrefix(ATTACHMENTS_DIR)
                    if (!isValidFileName(fileName)) continue
                    if (fileName in files) return ZipContent.BadFile(fileName)
                    val kind =
                        zip.stage(File(stagingDir, fileName), maxFileBytes) ?: return ZipContent.BadFile(fileName)
                    files[fileName] = kind.kind
                }
            }
        }
        json?.let { ZipContent.Data(it, files) } ?: ZipContent.Missing
    } catch (_: ZipException) {
        ZipContent.Missing
    }

/** The rest of the stream, or null once it passes [maxBytes]; never buffers more than that. */
private fun InputStream.readCapped(maxBytes: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val read = read(buffer, 0, minOf(buffer.size, maxBytes + 1 - out.size()))
        if (read < 0) return out.toByteArray()
        out.write(buffer, 0, read)
        if (out.size() > maxBytes) return null
    }
}

/** A staged file and the kind its first bytes show (null for none the app writes). */
private class Staged(
    val kind: FileKind?,
)

/** Copies the rest of the stream to [target]; null when it is empty or passes [maxBytes]. */
private fun InputStream.stage(
    target: File,
    maxBytes: Long,
): Staged? {
    val header = ByteArray(HEADER_BYTES)
    var headerSize = 0
    var total = 0L
    val buffer = ByteArray(64 * 1024)
    target.outputStream().use { out ->
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            if (headerSize < HEADER_BYTES) {
                val take = minOf(read, HEADER_BYTES - headerSize)
                buffer.copyInto(header, headerSize, 0, take)
                headerSize += take
            }
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
    }
    if (total == 0L) return null
    return Staged(FileKind.ofHeader(header.copyOf(headerSize)))
}
