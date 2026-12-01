package de.revlog.app.ui.expense

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.costs.ExpenseCategory
import de.revlog.app.data.AttachmentOwner
import de.revlog.app.data.Expense
import de.revlog.app.data.Vehicle
import de.revlog.app.format.centsInputText
import de.revlog.app.format.parseCents
import de.revlog.app.ui.attachment.AttachmentDraft
import de.revlog.app.ui.components.trimmedOrNull
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Fields that can hold an error, in form order. */
enum class ExpenseField { Category, Amount }

/**
 * Logs an expense ([entryId] null) or edits one. With [copyOfId] a new expense starts as a copy of that one, dated
 * today: how recurring costs such as insurance are entered again.
 */
class ExpenseFormViewModel(
    private val container: AppContainer,
    state: SavedStateHandle,
    private val vehicleId: Long,
    private val entryId: Long?,
    copyOfId: Long?,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()
    var date by mutableStateOf(today)
    var category by mutableStateOf<ExpenseCategory?>(null)
    val amount = TextFieldState()
    val notes = TextFieldState()
    var showNotes by mutableStateOf(false)
    var datePickerOpen by mutableStateOf(false)

    var vehicle by mutableStateOf<Vehicle?>(null)
        private set

    private var original: Expense? = null
    val editing: Boolean get() = entryId != null

    private var attempted by mutableStateOf(false)
    private var saving = false

    /** The id of the saved expense, once saved. */
    var savedId by mutableStateOf<Long?>(null)
        private set

    /** Receipts; added files are copied at once, rows follow on save. A copy starts without the original's. */
    val attachments = AttachmentDraft(container.attachments, viewModelScope, state)

    init {
        viewModelScope.launch {
            if (entryId != null) attachments.load(AttachmentOwner.Expense(entryId))
            when {
                entryId != null -> container.expenses.get(entryId)?.let { fill(it, keepDate = true) }
                copyOfId != null -> container.expenses.get(copyOfId)?.let { fill(it, keepDate = false) }
            }
            vehicle = container.vehicles.get(vehicleId)
        }
    }

    private fun fill(
        expense: Expense,
        keepDate: Boolean,
    ) {
        if (keepDate) {
            original = expense
            date = expense.date
        }
        category = expense.category
        amount.setTextAndPlaceCursorAtEnd(centsInputText(expense.amountCents))
        notes.setTextAndPlaceCursorAtEnd(expense.notes.orEmpty())
        showNotes = expense.notes != null
    }

    private val amountCents: Long? get() = parseCents(amount.text.toString())

    fun hasError(field: ExpenseField): Boolean =
        attempted &&
            when (field) {
                ExpenseField.Category -> category == null
                ExpenseField.Amount -> amountCents == null
            }

    /** Saves when every field is valid; otherwise returns the first field with an error. */
    fun save(): ExpenseField? {
        attempted = true
        ExpenseField.entries.firstOrNull(::hasError)?.let { return it }
        val picked = category ?: return ExpenseField.Category
        val cents = amountCents ?: return ExpenseField.Amount
        if (saving || vehicle == null) return null
        saving = true
        val expense =
            (original ?: Expense(vehicleId = vehicleId, date = date, category = picked, amountCents = cents)).copy(
                date = date,
                category = picked,
                amountCents = cents,
                notes = notes.trimmedOrNull(),
            )
        viewModelScope.launch {
            val changes = attachments.changes()
            attachments.commit()
            savedId = container.expenses.save(expense, changes)
        }
        return null
    }

    override fun onCleared() {
        attachments.discard()
    }
}
