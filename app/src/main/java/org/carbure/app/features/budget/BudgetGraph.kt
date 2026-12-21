package org.carbure.app.features.budget

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.category.model.Category
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.LocalDarkTheme
import org.carbure.app.shared.theme.forTheme
import org.carbure.app.shared.theme.secondaryText

private object GraphLayout {
    val ringWidth = 30.dp
    val shineWidth = 4.dp
    val padding = 20.dp
    val iconSize = 40.dp
    val textPadding = 10.dp
    const val RING_BACKGROUND_OPACITY = 0.5f
    const val SHINE_OPACITY = 0.4f
    const val START_ANGLE = -90f
    const val FULL_SWEEP = 360f
    const val WIDTH_FRACTION = 0.75f
}

/** Donut showing how much of a budget is consumed, with the category in its centre. */
@Composable
fun BudgetGraph(budget: Budget, categories: CategoryTree, modifier: Modifier = Modifier) {
    val category = categories.category(budget.id)
    val categoryColor = categories.color(category).forTheme()
    // Without a budget, nothing to judge: the colour of the category (#612)
    val progressColor = budget.progressColor(categoryColor)
    val amountColor = budget.amountColor(categoryColor, LocalDarkTheme.current)
    val ratio by animateFloatAsState((budget.progress / 100).coerceIn(0.0, 1.0).toFloat(), label = "budgetRing")

    Column(
        modifier = modifier.fillMaxWidth().padding(GraphLayout.padding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(GraphLayout.WIDTH_FRACTION).aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            BudgetRing(ratio, trackColor = categoryColor, progressColor = progressColor)
            RingLabel(budget, category, categoryColor, amountColor)
        }
        BudgetAmounts(budget, categoryColor, amountColor)
        budget.note?.let { BudgetNote(it) }
    }
}

/** The ring of the budget used, [ratio] of its turn, over a track of the colour of the category. */
@Composable
private fun BudgetRing(ratio: Float, trackColor: Color, progressColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize().padding(GraphLayout.ringWidth / 2)) {
        val ring = GraphLayout.ringWidth.toPx()
        drawCircle(trackColor.copy(alpha = GraphLayout.RING_BACKGROUND_OPACITY), style = Stroke(ring))
        val sweep = GraphLayout.FULL_SWEEP * ratio
        drawArc(
            progressColor,
            GraphLayout.START_ANGLE,
            sweep,
            useCenter = false,
            style = Stroke(ring, cap = StrokeCap.Round),
        )
        drawArc(
            Color.White.copy(alpha = GraphLayout.SHINE_OPACITY),
            GraphLayout.START_ANGLE,
            sweep,
            useCenter = false,
            style = Stroke(GraphLayout.shineWidth.toPx(), cap = StrokeCap.Round),
        )
    }
}

/** Inside the ring: the category, and the share of the budget used (or the amount spent without a budget). */
@Composable
private fun RingLabel(
    budget: Budget,
    category: Category,
    categoryColor: Color,
    amountColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = GraphLayout.ringWidth + GraphLayout.textPadding),
    ) {
        Icon(
            CategoryIcons.forSymbol(category.displayIcon),
            contentDescription = null,
            tint = categoryColor,
            modifier = Modifier.padding(8.dp).size(GraphLayout.iconSize),
        )
        Text(
            budget.displayedName(category),
            style = CarbureText.categoryName,
            color = categoryColor,
            textAlign = TextAlign.Center,
        )
        if (budget.budget > 0) {
            Text(
                AmountFormatter.percent(budget.progress),
                style = CarbureText.progressBold,
                color = amountColor,
            )
        } else {
            Text(
                AmountFormatter.signedCurrency(budget.signedConsumed),
                style = CarbureText.progressBold,
                color = categoryColor,
            )
        }
    }
}

/** Under the ring: the amount spent and, when there is one, the budget. */
@Composable
private fun BudgetAmounts(budget: Budget, categoryColor: Color, amountColor: Color, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = GraphLayout.textPadding, vertical = 8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.consumed), style = CarbureText.amountRegular, color = secondaryText)
            Text(
                AmountFormatter.signedCurrency(budget.signedConsumed),
                style = CarbureText.amountBold,
                color = amountColor,
            )
        }
        Spacer(Modifier.weight(1f))
        if (budget.budget > 0) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.budget), style = CarbureText.amountRegular, color = secondaryText)
                PlannedAmount(budget, categoryColor)
            }
        }
    }
}

/** The amount of the budget; TalkBack says in words that it is the sum of the sub-categories. */
@Composable
private fun PlannedAmount(budget: Budget, color: Color, modifier: Modifier = Modifier) {
    val sumLabel = stringResource(R.string.budget_sum_of_children)
    Text(
        budget.displayedAmount(AmountFormatter::currency),
        style = CarbureText.amountBold,
        color = color,
        modifier = modifier.semantics {
            if (budget.isSumOfChildren) {
                contentDescription = AmountFormatter.currency(budget.budget)
                stateDescription = sumLabel
            }
        },
    )
}

/** The reminder of what the budget covers. */
@Composable
private fun BudgetNote(note: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = GraphLayout.textPadding).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.budget_note), style = CarbureText.amountRegular, color = secondaryText)
        Text(note, style = CarbureText.label)
    }
}
