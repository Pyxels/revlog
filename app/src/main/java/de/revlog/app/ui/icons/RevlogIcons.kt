package de.revlog.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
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
    val Fuel = strokeIcon("Fuel", "M12 2.7l5.66 5.66a8 8 0 1 1-11.32 0z")
    val Expense =
        strokeIcon(
            "Expense",
            "M4 10h12M4 14h9M19 6a7.7 7.7 0 0 0-5.2-2A7.9 7.9 0 0 0 6 12c0 4.4 3.5 8 7.8 8 2 0 3.8-.8 5.2-2",
        )
    val Duplicate =
        strokeIcon(
            "Duplicate",
            "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2z",
            "M4 16a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2",
        )
    val Stats = strokeIcon("Stats", "M5 20V10M12 20V4M19 20v-7")
    val Bell = strokeIcon("Bell", "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9", "M10.3 21a1.94 1.94 0 0 0 3.4 0")
    val Rides = strokeIcon("Rides", "M3 11l19-9-9 19-2-8-8-2z")
    val Bluetooth = strokeIcon("Bluetooth", "M7 7l10 10-5 5V2l5 5L7 17")
    val ChevronDown = strokeIcon("ChevronDown", "M6 9l6 6 6-6", strokeWidth = 2.5f)
    val Close = strokeIcon("Close", "M18 6L6 18M6 6l12 12")
    val ChevronRight = strokeIcon("ChevronRight", "M9 6l6 6-6 6")
    val ChevronLeft = strokeIcon("ChevronLeft", "M15 18l-6-6 6-6")
    val Back = strokeIcon("Back", "M19 12H5", "M12 19l-7-7 7-7")
    val More = strokeIcon("More", "M12 5h.01M12 12h.01M12 19h.01", strokeWidth = 3.2f)
    val Edit = strokeIcon("Edit", "M12 20h9", "M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4z")
    val Check = strokeIcon("Check", "M20 6L9 17l-5-5", strokeWidth = 2.5f)
    val Plus = strokeIcon("Plus", "M12 5v14M5 12h14")
    val Calendar =
        strokeIcon(
            "Calendar",
            "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
            "M16 2v4M8 2v4M3 10h18",
        )
    val Archive =
        strokeIcon(
            "Archive",
            "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z",
            "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8",
            "M10 12h4",
        )
    val Trash =
        strokeIcon(
            "Trash",
            "M3 6h18",
            "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
            "M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6",
        )

    /** Arrow out of a tray: export. */
    val Export =
        strokeIcon("Export", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "M17 8l-5-5-5 5", "M12 3v12")

    /** Arrow into a tray: import. */
    val Import =
        strokeIcon("Import", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "M7 10l5 5 5-5", "M12 15V3")

    /** Add receipt, as on the fill-up design. */
    val Paperclip =
        strokeIcon(
            "Paperclip",
            "M21.44 11.05l-9.19 9.19a6 6 0 0 1-8.49-8.49l9.19-9.19a4 4 0 0 1 5.66 5.66l-9.2 9.19" +
                "a2 2 0 0 1-2.83-2.83l8.49-8.48",
        )
    val Camera =
        strokeIcon(
            "Camera",
            "M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z",
            "M16 13a4 4 0 1 1-8 0a4 4 0 1 1 8 0z",
        )
    val Image =
        strokeIcon(
            "Image",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
            "M10 8.5a1.5 1.5 0 1 1-3 0a1.5 1.5 0 1 1 3 0z",
            "M21 15l-5-5L5 21",
        )
    val Document =
        strokeIcon(
            "Document",
            "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z",
            "M14 2v6h6",
            "M16 13H8M16 17H8M10 9H8",
        )
    val Pause = strokeIcon("Pause", "M9 5v14M15 5v14")
    val Play = strokeIcon("Play", "M7 4l13 8-13 8z")
    val Stop = strokeIcon("Stop", "M7 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z")

    /** Two lines merging into one: combine a ride with the next. */
    val Combine = strokeIcon("Combine", "M8 6l4-4 4 4", "M12 2v10.3a4 4 0 0 1-1.17 2.83L4 22", "M20 22l-5-5")

    /** Signal bars: GPS reception on the live ride screen. */
    val Signal = strokeIcon("Signal", "M4 20v-3M9 20v-7M14 20V9M19 20V5")

    /** Arrow down onto a line: export one ride as GPX, as on the ride detail design. */
    val Download = strokeIcon("Download", "M12 3v12", "M7 10l5 5 5-5", "M5 21h14")
    val Battery =
        strokeIcon("Battery", "M3 7h14a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z", "M23 13v-2")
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

    /** A speech bubble: the header's Feedback button while feedback mode is on. */
    val Feedback = strokeIcon("Feedback", "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z")

    /** A curved arrow back: Undo in the markup view. */
    val Undo = strokeIcon("Undo", "M3 7v6h6", "M21 17a9 9 0 0 0-9-9a9 9 0 0 0-6 2.3L3 13")

    /** A circled i: Settings, About. */
    val Info = strokeIcon("Info", "M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0z", "M12 16v-4M12 8h.01")

    /** A map pin: the parked spot on the overview and the ride finish form. */
    val Pin =
        strokeIcon("Pin", "M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0z", "M15 10a3 3 0 1 1-6 0a3 3 0 1 1 6 0z")

    /** A box with an arrow out: hand something to another app, such as the parked spot to a maps app. */
    val OpenExternal =
        strokeIcon(
            "OpenExternal",
            "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
            "M15 3h6v6",
            "M10 14L21 3",
        )

    /** Three linked dots: send something to people through another app, such as the parked spot. */
    val Share =
        strokeIcon(
            "Share",
            "M21 5a3 3 0 1 1-6 0a3 3 0 1 1 6 0z",
            "M9 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z",
            "M21 19a3 3 0 1 1-6 0a3 3 0 1 1 6 0z",
            "M8.59 13.51l6.83 3.98M15.41 6.51l-6.82 3.98",
        )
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
