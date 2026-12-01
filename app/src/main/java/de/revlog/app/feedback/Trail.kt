package de.revlog.app.feedback

import java.time.Instant

/** How many lines the trail keeps: the newest ones. */
const val TRAIL_MAX = 50

/** One line of the trail: when, and what in fixed words and screen names, never anything typed. */
data class TrailEntry(
    val at: Instant,
    val what: String,
)

/**
 * The last [TRAIL_MAX] screen changes and actions, in memory only and lost with the process. It records only while
 * feedback mode is [on]; switching it off empties it. Nothing of it goes to the system log.
 */
class FeedbackTrail(
    private val now: () -> Instant = Instant::now,
) {
    private val lines = ArrayDeque<TrailEntry>()
    private var enabled = false
    private var page: String? = null
    private var tab: String? = null

    /**
     * Starts or stops recording. Starting records where the app is, as the first screen of a cold start can show
     * before the mode is read; stopping empties the trail.
     */
    @Synchronized
    fun on(enabled: Boolean) {
        if (enabled == this.enabled) return
        this.enabled = enabled
        if (enabled) {
            page?.let { record("screen: $it") }
            tab?.takeIf { page == VEHICLE_PAGE }?.let { record("tab: $it") }
        } else {
            lines.clear()
        }
    }

    @Synchronized
    fun record(what: String) {
        if (!enabled) return
        lines.addLast(TrailEntry(now(), what))
        while (lines.size > TRAIL_MAX) lines.removeFirst()
    }

    /** The top screen of the app changed to [name] (a route name with its ids). */
    @Synchronized
    fun page(name: String) {
        if (name == page) return
        page = name
        record("screen: $name")
    }

    /** The vehicle tab changed to [name]. */
    @Synchronized
    fun tab(name: String) {
        if (name == tab) return
        tab = name
        record("tab: $name")
    }

    /** Where the app is: the top screen, and the tab while the vehicle tabs show. */
    @Synchronized
    fun screen(): String {
        val top = page ?: return "unknown"
        val tabName = tab
        return if (top == VEHICLE_PAGE && tabName != null) "$top / $tabName" else top
    }

    /** The lines kept, oldest first. */
    @Synchronized
    fun snapshot(): List<TrailEntry> = lines.toList()

    companion object {
        /** The page name of the vehicle tabs. */
        const val VEHICLE_PAGE = "Vehicle"
    }
}

/**
 * A route's name for the trail: its class name without the package and the "Route" suffix, then its arguments (ids
 * and flags, never typed text), e.g. `FuelDetail(entryId=3, readOnly=false)`.
 */
fun routeName(
    route: String?,
    arguments: Map<String, Any?>,
): String {
    val base =
        route
            ?.substringBefore('/')
            ?.substringBefore('?')
            ?.substringAfterLast('.')
            ?.removeSuffix("Route")
            ?.ifEmpty { null } ?: "unknown"
    val args = arguments.entries.sortedBy { it.key }.joinToString(", ") { "${it.key}=${it.value}" }
    return if (args.isEmpty()) base else "$base($args)"
}
