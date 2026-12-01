package de.revlog.app.data

import kotlinx.coroutines.flow.Flow

class ExpenseRepository(
    private val dao: ExpenseDao,
) {
    fun observeForVehicle(vehicleId: Long): Flow<List<Expense>> = dao.observeForVehicle(vehicleId)

    fun observe(id: Long): Flow<Expense?> = dao.observe(id)

    suspend fun get(id: Long): Expense? = dao.get(id)

    /** Inserts a new expense ([Expense.id] 0) or updates one; returns its id. */
    suspend fun save(expense: Expense): Long =
        if (expense.id == 0L) {
            dao.insert(expense)
        } else {
            dao.update(expense)
            expense.id
        }

    suspend fun delete(expense: Expense) = dao.delete(expense)
}
