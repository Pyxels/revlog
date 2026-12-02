package de.revlog.app.ui.vehicle

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.revlog.app.R
import de.revlog.app.data.Vehicle
import de.revlog.app.data.VehicleType

@Composable
fun vehicleTypeLabel(type: VehicleType): String =
    stringResource(
        when (type) {
            VehicleType.Motorcycle -> R.string.vehicle_type_motorcycle
            VehicleType.Car -> R.string.vehicle_type_car
        },
    )

/** "Motorcycle · 2019", the year left out when unknown. */
@Composable
fun vehicleSubtitle(vehicle: Vehicle): String =
    listOfNotNull(vehicleTypeLabel(vehicle.type), vehicle.year?.toString()).joinToString(" · ")

/** "MT-07 · Motorcycle", the subtitle of a form about the vehicle. */
@Composable
fun vehicleFormSubtitle(vehicle: Vehicle): String = "${vehicle.name} · ${vehicleTypeLabel(vehicle.type)}"

/** The vehicle the app shows: the one used last while it is in the garage, otherwise the first in the garage. */
fun pickCurrentVehicle(
    active: List<Vehicle>,
    lastVehicleId: Long?,
): Vehicle? = active.firstOrNull { it.id == lastVehicleId } ?: active.firstOrNull()

/** "Tyres 120/70 ZR17 · 180/55 ZR17" (front, rear), one size when both are the same; null without any. */
@Composable
fun vehicleTyres(vehicle: Vehicle): String? {
    val front = vehicle.tyreFront
    val rear = vehicle.tyreRear
    return when {
        front == null && rear == null -> null
        front == rear || rear == null -> stringResource(R.string.vehicle_tyres_one, front ?: rear.orEmpty())
        front == null -> stringResource(R.string.vehicle_tyres_rear_only, rear)
        else -> stringResource(R.string.vehicle_tyres_both, front, rear)
    }
}
