package de.revlog.app.export

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/*
 * The export zip: data.json at the root; attachments/ and tracks/ are reserved for later slices and only
 * appear once there is something to put in them. Entries other than data.json are ignored on import for now.
 */

const val DATA_ENTRY = "data.json"

/**
 * data.json larger than this is not read, so a wrong file cannot exhaust memory. Tracks and attachments get their
 * own entries, so data.json stays small.
 */
const val MAX_DATA_BYTES = 16 * 1024 * 1024

/** What an export zip holds. */
sealed interface ZipContent {
    data class Data(
        val json: String,
    ) : ZipContent

    /** Not a zip, or no data.json in it. */
    data object Missing : ZipContent

    /** data.json is larger than [MAX_DATA_BYTES]. */
    data object TooLarge : ZipContent
}

/** The suggested file name, e.g. `revlog-export-2026-12-01.zip`. */
fun exportFileName(date: LocalDate): String = "revlog-export-$date.zip"

/** Writes the export zip to [out]; the caller closes [out]. */
fun writeExportZip(
    out: OutputStream,
    dataJson: String,
) {
    val zip = ZipOutputStream(out)
    zip.putNextEntry(ZipEntry(DATA_ENTRY))
    zip.write(dataJson.toByteArray(Charsets.UTF_8))
    zip.closeEntry()
    zip.finish()
}

/** The data.json of an export zip; reading stops as soon as it exceeds [maxBytes]. */
fun readExportZip(
    input: InputStream,
    maxBytes: Int = MAX_DATA_BYTES,
): ZipContent =
    try {
        val zip = ZipInputStream(input)
        val entry = generateSequence { zip.nextEntry }.firstOrNull { !it.isDirectory && it.name == DATA_ENTRY }
        if (entry == null) {
            ZipContent.Missing
        } else {
            zip.readCapped(maxBytes)?.let { ZipContent.Data(it.toString(Charsets.UTF_8)) } ?: ZipContent.TooLarge
        }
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
