package io.carbure.app.shared.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = CarbureColors.Pink,
    onPrimary = Color.White,
    secondary = CarbureColors.Orange,
    tertiary = CarbureColors.Blue,
    error = CarbureColors.Red,
    background = CarbureColors.GroupedBackgroundLight,
    surface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = CarbureColors.Pink,
    onPrimary = Color.White,
    secondary = CarbureColors.Orange,
    tertiary = CarbureColors.Blue,
    error = CarbureColors.Red,
    background = CarbureColors.GroupedBackgroundDark,
    surface = Color(0xFF1C1C1E),
)

@Composable
fun CarbureTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = CarbureTypography,
        content = content,
    )
}

/** Background behind lists of cards, like iOS `systemGroupedBackground`. */
val groupedBackground: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.background

/** Secondary text colour, like iOS `.secondary`. */
val secondaryText: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurfaceVariant
