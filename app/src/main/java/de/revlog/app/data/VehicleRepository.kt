package de.revlog.app.data

import de.revlog.app.service.starterTasksFor
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

class VehicleRepository(
    private val dao: VehicleDao,
    /** Looks up a string resource, for the names of the starter tasks. */
    private val text: (Int) -> String,
    /** Deletes a replaced or removed photo's file once the vehicle is saved. */
    private val deleteFiles: suspend (List<String>) -> Unit,
) {
    /** Vehicles of the garage, in the order they were added. */
    fun observeActive(): Flow<List<Vehicle>> = dao.observeActive()

    /** Archived vehicles, most recently archived first. */
    fun observeArchived(): Flow<List<Vehicle>> = dao.observeArchived()

    suspend fun get(id: Long): Vehicle? = dao.get(id)

    fun observe(id: Long): Flow<Vehicle?> = dao.observe(id)

    /**
     * Inserts a new vehicle with the starter tasks of its type (the seasonal tyre change only with [seasonalTyres]),
     * or updates an existing one; returns its id. A photo the update replaced or removed is deleted after the write.
     */
    suspend fun save(
        vehicle: Vehicle,
        seasonalTyres: Boolean = true,
    ): Long =
        if (vehicle.id == 0L) {
            dao.insertWithTasks(vehicle) { id -> starterTasksFor(id, vehicle.type, text, seasonalTyres) }
        } else {
            val before = dao.get(vehicle.id)?.photoFile
            dao.change(vehicle)
            if (before != null && before != vehicle.photoFile) deleteFiles(listOf(before))
            vehicle.id
        }

    /** Archives a vehicle with its sale data; its parked spot is cleared. */
    suspend fun archive(
        id: Long,
        at: Instant,
        saleDate: LocalDate?,
        salePriceCents: Long?,
    ) = dao.archive(id, at, saleDate, salePriceCents)

    /** Brings a vehicle back to the garage. The sale data stays, so archiving again starts from it. */
    suspend fun restore(id: Long) = dao.restore(id)
}
