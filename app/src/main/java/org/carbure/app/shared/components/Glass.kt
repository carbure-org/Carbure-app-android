package org.carbure.app.shared.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private object GlassStyle {
    const val HIGHLIGHT_STRONG = 0.4f
    const val HIGHLIGHT_SOFT = 0.1f
    const val BORDER_STRONG = 0.55f
    const val BORDER_SOFT = 0.15f
    const val BORDER_TINT = 0.3f

    /** Where along the panel the highlight is soft, then gone. */
    const val HIGHLIGHT_SOFT_STOP = 0.25f
    const val HIGHLIGHT_END_STOP = 0.5f
    val borderWidth = 1.dp
}

/**
 * The frosted-glass backdrop shared by tiles, rows and buttons: a tinted gradient base,
 * a highlight running off the top-left, and a gradient border.
 */
fun Modifier.glassPanel(
    tint: Color,
    cornerRadius: Dp,
    baseOpacity: Float,
    trailingBaseOpacity: Float,
    borderWidth: Dp = GlassStyle.borderWidth,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(
            Brush.linearGradient(
                listOf(tint.copy(alpha = baseOpacity), tint.copy(alpha = trailingBaseOpacity)),
                start = Offset.Zero,
                end = Offset.Infinite,
            ),
        )
        .background(
            // The highlight fades out by the centre of the panel.
            Brush.linearGradient(
                0f to Color.White.copy(alpha = GlassStyle.HIGHLIGHT_STRONG),
                GlassStyle.HIGHLIGHT_SOFT_STOP to Color.White.copy(alpha = GlassStyle.HIGHLIGHT_SOFT),
                GlassStyle.HIGHLIGHT_END_STOP to Color.Transparent,
            ),
        )
        .border(
            borderWidth,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = GlassStyle.BORDER_STRONG),
                    Color.White.copy(alpha = GlassStyle.BORDER_SOFT),
                    tint.copy(alpha = GlassStyle.BORDER_TINT),
                ),
            ),
            shape,
        )
}

/** Card background used by list rows: the surface colour with a faint tinted border. */
@Composable
fun Modifier.glassCard(tint: Color, cornerRadius: Dp = 14.dp): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .shadow(4.dp, shape, ambientColor = tint.copy(alpha = 0.1f), spotColor = tint.copy(alpha = 0.1f))
        .clip(shape)
        .background(Brush.linearGradient(listOf(surface.copy(alpha = 0.95f), surface.copy(alpha = 0.85f))))
        .border(
            0.5.dp,
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), tint.copy(alpha = 0.2f))),
            shape,
        )
}

/** Rounded tinted square holding a category icon, as on the iOS rows. */
@Composable
fun CategoryIconBadge(
    icon: ImageVector,
    color: Color,
    size: Dp,
    iconSize: Dp,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .glassPanel(color, cornerRadius, baseOpacity = 0.9f, trailingBaseOpacity = 0.7f, borderWidth = 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}
