package org.carbure.app.shared.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Widest content that stays easy to read on a tablet or a desktop window. */
object ContentWidth {
    /** Lists and detail screens. */
    val content = 720.dp

    /** Forms, such as the login. */
    val form = 480.dp
}

/**
 * Caps the width of what follows at [maxWidth] and centers it, while still taking the whole
 * width: placed after `verticalScroll` or on a list item, the list keeps scrolling from the
 * edges of a large screen and backgrounds still fill it. On a phone, nothing changes.
 */
fun Modifier.readableWidth(maxWidth: Dp = ContentWidth.content): Modifier = layout { measurable, constraints ->
    val cap = maxWidth.roundToPx()
    if (!constraints.hasBoundedWidth || constraints.maxWidth <= cap) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val placeable = measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth, cap), maxWidth = cap))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place((constraints.maxWidth - placeable.width) / 2, 0)
    }
}
