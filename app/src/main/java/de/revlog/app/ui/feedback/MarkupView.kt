package de.revlog.app.ui.feedback

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.revlog.app.R
import de.revlog.app.feedback.Fit
import de.revlog.app.feedback.MarkPoint
import de.revlog.app.feedback.Marks
import de.revlog.app.feedback.Stroke
import de.revlog.app.feedback.extend
import de.revlog.app.feedback.markWidth
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke

/** [image] fitted into the space, with [strokes] (picture pixels) drawn on it in the markup ink. */
@Composable
fun MarkedPicture(
    image: ImageBitmap,
    strokes: List<Stroke>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val ink = RevlogTheme.colors.markup
    Canvas(modifier.clipToBounds().semantics { this.contentDescription = contentDescription }) {
        val fit = Fit.of(image.width, image.height, size.width, size.height) ?: return@Canvas
        drawPicture(image, fit)
        drawMarks(fit, strokes, ink)
    }
}

private fun DrawScope.drawPicture(
    image: ImageBitmap,
    fit: Fit,
) {
    drawImage(
        image = image,
        dstOffset = IntOffset(fit.left.roundToInt(), fit.top.roundToInt()),
        dstSize = IntSize((image.width * fit.scale).roundToInt(), (image.height * fit.scale).roundToInt()),
    )
}

private fun DrawScope.drawMarks(
    fit: Fit,
    strokes: List<Stroke>,
    ink: Color,
) {
    val style = DrawStroke(width = fit.viewMarkWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (stroke in strokes) {
        val first = stroke.points.firstOrNull() ?: continue
        val path = Path().apply { moveTo(fit.viewX(first), fit.viewY(first)) }
        // A single point is drawn as a dot: a line of no length with round ends
        if (stroke.points.size == 1) path.lineTo(fit.viewX(first), fit.viewY(first))
        stroke.points.drop(1).forEach { path.lineTo(fit.viewX(it), fit.viewY(it)) }
        drawPath(path, ink, style = style)
    }
}

/**
 * The full-screen markup view: [image] fitted to the screen, a finger draws in the markup ink; Undo and Clear,
 * then Cancel (also back) keeps the marks as they were, Done hands the new ones to [onDone].
 */
@Composable
fun MarkupDialog(
    image: ImageBitmap,
    initial: List<Stroke>,
    onDone: (List<Stroke>) -> Unit,
    onCancel: () -> Unit,
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        var marks by remember(initial) { mutableStateOf(Marks(initial)) }
        var drawing by remember { mutableStateOf<List<MarkPoint>>(emptyList()) }
        val ink = RevlogTheme.colors.markup
        val description = stringResource(R.string.feedback_markup_area)
        Column(
            Modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
        ) {
            Box(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    stringResource(R.string.feedback_markup).uppercase(),
                    style = RevlogTheme.typography.formTitle,
                    color = RevlogTheme.colors.text,
                )
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .semantics { contentDescription = description }
                    .pointerInput(image) {
                        val width = markWidth(image.width, image.height)
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            // The fit of the area's size now: it can change between gestures (rotation, window size)
                            val fit =
                                Fit.of(image.width, image.height, size.width.toFloat(), size.height.toFloat())
                                    ?: return@awaitEachGesture
                            var points = listOf(fit.toImage(down.position.x, down.position.y))
                            drawing = points
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                points = extend(points, fit.toImage(change.position.x, change.position.y), width)
                                drawing = points
                                change.consume()
                            }
                            marks = marks.draw(Stroke(points))
                            drawing = emptyList()
                        }
                    },
            ) {
                val fit = Fit.of(image.width, image.height, size.width, size.height) ?: return@Canvas
                drawPicture(image, fit)
                drawMarks(fit, marks.strokes + listOfNotNull(drawing.takeIf { it.isNotEmpty() }?.let(::Stroke)), ink)
            }
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PanelButton(
                        text = stringResource(R.string.feedback_markup_undo),
                        icon = RevlogIcons.Undo,
                        onClick = { marks = marks.undo() },
                        enabled = marks.canUndo,
                        modifier = Modifier.weight(1f),
                    )
                    PanelButton(
                        text = stringResource(R.string.feedback_markup_clear),
                        icon = RevlogIcons.Trash,
                        onClick = { marks = marks.clear() },
                        enabled = marks.canClear,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PanelButton(
                        text = stringResource(R.string.cancel),
                        icon = null,
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = stringResource(R.string.feedback_markup_done),
                        icon = RevlogIcons.Check,
                        onClick = { onDone(marks.strokes) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
