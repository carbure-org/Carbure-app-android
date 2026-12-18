package org.carbure.app.features.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.network.SessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.carbure.app.shared.WhileUiSubscribed
import javax.inject.Inject

/** Month navigation and pointed filter shared by the three tabs. */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: CarbureRepository,
    session: SessionManager,
) : ViewModel() {

    val selectedMonth = repository.selectedMonth

    val hidePointed = repository.hidePointed

    val isDemo: StateFlow<Boolean> = session.isDemoFlow

    /** Count shown in the transactions tab label, honouring the pointed filter. */
    val transactionCount: StateFlow<Int> =
        combine(repository.transactions, repository.hidePointed) { transactions, hide ->
            transactions.count { !hide || !it.isPointed }
        }.stateIn(viewModelScope, WhileUiSubscribed, 0)

    private var loadJob: Job? = null

    /** Shows and loads the previous month. */
    fun previousMonth() = changeMonth(-1)

    /** Shows and loads the next month. */
    fun nextMonth() = changeMonth(1)

    /** Hides or shows the pointed transactions in every tab. */
    fun setHidePointed(hide: Boolean) = repository.setHidePointed(hide)

    /** The initial month is loaded by the splash screen; only changes trigger a reload here. */
    private fun changeMonth(offset: Long) {
        val month = repository.selectedMonth.value.plusMonths(offset)
        repository.selectMonth(month)
        loadJob?.cancel()
        loadJob = viewModelScope.launch { repository.loadMonth(month) }
    }
}
