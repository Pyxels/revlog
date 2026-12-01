package de.revlog.app.data

import kotlinx.coroutines.flow.Flow

class OdometerRepository(
    private val dao: OdometerReadingDao,
) {
    fun observeForVehicle(vehicleId: Long): Flow<List<OdometerReading>> = dao.observeForVehicle(vehicleId)

    fun observeAll(): Flow<List<OdometerReading>> = dao.observeAll()

    suspend fun getForVehicle(vehicleId: Long): List<OdometerReading> = dao.getForVehicle(vehicleId)

    suspend fun get(id: Long): OdometerReading? = dao.get(id)

    /** Inserts a new reading or updates an existing one. */
    suspend fun save(reading: OdometerReading) {
        if (reading.id == 0L) dao.insert(reading) else dao.update(reading)
    }

    /** Deletes a manual reading. Readings of service entries are deleted with their entry. */
    suspend fun deleteManual(id: Long) = dao.deleteManual(id)
}
