package de.revlog.app.ui.settings

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.AllData
import de.revlog.app.export.ImportError
import de.revlog.app.export.ImportPreview
import de.revlog.app.export.ParsedExport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How many records of each kind an export holds. */
data class TransferCounts(
    val vehicles: Int,
    val odometerReadings: Int,
    val serviceTasks: Int,
    val serviceEntries: Int,
    val fuelEntries: Int,
    val expenses: Int,
    val rides: Int,
    val attachments: Int,
)

fun AllData.counts() =
    TransferCounts(
        vehicles.size,
        odometerReadings.size,
        serviceTasks.size,
        serviceEntries.size,
        fuelEntries.size,
        expenses.size,
        rides.size,
        attachments.size + vehicles.count { it.photoFile != null },
    )

/** Export and import progress, shown below the settings rows. */
sealed interface TransferState {
    data object Idle : TransferState

    data object Exporting : TransferState

    data object Reading : TransferState

    data object Importing : TransferState

    /** A valid export waits for the user to confirm that it replaces all data. */
    data class Confirm(
        val preview: ImportPreview,
    ) : TransferState

    data class Exported(
        val counts: TransferCounts,
    ) : TransferState

    data class Imported(
        val counts: TransferCounts,
    ) : TransferState

    /** The export could not be written; the picked file was deleted where the provider allows it. */
    data object ExportFailed : TransferState

    /** The file could not be read ([error] null) or is not a valid export; nothing was changed. */
    data class ImportRejected(
        val error: ImportError?,
    ) : TransferState

    /** Writing the import failed; the transaction rolled back, so nothing was changed. */
    data object ImportFailed : TransferState

    /** A ride is being recorded for a vehicle the import would replace; it has to be saved or discarded first. */
    data object RecordingBlocksImport : TransferState
}

class SettingsViewModel(
    private val container: AppContainer,
) : ViewModel() {
    /** The app's version name, for the About row. */
    val appVersion: String = container.appVersion

    /** Whether feedback mode is on; null until loaded. */
    val feedbackMode: StateFlow<Boolean?> =
        container.preferences.feedbackMode.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** How many feedback reports are stored; null until read. */
    val reportCount: StateFlow<Int?> =
        container.feedbackReports.reports
            .map { it.size }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setFeedbackMode(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setFeedbackMode(enabled) }
    }

    /** Whether automatic rides are on; null until loaded. */
    val autoRidesEnabled: StateFlow<Boolean?> =
        container.preferences.autoRidesEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Whether reminder notifications are on; null until loaded. */
    val remindersEnabled: StateFlow<Boolean?> =
        container.preferences.remindersEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Whether the system lets the app post notifications; refreshed when the screen resumes. */
    var canNotify by mutableStateOf(container.notifier.canPost())
        private set

    fun refreshCanNotify() {
        canNotify = container.notifier.canPost()
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setRemindersEnabled(enabled) }
    }

    /** Whether the app asked for the notification permission before, so a refusal now is final. */
    suspend fun permissionAsked(): Boolean = container.preferences.notificationPermissionAsked.first()

    fun markPermissionAsked() {
        viewModelScope.launch { container.preferences.setNotificationPermissionAsked() }
    }

    var state by mutableStateOf<TransferState>(TransferState.Idle)
        private set

    val busy: Boolean
        get() =
            state.let {
                it is TransferState.Exporting || it is TransferState.Reading ||
                    it is TransferState.Importing
            }

    /**
     * Writes the export to [uri]. Runs to the end even if the screen is left; a failed export deletes the file the
     * picker created.
     */
    fun export(uri: Uri) {
        if (busy) return
        state = TransferState.Exporting
        viewModelScope.launch {
            state =
                withContext(NonCancellable) {
                    try {
                        TransferState.Exported(container.transfer.export(uri).counts())
                    } catch (_: Exception) {
                        TransferState.ExportFailed
                    }
                }
        }
    }

    /** Reads and checks the picked file; a valid one waits in [TransferState.Confirm]. */
    fun read(uri: Uri) {
        if (busy) return
        if (container.rideRecorder.state.value != null) {
            state = TransferState.RecordingBlocksImport
            return
        }
        state = TransferState.Reading
        viewModelScope.launch {
            state =
                try {
                    when (val parsed = container.transfer.read(uri)) {
                        is ParsedExport.Valid -> TransferState.Confirm(parsed.preview)
                        is ParsedExport.Invalid -> TransferState.ImportRejected(parsed.error)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    TransferState.ImportRejected(null)
                }
        }
    }

    /** Replaces all data with the confirmed export. Runs to the end even if the screen is left meanwhile. */
    fun confirmImport() {
        val preview = (state as? TransferState.Confirm)?.preview ?: return
        // No recording may start while the data is replaced: it could lose its vehicle
        if (!container.rideRecorder.beginImport()) {
            container.discardStagedImport()
            state = TransferState.RecordingBlocksImport
            return
        }
        state = TransferState.Importing
        viewModelScope.launch {
            state =
                withContext(NonCancellable) {
                    try {
                        // Shown reminders point at tasks the import replaces; ids may be reused by other ones
                        container.notifier.cancelAll()
                        container.transfer.replaceAll(preview)
                        TransferState.Imported(preview.data.counts())
                    } catch (_: Exception) {
                        TransferState.ImportFailed
                    } finally {
                        container.rideRecorder.endImport()
                    }
                }
        }
    }

    fun cancelImport() {
        if (state is TransferState.Confirm) {
            state = TransferState.Idle
            container.discardStagedImport()
        }
    }

    override fun onCleared() {
        // Staged files of an export that is not being imported (read, waiting for confirmation, or cut off while
        // reading) go; a running import moves them itself and clears the rest
        if (state !is TransferState.Importing) container.discardStagedImport()
    }

    /** The system file picker could not be opened. */
    fun pickerUnavailable(export: Boolean) {
        state = if (export) TransferState.ExportFailed else TransferState.ImportRejected(null)
    }
}
