package de.revlog.app.data

import de.revlog.app.service.starterTasksFor
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

class VehicleRepository(
    private val dao: VehicleDao,
    /** Looks up a string resource, for the names of the starter tasks. */
    private val text: (Int) -> String,
) {
    /** Vehicles of the garage, in the order they were added. */
    fun observeActive(): Flow<List<Vehicle>> = dao.observeActive()

    /** Archived vehicles, most recently archived first. */
    fun observeArchived(): Flow<List<Vehicle>> = dao.observeArchived()

    suspend fun get(id: Long): Vehicle? = dao.get(id)

    fun observe(id: Long): Flow<Vehicle?> = dao.observe(id)

    /** Inserts a new vehicle with the starter tasks of its type, or updates an existing one; returns its id. */
    suspend fun save(vehicle: Vehicle): Long =
        if (vehicle.id == 0L) {
            dao.insertWithTasks(vehicle) { id -> starterTasksFor(id, vehicle.type, text) }
        } else {
            dao.change(vehicle)
            vehicle.id
        }

    suspend fun archive(
        id: Long,
        at: Instant,
        saleDate: LocalDate?,
        salePriceCents: Long?,
    ) = dao.setArchived(id, at, saleDate, salePriceCents)

    /** Brings a vehicle back to the garage. The sale data stays, so archiving again starts from it. */
    suspend fun restore(id: Long) = dao.restore(id)
}
