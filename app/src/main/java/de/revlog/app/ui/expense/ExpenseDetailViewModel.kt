package de.revlog.app.ui.expense

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Attachment
import de.revlog.app.data.AttachmentOwner
import de.revlog.app.data.Expense
import de.revlog.app.data.Vehicle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExpenseDetailState(
    val expense: Expense,
    val vehicle: Vehicle,
)

/** One expense, kept current while it is edited; deleting it ends the screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseDetailViewModel(
    private val container: AppContainer,
    entryId: Long,
) : ViewModel() {
    /** Null while loading, and once the expense is gone. */
    val state: StateFlow<ExpenseDetailState?> =
        container.expenses
            .observe(entryId)
            .filterNotNull()
            .flatMapLatest { expense ->
                container.vehicles
                    .observe(expense.vehicleId)
                    .filterNotNull()
                    .map { ExpenseDetailState(expense, it) }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val attachments: StateFlow<List<Attachment>> =
        container.attachments
            .observe(AttachmentOwner.Expense(entryId))
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var confirmDelete by mutableStateOf(false)
    private var deleting = false
    var deleted by mutableStateOf(false)
        private set

    fun delete() {
        confirmDelete = false
        val expense = state.value?.expense ?: return
        if (deleting) return
        deleting = true
        viewModelScope.launch {
            container.expenses.delete(expense)
            deleted = true
        }
    }
}
