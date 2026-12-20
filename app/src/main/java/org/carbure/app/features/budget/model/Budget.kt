package org.carbure.app.features.budget.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The budget of a category for a month. [id] is the category id, [progress] is on a
 * 0...100 scale. `consummed` keeps the API's spelling and is never negative; [net] is the
 * signed sum of the transactions, which servers older than 1.14.0 do not send.
 */
@Serializable
data class Budget(
    val id: Int,
    val name: String = "",
    val budget: Double = 0.0,
    val consummed: Double = 0.0,
    val progress: Double = 0.0,
    val net: Double? = null,
    val type: String = "DEBIT",
    /** `own` for an amount of its own, `children` for the sum of the budgets of its sub-categories. */
    @SerialName("budget_mode") val mode: String = "own",
    /** Number of sub-categories. */
    val children: Int = 0,
    /** Sum of the budgets of the sub-categories. */
    @SerialName("children_budget") val childrenBudget: Double = 0.0,
    /** Reminder of what the budget covers, null without one (and before Carbure 1.13). */
    val note: String? = null,
    /**
     * The transactions put on a parent category itself rather than on one of its
     * sub-categories: no budget, and [id] is the one of the parent.
     */
    val own: Boolean = false,
) {
    val remaining: Double get() = budget - consummed

    /** Only a defined budget can be exceeded: without one, what is spent is no overspending. */
    val isExceeded: Boolean get() = budget > 0 && consummed > budget

    /** Whether the budget holds, null without a budget: there is nothing to judge. */
    val status: BudgetStatus? get() = when {
        budget <= 0 -> null
        !isExceeded -> BudgetStatus.WITHIN
        consummed * PERCENT <= budget * TOLERATED_PROGRESS -> BudgetStatus.SLIGHTLY_OVER
        else -> BudgetStatus.OVER
    }

    /**
     * What was spent, with its sign: negative for an expense, positive for an income or when
     * the refunds of the month exceed the expenses. Without [net], the direction is the one
     * of the type of the category.
     */
    val signedConsumed: Double get() = net ?: if (type == INCOME_TYPE) consummed else -consummed

    val hasBudget: Boolean get() = budget != 0.0

    /** Whether [budget] is the sum of the budgets of the sub-categories, not an amount of its own. */
    val isSumOfChildren: Boolean get() = mode == CHILDREN_MODE

    companion object {
        private const val PERCENT = 100

        /** Consumption (in % of the budget) up to which an overrun is small. */
        private const val TOLERATED_PROGRESS = 105

        /** Mode of a budget that is the sum of those of its sub-categories. */
        private const val CHILDREN_MODE = "children"

        /** Type of the income categories in the API. */
        private const val INCOME_TYPE = "CREDIT"

        /** Budgets with an allocated amount first, largest first; unbudgeted ones last. */
        fun sortForDisplay(budgets: List<Budget>): List<Budget> = budgets.sortedWith(
            compareBy<Budget> { it.budget == 0.0 }.thenByDescending { it.budget },
        )
    }
}

/** Whether a defined budget holds. */
enum class BudgetStatus {
    /** Up to 100 % of the budget. */
    WITHIN,

    /** Over by 5 % of the budget at most. */
    SLIGHTLY_OVER,

    /** Over by more than 5 % of the budget. */
    OVER,
}
