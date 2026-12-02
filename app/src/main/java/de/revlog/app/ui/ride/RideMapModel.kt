package de.revlog.app.ui.ride

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import de.revlog.app.data.MapRideRow
import de.revlog.app.data.Ride
import de.revlog.app.data.RideRepository
import de.revlog.app.ride.MAP_LEVELS
import de.revlog.app.ride.MapSource
import de.revlog.app.ride.MetreBounds
import de.revlog.app.ride.RideMap
import de.revlog.app.ride.RoadRide
import de.revlog.app.ride.fitUnitsPerMetre
import de.revlog.app.ride.projectRides
import de.revlog.app.ride.roadsRiddenMetres
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/** What the Rides tab shows. */
enum class RidesView { List, Map }

/** The ride map's filter: the vehicle's rides or every vehicle's ([allVehicles]), all time ([year] null) or one year. */
data class MapFilter(
    val allVehicles: Boolean = false,
    val year: Int? = null,
)

/** The figures of the rides in the map's filter; sums of what is known, null when nothing is. */
data class MapSummary(
    val rides: Int,
    val distanceMetres: Long,
    val movingSeconds: Long?,
    val elevationGainMetres: Long?,
    /** Rides in the filter that have no track to draw, e.g. manual ones. */
    val withoutTrack: Int,
    /** The length of the roads the filter's tracks cover, each road once (see [roadsRiddenMetres]). */
    val roadsRiddenMetres: Double,
)

/**
 * The ride map for one [filter]: the [years] that have rides in its scope (oldest first), the projected [map] of the
 * recorded tracks (null when there is none), the rides drawn on it by id and whether their vehicle is archived.
 */
class RideMapState(
    val filter: MapFilter,
    val years: List<Int>,
    val map: RideMap?,
    /** The paths of [map], built with it. */
    val paths: MapPaths?,
    val rides: Map<Long, MapRideRow>,
    val summary: MapSummary,
)

/** The periods of the map: the [years] with rides, oldest first, then all time (null). */
fun mapPeriods(years: List<Int>): List<Int?> = years + null

/** Where [year] is among [periods]; a year not there counts as all time. */
fun periodIndex(
    periods: List<Int?>,
    year: Int?,
): Int = periods.indexOf(year).takeIf { it >= 0 } ?: periods.lastIndex

/**
 * The rides' paths in map metres: [levels] holds, per simplification level, one path per ride of the map in its
 * order, each segment its own subpath. Built once with the map, off the main thread.
 */
class MapPaths(
    val levels: List<List<Path>>,
)

fun mapPaths(map: RideMap): MapPaths =
    MapPaths(
        List(MAP_LEVELS) { level ->
            map.rides.map { ride ->
                Path().apply {
                    ride.levels[level.coerceAtMost(ride.levels.lastIndex)].forEach { xy ->
                        moveTo(xy[0], xy[1])
                        // A lone point is a line of no length, which its round caps draw as a dot
                        if (xy.size == 2) lineTo(xy[0], xy[1])
                        for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
                    }
                }
            }
        },
    )

/** How far beyond the fitted view the map zooms out. */
private const val ZOOM_OUT_BEYOND_FIT = 4f

/**
 * What part of the map is shown and which ride is selected; kept in the view model, so it survives opening a ride
 * and rotation, and reset when the filter changes. [scale] is in pixels per metre (0 until fitted) around the centre
 * [centreX], [centreY] in map metres. The scale stays between a quarter of the fitted one and the closest zoom; the
 * centre stays inside the tracks' box, so they never leave the view.
 */
@Stable
class MapCamera {
    var scale by mutableFloatStateOf(0f)
        private set
    var centreX by mutableFloatStateOf(0f)
        private set
    var centreY by mutableFloatStateOf(0f)
        private set
    var selectedRideId by mutableStateOf<Long?>(null)

    /** The rides the last tap hit, newest first: the selection steps through them on taps at the same spot. */
    var hitRideIds by mutableStateOf<List<Long>>(emptyList())
    private var bounds = MetreBounds(0f, 0f, 0f, 0f)
    private var width = 0f
    private var height = 0f
    private var minScale = 0f
    private var maxScale = 0f

    /** Forgets the view and the selection; the next [layout] fits the tracks again. */
    fun reset() {
        scale = 0f
        selectedRideId = null
        hitRideIds = emptyList()
    }

