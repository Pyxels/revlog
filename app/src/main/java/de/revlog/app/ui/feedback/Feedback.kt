package de.revlog.app.ui.feedback

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.feedback.encodePng
import de.revlog.app.ui.components.RevlogIconButton
import de.revlog.app.ui.icons.RevlogIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the header's Feedback button calls. */
fun interface FeedbackLauncher {
    fun open()
}

/** The Feedback button's action while feedback mode is on; null while it is off, so no header shows the button. */
val LocalFeedback = compositionLocalOf<FeedbackLauncher?> { null }

/**
 * The header's Feedback button: shown only while feedback mode is on, always the last button on the right of a
 * header, never beside the back arrow.
 */
@Composable
fun FeedbackButton(modifier: Modifier = Modifier) {
    val launcher = LocalFeedback.current ?: return
    RevlogIconButton(
        icon = RevlogIcons.Feedback,
        contentDescription = stringResource(R.string.feedback_button),
        onClick = launcher::open,
        modifier = modifier,
    )
}

/** Whether headers show the Feedback button, for their end padding. */
@Composable
fun feedbackButtonShown(): Boolean = LocalFeedback.current != null

/**
 * The app's content with feedback mode: while on, everything [content] draws is recorded so the Feedback tap can
 * take a picture of the app's own window (no permission, no other app). The sheet is shown beside it.
 */
@Composable
fun FeedbackHost(
    viewModel: FeedbackViewModel,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val launcher = remember(viewModel, layer) { FeedbackLauncher { viewModel.open { capture(layer) } } }
    CompositionLocalProvider(LocalFeedback provides launcher.takeIf { mode }) {
        Box(modifier.fillMaxSize().then(if (mode) Modifier.captured(layer) else Modifier)) { content() }
    }
}

/** Records everything this draws into [layer], then draws it as before. */
private fun Modifier.captured(layer: GraphicsLayer): Modifier =
    drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }

/** The last frame recorded into [layer], as PNG bytes and image; null when it could not be made. */
private suspend fun capture(layer: GraphicsLayer): Capture? =
    try {
        val image = layer.toImageBitmap()
        val png = withContext(Dispatchers.Default) { encodePng(image.asAndroidBitmap()) }
        png?.let { Capture(it, image) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
