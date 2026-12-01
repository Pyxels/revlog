package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * A photo or PDF (receipt, invoice) of a service entry, fill-up or expense: exactly one of [serviceEntryId],
 * [fuelEntryId] and [expenseId] is set. Deleting the owner deletes the row (FK cascade); the repository deletes
 * the file. The file lives in the attachment directory under [file], a generated name.
 */
@Entity(
    tableName = "attachment",
    foreignKeys = [
        ForeignKey(
            entity = ServiceEntry::class,
            parentColumns = ["id"],
            childColumns = ["serviceEntryId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FuelEntry::class,
            parentColumns = ["id"],
            childColumns = ["fuelEntryId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Expense::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("serviceEntryId"),
        Index("fuelEntryId"),
        Index("expenseId"),
        Index("file", unique = true),
    ],
)
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serviceEntryId: Long? = null,
    val fuelEntryId: Long? = null,
    val expenseId: Long? = null,
    val file: String,
    val mimeType: String,
    val createdAt: Instant,
)

/** The entry [this] belongs to; null when not exactly one owner is set. */
val Attachment.owner: AttachmentOwner?
    get() =
        when {
            serviceEntryId != null && fuelEntryId == null && expenseId == null -> {
                AttachmentOwner.Service(serviceEntryId)
            }

            fuelEntryId != null && serviceEntryId == null && expenseId == null -> {
                AttachmentOwner.Fuel(fuelEntryId)
            }

            expenseId != null && serviceEntryId == null && fuelEntryId == null -> {
                AttachmentOwner.Expense(expenseId)
            }

            else -> {
                null
            }
        }

/** The entry an attachment belongs to. */
sealed interface AttachmentOwner {
    val id: Long

    data class Service(
        override val id: Long,
    ) : AttachmentOwner

    data class Fuel(
        override val id: Long,
    ) : AttachmentOwner

    data class Expense(
        override val id: Long,
    ) : AttachmentOwner
}

/** A file already in the attachment directory that a form wants to attach on save. */
data class NewAttachment(
    val file: String,
    val mimeType: String,
    val createdAt: Instant,
)

/** What saving a form does to the entry's attachments. */
data class AttachmentChanges(
    val added: List<NewAttachment> = emptyList(),
    val removed: List<Attachment> = emptyList(),
) {
    companion object {
        val None = AttachmentChanges()
    }
}

fun NewAttachment.toAttachment(owner: AttachmentOwner): Attachment =
    Attachment(
        serviceEntryId = (owner as? AttachmentOwner.Service)?.id,
        fuelEntryId = (owner as? AttachmentOwner.Fuel)?.id,
        expenseId = (owner as? AttachmentOwner.Expense)?.id,
        file = file,
        mimeType = mimeType,
        createdAt = createdAt,
    )
