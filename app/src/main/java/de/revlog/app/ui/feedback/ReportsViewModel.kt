package de.revlog.app.ui.feedback

import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.feedback.FeedbackReport
import de.revlog.app.feedback.Stroke
import de.revlog.app.feedback.decodePicture
import de.revlog.app.feedback.toStrokes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

/** The largest edge a picture is decoded at for the report page: a screen picture always fits whole. */
private const val FULL_EDGE = 8_192

/** Saving all reports as one file. */
sealed interface ReportsSave {
    data object Idle : ReportsSave

    data object Saving : ReportsSave

    data class Saved(
        val count: Int,
    ) : ReportsSave

    data object Failed : ReportsSave
}

/** Settings, Feedback, Reports: the list, saving them all as one zip and deleting them all. */
class ReportsViewModel(
    private val container: AppContainer,
) : ViewModel() {
    /** Newest first; null until read. */
    val reports: StateFlow<List<FeedbackReport>?> =
        container.feedbackReports.reports.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var save by mutableStateOf<ReportsSave>(ReportsSave.Idle)
        private set

    /** Whether the inline "delete all" confirmation shows. */
    var confirmDelete by mutableStateOf(false)

    fun fileName(today: LocalDate): String = "revlog-feedback-$today.zip"

    fun shown(report: FeedbackReport) = container.feedbackReports.shown(report)

    /** Writes every report into the document [uri] the system picker created; a failed write deletes it. */
    fun saveAll(uri: Uri) {
        if (save == ReportsSave.Saving) return
        save = ReportsSave.Saving
        val resolver = container.contentResolver
        viewModelScope.launch {
            val count = reports.value?.size ?: 0
            val ok =
                withContext(Dispatchers.IO + NonCancellable) {
                    try {
                        val out = resolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")
                        out.use { container.feedbackReports.writeZip(it) }
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        runCatching { DocumentsContract.deleteDocument(resolver, uri) }
                        false
                    }
                }
            save = if (ok) ReportsSave.Saved(count) else ReportsSave.Failed
        }
    }

    fun pickerUnavailable() {
        save = ReportsSave.Failed
    }

    fun deleteAll() {
        confirmDelete = false
        save = ReportsSave.Idle
        viewModelScope.launch { container.feedbackReports.deleteAll() }
    }
}

/** One report's page: its facts, the picture with its marks, the words to change, and delete. */
class ReportViewModel(
    private val container: AppContainer,
    private val id: String,
) : ViewModel() {
    private val store = container.feedbackReports

    /** Null until read, and once the report is gone. */
    val report: StateFlow<FeedbackReport?> =
        store.reports
            .map { list -> list.firstOrNull { it.id == id } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The picture as taken, for showing with its marks and for the markup view; null while loading or none. */
    var picture by mutableStateOf<ImageBitmap?>(null)
        private set

    val words = TextFieldState()
    private var savedWords: String? = null

    var markFailed by mutableStateOf(false)
        private set

    var deleted by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val loaded = store.get(id) ?: return@launch
            savedWords = loaded.words
            words.setTextAndPlaceCursorAtEnd(loaded.words)
            if (loaded.picture) picture = decodePicture(store.picture(id), FULL_EDGE)?.asImageBitmap()
        }
    }

    fun strokes(report: FeedbackReport): List<Stroke> = report.marks.toStrokes()

    fun wordsChanged(): Boolean = savedWords != null && words.text.toString().trim() != savedWords

    fun saveWords() {
        val text = words.text.toString().trim()
        if (savedWords == null || text == savedWords) return
        savedWords = text
        container.saveReportWords(id, text)
    }

    fun saveMarks(strokes: List<Stroke>) {
        markFailed = false
        val saved = container.saveReportMarks(id, strokes)
        viewModelScope.launch { markFailed = !saved.await() }
    }

    fun delete() {
        viewModelScope.launch {
            store.delete(id)
            deleted = true
        }
    }

    /** Words typed and not saved are saved on leaving the page. */
    override fun onCleared() {
        if (!deleted) saveWords()
    }
}
