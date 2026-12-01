package de.revlog.app.data

import kotlinx.coroutines.flow.Flow

class ExpenseRepository(
    private val dao: ExpenseDao,
    private val attachments: AttachmentRepository,
) {
    fun observeForVehicle(vehicleId: Long): Flow<List<Expense>> = dao.observeForVehicle(vehicleId)

    fun observe(id: Long): Flow<Expense?> = dao.observe(id)

    suspend fun get(id: Long): Expense? = dao.get(id)

    /** Inserts a new expense ([Expense.id] 0) or updates one, and applies [attachmentChanges]; returns its id. */
    suspend fun save(
        expense: Expense,
        attachmentChanges: AttachmentChanges = AttachmentChanges.None,
    ): Long =
        attachments
            .saveWith(attachmentChanges) {
                val id =
                    if (expense.id == 0L) {
                        dao.insert(expense)
                    } else {
                        dao.update(expense)
                        expense.id
                    }
                AttachmentOwner.Expense(id)
            }.id

    /** Deletes the expense and its attachments. */
    suspend fun delete(expense: Expense) =
        attachments.deleteWith(AttachmentOwner.Expense(expense.id)) { dao.delete(expense) }
}
