package de.revlog.app.data

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

class VehicleRepository(
    private val dao: VehicleDao,
) {
    /** Vehicles of the garage, in the order they were added. */
    fun observeActive(): Flow<List<Vehicle>> = dao.observeActive()

    /** Archived vehicles, most recently archived first. */
    fun observeArchived(): Flow<List<Vehicle>> = dao.observeArchived()

    suspend fun get(id: Long): Vehicle? = dao.get(id)

    /** Inserts a new vehicle or updates an existing one; returns its id. */
    suspend fun save(vehicle: Vehicle): Long =
        if (vehicle.id == 0L) {
            dao.insert(vehicle)
        } else {
            dao.update(vehicle)
            vehicle.id
        }

    suspend fun archive(
        id: Long,
        at: Instant,
        saleDate: LocalDate?,
        salePriceCents: Long?,
    ) = dao.setArchived(id, at, saleDate, salePriceCents)

    /** Brings a vehicle back to the garage; the sale data goes, since it was not sold after all. */
    suspend fun restore(id: Long) = dao.setArchived(id, at = null, saleDate = null, salePriceCents = null)
}
