package org.carbure.app.features.trend

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import org.carbure.app.core.data.CarbureRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.shared.WhileUiSubscribed
import javax.inject.Inject

/** What the trend screen shows: the statistics, the progress of the load and the visible series. */
data class TrendUiState(
    val stats: TrendStats = TrendStats(emptyList()),
    val isLoading: Boolean = false,
    val progress: Float = 0f,
    val failed: Boolean = false,
    val visibleSeries: Set<TrendSeries> = TrendSeries.entries.toSet(),
)

/** Income, spending and balance of the last [MONTH_COUNT] months. */
@HiltViewModel
class TrendViewModel @Inject constructor(
    private val repository: CarbureRepository,
) : ViewModel() {

    private val loading = MutableStateFlow(false)
    private val failed = MutableStateFlow(false)
    private val visibleSeries = MutableStateFlow(TrendSeries.entries.toSet())

    val uiState: StateFlow<TrendUiState> = combine(
        repository.monthlyTrends,
        loading,
        repository.trendProgress,
        failed,
        visibleSeries,
    ) { trends, isLoading, progress, hasFailed, series ->
        TrendUiState(TrendStats(trends), isLoading, progress, hasFailed, series)
    }.stateIn(viewModelScope, WhileUiSubscribed, TrendUiState())

    init {
        loadIfNeeded()
    }

    /** One request per month, so the period is not reloaded every time the screen opens. */
    private fun loadIfNeeded() {
        if (repository.monthlyTrends.value.isEmpty()) refresh()
    }

    /** Loads the period again, unless a load is running. */
    fun refresh() {
        if (loading.value) return
        viewModelScope.launch {
            loading.value = true
            failed.value = !repository.loadMonthlyTrends(MONTH_COUNT)
            loading.value = false
        }
    }

    /** Shows or hides a series, keeping at least one visible. */
    fun toggle(series: TrendSeries) {
        visibleSeries.update { current ->
            when {
                series !in current -> current + series
                current.size > 1 -> current - series
                else -> current
            }
        }
    }

    companion object {
        /** Number of months covered by the screen. */
        const val MONTH_COUNT = 24
    }
}
