package de.revlog.app.export

import de.revlog.app.attachment.FileKind
import de.revlog.app.attachment.HEADER_BYTES
import de.revlog.app.attachment.MAX_FILE_BYTES
import de.revlog.app.attachment.isValidFileName
import de.revlog.app.ride.isValidTrackFileName
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.io.Writer
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/*
 * The export zip: data.json at the root, the files of attachments and vehicle photos under attachments/ beside
 * it, and the track files of recorded rides under tracks/. Other entries are ignored on import.
 */

const val DATA_ENTRY = "data.json"

/** The directory of attachment and photo files in the zip. */
const val ATTACHMENTS_DIR = "attachments/"

/** The directory of ride track files in the zip. */
const val TRACKS_DIR = "tracks/"

/** Where the file [name] sits in the zip: tracks under [TRACKS_DIR], everything else under [ATTACHMENTS_DIR]. */
fun zipPath(name: String): String = (if (isValidTrackFileName(name)) TRACKS_DIR else ATTACHMENTS_DIR) + name

/** The file name of the zip entry [path] when it is one an export writes, else null. */
private fun fileNameOf(path: String): String? {
    val name =
        when {
            path.startsWith(ATTACHMENTS_DIR) -> path.removePrefix(ATTACHMENTS_DIR).takeIf(::isValidFileName)
            path.startsWith(TRACKS_DIR) -> path.removePrefix(TRACKS_DIR).takeIf(::isValidTrackFileName)
            else -> null
        }
    return name?.takeIf { zipPath(it) == path }
}

/**
 * data.json larger than this is not read, so a wrong file cannot exhaust memory. Tracks and attachments get their
 * own entries, so data.json stays small.
 */
const val MAX_DATA_BYTES = 16 * 1024 * 1024

/** The most bytes all files under attachments/ and tracks/ of one import may take on disk (2 GiB). */
const val MAX_STAGED_BYTES = 2L * 1024 * 1024 * 1024

/** The most files under attachments/ and tracks/ one import stages. */
const val MAX_STAGED_FILES = 10_000

/** What an export zip holds. */
sealed interface ZipContent {
    /**
     * data.json, and the files it names staged from attachments/ and tracks/ with the kind their first bytes show
     * (null for a track file or anything the app does not write).
     */
    data class Data(
        val json: String,
        val files: Map<String, FileKind?> = emptyMap(),
    ) : ZipContent

    /** Not a zip, or no data.json in it. */
    data object Missing : ZipContent

    /** data.json is larger than [MAX_DATA_BYTES]. */
    data object TooLarge : ZipContent

    /** A file under attachments/ or tracks/ comes before data.json, so the import cannot tell which it needs. */
    data object FilesBeforeData : ZipContent

    /** A named file is empty, larger than allowed or in the zip twice. */
    data class BadFile(
        val name: String,
    ) : ZipContent

    /** data.json names more files than one import stages. */
    data object TooManyFiles : ZipContent

    /** The named files together take more than one import stages. */
    data object FilesTooLarge : ZipContent
}

/** The suggested file name, e.g. `revlog-export-2026-12-01.zip`. */
fun exportFileName(date: LocalDate): String = "revlog-export-$date.zip"

/**
 * Writes the export zip to [out], data.json first, then [files] (zip name to file) under attachments/ and the
 * [tracks] (zip name to a writer of its content) under tracks/, one at a time.
 */
fun writeExportZip(
    out: OutputStream,
    dataJson: String,
    files: Map<String, File> = emptyMap(),
    tracks: Map<String, (Writer) -> Unit> = emptyMap(),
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
    tracks.forEach { (name, write) ->
        zip.putNextEntry(ZipEntry(TRACKS_DIR + name))
        // Flushed, not closed: closing would close the zip
        val writer = OutputStreamWriter(zip, Charsets.UTF_8).buffered()
        write(writer)
        writer.flush()
        zip.closeEntry()
    }
    zip.finish()
}

/**
 * Reads data.json of an export zip into memory, stopping as soon as it exceeds [maxBytes]; it comes first in the
 * zip, and a file under attachments/ or tracks/ before it is refused. [named] tells from data.json which files it
 * needs (none when it is not valid); only those stream into [stagingDir] (skipped without one), each up to
 * [maxFileBytes] and together up to [maxTotalBytes] and [maxFiles]. Entries other than those are ignored. The
 * caller cleans the directory up.
 */
fun readExportZip(
    input: InputStream,
    stagingDir: File? = null,
    maxBytes: Int = MAX_DATA_BYTES,
    maxFileBytes: Long = MAX_FILE_BYTES,
    maxTotalBytes: Long = MAX_STAGED_BYTES,
    maxFiles: Int = MAX_STAGED_FILES,
    named: (json: String) -> Set<String> = { emptySet() },
): ZipContent =
    try {
        val zip = ZipInputStream(input)
        var json: String? = null
        var wanted = emptySet<String>()
        val files = HashMap<String, FileKind?>()
        var total = 0L
        for (entry in generateSequence { zip.nextEntry }) {
            if (entry.isDirectory) continue
            val name = entry.name
            val fileName = fileNameOf(name)
            when {
                name == DATA_ENTRY && json == null -> {
                    val text = zip.readCapped(maxBytes)?.toString(Charsets.UTF_8) ?: return ZipContent.TooLarge
                    json = text
                    if (stagingDir == null) break
                    wanted = named(text)
                    if (wanted.size > maxFiles) return ZipContent.TooManyFiles
                    if (wanted.isEmpty()) break
                }

                fileName == null || stagingDir == null -> {
                    continue
                }

                json == null -> {
                    return ZipContent.FilesBeforeData
                }

                fileName in wanted -> {
                    if (fileName in files) return ZipContent.BadFile(fileName)
                    val remaining = maxTotalBytes - total
                    when (val staged = zip.stage(File(stagingDir, fileName), minOf(maxFileBytes, remaining))) {
                        is Staging.Done -> {
                            files[fileName] = staged.kind
                            total += staged.size
                        }

                        Staging.Empty -> {
                            return ZipContent.BadFile(fileName)
                        }

                        Staging.Overflow -> {
                            return if (maxFileBytes <= remaining) {
                                ZipContent.BadFile(fileName)
                            } else {
                                ZipContent.FilesTooLarge
                            }
                        }
                    }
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

/** How copying one file to the staging directory went. */
private sealed interface Staging {
    /** Copied: [size] bytes, of the kind its first bytes show (null for none the app writes). */
    class Done(
        val kind: FileKind?,
        val size: Long,
    ) : Staging

    data object Empty : Staging

    /** Larger than allowed; the copy stopped. */
    data object Overflow : Staging
}

/** Copies the rest of the stream to [target], up to [maxBytes]. */
private fun InputStream.stage(
    target: File,
    maxBytes: Long,
): Staging {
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
            if (total > maxBytes) return Staging.Overflow
            out.write(buffer, 0, read)
        }
    }
    if (total == 0L) return Staging.Empty
    return Staging.Done(FileKind.ofHeader(header.copyOf(headerSize)), total)
}
