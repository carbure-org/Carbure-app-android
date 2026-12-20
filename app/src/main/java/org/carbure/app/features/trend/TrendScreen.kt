package org.carbure.app.features.trend

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.components.EmptyState
import org.carbure.app.shared.components.FailureState
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.components.glassPanel
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.monthName
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText
import kotlin.math.abs

private object TrendLayout {
    val sectionSpacing = 20.dp
    val chartHeight = 280.dp
    val readoutRowSpacing = 6.dp
    val legendSpacing = 10.dp
    val legendDotSize = 10.dp
    val legendItemSpacing = 6.dp
    const val LEGEND_INACTIVE_OPACITY = 0.35f
    val summarySpacing = 12.dp
    val cardSpacing = 4.dp
    val cardPadding = 12.dp
    val cardRadius = 12.dp
    const val CARD_BASE_OPACITY = 0.2f
    const val CARD_TRAILING_OPACITY = 0.12f
    val statePadding = 40.dp
    val progressBarWidth = 220.dp
}

/** Evolution over the last months: the chart, the month under the finger and the summary figures. */
@Composable
fun TrendScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: TrendViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var scrubX by remember { mutableStateOf<Double?>(null) }
    val stats = state.stats
    val focused = scrubX?.let(stats::nearest) ?: stats.latest

    ScreenScaffold(
        title = stringResource(R.string.trend),
        onBack = onBack,
        modifier = modifier,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState(), enabled = scrubX == null)
                .readableWidth()
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(TrendLayout.sectionSpacing),
        ) {
            when {
                state.isLoading && !stats.hasData -> LoadingView(state.progress)

                state.failed && !stats.hasData -> FailureState(
                    icon = Icons.Filled.Warning,
                    message = stringResource(R.string.history_load_failed),
                    retryLabel = stringResource(R.string.retry),
                    onRetry = viewModel::refresh,
                )

                stats.hasData -> {
                    ChartSection(state, focused, onScrub = { scrubX = it }, onToggle = viewModel::toggle)
                    DriftView(stats.spendingDrift)
                    SummarySection(stats)
                }

                else -> EmptyState(
                    icon = Icons.AutoMirrored.Filled.ShowChart,
                    message = stringResource(R.string.no_data),
                )
            }
        }
    }
}

@Composable
private fun ChartSection(
    state: TrendUiState,
    focused: MonthlyTrend?,
    onScrub: (Double?) -> Unit,
    onToggle: (TrendSeries) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TrendLayout.legendSpacing)) {
        Text(
            stringResource(R.string.last_months_format, TrendViewModel.MONTH_COUNT),
            style = CarbureText.detail,
            color = secondaryText,
        )
        focused?.let { Readout(it) }
        TrendChart(
            stats = state.stats,
            visibleSeries = state.visibleSeries,
            focusedTrend = focused,
            onScrub = onScrub,
            contentDescription = stringResource(R.string.trend),
            modifier = Modifier.fillMaxWidth().height(TrendLayout.chartHeight),
        )
        Legend(state.visibleSeries, onToggle)
    }
}

@Composable
private fun Readout(trend: MonthlyTrend) {
    val isPositive = trend.balance >= 0
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(TrendLayout.readoutRowSpacing),
    ) {
        Text(
            AmountFormatter.signedCurrency(trend.balance),
            style = CarbureText.insightAmount,
            color = if (isPositive) TrendSeries.GainColor else TrendSeries.LossColor,
        )
        Text(
            stringResource(if (isPositive) R.string.set_aside else R.string.overspent),
            style = CarbureText.detail,
            color = secondaryText,
        )
        Spacer(Modifier.weight(1f))
        Text(trend.month.monthName(), style = CarbureText.detail, color = secondaryText)
    }
}

@Composable
private fun Legend(visible: Set<TrendSeries>, onToggle: (TrendSeries) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(TrendLayout.legendSpacing)) {
        TrendSeries.entries.forEach { series ->
            val isVisible = series in visible
            Row(
                modifier = Modifier
                    .alpha(if (isVisible) 1f else TrendLayout.LEGEND_INACTIVE_OPACITY)
                    .semantics { selected = isVisible }
                    .clickable(role = Role.Checkbox) { onToggle(series) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TrendLayout.legendItemSpacing),
            ) {
                LegendSwatch(series)
                Text(stringResource(series.title), style = CarbureText.detail)
            }
        }
    }
}

