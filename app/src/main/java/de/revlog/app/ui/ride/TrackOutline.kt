package de.revlog.app.ui.ride

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import de.revlog.app.data.Ride
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/**
 * A ride's [outline] (see [de.revlog.app.ride.trackOutline]) filling the square it is given: each segment as a line,
 * a single-point one as a dot. Decorative; the row it sits in says what it is.
 */
@Composable
fun TrackOutline(
    outline: List<FloatArray>,
    modifier: Modifier = Modifier,
) {
    val color = RevlogTheme.colors.text
    Spacer(
        modifier.drawWithCache {
            val side = minOf(size.width, size.height)
            val left = (size.width - side) / 2
            val top = (size.height - side) / 2
            val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val dots = mutableListOf<Offset>()
            val path = Path()
            outline.forEach { xy ->
                if (xy.size >= 4) {
                    path.moveTo(left + xy[0] * side, top + xy[1] * side)
                    for (i in 2 until xy.size step 2) path.lineTo(left + xy[i] * side, top + xy[i + 1] * side)
                } else if (xy.size == 2) {
                    dots += Offset(left + xy[0] * side, top + xy[1] * side)
                }
            }
            onDrawBehind {
                drawPath(path, color, style = stroke)
                dots.forEach { drawCircle(color, radius = stroke.width / 2, center = it) }
            }
        },
    )
}

/**
 * A ride's tile: a recorded ride's track outline (blank while it loads), else, for a manual ride or one without a
 * stored track, the ride icon.
 */
@Composable
fun RideTile(
    ride: Ride,
    outlines: RideOutlines,
    modifier: Modifier = Modifier,
) {
    // Keyed, so a row that gets another ride starts from that ride's state, not the last one's
    key(ride.id, ride.startedAt, ride.endedAt, ride.manual) {
        val initial = if (ride.manual) emptyList() else outlines.cached(ride)
        val outline by produceState(initial) {
            if (value == null) value = outlines.of(ride)
        }
        val loaded = outline
        if (loaded == null) {
            // Blank while it loads
        } else if (loaded.isEmpty()) {
            Icon(
                RevlogIcons.Rides,
                contentDescription = null,
                tint = RevlogTheme.colors.text,
                modifier = modifier.size(20.dp),
            )
        } else {
            TrackOutline(loaded, modifier.size(28.dp))
        }
    }
}
