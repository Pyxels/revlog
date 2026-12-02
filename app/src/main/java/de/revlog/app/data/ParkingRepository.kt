package de.revlog.app.data

import kotlinx.coroutines.flow.Flow

/** The spot each vehicle was parked at last. */
class ParkingRepository(
    private val dao: ParkedSpotDao,
) {
    fun observe(vehicleId: Long): Flow<ParkedSpot?> = dao.observe(vehicleId)

    /** Replaces the vehicle's spot; false when the vehicle is archived or gone. */
    suspend fun save(spot: ParkedSpot): Boolean = dao.save(spot)

    suspend fun clear(vehicleId: Long) = dao.delete(vehicleId)
}
