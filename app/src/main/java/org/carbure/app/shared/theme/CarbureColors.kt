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

    /** Shades of [Green], [Orange] and [Red] for small texts on a light background (contrast ≥ 4.5). */
    val GreenText = Color(0xFF1F7A35)
    val OrangeText = Color(0xFFB34700)
    val RedText = Color(0xFFD70015)

    /** Light grouped background behind cards, like `systemGroupedBackground`. */
    val GroupedBackgroundLight = Color(0xFFF2F2F7)
    val GroupedBackgroundDark = Color(0xFF000000)
}

/**
 * Colour of a category or insight from its server-side name. Mirrors the iOS
 * `UIColor.getCustomColor`, including its hand-tuned hues.
 */
fun namedColor(name: String): Color = NamedColors[name] ?: DefaultNamedColor

/** Colour of a hue written, as on iOS, on a 0...1 scale, at full saturation. */
private fun iosHsv(hue: Float, value: Float): Color = Color.hsv(hue * FULL_TURN_DEGREES, 1f, value)

private const val FULL_TURN_DEGREES = 360f
private val DefaultNamedColor = Color(0xFF808080)

private val NamedColors: Map<String, Color> = mapOf(
    "red" to Color(0xFFFF0000),
    "blue" to Color(0xFF0000FF),
    "green" to iosHsv(0.2778f, 0.73f),
    "purple" to iosHsv(0.8111f, 0.65f),
    "yellow" to iosHsv(0.1611f, 0.93f),
    "brown" to Color(0xFF996633),
    "cyan" to iosHsv(0.5194f, 0.6f),
    "darkGray" to iosHsv(0.5778f, 0.14f),
    "gray" to DefaultNamedColor,
    "magenta" to Color(0xFFFF00FF),
    "pink" to iosHsv(0.85f, 0.83f),
    "orange" to Color(0xFFFF8000),
    "mint" to Color(0xFF00C7BE),
    "teal" to Color(0xFF30B0C7),
    "indigo" to Color(0xFF5856D6),
    "amber" to Color(0xFFFFC208),
    "lime" to Color(0xFF8CC24A),
    "lightGray" to Color(0xFFAAAAAA),
)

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
