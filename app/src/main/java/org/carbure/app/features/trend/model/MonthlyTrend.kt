package io.carbure.app.features.trend.model

import io.carbure.app.features.insight.model.Insight
import io.carbure.app.features.insight.model.amountOfAggregate
import java.time.YearMonth

/**
 * Aggregated figures for a single month, built from the `budget/insights` aggregate rows:
 * the API is month-scoped, so one value of this type corresponds to exactly one request.
 */
data class MonthlyTrend(
    val month: YearMonth,
    val credit: Double,
    val plannedBudget: Double,
    val debit: Double,
) {
    /** What was left at the end of the month. */
    val balance: Double get() = credit - debit

    /** Share of the planned budget that was consumed, `null` when nothing was planned. */
    val budgetUsage: Double? get() = if (plannedBudget > 0) debit / plannedBudget else null

    val isOverBudget: Boolean get() = plannedBudget > 0 && debit > plannedBudget

    /** Whether the month carries no figures at all, e.g. before the account existed. */
    val isEmpty: Boolean get() = credit == 0.0 && plannedBudget == 0.0 && debit == 0.0

    companion object {
        fun fromInsights(month: YearMonth, insights: List<Insight>) = MonthlyTrend(
            month = month,
            credit = insights.amountOfAggregate(Insight.AggregateName.CREDIT),
            plannedBudget = insights.amountOfAggregate(Insight.AggregateName.PLANNED_BUDGET),
            debit = insights.amountOfAggregate(Insight.AggregateName.DEBIT),
        )
    }
}
