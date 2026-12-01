package de.revlog.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The stroke icons of the designs (24 x 24 viewport, round caps and joins), drawn as vectors. The paint
 * is a placeholder: `Icon` tints them with the content colour.
 */
object RevlogIcons {
    val Overview = strokeIcon("Overview", "M12 14l4-4", "M3.34 19a10 10 0 1 1 17.32 0")
    val Timeline = strokeIcon("Timeline", "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01")
    val Service =
        strokeIcon(
            "Service",
            "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94" +
                "l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z",
        )
    val Stats = strokeIcon("Stats", "M5 20V10M12 20V4M19 20v-7")
    val Rides = strokeIcon("Rides", "M3 11l19-9-9 19-2-8-8-2z")
    val ChevronDown = strokeIcon("ChevronDown", "M6 9l6 6 6-6", strokeWidth = 2.5f)
    val Close = strokeIcon("Close", "M18 6L6 18M6 6l12 12")
    val ChevronRight = strokeIcon("ChevronRight", "M9 6l6 6-6 6")
    val Back = strokeIcon("Back", "M19 12H5", "M12 19l-7-7 7-7")
    val Settings =
        strokeIcon(
            "Settings",
            "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08" +
                "a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51" +
                "a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08" +
                "a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18" +
                "a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39" +
                "a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09" +
                "a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25" +
                "a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
            "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z",
        )
    val More =
        ImageVector
            .Builder("More", 24.dp, 24.dp, 24f, 24f)
            .apply {
                listOf(5f, 12f, 19f).forEach { cy ->
                    path(fill = Placeholder) {
                        moveTo(12f, cy - 1.6f)
                        arcToRelative(1.6f, 1.6f, 0f, true, true, 0f, 3.2f)
                        arcToRelative(1.6f, 1.6f, 0f, true, true, 0f, -3.2f)
                        close()
                    }
                }
            }.build()
}

private val Placeholder = SolidColor(Color.Black)

private fun strokeIcon(
    name: String,
    vararg pathData: String,
    strokeWidth: Float = 2f,
): ImageVector =
    ImageVector
        .Builder(name, 24.dp, 24.dp, 24f, 24f)
        .apply {
            pathData.forEach { data ->
                addPath(
                    pathData = addPathNodes(data),
                    stroke = Placeholder,
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
