package org.carbure.app.shared.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

private object GroupedLayout {
    val radius = 12.dp
    val horizontalPadding = 16.dp
    val rowMinHeight = 48.dp
    val iconContainer = 32.dp
    val iconSize = 18.dp
    val iconRadius = 8.dp
}

/** Inset grouped section: an optional header, rounded rows on a card, an optional footer. */
@Composable
fun GroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        header?.let {
            Text(
                it.uppercase(),
                style = CarbureText.caption2,
                color = secondaryText,
                modifier = Modifier.padding(horizontal = GroupedLayout.horizontalPadding),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(GroupedLayout.radius))
                .background(MaterialTheme.colorScheme.surface),
            content = content,
        )
        footer?.let {
            Text(
                it,
                style = CarbureText.detail,
                color = secondaryText,
                modifier = Modifier.padding(horizontal = GroupedLayout.horizontalPadding),
            )
        }
    }
}

/** One row of a [GroupedSection]; TalkBack reads [onClickLabel] as its action ("double-tap to ..."). */
@Composable
fun GroupedRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = GroupedLayout.rowMinHeight)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        onClickLabel = onClickLabel,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = GroupedLayout.horizontalPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** Divider between the rows of a [GroupedSection]. */
@Composable
fun GroupedDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier.padding(start = GroupedLayout.horizontalPadding),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** White symbol on a rounded tile of [color], as in a settings list. */
@Composable
fun IconTile(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = GroupedLayout.iconContainer,
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(GroupedLayout.iconRadius))
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.85f), color))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(GroupedLayout.iconSize))
    }
}
