package de.revlog.app.feedback

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a report is about. */
@Serializable
enum class FeedbackKind {
    @SerialName("bug")
    Bug,

    @SerialName("idea")
    Idea,

    @SerialName("other")
    Other,
}

/** One line of a report's trail; [at] is an ISO-8601 instant. */
@Serializable
data class ReportTrailLine(
    val at: String,
    val what: String,
)

/**
 * A feedback report as stored in `report.json` beside its pictures, and as written to `reports.json` of the saved
 * zip. Times are ISO-8601 instants. [marks] are the strokes drawn on the picture, each as x, y pairs in the
 * picture's pixels, so the marks stay editable.
 */
@Serializable
data class FeedbackReport(
    val id: String,
    val createdAt: String,
    val kind: FeedbackKind,
    val words: String,
    val screen: String,
    val trail: List<ReportTrailLine>,
    val appVersion: String,
    val androidVersion: String,
    val device: String,
    val screenSize: String,
    val picture: Boolean,
    val marks: List<List<Float>> = emptyList(),
)

/** Where a report was made: what the report keeps besides the person's words and the picture. */
data class ReportContext(
    val screen: String,
    val trail: List<TrailEntry>,
    val appVersion: String,
    val androidVersion: String,
    val device: String,
    val screenSize: String,
)

/** The strokes as stored: each a flat list of x, y. */
fun List<Stroke>.toStored(): List<List<Float>> = map { stroke -> stroke.points.flatMap { listOf(it.x, it.y) } }

/** The stored strokes back; an odd last value and empty strokes are dropped. */
fun List<List<Float>>.toStrokes(): List<Stroke> =
    mapNotNull { flat ->
        flat
            .chunked(2)
            .filter { it.size == 2 }
            .map { (x, y) -> MarkPoint(x, y) }
            .takeIf { it.isNotEmpty() }
            ?.let(::Stroke)
    }
