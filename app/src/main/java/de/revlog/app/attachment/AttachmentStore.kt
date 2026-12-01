package de.revlog.app.attachment

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Size
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Why a picked or captured file was not added. */
enum class AddFailure {
    /** A PDF above [MAX_FILE_BYTES]. */
    TooLarge,

    /** Not an image or PDF the app can read. */
    Unreadable,
}

/** A file written to the attachment directory, or why there is none. */
sealed interface AddResult {
    data class Added(
        val file: String,
        val kind: FileKind,
    ) : AddResult

    data class Failed(
        val failure: AddFailure,
    ) : AddResult
}

/**
 * The files of attachments and vehicle photos in app-private storage (`files/attachments/`), named by generated
 * ids. Photos are downscaled to [MAX_PHOTO_EDGE] px on the long edge and re-encoded as JPEG, which also drops
 * their metadata (location); PDFs are copied as they are. `files/import-staging/` holds the files of an export
 * being imported.
 */
class AttachmentStore(
    private val context: Context,
) {
    private val resolver: ContentResolver = context.contentResolver
    val dir: File = File(context.filesDir, "attachments")
    val stagingDir: File = File(context.filesDir, "import-staging")
    private val captureDir = File(context.cacheDir, "camera")

    fun file(name: String): File = File(dir, name)

    /** A content uri other apps can read once granted, for opening a file in the system viewer. */
    fun uri(name: String): Uri = FileProvider.getUriForFile(context, authority, file(name))

    /** FileProvider authority, under the app id (see the manifest). */
    private val authority = "${context.packageName}.files"

    /**
     * The capture file [name] from [newCapture], for a form restored after the process died while the camera app
     * was open; null for a name the app would not write.
     */
    fun capture(name: String): File? = if (isValidFileName(name)) File(captureDir, name) else null

    /** A fresh file the camera app writes a photo to, and its uri for the capture intent. */
    fun newCapture(): Pair<File, Uri> {
        captureDir.mkdirs()
        val target = File(captureDir, newFileName(FileKind.Jpeg))
        return target to FileProvider.getUriForFile(context, authority, target)
    }

    /** Stores a picked image (any format the platform decodes) as a downscaled JPEG. */
    suspend fun addImage(uri: Uri): AddResult =
        withContext(Dispatchers.IO) { addPhoto(ImageDecoder.createSource(resolver, uri)) }

    /** Stores the photo the camera wrote to [capture] as a downscaled JPEG, then deletes the capture. */
    suspend fun addCapture(capture: File): AddResult =
        withContext(Dispatchers.IO) {
            try {
                addPhoto(ImageDecoder.createSource(capture))
            } finally {
                capture.delete()
            }
        }

    /** Copies a picked PDF as it is, up to [MAX_FILE_BYTES]. */
    suspend fun addPdf(uri: Uri): AddResult =
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val name = newFileName(FileKind.Pdf)
            val target = file(name)
            val result =
                try {
                    val input = resolver.openInputStream(uri) ?: throw IOException("no stream")
                    input.use { copyPdf(it, target) }
                } catch (_: IOException) {
                    AddFailure.Unreadable
                } catch (_: SecurityException) {
                    AddFailure.Unreadable
                }
            if (result == null) {
                AddResult.Added(name, FileKind.Pdf)
            } else {
                target.delete()
                AddResult.Failed(result)
            }
        }

    /** Copies [input] to [target]; the failure, or null when it is a PDF within the size limit. */
    private fun copyPdf(
        input: InputStream,
        target: File,
    ): AddFailure? {
        val header = ByteArray(HEADER_BYTES)
        var headerSize = 0
        var total = 0L
        val buffer = ByteArray(64 * 1024)
        target.outputStream().use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (headerSize < HEADER_BYTES) {
                    val take = minOf(read, HEADER_BYTES - headerSize)
                    buffer.copyInto(header, headerSize, 0, take)
                    headerSize += take
                }
                total += read
                if (total > MAX_FILE_BYTES) return AddFailure.TooLarge
                out.write(buffer, 0, read)
            }
        }
        return if (FileKind.ofHeader(header.copyOf(headerSize)) == FileKind.Pdf) null else AddFailure.Unreadable
    }

    private fun addPhoto(source: ImageDecoder.Source): AddResult {
        dir.mkdirs()
        val bitmap =
            try {
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val size = info.size
                    val scale = MAX_PHOTO_EDGE.toFloat() / max(size.width, size.height)
                    if (scale < 1f) {
                        decoder.setTargetSize(
                            (size.width * scale).roundToInt().coerceAtLeast(1),
                            (size.height * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } catch (_: IOException) {
                return AddResult.Failed(AddFailure.Unreadable)
            } catch (_: SecurityException) {
                return AddResult.Failed(AddFailure.Unreadable)
            }
        val name = newFileName(FileKind.Jpeg)
        val target = file(name)
        return try {
            target.outputStream().use { out ->
                // JPEG has no transparency; a PNG with alpha gets a white ground instead of black
                val opaque =
                    if (bitmap.hasAlpha()) {
                        createBitmap(bitmap.width, bitmap.height).also {
                            Canvas(it).apply {
                                drawColor(Color.WHITE)
                                drawBitmap(bitmap, 0f, 0f, null)
                            }
                        }
                    } else {
                        bitmap
                    }
                if (!opaque.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) throw IOException("encode")
            }
            AddResult.Added(name, FileKind.Jpeg)
        } catch (_: IOException) {
            target.delete()
            AddResult.Failed(AddFailure.Unreadable)
        }
    }

    /**
     * A small preview of [name] whose long edge is about [edgePx]: the image itself, or a PDF's first page. Null
     * when the file is missing or cannot be read.
     */
    suspend fun thumbnail(
        name: String,
        edgePx: Int,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            val source = file(name)
            if (!source.isFile) return@withContext null
            when (FileKind.ofName(name)) {
                FileKind.Jpeg -> decodeScaled(source, edgePx)
                FileKind.Pdf -> renderFirstPage(source, edgePx)
                null -> null
            }
        }

    /** [name] decoded to fit [maxEdgePx], for the in-app viewer. */
    suspend fun image(
        name: String,
        maxEdgePx: Int,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            val source = file(name)
            if (source.isFile) decodeScaled(source, maxEdgePx) else null
        }

    private fun decodeScaled(
        source: File,
        edgePx: Int,
    ): Bitmap? =
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
                val size = info.size
                val scale = edgePx.toFloat() / max(size.width, size.height)
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (size.width * scale).roundToInt().coerceAtLeast(1),
                        (size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        } catch (_: IOException) {
            null
        }

    private fun renderFirstPage(
        source: File,
        edgePx: Int,
    ): Bitmap? =
        try {
            ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount == 0) return null
                    renderer.openPage(0).use { page ->
                        val scale = edgePx.toFloat() / max(page.width, page.height)
                        val size = Size((page.width * scale).roundToInt(), (page.height * scale).roundToInt())
                        val bitmap =
                            createBitmap(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            // A password-protected or broken PDF
            null
        }

    /** Deletes the files [names] (best effort). */
    suspend fun delete(names: Collection<String>) {
        if (names.isEmpty()) return
        withContext(Dispatchers.IO) { names.forEach { file(it).delete() } }
    }

    /** The files that exist of [names]. */
    suspend fun existing(names: Collection<String>): Set<String> =
        withContext(Dispatchers.IO) { names.filterTo(HashSet()) { file(it).isFile } }

    /**
     * Removes what a crash or a closed form left behind: files no record points to that are older than
     * [startedAtMillis], camera captures older than [CAPTURE_MAX_AGE_MILLIS] and an abandoned import. A younger
     * capture may still be picked up by a form restored after the process died while the camera app was open.
     */
    suspend fun sweep(
        referenced: Set<String>,
        startedAtMillis: Long,
    ) = withContext(Dispatchers.IO) {
        val files =
            dir
                .listFiles()
                .orEmpty()
                .filter { it.isFile }
                .map { StoredFile(it.name, it.lastModified()) }
        orphans(files, referenced, startedAtMillis).forEach { file(it).delete() }
        val oldCaptures = System.currentTimeMillis() - CAPTURE_MAX_AGE_MILLIS
        captureDir
            .listFiles()
            .orEmpty()
            .filter { it.lastModified() < oldCaptures }
            .forEach { it.delete() }
        stagingDir
            .listFiles()
            .orEmpty()
            .filter { it.lastModified() < startedAtMillis }
            .forEach { it.delete() }
    }

    /** Empties the import staging directory. */
    suspend fun clearStaging() = withContext(Dispatchers.IO) { stagingDir.deleteRecursively() }

    /** A fresh, empty import staging directory. */
    suspend fun newStaging(): File =
        withContext(Dispatchers.IO) {
            stagingDir.deleteRecursively()
            if (!stagingDir.mkdirs()) throw IOException("staging")
            stagingDir
        }

    /**
     * Moves staged files into the attachment directory, each under the new name [names] gives it, so none can
     * collide with a file in use. On failure the files moved so far are deleted and the error rethrown.
     */
    suspend fun moveFromStaging(names: Map<String, String>) =
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val moved = ArrayList<String>()
            try {
                names.forEach { (staged, name) ->
                    if (!File(stagingDir, staged).renameTo(file(name))) throw IOException("move $staged")
                    moved += name
                }
            } catch (e: IOException) {
                moved.forEach { file(it).delete() }
                throw e
            }
        }

    companion object {
        /** Long edge of a stored photo: sharp enough to read a receipt, small enough for the export. */
        const val MAX_PHOTO_EDGE = 2048

        const val JPEG_QUALITY = 85

        /** Camera captures older than this (24 h) are left over: no restored form will pick them up any more. */
        const val CAPTURE_MAX_AGE_MILLIS = 24L * 60 * 60 * 1000
    }
}
