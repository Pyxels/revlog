package de.revlog.app.ui.feedback

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.feedback.FeedbackKind
import de.revlog.app.feedback.ReportContext
import de.revlog.app.feedback.Stroke
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

/** A screen picture taken at the Feedback tap: its PNG bytes and the same as an image to show. */
class Capture(
    val png: ByteArray,
    val image: ImageBitmap,
)

/** What the Feedback tap took: the moment, where the app was, and the picture (null when it failed). */
class Taken(
    val at: Instant,
    val context: ReportContext,
    val capture: Capture?,
)

/**
 * Feedback mode for the whole app (scoped to the activity): the Feedback button's state, the report being written
 * in the sheet and saving it. The kind, words and picture switch hold until Save or Cancel; a new tap takes a new
 * picture without marks.
 */
class FeedbackViewModel(
    private val container: AppContainer,
) : ViewModel() {
    /** The trail of screens and actions the root navigation and the vehicle tabs feed. */
    val trail = container.feedbackTrail

    /** Whether feedback mode is on. */
    val mode: StateFlow<Boolean> =
        container.preferences.feedbackMode.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** The last tap's picture and context; null while no report is being written. */
    var taken by mutableStateOf<Taken?>(null)
        private set

    /** Whether the sheet shows; back or a tap outside hides it and keeps what was entered. */
    var sheetOpen by mutableStateOf(false)
        private set

    var kind by mutableStateOf(FeedbackKind.Bug)
    val words = TextFieldState()
    var includePicture by mutableStateOf(true)

    /** The marks drawn on the current picture. */
    var strokes by mutableStateOf<List<Stroke>>(emptyList())

    var saving by mutableStateOf(false)
        private set

    /** Whether the last save failed; shown in the sheet. */
    var saveFailed by mutableStateOf(false)
        private set

    private var opening = false

    /** The tap: [capture] takes the picture of the app's window first, then the sheet opens. */
    fun open(capture: suspend () -> Capture?) {
        if (opening || saving) return
        opening = true
        container.feedbackTrail.record("feedback opened")
        val context = container.reportContext()
        viewModelScope.launch {
            try {
                val picture = capture()
                taken = Taken(Instant.now(), context, picture)
                strokes = emptyList()
                saveFailed = false
                sheetOpen = true
            } finally {
                opening = false
            }
        }
    }

    /** Back or a tap outside the sheet: hidden, what was entered stays for the next tap. */
    fun hide() {
        if (!saving) sheetOpen = false
    }

    fun cancel() {
        if (saving) return
        reset()
    }

    fun save() {
        val current = taken ?: return
        if (saving) return
        saving = true
        saveFailed = false
        viewModelScope.launch {
            val picture = current.capture?.takeIf { includePicture }
            val saved =
                container.feedbackReports.save(
                    createdAt = current.at,
                    kind = kind,
                    words = words.text.toString().trim(),
                    context = current.context,
                    picture = picture?.png,
                    strokes = if (picture != null) strokes else emptyList(),
                )
            saving = false
            if (saved) reset() else saveFailed = true
        }
    }

    private fun reset() {
        sheetOpen = false
        taken = null
        kind = FeedbackKind.Bug
        words.clearText()
        includePicture = true
        strokes = emptyList()
        saveFailed = false
    }
}
