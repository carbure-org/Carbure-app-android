package org.carbure.app.features.trend

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import org.carbure.app.R
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.shared.theme.CarbureColors
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * What the trend chart plots: income and spending are two mirrored areas facing each
 * other across the axis; the balance runs between them, blue when kept, orange when overspent.
 */
enum class TrendSeries(@StringRes val title: Int, val color: Color) {
    Credit(R.string.income, CarbureColors.Green),
    Debit(R.string.spending, CarbureColors.Red),
    Balance(R.string.balance, CarbureColors.Blue),
    ;

    /** Raw figure for a month. Income and spending are positive; the balance is signed. */
    fun value(trend: MonthlyTrend): Double = when (this) {
        Credit -> trend.credit
        Debit -> trend.debit
        Balance -> trend.balance
    }

    /** Figure as plotted: spending is mirrored below the axis. */
    fun plottedValue(trend: MonthlyTrend): Double = when (this) {
        Credit -> trend.credit
        Debit -> -trend.debit
        Balance -> trend.balance
    }

    companion object {
        val GainColor = CarbureColors.Blue
        val LossColor = CarbureColors.Orange
    }
}

/** Position of a month on the chart's x axis: months since year 0, so gaps stay gaps. */
fun YearMonth.axisPosition(): Double = (year * MONTHS_PER_YEAR + monthValue - 1).toDouble()

private const val MONTHS_PER_YEAR = 12

/**
 * One sample of the balance curve. An extra sample sits wherever the curve crosses zero,
 * so the gain and loss fills meet exactly on the axis.
 */
data class BalancePoint(val x: Double, val value: Double)

/** Summary figures and chart geometry derived from the loaded months. */
data class TrendStats(val trends: List<MonthlyTrend>) {

    /** Months that actually carry figures, e.g. excluding months before the first import. */
    val populated: List<MonthlyTrend> = trends.filterNot { it.isEmpty }

    val hasData: Boolean get() = populated.isNotEmpty()

    val latest: MonthlyTrend? get() = populated.lastOrNull()

    val averageSpending: Double get() = average { it.debit }

    val averageIncome: Double get() = average { it.credit }

    val totalBalance: Double get() = populated.sumOf { it.balance }

    val overBudgetCount: Int get() = populated.count { it.isOverBudget }

    val highestSpendingMonth: MonthlyTrend? get() = populated.maxByOrNull { it.debit }

    val lowestSpendingMonth: MonthlyTrend? get() = populated.minByOrNull { it.debit }

    /**
     * Average spending of the recent half of the period minus that of the older half,
     * i.e. whether spending is drifting up or down. Null when too short to tell.
     */
    val spendingDrift: Double?
        get() {
            if (populated.size < MIN_MONTHS_FOR_DRIFT) return null
            val midpoint = populated.size / 2
            val older = populated.take(midpoint)
            val recent = populated.drop(midpoint)
            return recent.sumOf { it.debit } / recent.size - older.sumOf { it.debit } / older.size
        }

    val balancePoints: List<BalancePoint> get() = balancePoints(populated)

    /** The populated month closest to the axis position [x], e.g. under the finger. */
    fun nearest(x: Double): MonthlyTrend? = populated.minByOrNull { abs(it.month.axisPosition() - x) }

    /**
     * Value range covered by the plotted series, padded, and always including zero so
     * everything reads against the axis.
     */
    fun valueRange(series: Set<TrendSeries>): ClosedFloatingPointRange<Double> {
        val values = populated.flatMap { trend -> series.map { it.plottedValue(trend) } }
        if (values.isEmpty()) return -1.0..1.0
        val lowest = min(values.min(), 0.0)
        val highest = max(values.max(), 0.0)
        val padding = max((highest - lowest) * RANGE_PADDING, 1.0)
        return (lowest - padding)..(highest + padding)
    }

    private fun average(selector: (MonthlyTrend) -> Double): Double =
        if (populated.isEmpty()) 0.0 else populated.sumOf(selector) / populated.size

    companion object {
        private const val MIN_MONTHS_FOR_DRIFT = 4
        private const val RANGE_PADDING = 0.1

        /** Balance samples with a zero sample interpolated wherever consecutive months change sign. */
        fun balancePoints(trends: List<MonthlyTrend>): List<BalancePoint> {
            val points = mutableListOf<BalancePoint>()
            trends.forEachIndexed { index, trend ->
                if (index > 0) {
                    val previous = trends[index - 1]
                    val crossesAxis = (previous.balance < 0) != (trend.balance < 0)
                    if (crossesAxis && previous.balance != 0.0 && trend.balance != 0.0) {
                        val ratio = -previous.balance / (trend.balance - previous.balance)
                        val start = previous.month.axisPosition()
                        val end = trend.month.axisPosition()
                        points += BalancePoint(start + (end - start) * ratio, 0.0)
                    }
                }
                points += BalancePoint(trend.month.axisPosition(), trend.balance)
            }
            return points
        }
    }
}

/** Rounding error, as a fraction of the step, below which a tick is taken as on the bound or zero. */
private const val TICK_TOLERANCE = 1e-9

/** Round axis values covering [low, high], about [target] of them, always including zero. */
internal fun niceTicks(low: Double, high: Double, target: Int): List<Double> {
    val span = high - low
    if (span <= 0 || target <= 0) return listOf(0.0)
    val rough = span / target
    val magnitude = 10.0.pow(floor(log10(rough)))
    val step = listOf(1.0, 2.0, 5.0, 10.0).map { it * magnitude }.first { it >= rough }
    val first = ceil(low / step) * step
    val ticks = generateSequence(first) { it + step }.takeWhile { it <= high + step * TICK_TOLERANCE }.toList()
    return ticks.map { if (abs(it) < step * TICK_TOLERANCE) 0.0 else it }
}
