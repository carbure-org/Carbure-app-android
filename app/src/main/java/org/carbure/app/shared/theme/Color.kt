package org.carbure.app.shared.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Colours matching the iOS system palette the app was designed with. */
object CarbureColors {
    val Pink = Color(0xFFFF2D55)
    val Orange = Color(0xFFFF9500)
    val Green = Color(0xFF34C759)
    val Red = Color(0xFFFF3B30)
    val Blue = Color(0xFF007AFF)
    val Purple = Color(0xFFAF52DE)
    val Gray = Color(0xFF8E8E93)

    /** Light grouped background behind cards, like `systemGroupedBackground`. */
    val GroupedBackgroundLight = Color(0xFFF2F2F7)
    val GroupedBackgroundDark = Color(0xFF000000)
}

/**
 * Colour of a category or insight from its server-side name. Mirrors the iOS
 * `UIColor.getCustomColor`, including its hand-tuned hues.
 */
fun namedColor(name: String): Color = when (name) {
    "red" -> Color(0xFFFF0000)
    "blue" -> Color(0xFF0000FF)
    "green" -> Color.hsv(0.2778f * 360, 1f, 0.73f)
    "purple" -> Color.hsv(0.8111f * 360, 1f, 0.65f)
    "yellow" -> Color.hsv(0.1611f * 360, 1f, 0.93f)
    "brown" -> Color(0xFF996633)
    "cyan" -> Color.hsv(0.5194f * 360, 1f, 0.6f)
    "darkGray" -> Color.hsv(0.5778f * 360, 1f, 0.14f)
    "gray" -> Color(0xFF808080)
    "magenta" -> Color(0xFFFF00FF)
    "pink" -> Color.hsv(0.85f * 360, 1f, 0.83f)
    "orange" -> Color(0xFFFF8000)
    "mint" -> Color(0xFF00C7BE)
    "teal" -> Color(0xFF30B0C7)
    "indigo" -> Color(0xFF5856D6)
    "amber" -> Color(0xFFFFC208)
    "lime" -> Color(0xFF8CC24A)
    "lightGray" -> Color(0xFFAAAAAA)
    else -> Color(0xFF808080)
}

/** Colours darker than this luminance are lightened on a dark background, the darkest the most. */
private const val DARK_MODE_TARGET_LUMINANCE = 0.5f
private const val DARK_MODE_MAXIMUM_BLEND = 0.45f

/** This colour blended with white in proportion to how dark it is, like the iOS app. */
fun Color.lightenedForDarkMode(): Color {
    val blend = (DARK_MODE_TARGET_LUMINANCE - luminance()).coerceIn(0f, DARK_MODE_MAXIMUM_BLEND)
    return Color(red + (1 - red) * blend, green + (1 - green) * blend, blue + (1 - blue) * blend, alpha)
}

/** A [namedColor] made readable on the current background. */
@Composable
@ReadOnlyComposable
fun Color.forTheme(): Color = if (LocalDarkTheme.current) lightenedForDarkMode() else this
