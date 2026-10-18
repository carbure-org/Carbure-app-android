package org.carbure.app.features.trend.model

import kotlinx.serialization.Serializable
import java.time.YearMonth
import java.time.format.DateTimeParseException

/** Aggregated figures for a single month, used by the trend screen and the insights chart. */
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
        /** A month's figures from a row of `GET budget/trends`; null when its month is unreadable. */
        fun fromRow(row: TrendRow): MonthlyTrend? {
            val month = try {
                YearMonth.parse(row.month)
            } catch (_: DateTimeParseException) {
                return null
            }
            return MonthlyTrend(month, credit = row.credit, plannedBudget = row.planned, debit = row.debit)
        }
    }
}

/** A row of `GET budget/trends`: the totals of one month (`YYYY-MM`), spending as a positive [debit]. */
@Serializable
data class TrendRow(
    val month: String,
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val offBudget: Double = 0.0,
    val planned: Double = 0.0,
    val savings: Double = 0.0,
)
