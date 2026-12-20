package org.carbure.app.features.budget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.UserAccess
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.budget.model.BudgetStatus
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.category.model.Category
import org.carbure.app.shared.WhileUiSubscribed
import org.carbure.app.shared.theme.CarbureColors
import java.time.YearMonth
import javax.inject.Inject

/** What the budget screens show: the budgets of the month, the loaded sub-budgets and the categories. */
data class BudgetUiState(
    val budgets: List<Budget> = emptyList(),
    val subBudgets: List<Budget> = emptyList(),
    val categories: CategoryTree = CategoryTree.Empty,
    val month: YearMonth = YearMonth.now(),
    /** Whether the budgets of the previous month can be copied to this one. */
    val canCopyPreviousMonth: Boolean = false,
) {
    val sortedBudgets: List<Budget> get() = Budget.sortForDisplay(budgets)

    /** [budget] or, with [own], [ownBudget]. */
    fun budget(id: Int, own: Boolean): Budget? = if (own) ownBudget(id) else budget(id)

    /** A budget from the month list, else from the loaded sub-budgets. */
    fun budget(id: Int): Budget? = budgets.firstOrNull { it.id == id }
        ?: subBudgets.firstOrNull { it.id == id && !it.own }

    /** The transactions put on the parent category [parentId] itself, nothing spent when there are none. */
    fun ownBudget(parentId: Int): Budget =
        subBudgets.firstOrNull { it.id == parentId && it.own } ?: Budget(parentId, own = true)

    /** Whether the budget's category has sub-categories, whose budgets are then listed. */
    fun hasSubcategories(budgetId: Int): Boolean = budgetId != 0 && categories.hasChildren(budgetId)

    /**
     * The parent category whose sub-budgets the detail of a budget needs: the category itself
     * when it lists them, else the one it belongs to, null for a category without any.
     */
    fun subBudgetParent(budgetId: Int, own: Boolean): Int? {
        if (own || hasSubcategories(budgetId)) return budgetId
        return categories.category(budgetId).parentCategory.takeIf { it != 0 }
    }

    /** Budgets of the sub-categories of [parentId] and its own transactions, in display order. */
    fun sortedSubBudgets(parentId: Int): List<Budget> = Budget.sortForDisplay(
        subBudgets.filter { if (it.own) it.id == parentId else categories.category(it.id).parentCategory == parentId },
    )

    val totalBudget: Double get() = budgets.sumOf { it.budget }
    val totalConsumed: Double get() = budgets.sumOf { it.consummed }
    val exceededCount: Int get() = budgets.count { it.isExceeded }
}

/**
 * Colour of the progress bar of the row and of the ring of the detail: green within the
 * budget, orange for a small overrun, red beyond; [categoryColor] without a budget.
 */
fun Budget.progressColor(categoryColor: Color): Color = when (status) {
    BudgetStatus.WITHIN -> CarbureColors.Green
    BudgetStatus.SLIGHTLY_OVER -> CarbureColors.Orange
    BudgetStatus.OVER -> CarbureColors.Red
    null -> categoryColor
}

/** [progressColor] for the texts: darker shades on a light background, to stay readable (WCAG AA). */
fun Budget.amountColor(categoryColor: Color, darkTheme: Boolean): Color = when {
    darkTheme -> progressColor(categoryColor)
    status == BudgetStatus.WITHIN -> CarbureColors.GreenText
    status == BudgetStatus.SLIGHTLY_OVER -> CarbureColors.OrangeText
    status == BudgetStatus.OVER -> CarbureColors.RedText
    else -> categoryColor
}

/** Consumed share for the progress bars, clamped to 0..1. */
fun Budget.progressRatio(): Float = if (budget > 0) (consummed / budget).coerceIn(0.0, 1.0).toFloat() else 0f

/** Name of the budget: the one of its [category], with a mention for the transactions put on a parent itself. */
@Composable
fun Budget.displayedName(category: Category): String =
    if (own) stringResource(R.string.budget_own_transactions, category.name) else category.name

/** The amount of the budget in [format], marked as the sum of those of the sub-categories when it is one. */
fun Budget.displayedAmount(format: (Double) -> String): String =
    if (isSumOfChildren) "Σ ${format(budget)}" else format(budget)

/** Parses the budget editor field: a strictly positive whole number, else null. */
fun parseBudgetAmount(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it > 0 }

/** Budgets of the selected month, and the setting of a budget. */
@HiltViewModel
class BudgetViewModel @Inject constructor(private val repository: CarbureRepository, userAccess: UserAccess) :
    ViewModel() {

    /** A read-only member cannot set a budget. */
    val readOnly: StateFlow<Boolean> = userAccess.readOnly

    val uiState: StateFlow<BudgetUiState> = combine(
        repository.budgets,
        repository.subBudgets,
        repository.categories.map(::CategoryTree),
        repository.selectedMonth,
        repository.canCopyBudgets,
    ) { budgets, subBudgets, tree, month, canCopy ->
        BudgetUiState(budgets, subBudgets, tree, month, canCopy)
    }.stateIn(
        viewModelScope,
        WhileUiSubscribed,
        BudgetUiState(
            repository.budgets.value,
            repository.subBudgets.value,
            CategoryTree(repository.categories.value),
            repository.selectedMonth.value,
            repository.canCopyBudgets.value,
        ),
    )

    /** Whether the server has the note of the budgets, which the editor then offers. */
    val hasNotes: StateFlow<Boolean> = repository.server.map { it?.hasBudgetNotes == true }
        .stateIn(viewModelScope, WhileUiSubscribed, repository.server.value?.hasBudgetNotes == true)

    private var subBudgetJob: Job? = null

    /** Loads the budgets of the sub-categories of [parentId] for the selected month, replacing the previous load. */
    fun loadSubBudgets(parentId: Int) {
        subBudgetJob?.cancel()
        subBudgetJob = viewModelScope.launch { repository.loadSubBudgets(repository.selectedMonth.value, parentId) }
    }

    /** Copies the budgets of the previous month to the selected one, over those already set with [overwrite]. */
    fun copyPreviousMonth(overwrite: Boolean) {
        viewModelScope.launch { repository.copyBudgets(repository.selectedMonth.value, overwrite) }
    }

    /**
     * Sets the budget of [categoryId] to [amount] for the selected month, 0 for none of its
     * own; a null [note] keeps the current one.
     */
    fun setBudget(categoryId: Int, amount: Double, note: String? = null) {
        viewModelScope.launch {
            repository.createBudget(categoryId, amount, repository.selectedMonth.value, note)
        }
    }
}
