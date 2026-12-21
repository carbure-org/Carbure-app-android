package org.carbure.app.features.insight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.components.EmptyState
import org.carbure.app.shared.components.glassPanel
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.forTheme
import org.carbure.app.shared.theme.namedColor
import org.carbure.app.shared.theme.secondaryText

private object InsightLayout {
    val iconSize = 16.dp
    val iconSpacing = 6.dp
    const val SQUARES_PER_ROW = 10
    val squareSpacing = 4.dp
    val squareRadius = 6.dp
    val sectionSpacing = 16.dp
    val boxSpacing = 8.dp
    val boxPadding = 12.dp
    val boxRadius = 10.dp
    const val SQUARE_BASE_OPACITY = 0.7f
    const val SQUARE_TRAILING_OPACITY = 0.5f
    const val BOX_BASE_OPACITY = 0.25f
    const val BOX_TRAILING_OPACITY = 0.15f
}

/** Insights of the month: the indicators set on the server and the chart of the income. */
@Composable
fun InsightScreen(
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
    viewModel: InsightViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .readableWidth()
            .padding(16.dp)
            .padding(bottom = contentBottomPadding + bottomInset),
        verticalArrangement = Arrangement.spacedBy(InsightLayout.sectionSpacing),
    ) {
        if (state.hasInsights) {
            InsightBoxes(state.insights)
            CreditVisualization(state)
        } else {
            EmptyState(
                icon = Icons.Filled.PieChart,
                message = stringResource(R.string.no_data),
                iconSize = 60.dp,
                topPadding = 100.dp,
            )
        }
    }
}

@Composable
private fun InsightBoxes(insights: List<Insight>) {
    Column(verticalArrangement = Arrangement.spacedBy(InsightLayout.boxSpacing)) {
        insights.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(InsightLayout.boxSpacing)) {
                row.forEach { InsightBox(it, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun InsightBox(insight: Insight, modifier: Modifier = Modifier) {
    val color = namedColor(insight.color).forTheme()
    Column(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(InsightLayout.boxRadius), spotColor = color)
            .glassPanel(
                color,
                InsightLayout.boxRadius,
                InsightLayout.BOX_BASE_OPACITY,
                InsightLayout.BOX_TRAILING_OPACITY,
            )
            .padding(InsightLayout.boxPadding)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(InsightLayout.iconSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            insight.icon?.takeIf { it.isNotBlank() }?.let {
                Icon(
                    CategoryIcons.forSymbol(it),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(InsightLayout.iconSize),
                )
            }
            Text(
                insight.name,
                style = CarbureText.insightName.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(AmountFormatter.wholeCurrency(insight.amount), style = CarbureText.insightAmount)
    }
}

@Composable
private fun CreditVisualization(state: InsightUiState) {
    val chart = state.chart
    val chartLabel = stringResource(R.string.credit_chart)
    val chartValue = stringResource(
        R.string.credit_chart_value,
        AmountFormatter.wholeCurrency(state.totalDebit),
        AmountFormatter.wholeCurrency(state.totalPlannedBudget),
        AmountFormatter.wholeCurrency(state.totalCredit),
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = chartLabel
                stateDescription = chartValue
            },
            verticalArrangement = Arrangement.spacedBy(InsightLayout.squareSpacing),
        ) {
            List(chart.creditSquares) { it }.chunked(InsightLayout.SQUARES_PER_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(InsightLayout.squareSpacing)) {
                    row.forEach { index -> Square(colorFor(chart.kindAt(index)), Modifier.weight(1f)) }
                    repeat(InsightLayout.SQUARES_PER_ROW - row.size) { Spacer(Modifier.weight(1f).height(0.dp)) }
                }
            }
        }
        Text(
            stringResource(R.string.square_legend, AmountFormatter.wholeCurrency(chart.amountPerSquare)),
            style = CarbureText.detail,
            color = secondaryText,
        )
    }
}

private fun colorFor(kind: CreditChart.Kind): Color = when (kind) {
    CreditChart.Kind.Debit -> CarbureColors.Red
    CreditChart.Kind.Planned -> CarbureColors.Blue
    CreditChart.Kind.Credit -> CarbureColors.Green
}

@Composable
private fun Square(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .aspectRatio(1f)
            .shadow(2.dp, RoundedCornerShape(InsightLayout.squareRadius), spotColor = color)
            .glassPanel(
                color,
                InsightLayout.squareRadius,
                InsightLayout.SQUARE_BASE_OPACITY,
                InsightLayout.SQUARE_TRAILING_OPACITY,
            ),
    )
}