    /**
     * Takes the tracks' [bounds] and the canvas size. Without a view yet it fits all tracks inside [padding], at most
     * at [closest] pixels per metre; else it keeps the view, within the limits.
     */
    fun layout(
        bounds: MetreBounds,
        width: Int,
        height: Int,
        padding: Float,
        closest: Float,
    ) {
        if (width <= 0 || height <= 0) return
        this.bounds = bounds
        this.width = width.toFloat()
        this.height = height.toFloat()
        val fit =
            fitUnitsPerMetre(
                (this.width - 2 * padding).coerceAtLeast(1f),
                (this.height - 2 * padding).coerceAtLeast(1f),
                bounds.width.toDouble(),
                bounds.height.toDouble(),
            ).toFloat()
        maxScale = maxOf(fit, closest)
        minScale = minOf(fit / ZOOM_OUT_BEYOND_FIT, maxScale)
        if (scale == 0f) {
            scale = fit.coerceAtMost(maxScale)
            centreX = bounds.centreX
            centreY = bounds.centreY
        } else {
            scale = scale.coerceIn(minScale, maxScale)
            centreX = centreX.coerceIn(bounds.left, bounds.right)
            centreY = centreY.coerceIn(bounds.top, bounds.bottom)
        }
    }

    /** One step of a pinch or drag: the map point under the fingers stays under them. */
    fun transform(
        centroid: Offset,
        pan: Offset,
        zoom: Float,
    ) {
        if (scale <= 0f || width <= 0f) return
        val held = toMap(centroid - pan)
        val next = (scale * zoom).coerceIn(minScale, maxScale)
        scale = next
        centreX = (held.x - (centroid.x - width / 2) / next).coerceIn(bounds.left, bounds.right)
        centreY = (held.y - (centroid.y - height / 2) / next).coerceIn(bounds.top, bounds.bottom)
    }

    /** The map point in metres under the canvas point [at]. */
    fun toMap(at: Offset): Offset = Offset(centreX + (at.x - width / 2) / scale, centreY + (at.y - height / 2) / scale)
}

/** The stored tracks of rides as positions, loaded once per ride and kept; one per Rides view model. */
class MapTracks(
    private val rides: RideRepository,
) {
    /** By ride id and start (an import can reuse an id); a stored track never changes. */
    private val loaded = ConcurrentHashMap<Pair<Long, Instant?>, MapSource>()

    suspend fun of(ride: Ride): MapSource {
        val key = ride.id to ride.startedAt
        loaded[key]?.let { return it }
        val source = MapSource(ride.id, if (ride.manual) emptyList() else rides.trackCoordinates(ride.id))
        loaded[key] = source
        return source
    }
}

/**
 * The map state of [rows] (the rides in the filter's scope) for [filter]: a year without rides falls back to all
 * time. Tracks are loaded through [tracks] and projected newest ride first, so a tap on a road ridden often selects
 * the newest ride on it. Run it off the main thread.
 */
suspend fun rideMapState(
    rows: List<MapRideRow>,
    filter: MapFilter,
    tracks: MapTracks,
): RideMapState {
    val years = rows.map { it.ride.date.year }.distinct().sorted()
    val shown = if (filter.year in years) filter else filter.copy(year = null)
    val inPeriod =
        rows
            .filter { shown.year == null || it.ride.date.year == shown.year }
            .sortedWith(compareBy(NewestRideFirst) { it.ride })
    val sources = inPeriod.map { tracks.of(it.ride) }
    val roads =
        inPeriod.zip(sources).mapNotNull { (row, source) ->
            row.ride.startedAt?.let { RoadRide(row.ride.id, it, source.segments) }
        }
    val map = projectRides(sources)
    val drawn = map?.rides?.size ?: 0
    val ridesList = inPeriod.map { it.ride }
    val summary =
        MapSummary(
            rides = ridesList.size,
            distanceMetres = ridesList.sumOf { it.distanceMetres },
            movingSeconds = ridesList.mapNotNull { it.movingSeconds }.takeIf { it.isNotEmpty() }?.sum(),
            elevationGainMetres =
                ridesList.mapNotNull { it.elevationGainMetres?.toLong() }.takeIf { it.isNotEmpty() }?.sum(),
            withoutTrack = ridesList.size - drawn,
            roadsRiddenMetres = roadsRiddenMetres(roads),
        )
    return RideMapState(shown, years, map, map?.let(::mapPaths), inPeriod.associateBy { it.ride.id }, summary)
}
