package org.carbure.app.features.budget

import org.carbure.app.features.budget.model.Budget
import kotlin.math.roundToInt

/** What the editor of [budget] holds, and what it saves. */
data class BudgetDraft(
    val budget: Budget,
    /** No amount of its own: the sum of the sub-categories for a parent category, no budget for another one. */
    val withoutAmount: Boolean,
    val amountText: String,
    val note: String,
) {
    /** The editor opens on what the budget is now; a budget without an amount of its own has none to show. */
    constructor(budget: Budget) : this(budget, budget.isSumOfChildren, initialAmount(budget), budget.note.orEmpty())

    /**
     * The amount to save, 0 for none of its own, null while the text is no valid amount. An
     * amount left as it is keeps its cents, which the editor does not show.
     */
    val amount: Double? get() = when {
        withoutAmount -> 0.0
        amountText.isEmpty() -> null
        amountText == initialAmount(budget) -> budget.budget
        else -> parseBudgetAmount(amountText)?.toDouble()
    }

    /** Whether the text typed is refused, which an empty field is not yet. */
    val isAmountInvalid: Boolean get() = amountText.isNotEmpty() && amount == null

    /** The note to save, empty to remove it, null when it did not change. */
    val changedNote: String? get() = note.trim().takeIf { it != budget.note.orEmpty() }

    companion object {
        /** Longest note the server accepts. */
        const val NOTE_LENGTH = 200

        private fun initialAmount(budget: Budget): String =
            if (budget.isSumOfChildren || !budget.hasBudget) "" else budget.budget.roundToInt().toString()
    }
}
