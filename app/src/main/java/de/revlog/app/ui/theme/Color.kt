package de.revlog.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Colour tokens of the "Instrument" style. Screens read them through [RevlogTheme.colors]. */
@Immutable
data class RevlogColors(
    /** Window background, inset wells. */
    val ground: Color,
    /** Raised panels and cards. */
    val panel: Color,
    /** Hairline borders, dividers, empty progress tracks. */
    val line: Color,
    /** Primary text and icons. */
    val text: Color,
    /** Labels, secondary text, inactive tabs, ok status. */
    val muted: Color,
    /** Leading zeros and other de-emphasised digits. */
    val dim: Color,
    /** The one accent: selection, primary actions, due soon. */
    val accent: Color,
    /** Text and icons on an accent fill. */
    val onAccent: Color,
    /** Overdue status. */
    val overdue: Color,
    /** Progress bar fill of a task that is ok. */
    val okBar: Color,
    /** The vertical guide line and the marked point while a chart or track is scrubbed. */
    val guide: Color,
    /** The ink of marks drawn on a feedback picture; used for nothing else. */
    val markup: Color,
)

internal val InstrumentColors =
    RevlogColors(
        ground = Color(0xFF0E0F11),
        panel = Color(0xFF17191C),
        line = Color(0xFF2A2D32),
        text = Color(0xFFECEDEE),
        muted = Color(0xFF9BA1A8),
        dim = Color(0xFF6B7178),
        accent = Color(0xFFFFB000),
        onAccent = Color(0xFF0E0F11),
        overdue = Color(0xFFFF6B5A),
        okBar = Color(0xFF6F7780),
        guide = Color(0xFFC4C8CC),
        markup = Color(0xFFFF2BD6),
    )