@Composable
private fun LegendSwatch(series: TrendSeries) {
    val brush = if (series == TrendSeries.Balance) {
        Brush.verticalGradient(
            0f to TrendSeries.GainColor,
            0.5f to TrendSeries.GainColor,
            0.5f to TrendSeries.LossColor,
            1f to TrendSeries.LossColor,
        )
    } else {
        Brush.linearGradient(listOf(series.color, series.color))
    }
    Box(Modifier.size(TrendLayout.legendDotSize).background(brush, CircleShape))
}

@Composable
private fun DriftView(drift: Double?) {
    drift ?: return
    val amount = AmountFormatter.wholeCurrency(abs(drift))
    val (message, icon) = when {
        drift > 0 -> stringResource(R.string.spending_up_format, amount) to Icons.AutoMirrored.Filled.TrendingUp
        drift < 0 -> stringResource(R.string.spending_down_format, amount) to Icons.AutoMirrored.Filled.TrendingDown
        else -> stringResource(R.string.spending_stable) to Icons.AutoMirrored.Filled.TrendingFlat
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = if (drift > 0) CarbureColors.Red else CarbureColors.Green)
        Text(message, style = CarbureText.label)
    }
}

@Composable
private fun SummarySection(stats: TrendStats, modifier: Modifier = Modifier) {
    val items = summaryItems(stats)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TrendLayout.summarySpacing)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(TrendLayout.summarySpacing)) {
                row.forEach { item ->
                    SummaryCard(item.title, item.value, item.color, Modifier.weight(1f), item.detail)
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A card of the summary: what it measures, its value, and an optional detail under it. */
private class SummaryItem(val title: String, val value: String, val color: Color, val detail: String? = null)

/** The averages, the cumulated balance, the months over budget, then the highest and lowest months. */
@Composable
private fun summaryItems(stats: TrendStats): List<SummaryItem> = buildList {
    val spending = TrendSeries.Debit.color
    val income = TrendSeries.Credit.color
    add(
        SummaryItem(
            stringResource(R.string.average_spending),
            AmountFormatter.wholeCurrency(stats.averageSpending),
            spending,
        ),
    )
    add(
        SummaryItem(
            stringResource(R.string.average_income),
            AmountFormatter.wholeCurrency(stats.averageIncome),
            income,
        ),
    )
    add(
        SummaryItem(
            stringResource(R.string.cumulated_balance),
            AmountFormatter.wholeCurrency(stats.totalBalance),
            if (stats.totalBalance >= 0) income else spending,
        ),
    )
    add(
        SummaryItem(
            stringResource(R.string.months_over_budget),
            stringResource(R.string.count_of_total, stats.overBudgetCount, stats.populated.size),
            CarbureColors.Blue,
        ),
    )
    stats.highestSpendingMonth?.let { highest ->
        val debit = AmountFormatter.wholeCurrency(highest.debit)
        add(SummaryItem(stringResource(R.string.highest_month), highest.month.monthName(), spending, debit))
    }
    stats.lowestSpendingMonth?.let { lowest ->
        val debit = AmountFormatter.wholeCurrency(lowest.debit)
        add(SummaryItem(stringResource(R.string.lowest_month), lowest.month.monthName(), income, debit))
    }
}

@Composable
private fun SummaryCard(
    title: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Column(
        modifier = modifier
            .glassPanel(tint, TrendLayout.cardRadius, TrendLayout.CARD_BASE_OPACITY, TrendLayout.CARD_TRAILING_OPACITY)
            .padding(TrendLayout.cardPadding)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(TrendLayout.cardSpacing),
    ) {
        Text(
            title,
            style = CarbureText.insightName,
            color = secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(value, style = CarbureText.insightAmount, maxLines = 1, overflow = TextOverflow.Ellipsis)
        detail?.let { Text(it, style = CarbureText.detail, color = tint) }
    }
}

@Composable
private fun LoadingView(progress: Float) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = TrendLayout.statePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.width(TrendLayout.progressBarWidth))
        Text(stringResource(R.string.history_loading), style = CarbureText.label, color = secondaryText)
    }
}
