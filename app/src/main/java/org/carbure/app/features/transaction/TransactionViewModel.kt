package org.carbure.app.features.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.UserAccess
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.transaction.model.Transaction
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TransactionUiState(
    val transactions: List<Transaction> = emptyList(),
    val categories: CategoryTree = CategoryTree.Empty,
    val hidePointed: Boolean = false,
) {
    /**
     * Transactions of [categoryId] and its sub-categories ([ALL_CATEGORIES] for every
     * one), without the pointed ones when [hidePointed] is on.
     */
    fun filtered(categoryId: Int): List<Transaction> = transactions.filter { transaction ->
        val pointedOk = !hidePointed || !transaction.isPointed
        pointedOk && (categoryId == ALL_CATEGORIES || categories.belongsTo(transaction.category, categoryId))
    }

    companion object {
        const val ALL_CATEGORIES = -1
    }
}

/** Transaction lists, detail and the actions on a transaction. */
@HiltViewModel
class TransactionViewModel @Inject constructor(
    private val repository: CarbureRepository,
    userAccess: UserAccess,
) : ViewModel() {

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
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        TransactionUiState(
            repository.transactions.value,
            CategoryTree(repository.categories.value),
            repository.hidePointed.value,
        ),
    )

    suspend fun pointTransaction(transaction: Transaction): Boolean =
        repository.pointTransaction(transaction)

    suspend fun updateCategory(transaction: Transaction, categoryId: Int): Boolean =
        repository.updateTransactionCategory(transaction, categoryId)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
