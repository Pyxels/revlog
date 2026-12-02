package de.revlog.app.data

import de.revlog.app.ride.NewRoad
import de.revlog.app.ride.RoadMemory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn

/**
 * The new road of every recorded ride (see [RoadMemory]), derived from the stored tracks and never stored: each
 * vehicle type has its own road memory, shared by all its vehicles, archived ones included. Computed off the main
 * thread while someone watches, and again for a type whenever its rides change (added, deleted, imported, a vehicle's
 * type changed); the last result per type is kept in memory, so watching again without a change costs nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NewRoads(
    private val rides: RideRepository,
    scope: CoroutineScope,
) {
    /** Per type: the rides it was computed from and the result. Only touched by the one upstream collector. */
    private var computed = emptyMap<VehicleType, Pair<List<RoadRideRow>, Map<Long, NewRoad>>>()

    /**
     * New road by ride id; a ride without a line in its track (manual, no points) has none. Nothing is replayed once
     * nobody watched for a while, so a later subscriber never sees numbers from before a change.
     */
    val byRide: Flow<Map<Long, NewRoad>> =
        rides
            .observeRoadRides()
            .distinctUntilChanged()
            .mapLatest { rows -> compute(rows) }
            .flowOn(Dispatchers.Default)
            .shareIn(scope, SharingStarted.WhileSubscribed(KEEP_MILLIS, replayExpirationMillis = 0), replay = 1)

    private suspend fun compute(rows: List<RoadRideRow>): Map<Long, NewRoad> {
        val byType = rows.groupBy { it.type }.mapValues { (_, list) -> list.sortedBy { it.rideId } }
        val next =
            byType.mapValues { (type, list) ->
                computed[type]?.takeIf { it.first == list } ?: (list to count(list))
            }
        computed = next
        return next.values.fold(emptyMap()) { all, (_, result) -> all + result }
    }

    /** Counts the [rows] in start order, loading one track at a time and dropping it once counted. */
    private suspend fun count(rows: List<RoadRideRow>): Map<Long, NewRoad> {
        val memory = RoadMemory()
        val result = HashMap<Long, NewRoad>()
        rows.sortedWith(compareBy<RoadRideRow> { it.startedAt }.thenBy { it.rideId }).forEach { row ->
            memory.ride(rides.trackCoordinates(row.rideId))?.let { result[row.rideId] = it }
        }
        return result
    }
}

/** How long the computation stays subscribed after the last screen showing new road is left. */
private const val KEEP_MILLIS = 5_000L
