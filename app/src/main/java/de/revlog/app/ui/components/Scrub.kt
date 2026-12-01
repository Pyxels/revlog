package de.revlog.app.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.revlog.app.ui.theme.RevlogTheme
import kotlin.math.abs

/**
 * How long a press has to rest before it scrubs, ms. A vertical scroll passes the touch slop well before that, so
 * it still scrolls the page; a horizontal drag scrubs at once.
 */
private const val PRESS_DELAY_MILLIS = 150L

/**
 * The scrubbed point of a chart, or of several charts that show the same data; null while nothing is scrubbed.
 * Read it only while drawing, so a scrub redraws the charts without recomposing the screen.
 */
@Stable
class ScrubPosition {
    var index by mutableStateOf<Int?>(null)

    /** The gesture that set [index] last; only that one clears it when its finger lifts. Not observed. */
    var owner: Any? = null
}

/**
 * Scrubbing into [position]: a horizontal drag, or a press that rests for [PRESS_DELAY_MILLIS], sets its index to
 * [hit] of the finger's position and again on every move (in any direction from then on, without the page
 * scrolling); lifting the finger or a cancelled gesture clears it, unless another gesture (a second finger on a
 * chart sharing [position]) has set it since. A drag that starts vertically is left to the scrollable parent, a
 * quick tap does nothing. The detector restarts only when [position] changes, so [hit] has to read changing values
 * through stable holders or state.
 */
fun Modifier.scrubbable(
    position: ScrubPosition,
    hit: (Offset) -> Int?,
): Modifier =
    pointerInput(position) {
        val token = Any()

        fun scrubAt(at: Offset) {
            position.index = hit(at)
            position.owner = token
        }

        awaitEachGesture {
            val down = awaitFirstDown()
            var start = down.position
            val slop = viewConfiguration.touchSlop
            // True for a horizontal drag, false for anything that is not a scrub, null for a resting press
            val horizontal =
                withTimeoutOrNull(PRESS_DELAY_MILLIS) { awaitDragDirection(down.id, slop) { start = it } }
            if (horizontal == false) return@awaitEachGesture
            try {
                scrubAt(start)
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.positionChanged()) {
                        change.consume()
                        scrubAt(change.position)
                    }
                }
            } finally {
                if (position.owner === token) {
                    position.index = null
                    position.owner = null
                }
            }
        }
    }

/**
 * Follows pointer [id] until it has moved further than [slop]: true when that move is mostly horizontal (consumed,
 * so the page does not scroll), false when it is vertical, lifted or taken by someone else. [onMove] gets every
 * position.
 */
private suspend fun AwaitPointerEventScope.awaitDragDirection(
    id: PointerId,
    slop: Float,
    onMove: (Offset) -> Unit,
): Boolean {
    var moved = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id }
        if (change == null || !change.pressed || change.isConsumed) return false
        moved += change.positionChange()
        onMove(change.position)
        if (moved.getDistance() > slop) {
            val horizontal = abs(moved.x) > abs(moved.y)
            if (horizontal) change.consume()
            return horizontal
        }
    }
}

/**
 * Where a chart last drew its points (y NaN where there is no point) and the span of its guide line, for the scrub
 * gesture to snap to and the scrub overlay to mark. Plain fields: written while drawing the static chart (once per
 * size), read by the gesture and the overlay, never observed.
 */
class DrawnPoints {
    var xs = DoubleArray(0)
    var ys = FloatArray(0)
    var top = 0f
    var bottom = 0f
}

/** The colours, shape and text styles of a scrub: guide line, marked point and tooltip panel. */
@Immutable
class ScrubStyle(
    val guide: Color,
    val accent: Color,
    val panel: Color,
    val line: Color,
    val shape: Shape,
    val text: TextStyle,
    val caption: SpanStyle,
    val value: SpanStyle,
) {
    /** A tooltip: [caption] small and muted on the first line, then one line per value. */
    fun tooltip(
        caption: String,
        values: List<String>,
    ): AnnotatedString =
        buildAnnotatedString {
            withStyle(this@ScrubStyle.caption) { append(caption.uppercase()) }
            values.forEach {
                append("\n")
                withStyle(value) { append(it) }
            }
        }
}

@Composable
fun scrubStyle(): ScrubStyle {
    val colors = RevlogTheme.colors
    val typography = RevlogTheme.typography
    return ScrubStyle(
        guide = colors.guide,
        accent = colors.accent,
        panel = colors.panel,
        line = colors.line,
        shape = RevlogTheme.shapes.well,
        text = typography.numberSmall.copy(color = colors.text),
        caption = typography.label.toSpanStyle().copy(color = colors.muted),
        value = typography.numberSmall.toSpanStyle().copy(color = colors.text),
    )
}

/**
 * The scrub of point [index] of [drawn]: the guide line, the point marked (where it has one, cut out with
 * [ground]) and the [tooltip] at the top. Nothing for an index the chart has not drawn.
 */
fun DrawScope.drawScrub(
    style: ScrubStyle,
    measurer: TextMeasurer,
    drawn: DrawnPoints,
    index: Int,
    ground: Color,
    tooltip: AnnotatedString,
) {
    if (index !in drawn.xs.indices || index !in drawn.ys.indices) return
    val x = drawn.xs[index].toFloat()
    drawScrubGuide(style, x, drawn.top, drawn.bottom)
    val y = drawn.ys[index]
    if (y.isFinite()) drawScrubPoint(style, Offset(x, y), ground)
    drawScrubTooltip(style, measurer, tooltip, x, 0f)
}

/** The vertical guide line at [x] from [top] to [bottom]. */
fun DrawScope.drawScrubGuide(
    style: ScrubStyle,
    x: Float,
    top: Float,
    bottom: Float,
) {
    drawLine(style.guide, Offset(x, top), Offset(x, bottom), strokeWidth = 1.dp.toPx())
}

/** The marked point: an accent dot in a guide-coloured ring, cut out from what lies below by the [ground] colour. */
fun DrawScope.drawScrubPoint(
    style: ScrubStyle,
    center: Offset,
    ground: Color,
    radius: Float = 6.dp.toPx(),
) {
    drawCircle(ground, radius = radius + 2.dp.toPx(), center = center)
    drawCircle(style.accent, radius = radius - 2.dp.toPx(), center = center)
    drawCircle(style.guide, radius = radius, center = center, style = Stroke(2.dp.toPx()))
}

/**
 * The tooltip panel with [text], beside the guide line at [x]: right of it where it fits, else left, its top at
 * [top]; always kept inside the drawing.
 */
fun DrawScope.drawScrubTooltip(
    style: ScrubStyle,
    measurer: TextMeasurer,
    text: AnnotatedString,
    x: Float,
    top: Float,
) {
    val layout = measurer.measure(text, style.text)
    val padH = 8.dp.toPx()
    val padV = 6.dp.toPx()
    val gap = 8.dp.toPx()
    val box = Size(layout.size.width + 2 * padH, layout.size.height + 2 * padV)
    val left =
        (if (x + gap + box.width <= size.width) x + gap else x - gap - box.width)
            .coerceAtMost(size.width - box.width)
            .coerceAtLeast(0f)
    val boxTop = top.coerceAtMost(size.height - box.height).coerceAtLeast(0f)
    val outline = style.shape.createOutline(box, layoutDirection, this)
    translate(left, boxTop) {
        drawOutline(outline, style.panel)
        drawOutline(outline, style.line, style = Stroke(1.dp.toPx()))
        drawText(layout, topLeft = Offset(padH, padV))
    }
}
