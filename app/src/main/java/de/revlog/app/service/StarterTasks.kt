package de.revlog.app.service

import androidx.annotation.StringRes
import de.revlog.app.R
import de.revlog.app.data.ServiceTask
import de.revlog.app.data.VehicleType

/**
 * A task every new vehicle of a type starts with. Intervals follow common German-market practice. A [seasonal]
 * task (the car's seasonal tyre change) is left out when the new car has no seasonal tyre change.
 */
data class StarterTask(
    @StringRes val name: Int,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val seasonal: Boolean = false,
)

private val MotorcycleTasks =
    listOf(
        StarterTask(R.string.starter_chain_lube, intervalKm = 500),
        StarterTask(R.string.starter_chain_clean, intervalKm = 2_000),
        StarterTask(R.string.starter_oil_filter, intervalKm = 10_000, intervalMonths = 12),
        StarterTask(R.string.starter_air_filter, intervalKm = 20_000),
        StarterTask(R.string.starter_brake_fluid, intervalMonths = 24),
        StarterTask(R.string.starter_tyres, intervalMonths = 60),
        StarterTask(R.string.starter_hu, intervalMonths = 24),
    )

private val CarTasks =
    listOf(
        StarterTask(R.string.starter_oil_filter, intervalKm = 15_000, intervalMonths = 12),
        StarterTask(R.string.starter_inspection, intervalKm = 30_000, intervalMonths = 24),
        StarterTask(R.string.starter_cabin_filter, intervalKm = 15_000, intervalMonths = 12),
        StarterTask(R.string.starter_brake_fluid, intervalMonths = 24),
        StarterTask(R.string.starter_tyre_change, intervalMonths = 6, seasonal = true),
        StarterTask(R.string.starter_tyres, intervalMonths = 72),
        StarterTask(R.string.starter_hu, intervalMonths = 24),
    )

/** The starter tasks of a new vehicle of [type]; without [seasonalTyres] the seasonal tyre change is left out. */
fun starterTasks(
    type: VehicleType,
    seasonalTyres: Boolean = true,
): List<StarterTask> =
    when (type) {
        VehicleType.Motorcycle -> MotorcycleTasks
        VehicleType.Car -> CarTasks
    }.filter { seasonalTyres || !it.seasonal }

/** The starter tasks of a vehicle, named through [text] (a string resource lookup). */
fun starterTasksFor(
    vehicleId: Long,
    type: VehicleType,
    text: (Int) -> String,
    seasonalTyres: Boolean = true,
): List<ServiceTask> =
    starterTasks(type, seasonalTyres).map {
        ServiceTask(
            vehicleId = vehicleId,
            name = text(it.name),
            intervalKm = it.intervalKm,
            intervalMonths = it.intervalMonths,
        )
    }
