package de.revlog.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class MoveRideSpotTest {
    private val ride = 7L
    private val car = 1L
    private val bike = 2L

    private fun spot(
        vehicleId: Long,
        hour: Int,
        rideId: Long? = null,
        lat: Double = 50.0 + hour / 100.0,
    ) = ParkedSpot(
        vehicleId = vehicleId,
        lat = lat,
        lon = 10.0,
        accuracyMetres = 5.0,
        parkedAt = Instant.parse("2026-12-01T00:00:00Z").plusSeconds(hour * 3_600L),
        rideId = rideId,
    )

    @Test
    fun `the old vehicle gets its previous spot back and the new one takes the newer ride spot`() {
        val carPrevious = spot(car, 1, rideId = 3)
        val carSpot = spot(car, 5, rideId = ride).replacing(carPrevious)
        val bikeSpot = spot(bike, 2)

        val moved = moveRideSpot(ride, carSpot, bikeSpot, bike)

        assertEquals(carPrevious, moved.from)
        assertEquals(spot(bike, 5, rideId = ride).replacing(bikeSpot), moved.to)
    }

    @Test
    fun `without a previous spot the old vehicle has none`() {
        val moved = moveRideSpot(ride, spot(car, 5, rideId = ride), null, bike)

        assertNull(moved.from)
        assertEquals(spot(bike, 5, rideId = ride), moved.to)
    }

    @Test
    fun `the new vehicle keeps its own spot when it is newer or as new`() {
        val carSpot = spot(car, 5, rideId = ride)
        val newer = spot(bike, 6)
        val same = spot(bike, 5, lat = 1.0)

        assertEquals(newer, moveRideSpot(ride, carSpot, newer, bike).to)
        assertEquals(same, moveRideSpot(ride, carSpot, same, bike).to)
        assertNull(moveRideSpot(ride, carSpot, newer, bike).from)
    }

    @Test
    fun `a ride spot already replaced on the old vehicle is dropped there and still offered to the new one`() {
        val carSpot = spot(car, 8).replacing(spot(car, 5, rideId = ride))

        val moved = moveRideSpot(ride, carSpot, spot(bike, 2), bike)

        assertEquals(spot(car, 8), moved.from)
        assertEquals(spot(bike, 5, rideId = ride).replacing(spot(bike, 2)), moved.to)
    }

    @Test
    fun `spots not saved by the ride stay as they are`() {
        val carSpot = spot(car, 5, rideId = 3).replacing(spot(car, 1, rideId = 4))
        val bikeSpot = spot(bike, 2)

        assertEquals(MovedSpots(carSpot, bikeSpot), moveRideSpot(ride, carSpot, bikeSpot, bike))
        assertEquals(MovedSpots(null, null), moveRideSpot(ride, null, null, bike))
    }
}
