package org.carbure.app.features.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.UserAccess
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.shared.WhileUiSubscribed
import javax.inject.Inject

/** What the transaction screens show: the transactions of the month, the categories and the pointed filter. */
data class TransactionUiState(
    val transactions: List<Transaction> = emptyList(),
    val categories: CategoryTree = CategoryTree.Empty,
    val hidePointed: Boolean = false,
) {
    /**
     * Transactions of [categoryId] and its sub-categories ([ALL_CATEGORIES] for every
     * one), without those of the sub-categories with [ownOnly], nor the pointed ones when
     * [hidePointed] is on.
     */
    fun filtered(categoryId: Int, ownOnly: Boolean = false): List<Transaction> = transactions.filter { transaction ->
        val pointedOk = !hidePointed || !transaction.isPointed
        pointedOk && when {
            categoryId == ALL_CATEGORIES -> true
            ownOnly -> transaction.category == categoryId
            else -> categories.belongsTo(transaction.category, categoryId)
        }
    }

    companion object {
        const val ALL_CATEGORIES = -1
    }
}

/** Transaction lists, detail and the actions on a transaction. */
@HiltViewModel
class TransactionViewModel @Inject constructor(private val repository: CarbureRepository, userAccess: UserAccess) :
    ViewModel() {

    /** A read-only member cannot point or recategorise. */
    val readOnly: StateFlow<Boolean> = userAccess.readOnly

    val uiState: StateFlow<TransactionUiState> = combine(
        repository.transactions,
        repository.categories.map(::CategoryTree),
        repository.hidePointed,
    ) { transactions, tree, hidePointed ->
        TransactionUiState(transactions, tree, hidePointed)
    }.stateIn(
        viewModelScope,
        WhileUiSubscribed,
        TransactionUiState(
            repository.transactions.value,
            CategoryTree(repository.categories.value),
            repository.hidePointed.value,
        ),
    )

    private val _isSaving = MutableStateFlow(false)

    /** True while a change is sent; the actions are disabled meanwhile. */
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    /** Marks [transaction] as pointed; false when the request failed or another change is running. */
    suspend fun pointTransaction(transaction: Transaction): Boolean =
        saving { repository.pointTransaction(transaction) }

    /** Moves [transaction] to the category [categoryId]; false when the request failed or another change is running. */
    suspend fun updateCategory(transaction: Transaction, categoryId: Int): Boolean =
        saving { repository.updateTransactionCategory(transaction, categoryId) }

    /** Runs one change at a time, so that a double tap sends a single request. */
    private suspend fun saving(change: suspend () -> Boolean): Boolean {
        if (!_isSaving.compareAndSet(expect = false, update = true)) return false
        return try {
            change()
        } finally {
            _isSaving.value = false
        }
    }
}
