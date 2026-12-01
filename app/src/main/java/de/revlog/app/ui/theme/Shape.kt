package de.revlog.app.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shape tokens of the "Instrument" style: hairline borders, no elevation. Screens read them through
 * [RevlogTheme.shapes].
 */
@Immutable
data class RevlogShapes(
    /** Panels and cards. */
    val panel: CornerBasedShape,
    /** Buttons and small touch targets. */
    val button: CornerBasedShape,
    /** Large tile buttons such as the quick actions. */
    val tile: CornerBasedShape,
    /** Inset wells: inputs, odometer digit cells, badges. */
    val well: CornerBasedShape,
    /** Progress bars. */
    val bar: CornerBasedShape,
    /** Width of every border and divider. */
    val hairline: Dp,
)

internal val InstrumentShapes =
    RevlogShapes(
        panel = RoundedCornerShape(10.dp),
        button = RoundedCornerShape(6.dp),
        tile = RoundedCornerShape(8.dp),
        well = RoundedCornerShape(4.dp),
        bar = RoundedCornerShape(3.dp),
        hairline = 1.dp,
    )
