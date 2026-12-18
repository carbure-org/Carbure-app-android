package org.carbure.app.features.splash

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import org.carbure.app.R
import org.carbure.app.core.data.CarbureRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

/** Progress of the initial load: the share done, the step running, and how it ended. */
data class SplashUiState(
    val progress: Float = 0f,
    @StringRes val message: Int? = null,
    val loadFailed: Boolean = false,
    val isReady: Boolean = false,
)

/**
 * Initial load, one dataset at a time so the progress bar and the step message reflect
 * what is happening. This is the only place the first month is fetched.
 */
@HiltViewModel
class SplashViewModel @Inject constructor(
    private val repository: CarbureRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Loads the current month from the start; also the retry after a failure. */
    fun load() {
        viewModelScope.launch {
            _uiState.value = SplashUiState()
            repository.clearError()
            val month = YearMonth.now()
            repository.selectMonth(month)

            val steps: List<Pair<Int, suspend () -> Boolean>> = listOf(
                R.string.loading_categories to { repository.loadCategories() },
                R.string.loading_budgets to { repository.loadBudgets(month) },
                R.string.loading_transactions to { repository.loadTransactions(month) },
                R.string.loading_insights to { repository.loadInsights(month) },
            )

            var allSucceeded = true
            steps.forEachIndexed { index, (message, step) ->
                _uiState.update { it.copy(message = message) }
                allSucceeded = step() && allSucceeded
                _uiState.update { it.copy(progress = (index + 1).toFloat() / steps.size) }
            }

            _uiState.update {
                if (allSucceeded) it.copy(isReady = true) else it.copy(message = null, loadFailed = true)
            }
        }
    }
}
