package de.revlog.app.feedback

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val REPORT_FILE = "report.json"
private const val PICTURE_FILE = "picture.png"
private const val MARKED_PREFIX = "marked-"
private const val PNG = ".png"

private val IdFormat = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC)

private val ReportJson =
    Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = true
    }

/**
 * Feedback reports in app-private storage, apart from the data: `files/feedback/<id>/` holds `report.json`, the
 * picture as taken (`picture.png`) and the marked one (`marked-<key>.png`, the key derived from the marks in
 * `report.json`, so a marked picture never pairs with other marks). Not exported, and an import leaves them. A
 * folder without a readable `report.json` (a crash while saving) is deleted when the reports are read, and so is a
 * marked picture its report does not name.
 */
class FeedbackStore(
    private val dir: File,
    /** Draws strokes on a PNG in the markup ink; null when it cannot. */
    private val mark: suspend (png: ByteArray, strokes: List<Stroke>) -> ByteArray?,
) {
    private val mutex = Mutex()
    private val state = MutableStateFlow<List<FeedbackReport>?>(null)

    /** Every report, newest first. */
    val reports: Flow<List<FeedbackReport>> = state.onStart { ensureLoaded() }.filterNotNull()

    fun picture(id: String): File = File(File(dir, id), PICTURE_FILE)

    /** The picture with [report]'s marks; null when it has none. */
    fun marked(report: FeedbackReport): File? =
        if (report.marks.isEmpty()) null else File(File(dir, report.id), markedName(report.marks))

    /** The picture as it shows: the marked one when there are marks and it is there. */
    fun shown(report: FeedbackReport): File? =
        when {
            !report.picture -> null
            else -> marked(report)?.takeIf { it.isFile } ?: picture(report.id)
        }

    suspend fun get(id: String): FeedbackReport? {
        ensureLoaded()
        return state.value?.firstOrNull { it.id == id }
    }

    /** Files a new report; false when it could not be written (nothing is left behind). */
    suspend fun save(
        createdAt: Instant,
        kind: FeedbackKind,
        words: String,
        context: ReportContext,
        picture: ByteArray?,
        strokes: List<Stroke>,
    ): Boolean =
        io {
            loadLocked()
            val id = freeId(createdAt)
            val folder = File(dir, id)
            val marked = if (picture != null && strokes.isNotEmpty()) mark(picture, strokes) else null
            val report =
                FeedbackReport(
                    id = id,
                    createdAt = createdAt.toString(),
                    kind = kind,
                    words = words,
                    screen = context.screen,
                    trail = context.trail.map { ReportTrailLine(it.at.toString(), it.what) },
                    appVersion = context.appVersion,
                    androidVersion = context.androidVersion,
                    device = context.device,
                    screenSize = context.screenSize,
                    picture = picture != null,
                    marks = if (marked != null) strokes.toStored() else emptyList(),
                )
            try {
                if (!folder.mkdirs()) throw IOException("cannot create $id")
                if (picture != null) File(folder, PICTURE_FILE).writeBytes(picture)
                if (marked != null) File(folder, markedName(report.marks)).writeBytes(marked)
                write(report)
                state.value = listOf(report) + state.value.orEmpty()
                true
            } catch (e: IOException) {
                folder.deleteRecursively()
                false
            }
        }

    /** Changes a report's words; false when it could not be written. */
    suspend fun updateWords(
        id: String,
        words: String,
    ): Boolean = update(id) { it.copy(words = words) }

    /**
     * Replaces a report's marks (none removes the marked picture); false when they could not be stored. The new
     * marked picture is written under its own name before `report.json` names it, so a failure on the way leaves the
     * old marks with their own picture.
     */
    suspend fun updateMarks(
        id: String,
        strokes: List<Stroke>,
    ): Boolean =
        io {
            val report = loadLocked().firstOrNull { it.id == id } ?: return@io false
            if (!report.picture) return@io false
            val changed = report.copy(marks = strokes.toStored())
            try {
                marked(changed)?.let { file ->
                    val png = mark(picture(id).readBytes(), strokes) ?: return@io false
                    writeAtomically(file, png)
                }
                write(changed)
                replace(changed)
                dropStaleMarked(changed)
                true
            } catch (e: IOException) {
                false
            }
        }

    suspend fun delete(id: String) {
        io {
            File(dir, id).deleteRecursively()
            state.value = state.value?.filterNot { it.id == id }
        }
    }

    suspend fun deleteAll() {
        io {
            dir.listFiles()?.forEach { it.deleteRecursively() }
            state.value = emptyList()
        }
    }

    /** Writes every report as one zip: `reports.json` (newest first) and the pictures under `pictures/`. */
    suspend fun writeZip(out: OutputStream) {
        io {
            val reports = loadLocked()
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("reports.json"))
                zip.write(ReportJson.encodeToString(ListSerializer(FeedbackReport.serializer()), reports).toByteArray())
                zip.closeEntry()
                for (report in reports) {
                    if (!report.picture) continue
                    // A picture that is gone is left out rather than failing the whole zip
                    val picture = picture(report.id)
                    if (picture.isFile) {
                        zip.putNextEntry(ZipEntry("pictures/${report.id}.png"))
                        picture.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                    val marked = marked(report)
                    if (marked != null && marked.isFile) {
                        zip.putNextEntry(ZipEntry("pictures/${report.id}-marked.png"))
                        marked.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    private suspend fun update(
        id: String,
        change: (FeedbackReport) -> FeedbackReport,
    ): Boolean =
        io {
            val report = loadLocked().firstOrNull { it.id == id } ?: return@io false
            val changed = change(report)
            try {
                write(changed)
                replace(changed)
                true
            } catch (e: IOException) {
                false
            }
        }

    private fun replace(report: FeedbackReport) {
        state.value = state.value?.map { if (it.id == report.id) report else it }
    }

    private suspend fun ensureLoaded() {
        if (state.value == null) io { loadLocked() }
    }

    /** The reports, read from storage the first time; only under the lock. */
    private fun loadLocked(): List<FeedbackReport> {
        state.value?.let { return it }
        val folders = dir.listFiles()?.filter { it.isDirectory }.orEmpty()
        val reports =
            folders.mapNotNull { folder ->
                val report =
                    runCatching {
                        ReportJson.decodeFromString(
                            FeedbackReport.serializer(),
                            File(folder, REPORT_FILE).readText(),
                        )
                    }.getOrNull()
                if (report == null || report.id != folder.name) {
                    folder.deleteRecursively()
                    null
                } else {
                    report.also(::dropStaleMarked)
                }
            }
        return reports.sortedByDescending { it.id }.also { state.value = it }
    }

    /** Deletes the marked pictures of [report]'s folder other than the one of its marks. */
    private fun dropStaleMarked(report: FeedbackReport) {
        val keep = marked(report)?.name
        File(dir, report.id)
            .listFiles { file -> file.name.startsWith(MARKED_PREFIX) && file.name != keep }
            ?.forEach { it.delete() }
    }

    private fun freeId(createdAt: Instant): String {
        val base = IdFormat.format(createdAt)
        return generateSequence(0) { it + 1 }
            .map { if (it == 0) base else "$base-$it" }
            .first { !File(dir, it).exists() }
    }

    private fun write(report: FeedbackReport) {
        writeAtomically(
            File(File(dir, report.id), REPORT_FILE),
            ReportJson.encodeToString(FeedbackReport.serializer(), report).toByteArray(),
        )
    }

    private fun writeAtomically(
        file: File,
        bytes: ByteArray,
    ) {
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("cannot write ${file.name}")
        }
    }

    /** The marked picture's file name for [marks]: a digest of them, so other marks never find it. */
    private fun markedName(marks: List<List<Float>>): String {
        val stored = ReportJson.encodeToString(ListSerializer(ListSerializer(Float.serializer())), marks)
        val digest = MessageDigest.getInstance("SHA-256").digest(stored.toByteArray())
        return MARKED_PREFIX + digest.take(8).joinToString("") { "%02x".format(it) } + PNG
    }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { mutex.withLock { block() } }
}
