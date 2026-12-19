package org.carbure.app.features.budget.model

import kotlinx.serialization.Serializable

/**
 * The budget of a category for a month. [id] is the category id, [progress] is on a
 * 0...100 scale. `consummed` keeps the API's spelling.
 */
@Serializable
data class Budget(
    val id: Int,
    val name: String = "",
    val budget: Double = 0.0,
    val consummed: Double = 0.0,
    val progress: Double = 0.0,
) {
    val remaining: Double get() = budget - consummed

    /** Only a defined budget can be exceeded: without one, what is spent is no overspending. */
    val isExceeded: Boolean get() = budget > 0 && consummed > budget

    /** Whether a defined budget is near its limit without being exceeded yet, as on iOS. */
    val isWarning: Boolean get() = budget > 0 && progress > WARNING_PROGRESS && !isExceeded

    val hasBudget: Boolean get() = budget != 0.0

    companion object {
        /** Consumption (in %) beyond which a budget is near its limit. */
        const val WARNING_PROGRESS = 80.0

        /** Budgets with an allocated amount first, largest first; unbudgeted ones last. */
        fun sortForDisplay(budgets: List<Budget>): List<Budget> =
            budgets.sortedWith(
                compareBy<Budget> { it.budget == 0.0 }.thenByDescending { it.budget }
            )
    }
}
