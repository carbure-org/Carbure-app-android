package org.carbure.app.features.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.transaction.model.RecurringSeries
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.components.CategoryIconBadge
import org.carbure.app.shared.components.glassCard
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.forTheme
import org.carbure.app.shared.theme.secondaryText

private const val BADGE_BACKGROUND_OPACITY = 0.12f
private const val APPROXIMATELY = "≈ "

/** "Monthly" pill of a recurring transaction, like the one of the web portal and of iOS. */
@Composable
internal fun RecurringBadge(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .background(CarbureColors.Pink.copy(alpha = BADGE_BACKGROUND_OPACITY), CircleShape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Icon(
            Icons.Filled.Autorenew,
            contentDescription = null,
            tint = CarbureColors.Pink,
            modifier = Modifier.size(12.dp),
        )
        Text(
            stringResource(R.string.recurring_badge),
            style = MaterialTheme.typography.labelSmall,
            color = CarbureColors.Pink,
            maxLines = 1,
        )
    }
}

/** Above the transactions of the month: how many are recurring, and a filter to see only them. */
@Composable
internal fun RecurringBar(state: TransactionUiState, onFilterChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val expected = state.expected.size
    val received = state.recurring.size - expected
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
    ) {
        Icon(Icons.Filled.Autorenew, contentDescription = null, tint = CarbureColors.Pink)
        Column(Modifier.weight(1f)) {
            Text(
                pluralStringResource(R.plurals.recurring_count, state.recurring.size, state.recurring.size),
                style = MaterialTheme.typography.titleSmall,
            )
            val parts = listOfNotNull(
                pluralStringResource(R.plurals.recurring_received, received, received),
                if (expected > 0) {
                    val missing = if (state.isPastMonth) R.plurals.recurring_missing else R.plurals.recurring_expected
                    pluralStringResource(missing, expected, expected)
                } else {
                    null
                },
            )
            Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = secondaryText)
        }
        FilterChip(
            selected = state.recurringOnly,
            onClick = { onFilterChange(!state.recurringOnly) },
            label = { Text(stringResource(R.string.recurring_only)) },
            leadingIcon = if (state.recurringOnly) {
                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
            } else {
                null
            },
        )
    }
}

/** Title of the series not seen in the month: still expected, or missing once it is over. */
@Composable
internal fun ExpectedHeader(isPastMonth: Boolean, modifier: Modifier = Modifier) {
    Text(
        stringResource(if (isPastMonth) R.string.recurring_missing_title else R.string.recurring_expected_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 12.dp)
            .semantics { heading() },
    )
}

/** A series not seen in the month, with its usual day and amount. */
@Composable
internal fun ExpectedRow(series: RecurringSeries, categories: CategoryTree, modifier: Modifier = Modifier) {
    val category = categories.category(series.category)
    val color = categories.color(category).forTheme()
    val amount = AmountFormatter.signedCurrency(series.usualAmount)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .glassCard(color)
            .padding(12.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        CategoryIconBadge(
            icon = CategoryIcons.forSymbol(category.displayIcon),
            color = color,
            size = 42.dp,
            iconSize = 22.dp,
            cornerRadius = 10.dp,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                series.label,
                style = CarbureText.rowLabel,
                color = CarbureColors.Gray,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.recurring_day, series.day),
                style = CarbureText.rowDate,
                color = CarbureColors.Gray,
            )
        }
        Text(
            if (series.variable) APPROXIMATELY + amount else amount,
            style = CarbureText.rowAmount,
            color = amountColor(series.usualAmount),
        )
    }
}
