package de.revlog.app.feedback

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** [bitmap] as PNG bytes; null when it could not be made. */
fun encodePng(bitmap: Bitmap): ByteArray? {
    // A hardware bitmap cannot be read: copied into memory first
    val readable =
        if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            bitmap
        }
    return try {
        ByteArrayOutputStream().use { out ->
            if (readable.compress(Bitmap.CompressFormat.PNG, 100, out)) out.toByteArray() else null
        }
    } finally {
        if (readable !== bitmap) readable.recycle()
    }
}

/** [png] with [strokes] drawn on it at its full size in [ink] (ARGB), as PNG bytes, off the main thread. */
suspend fun markPng(
    png: ByteArray,
    strokes: List<Stroke>,
    ink: Int,
): ByteArray? =
    withContext(Dispatchers.Default) {
        try {
            val options = BitmapFactory.Options().apply { inMutable = true }
            val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size, options) ?: return@withContext null
            try {
                drawStrokes(Canvas(bitmap), bitmap.width, bitmap.height, strokes, ink)
                encodePng(bitmap)
            } finally {
                bitmap.recycle()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

private fun drawStrokes(
    canvas: Canvas,
    width: Int,
    height: Int,
    strokes: List<Stroke>,
    ink: Int,
) {
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            style = Paint.Style.STROKE
            strokeWidth = markWidth(width, height)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    for (stroke in strokes) {
        val first = stroke.points.firstOrNull() ?: continue
        val path = Path().apply { moveTo(first.x, first.y) }
        // A single point is drawn as a dot: a line of no length with round ends
        if (stroke.points.size == 1) path.lineTo(first.x, first.y)
        stroke.points.drop(1).forEach { path.lineTo(it.x, it.y) }
        canvas.drawPath(path, paint)
    }
}

/** [file] decoded at most about [maxEdge] pixels on its long edge; null when it cannot be read. */
suspend fun decodePicture(
    file: File,
    maxEdge: Int,
): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }
