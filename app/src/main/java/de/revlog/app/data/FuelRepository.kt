package de.revlog.app.data

import kotlinx.coroutines.flow.Flow

class FuelRepository(
    private val dao: FuelDao,
) {
    fun observeEntries(vehicleId: Long): Flow<List<FuelEntryDetails>> = dao.observeEntries(vehicleId)

    suspend fun getEntries(vehicleId: Long): List<FuelEntryDetails> = dao.getEntries(vehicleId)

    fun observeEntry(id: Long): Flow<FuelEntryDetails?> = dao.observeEntry(id)

    suspend fun getEntry(id: Long): FuelEntryDetails? = dao.getEntry(id)

    /**
     * Inserts a new fill-up ([FuelEntry.id] 0) together with its [reading], or updates both. The reading of an
     * edited fill-up keeps its id, so it keeps its place among readings of the same date.
     */
    suspend fun saveEntry(
        entry: FuelEntry,
        reading: OdometerReading,
    ) {
        if (entry.id == 0L) {
            dao.addEntry(reading, entry)
        } else {
            dao.changeEntry(reading.copy(id = entry.readingId), entry)
        }
    }

    suspend fun deleteEntry(entry: FuelEntry) = dao.removeEntry(entry)
}
