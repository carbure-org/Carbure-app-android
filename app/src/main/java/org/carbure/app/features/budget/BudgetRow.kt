package org.carbure.app.features.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.components.CategoryIconBadge
import org.carbure.app.shared.components.glassCard
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.LocalDarkTheme
import org.carbure.app.shared.theme.forTheme
import org.carbure.app.shared.theme.secondaryText
import kotlin.math.roundToInt

private object BudgetRowLayout {
    val cardPadding = 14.dp
    val iconSize = 18.dp
    val iconContainer = 36.dp
    val iconRadius = 10.dp
    val progressHeight = 8.dp
    val progressRadius = 4.dp
    val spacing = 12.dp
}

/** Row of a budget: its category, what was spent and its progress bar. */
@Composable
fun BudgetRow(budget: Budget, categories: CategoryTree, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val category = categories.category(budget.id)
    val name = budget.displayedName(category)
    val color = categories.color(category).forTheme()
    val consumed = AmountFormatter.signedWholeCurrency(budget.signedConsumed)
    val amountColor = budget.amountColor(color, LocalDarkTheme.current)
    val sumLabel = stringResource(R.string.budget_sum_of_children)
    val description = if (budget.hasBudget) {
        stringResource(
            R.string.budget_accessibility_with_budget,
            name,
            consumed,
            AmountFormatter.wholeCurrency(budget.budget),
            budget.progress.roundToInt().toString(),
        )
    } else {
        stringResource(R.string.budget_accessibility_without_budget, name, consumed)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassCard(color)
            .clickable(onClick = onClick)
            .padding(BudgetRowLayout.cardPadding)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                if (budget.hasBudget && budget.isSumOfChildren) stateDescription = sumLabel
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BudgetRowLayout.spacing),
    ) {
        CategoryIconBadge(
            icon = CategoryIcons.forSymbol(category.displayIcon),
            color = color,
            size = BudgetRowLayout.iconContainer,
            iconSize = BudgetRowLayout.iconSize,
            cornerRadius = BudgetRowLayout.iconRadius,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = CarbureText.budgetRowName, modifier = Modifier.weight(1f))
                Text(
                    consumed,
                    style = CarbureText.budgetRowAmount,
                    color = amountColor,
                )
            }
            if (budget.hasBudget) {
                ProgressBar(budget, progressColor = budget.progressColor(color), textColor = amountColor)
            }
        }
    }
}

@Composable
private fun ProgressBar(budget: Budget, progressColor: Color, textColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val shape = RoundedCornerShape(BudgetRowLayout.progressRadius)
        Box(
            Modifier
                .fillMaxWidth()
                .height(BudgetRowLayout.progressHeight)
                .clip(shape)
                .background(CarbureColors.Gray.copy(alpha = 0.2f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(budget.progressRatio())
                    .clip(shape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(progressColor.copy(alpha = 0.9f), progressColor.copy(alpha = 0.7f)),
                        ),
                    )
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.4f), Color.Transparent))),
            )
        }
        Row {
            Text(AmountFormatter.percent(budget.progress), style = CarbureText.caption2, color = textColor)
            Spacer(Modifier.weight(1f))
            Text(
                budget.displayedAmount(AmountFormatter::wholeCurrency),
                style = CarbureText.caption2,
                color = secondaryText,
            )
        }
    }
}
