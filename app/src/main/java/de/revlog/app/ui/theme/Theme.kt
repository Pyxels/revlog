package de.revlog.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalRevlogColors = staticCompositionLocalOf { InstrumentColors }
private val LocalRevlogTypography = staticCompositionLocalOf { InstrumentTypography }
private val LocalRevlogShapes = staticCompositionLocalOf { InstrumentShapes }

/** The app theme. Dark only; the tokens live in [RevlogColors], [RevlogTypography] and [RevlogShapes]. */
@Composable
fun RevlogTheme(content: @Composable () -> Unit) {
    val colors = InstrumentColors
    val typography = InstrumentTypography
    val shapes = InstrumentShapes
    CompositionLocalProvider(
        LocalRevlogColors provides colors,
        LocalRevlogTypography provides typography,
        LocalRevlogShapes provides shapes,
    ) {
        // Material components that are used as they are pick up the tokens through this mapping
        MaterialTheme(
            colorScheme = materialColors(colors),
            typography = materialTypography(typography),
            shapes = Shapes(extraSmall = shapes.well, small = shapes.button, medium = shapes.panel),
            content = content,
        )
    }
}

/** Access to the theme tokens from screens. */
object RevlogTheme {
    val colors: RevlogColors
        @Composable @ReadOnlyComposable
        get() = LocalRevlogColors.current

    val typography: RevlogTypography
        @Composable @ReadOnlyComposable
        get() = LocalRevlogTypography.current

    val shapes: RevlogShapes
        @Composable @ReadOnlyComposable
        get() = LocalRevlogShapes.current
}

private fun materialColors(colors: RevlogColors) =
    darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        secondary = colors.accent,
        onSecondary = colors.onAccent,
        tertiary = colors.accent,
        onTertiary = colors.onAccent,
        background = colors.ground,
        onBackground = colors.text,
        surface = colors.ground,
        onSurface = colors.text,
        surfaceVariant = colors.panel,
        onSurfaceVariant = colors.muted,
        surfaceContainerLowest = colors.ground,
        surfaceContainerLow = colors.panel,
        surfaceContainer = colors.panel,
        surfaceContainerHigh = colors.panel,
        surfaceContainerHighest = colors.panel,
        surfaceTint = colors.panel,
        outline = colors.line,
        outlineVariant = colors.line,
        error = colors.overdue,
        onError = colors.ground,
    )

private fun materialTypography(type: RevlogTypography) =
    Typography(
        titleLarge = type.screenTitle,
        titleMedium = type.body,
        bodyLarge = type.body,
        bodyMedium = type.bodyLong,
        bodySmall = type.bodySmall,
        labelLarge = type.button,
        labelMedium = type.label,
        labelSmall = type.label,
    )
