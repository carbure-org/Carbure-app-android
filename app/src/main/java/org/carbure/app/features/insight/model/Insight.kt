package io.carbure.app.features.insight.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

/** A row of `GET budget/insights`: either a category total or one of the aggregate rows. */
@Serializable
data class Insight(
    val id: Int,
    val name: String = "",
    val amount: Double = 0.0,
    val color: String = "gray",
) {
    val isPositive: Boolean get() = amount > 0

    val isNegative: Boolean get() = amount < 0

    val absoluteAmount: Double get() = abs(amount)

    /** Names of the aggregate rows the API returns alongside the per-category rows. */
    object AggregateName {
        const val CREDIT = "CREDIT"
        const val PLANNED_BUDGET = "BUDGET-PLANIFIE"
        const val DEBIT = "DEBIT"
    }
}

/** Absolute amount of the aggregate row with the given name, or zero when absent. */
fun List<Insight>.amountOfAggregate(name: String): Double =
    firstOrNull { it.name == name }?.absoluteAmount ?: 0.0
