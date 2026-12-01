package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import de.revlog.app.costs.ExpenseCategory
import java.time.LocalDate

/**
 * A standalone cost that is neither a service nor a fill-up (insurance, tax, parts, ...). It carries no odometer
 * reading. [category] is stored by constant name.
 */
@Entity(
    tableName = "expense",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId")],
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val date: LocalDate,
    val category: ExpenseCategory,
    val amountCents: Long,
    val notes: String? = null,
)
