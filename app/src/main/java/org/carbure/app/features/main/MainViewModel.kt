package org.carbure.app.features.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.network.SessionManager
import org.carbure.app.shared.UiText
import org.carbure.app.shared.WhileUiSubscribed
import org.carbure.app.shared.errorMessage
import javax.inject.Inject

/** Month navigation, pointed filter and load errors shared by the three tabs. */
@HiltViewModel
class MainViewModel @Inject constructor(private val repository: CarbureRepository, session: SessionManager) :
    ViewModel() {

    val selectedMonth = repository.selectedMonth

    val hidePointed = repository.hidePointed

    val isDemo: StateFlow<Boolean> = session.isDemoFlow

    /** Count shown in the transactions tab label, honouring the pointed filter. */
    val transactionCount: StateFlow<Int> =
        combine(repository.transactions, repository.hidePointed) { transactions, hide ->
            transactions.count { !hide || !it.isPointed }
        }.stateIn(viewModelScope, WhileUiSubscribed, 0)

    /** Last failed load or change, from any tab or detail screen; null once dismissed. */
    val error: StateFlow<UiText?> = repository.error
        .map { it?.let(::errorMessage) }
        .stateIn(viewModelScope, WhileUiSubscribed, null)

    private val _isLoading = MutableStateFlow(false)

    /** True while the month is being reloaded. */
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)

    /** True while a pull to refresh loads everything again. */
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0

    /** Shows and loads the previous month. */
    fun previousMonth() = changeMonth(-1)

    /** Shows and loads the next month. */
    fun nextMonth() = changeMonth(1)

    /** Hides or shows the pointed transactions in every tab. */
    fun setHidePointed(hide: Boolean) = repository.setHidePointed(hide)

    /** Forgets the error once it has been shown. */
    fun dismissError() = repository.clearError()

    /** Reloads the selected month, and the categories if they failed to load. */
    fun retry() {
        repository.clearError()
        val reloadCategories = repository.categories.value.isEmpty()
        reload {
            if (reloadCategories) repository.loadCategories()
            repository.loadMonth(repository.selectedMonth.value)
        }
    }

    /** Pull to refresh: loads everything again, unless it already does. */
    fun refresh() {
        if (_isRefreshing.value) return
        repository.clearError()
        _isRefreshing.value = true
        viewModelScope.launch {
            try {
                repository.refresh()
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /** The initial month is loaded by the splash screen; only changes trigger a reload here. */
    private fun changeMonth(offset: Long) {
        val month = repository.selectedMonth.value.plusMonths(offset)
        repository.selectMonth(month)
        reload { repository.loadMonth(month) }
    }

    private fun reload(block: suspend () -> Unit) {
        loadJob?.cancel()
        val generation = ++loadGeneration
        _isLoading.value = true
        loadJob = viewModelScope.launch {
            try {
                block()
            } finally {
                // A cancelled load is replaced by a newer one, which owns the flag.
                if (generation == loadGeneration) _isLoading.value = false
            }
        }
    }
}
