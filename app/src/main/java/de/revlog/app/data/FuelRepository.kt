package de.revlog.app.data

import kotlinx.coroutines.flow.Flow

class FuelRepository(
    private val dao: FuelDao,
    private val attachments: AttachmentRepository,
) {
    fun observeEntries(vehicleId: Long): Flow<List<FuelEntryDetails>> = dao.observeEntries(vehicleId)

    suspend fun getEntries(vehicleId: Long): List<FuelEntryDetails> = dao.getEntries(vehicleId)

    fun observeEntry(id: Long): Flow<FuelEntryDetails?> = dao.observeEntry(id)

    suspend fun getEntry(id: Long): FuelEntryDetails? = dao.getEntry(id)

    /**
     * Inserts a new fill-up ([FuelEntry.id] 0) together with its [reading], or updates both, and applies
     * [attachmentChanges]; returns the fill-up id. The reading of an edited fill-up keeps its id, so it keeps its
     * place among readings of the same date.
     */
    suspend fun saveEntry(
        entry: FuelEntry,
        reading: OdometerReading,
        attachmentChanges: AttachmentChanges = AttachmentChanges.None,
    ): Long =
        attachments
            .saveWith(attachmentChanges) {
                val id =
                    if (entry.id == 0L) {
                        dao.addEntry(reading, entry)
                    } else {
                        dao.changeEntry(reading.copy(id = entry.readingId), entry)
                        entry.id
                    }
                AttachmentOwner.Fuel(id)
            }.id

    /** Deletes the fill-up with its reading and its attachments. */
    suspend fun deleteEntry(entry: FuelEntry) =
        attachments.deleteWith(AttachmentOwner.Fuel(entry.id)) { dao.removeEntry(entry) }
}
