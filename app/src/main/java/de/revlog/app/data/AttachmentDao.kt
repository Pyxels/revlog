package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
abstract class AttachmentDao {
    @Query("SELECT * FROM attachment WHERE serviceEntryId = :id ORDER BY id")
    protected abstract fun observeService(id: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachment WHERE fuelEntryId = :id ORDER BY id")
    protected abstract fun observeFuel(id: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachment WHERE expenseId = :id ORDER BY id")
    protected abstract fun observeExpense(id: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachment WHERE serviceEntryId = :id ORDER BY id")
    protected abstract suspend fun getService(id: Long): List<Attachment>

    @Query("SELECT * FROM attachment WHERE fuelEntryId = :id ORDER BY id")
    protected abstract suspend fun getFuel(id: Long): List<Attachment>

    @Query("SELECT * FROM attachment WHERE expenseId = :id ORDER BY id")
    protected abstract suspend fun getExpense(id: Long): List<Attachment>

    /** The attachments of [owner], oldest first. */
    fun observe(owner: AttachmentOwner): Flow<List<Attachment>> =
        when (owner) {
            is AttachmentOwner.Service -> observeService(owner.id)
            is AttachmentOwner.Fuel -> observeFuel(owner.id)
            is AttachmentOwner.Expense -> observeExpense(owner.id)
        }

    suspend fun get(owner: AttachmentOwner): List<Attachment> =
        when (owner) {
            is AttachmentOwner.Service -> getService(owner.id)
            is AttachmentOwner.Fuel -> getFuel(owner.id)
            is AttachmentOwner.Expense -> getExpense(owner.id)
        }

    @Insert
    abstract suspend fun insert(attachments: List<Attachment>)

    @Query("DELETE FROM attachment WHERE id IN (:ids)")
    abstract suspend fun delete(ids: List<Long>)

    /** Every file a record points to: attachments and vehicle photos. */
    @Query("SELECT file FROM attachment UNION SELECT photoFile FROM vehicle WHERE photoFile IS NOT NULL")
    abstract suspend fun referencedFiles(): List<String>
}
