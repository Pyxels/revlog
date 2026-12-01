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

/** data.json larger than this is not read, so a wrong file cannot exhaust memory. */
private const val MAX_DATA_BYTES = 64L * 1024 * 1024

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

/** The data.json of an export zip, or null when [input] is not a zip or has none. */
fun readExportZip(input: InputStream): String? =
    try {
        val zip = ZipInputStream(input)
        generateSequence { zip.nextEntry }
            .firstOrNull { !it.isDirectory && it.name == DATA_ENTRY }
            ?.let { zip.readCapped() }
            ?.toString(Charsets.UTF_8)
    } catch (_: ZipException) {
        null
    }

private fun InputStream.readCapped(): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        total += read
        if (total > MAX_DATA_BYTES) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
