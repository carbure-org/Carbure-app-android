package org.carbure.app.features.transaction

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.components.CategoryIconBadge
import org.carbure.app.shared.components.glassCard
import org.carbure.app.shared.formatApiDate
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.forTheme

private object RowLayout {
    val iconSize = 22.dp
    val iconContainer = 42.dp
    val iconRadius = 10.dp
    val iconTrailingPadding = 12.dp
    val checkmarkSize = 10.dp
    val rowPadding = 12.dp
    const val CHECKMARK_OPACITY = 0.8f

    /** Debits larger than this are shown in red. */
    const val NEGATIVE_DANGER = -100.0
}

/** Row of the transaction list: category icon, label, date and amount, marked once pointed. */
@Composable
fun TransactionRow(
    transaction: Transaction,
    categories: CategoryTree,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRecurring: Boolean = false,
) {
    val category = categories.category(transaction.category)
    val color = categories.color(category).forTheme()
    val amount = AmountFormatter.signedCurrency(transaction.amount)
    val date = formatApiDate(transaction.rdate)
    val summary = stringResource(R.string.transaction_accessibility_format, transaction.label, amount, date)
    val description =
        if (isRecurring) summary + ", " + stringResource(R.string.recurring_badge_description) else summary
    val hint = stringResource(
        if (transaction.isPointed) R.string.transaction_already_pointed else R.string.tap_to_view_details,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassCard(color)
            .clickable(onClick = onClick)
            .padding(RowLayout.rowPadding)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                onClick(label = hint) {
                    onClick()
                    true
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            CategoryIconBadge(
                icon = CategoryIcons.forSymbol(category.displayIcon),
                color = color,
                size = RowLayout.iconContainer,
                iconSize = RowLayout.iconSize,
                cornerRadius = RowLayout.iconRadius,
            )
            if (transaction.isPointed) {
                Icon(
                    Icons.Filled.CheckBox,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = RowLayout.CHECKMARK_OPACITY),
                    modifier = Modifier.padding(2.dp).size(RowLayout.checkmarkSize),
                )
            }
        }
        Spacer(Modifier.width(RowLayout.iconTrailingPadding))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                transaction.label,
                style = CarbureText.rowLabel,
                color = CarbureColors.Gray,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            DateLine(date, isRecurring)
        }
        Text(amount, style = CarbureText.rowAmount, color = amountColor(transaction.amount))
    }
}

/** The date, and the badge of a recurring transaction beside it, or below when the text is too large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateLine(date: String, isRecurring: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(date, style = CarbureText.rowDate, color = CarbureColors.Gray)
        if (isRecurring) RecurringBadge()
    }
}

@Composable
internal fun amountColor(value: Double): Color = when {
    value < RowLayout.NEGATIVE_DANGER -> CarbureColors.Red
    value <= 0 -> MaterialTheme.colorScheme.onSurface
    else -> CarbureColors.Green
}
