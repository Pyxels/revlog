package de.revlog.app.data

import kotlinx.coroutines.flow.Flow

class ServiceRepository(
    private val dao: ServiceDao,
    private val attachments: AttachmentRepository,
) {
    /** The vehicle's tasks in the order they were added. */
    fun observeTasks(vehicleId: Long): Flow<List<ServiceTask>> = dao.observeTasks(vehicleId)

    /** Tasks of all vehicles, archived ones included. */
    fun observeAllTasks(): Flow<List<ServiceTask>> = dao.observeAllTasks()

    /** Entries of all vehicles, archived ones included. */
    fun observeAllEntries(): Flow<List<ServiceEntryDetails>> = dao.observeAllEntries()

    suspend fun getTask(id: Long): ServiceTask? = dao.getTask(id)

    /** Inserts or updates a task; see [ServiceDao.changeTask] for what an edited interval does to its reminder. */
    suspend fun saveTask(task: ServiceTask) {
        if (task.id == 0L) dao.insertTask(task) else dao.changeTask(task)
    }

    /** Deletes a task. Entries that performed it stay, without it. */
    suspend fun deleteTask(id: Long) = dao.deleteTask(id)

    fun observeEntries(vehicleId: Long): Flow<List<ServiceEntryDetails>> = dao.observeEntries(vehicleId)

    fun observeEntry(id: Long): Flow<ServiceEntryDetails?> = dao.observeEntry(id)

    suspend fun getEntry(id: Long): ServiceEntryDetails? = dao.getEntry(id)

    /**
     * Inserts a new entry ([ServiceEntry.id] 0) together with its [reading], or updates both, and applies
     * [attachmentChanges]; returns the entry id. The reading of an edited entry keeps its id, so it keeps its place
     * among readings of the same date.
     */
    suspend fun saveEntry(
        entry: ServiceEntry,
        reading: OdometerReading,
        taskIds: Set<Long>,
        attachmentChanges: AttachmentChanges = AttachmentChanges.None,
    ): Long =
        attachments
            .saveWith(attachmentChanges) {
                val id =
                    if (entry.id == 0L) {
                        dao.addEntry(reading, entry, taskIds)
                    } else {
                        dao.changeEntry(reading.copy(id = entry.readingId), entry, taskIds)
                        entry.id
                    }
                AttachmentOwner.Service(id)
            }.id

    /** Deletes the entry with its reading and its attachments. */
    suspend fun deleteEntry(entry: ServiceEntry) =
        attachments.deleteWith(AttachmentOwner.Service(entry.id)) { dao.removeEntry(entry) }
}
