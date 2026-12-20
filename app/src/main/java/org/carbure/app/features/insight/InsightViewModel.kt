package org.carbure.app.features.insight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.shared.WhileUiSubscribed
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** What the insights screen shows: the indicators and the totals of the month. */
data class InsightUiState(
    val insights: List<Insight> = emptyList(),
    /** Totals of the month (`budget/trends`), which the chart shows. */
    val monthSummary: MonthlyTrend? = null,
) {
    val totalCredit: Double get() = monthSummary?.credit ?: 0.0
    val totalPlannedBudget: Double get() = monthSummary?.plannedBudget ?: 0.0
    val totalDebit: Double get() = monthSummary?.debit ?: 0.0
    val hasInsights: Boolean get() = insights.isNotEmpty()

    /** Square chart of the month's income, coloured by what was planned and spent. */
    val chart: CreditChart get() = CreditChart.build(totalCredit, totalPlannedBudget, totalDebit)
}

/**
 * Every square stands for part of the income: the first ones are red for what was spent,
 * the next blue for what was planned but not spent, the rest green.
 */
data class CreditChart(
    val amountPerSquare: Double,
    val creditSquares: Int,
    val plannedSquares: Int,
    val debitSquares: Int,
) {
    /** What a square stands for. */
    enum class Kind { Debit, Planned, Credit }

    /** What the square at [index] stands for: spending first, then the planned budget, then the rest of the income. */
    fun kindAt(index: Int): Kind = when {
        index < debitSquares -> Kind.Debit
        index < plannedSquares -> Kind.Planned
        else -> Kind.Credit
    }

    companion object {
        /** Amount represented by one square before any scaling. */
        const val BASE_AMOUNT_PER_SQUARE = 100.0

        /** Above this many squares the scale is raised, so the grid stays bounded. */
        const val MAX_SQUARES = 300.0

        const val SCALE_STEP = 10.0

        fun build(credit: Double, planned: Double, debit: Double): CreditChart {
            var scale = BASE_AMOUNT_PER_SQUARE
            while (credit / scale > MAX_SQUARES) scale *= SCALE_STEP
            fun squares(amount: Double) = ceil(amount / scale).toInt()
            return CreditChart(
                amountPerSquare = scale,
                creditSquares = max(1, squares(credit)),
                plannedSquares = squares(min(planned, credit)),
                debitSquares = squares(min(debit, credit)),
            )
        }
    }
}

/** Insights of the selected month, loaded with the month by [CarbureRepository]. */
@HiltViewModel
class InsightViewModel @Inject constructor(repository: CarbureRepository) : ViewModel() {

    val uiState: StateFlow<InsightUiState> = combine(repository.insights, repository.monthSummary, ::InsightUiState)
        .stateIn(
            viewModelScope,
            WhileUiSubscribed,
            InsightUiState(repository.insights.value, repository.monthSummary.value),
        )
}
