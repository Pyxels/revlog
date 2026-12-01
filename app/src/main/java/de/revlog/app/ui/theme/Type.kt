package de.revlog.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import de.revlog.app.R

private val Barlow =
    FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
    )

private val BarlowCondensed =
    FontFamily(
        Font(R.font.barlow_condensed_medium, FontWeight.Medium),
        Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
        Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    )

private val JetBrainsMono =
    FontFamily(
        Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
        Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
    )

/**
 * Type tokens of the "Instrument" style, taken from the designs. Screens read them through
 * [RevlogTheme.typography].
 *
 * Condensed styles are for uppercase labels and buttons: their text is uppercased where it is shown,
 * strings stay in sentence case.
 */
@Immutable
data class RevlogTypography(
    /** Vehicle name in the header. */
    val vehicleName: TextStyle,
    /** Title of a screen without a vehicle header, e.g. the garage. */
    val screenTitle: TextStyle,
    /** Title of a form, above its subtitle. */
    val formTitle: TextStyle,
    /** Vehicle name on a garage card. */
    val cardTitle: TextStyle,
    /** Section headings and panel captions. */
    val section: TextStyle,
    /** Status lines, tab labels, figure captions. */
    val label: TextStyle,
    /** Subtitles and badges, slightly wider tracking than [label]. */
    val labelWide: TextStyle,
    /** Text of buttons. */
    val button: TextStyle,
    /** Text of an accent-filled button inside a screen, e.g. "add entry". */
    val buttonBold: TextStyle,
    /** Text of the primary button at the bottom of a form. */
    val buttonLarge: TextStyle,
    /** Unit next to a large readout. */
    val unit: TextStyle,
    /** Content text, e.g. task and entry names. */
    val body: TextStyle,
    /** Longer content text such as notes. */
    val bodyLong: TextStyle,
    /** Secondary line under a content text. */
    val bodySmall: TextStyle,
    /** Numbers inside rows. */
    val numberSmall: TextStyle,
    /** Key figures. */
    val numberMedium: TextStyle,
    /** Values in short wells, e.g. a date. */
    val numberInput: TextStyle,
    /** Input wells and prominent values. */
    val numberLarge: TextStyle,
    /** Odometer digit cells. */
    val odometerDigit: TextStyle,
    /** The dominant readout of the ride recording screen. */
    val readout: TextStyle,
)

private val CenteredLineHeight =
    LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None)

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: TextUnit,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = 0.sp,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
    lineHeightStyle = CenteredLineHeight,
)

internal val InstrumentTypography =
    RevlogTypography(
        vehicleName = style(BarlowCondensed, FontWeight.Bold, 26.sp, 32.sp, 0.5.sp),
        screenTitle = style(BarlowCondensed, FontWeight.Bold, 24.sp, 32.sp, 1.5.sp),
        formTitle = style(BarlowCondensed, FontWeight.Bold, 22.sp, 26.sp, 0.5.sp),
        cardTitle = style(BarlowCondensed, FontWeight.Bold, 24.sp, 32.sp, 0.5.sp),
        section = style(BarlowCondensed, FontWeight.SemiBold, 13.sp, 18.sp, 1.5.sp),
        label = style(BarlowCondensed, FontWeight.SemiBold, 13.sp, 16.sp, 1.2.sp),
        labelWide = style(BarlowCondensed, FontWeight.SemiBold, 13.sp, 16.sp, 1.4.sp),
        button = style(BarlowCondensed, FontWeight.SemiBold, 15.sp, 20.sp, 1.4.sp),
        buttonBold = style(BarlowCondensed, FontWeight.Bold, 15.sp, 20.sp, 1.4.sp),
        buttonLarge = style(BarlowCondensed, FontWeight.Bold, 18.sp, 24.sp, 1.5.sp),
        unit = style(BarlowCondensed, FontWeight.SemiBold, 16.sp, 24.sp, 1.5.sp),
        body = style(Barlow, FontWeight.Medium, 16.sp, 20.sp),
        bodyLong = style(Barlow, FontWeight.Normal, 16.sp, 22.sp),
        bodySmall = style(Barlow, FontWeight.Normal, 14.sp, 18.sp),
        numberSmall = style(JetBrainsMono, FontWeight.Medium, 14.sp, 20.sp),
        numberMedium = style(JetBrainsMono, FontWeight.Medium, 20.sp, 26.sp),
        numberInput = style(JetBrainsMono, FontWeight.Medium, 18.sp, 24.sp),
        numberLarge = style(JetBrainsMono, FontWeight.Medium, 28.sp, 34.sp),
        odometerDigit = style(JetBrainsMono, FontWeight.Medium, 40.sp, 40.sp),
        readout = style(JetBrainsMono, FontWeight.Medium, 80.sp, 80.sp),
    )
