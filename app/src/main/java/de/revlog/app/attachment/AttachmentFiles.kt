package de.revlog.app.attachment

import java.util.UUID

/*
 * Rules for the files behind attachments and vehicle photos, shared by the store and the export. Pure JVM.
 * Files are named by a generated id plus the extension of their kind, never by a user's file name.
 */

/** What a stored file is. Photos are always re-encoded to JPEG; PDFs are kept as they are. */
enum class FileKind(
    val mimeType: String,
    val extension: String,
) {
    Jpeg("image/jpeg", "jpg"),
    Pdf("application/pdf", "pdf"),
    ;

    companion object {
        fun ofMimeType(mimeType: String): FileKind? = entries.firstOrNull { it.mimeType == mimeType }

        /** The kind a file name's extension names, or null for a name the app would never write. */
        fun ofName(name: String): FileKind? =
            if (isValidFileName(name)) entries.firstOrNull { name.endsWith(".${it.extension}") } else null

        /** The kind the first bytes of a file show, or null for anything else. */
        fun ofHeader(header: ByteArray): FileKind? =
            when {
                header.startsWith(JPEG_MAGIC) -> Jpeg
                header.startsWith(PDF_MAGIC) -> Pdf
                else -> null
            }
    }
}

/** Bytes [FileKind.ofHeader] needs. */
const val HEADER_BYTES = 5

private val JPEG_MAGIC = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
private val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)

private fun ByteArray.startsWith(prefix: ByteArray) =
    size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

/** The largest file the app stores or imports (32 MiB); photos are downscaled far below it. */
const val MAX_FILE_BYTES = 32L * 1024 * 1024

private val FILE_NAME = Regex("[A-Za-z0-9_-]{1,64}\\.(jpg|pdf)")

/** A name the app could have generated: no path separators, no dots but the extension's, a known extension. */
fun isValidFileName(name: String): Boolean = FILE_NAME.matches(name)

/** A fresh file name for a file of [kind]. */
fun newFileName(kind: FileKind): String = "${UUID.randomUUID()}.${kind.extension}"

/** A file found in the attachment directory. */
data class StoredFile(
    val name: String,
    val lastModifiedMillis: Long,
)

/**
 * The files of [files] no record points to ([referenced]) and which were written before [startedAtMillis]. Files
 * written since then may belong to a form that has not saved yet, so they are left alone.
 */
fun orphans(
    files: List<StoredFile>,
    referenced: Set<String>,
    startedAtMillis: Long,
): List<String> = files.filter { it.name !in referenced && it.lastModifiedMillis < startedAtMillis }.map { it.name }
