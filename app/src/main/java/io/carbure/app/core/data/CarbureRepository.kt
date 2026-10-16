package io.carbure.app.core.data

import android.util.Log
import io.carbure.app.core.network.CarbureApi
import io.carbure.app.features.budget.model.Budget
import io.carbure.app.features.category.model.Category
import io.carbure.app.features.insight.model.Insight
import io.carbure.app.features.transaction.model.Transaction
import io.carbure.app.features.trend.model.MonthlyTrend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.YearMonth
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Application-wide data store, the counterpart of the iOS `CarbureDataManager`:
 * exposes the loaded datasets as [StateFlow]s and applies mutations to both the server
 * and the local copy.
 *
 * Load methods never throw: failures land in [error] and are reported through the
 * returned flag, so callers can decide whether to show a retry.
 */
@Singleton
class CarbureRepository @Inject constructor(
    private val api: CarbureApi,
) {
    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()

    private val _budgets = MutableStateFlow<List<Budget>>(emptyList())
    val budgets: StateFlow<List<Budget>> = _budgets.asStateFlow()

    /** Budgets of the sub-categories of one parent, kept apart from the month list. */
    private val _subBudgets = MutableStateFlow<List<Budget>>(emptyList())
    val subBudgets: StateFlow<List<Budget>> = _subBudgets.asStateFlow()

    private val _transactions = MutableStateFlow<List<Transaction>>(emptyList())
    val transactions: StateFlow<List<Transaction>> = _transactions.asStateFlow()

    private val _insights = MutableStateFlow<List<Insight>>(emptyList())
    val insights: StateFlow<List<Insight>> = _insights.asStateFlow()

    /** Month-by-month aggregates, oldest first. */
    private val _monthlyTrends = MutableStateFlow<List<MonthlyTrend>>(emptyList())
    val monthlyTrends: StateFlow<List<MonthlyTrend>> = _monthlyTrends.asStateFlow()

    /** Progress of the trend load in range 0..1. */
    private val _trendProgress = MutableStateFlow(0f)
    val trendProgress: StateFlow<Float> = _trendProgress.asStateFlow()

    private val _error = MutableStateFlow<Throwable?>(null)
    val error: StateFlow<Throwable?> = _error.asStateFlow()

    /** Month shown by the main screen, shared by every tab. */
    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    /** When true, only transactions that are not pointed yet are listed. */
    private val _hidePointed = MutableStateFlow(false)
    val hidePointed: StateFlow<Boolean> = _hidePointed.asStateFlow()

    private var categoryLookup: Map<Int, Category> = emptyMap()
    private var subBudgetParent: Int? = null

    fun selectMonth(month: YearMonth) {
        _selectedMonth.value = month
    }

    fun setHidePointed(hide: Boolean) {
        _hidePointed.value = hide
    }

    // Loading

    suspend fun loadCategories(): Boolean = load("categories") {
        val fetched = api.categories()
        categoryLookup = fetched.associateBy { it.id }
        _categories.value = fetched
    }

    suspend fun loadBudgets(month: YearMonth): Boolean = load("budgets") {
        _budgets.value = api.budgets(month.monthValue, month.year)
    }

    suspend fun loadSubBudgets(month: YearMonth, parentCategory: Int): Boolean = load("sub-budgets") {
        subBudgetParent = parentCategory
        _subBudgets.value = api.budgets(month.monthValue, month.year, parentCategory)
    }

    suspend fun loadTransactions(month: YearMonth): Boolean = load("transactions") {
        _transactions.value = api.transactions(month.monthValue, month.year)
    }

    suspend fun loadInsights(month: YearMonth): Boolean = load("insights") {
        _insights.value = api.insights(month.monthValue, month.year)
    }

    /** Reloads everything month-scoped, in parallel. */
    suspend fun loadMonth(month: YearMonth): Boolean = coroutineScope {
        listOf(
            async { loadTransactions(month) },
            async { loadBudgets(month) },
            async { loadInsights(month) },
        ).awaitAll().all { it }
    }

    /**
     * Loads [monthCount] months of aggregates ending with [endingAt]. The API is
     * month-scoped, so this issues one request per month, [TREND_CONCURRENCY] at a time.
     * Months that fail individually are kept with zero values; [error] is only set when
     * every month failed.
     */
    suspend fun loadMonthlyTrends(monthCount: Int, endingAt: YearMonth = YearMonth.now()): Boolean {
        if (monthCount <= 0) return true
        _error.value = null
        _trendProgress.value = 0f

        val months = monthStarts(monthCount, endingAt)
        val semaphore = Semaphore(TREND_CONCURRENCY)
        val completed = AtomicInteger(0)

        val results = coroutineScope {
            months.map { month ->
                async {
                    val result = semaphore.withPermit {
                        try {
                            Result.success(api.insights(month.monthValue, month.year))
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (failure: Exception) {
                            Log.e(TAG, "Failed to load trend month $month", failure)
                            Result.failure(failure)
                        }
                    }
                    _trendProgress.value = completed.incrementAndGet().toFloat() / months.size
                    month to result
                }
            }.awaitAll()
        }

        val failures = results.mapNotNull { it.second.exceptionOrNull() }
        return if (failures.size == months.size) {
            _error.value = failures.last()
            _monthlyTrends.value = emptyList()
            false
        } else {
            _monthlyTrends.value = results.map { (month, result) ->
                MonthlyTrend.fromInsights(month, result.getOrDefault(emptyList()))
            }
            true
        }
    }

    // Mutations

    suspend fun pointTransaction(transaction: Transaction): Boolean = load("point transaction") {
        api.pointTransaction(transaction.id)
        updateTransaction(transaction.id) { it.copy(pointed = 1) }
    }

    /** Recategorises a transaction; the server points it at the same time. */
    suspend fun updateTransactionCategory(transaction: Transaction, categoryId: Int): Boolean =
        load("update category") {
            api.updateTransactionCategory(transaction.id, categoryId)
            updateTransaction(transaction.id) { it.copy(category = categoryId, pointed = 1) }
        }

    /** Sets the budget of a category for a month, then refreshes the affected lists. */
    suspend fun createBudget(categoryId: Int, amount: Double, month: YearMonth): Boolean {
        val created = load("create budget") {
            api.createBudget(month.monthValue, month.year, amount, categoryId)
        }
        if (!created) return false
        val reloaded = loadBudgets(month)
        val parent = subBudgetParent
        if (parent != null && _subBudgets.value.any { it.id == categoryId }) {
            loadSubBudgets(month, parent)
        }
        return reloaded
    }

    suspend fun sendTestPush(): Boolean = load("test push") { api.sendTestPush() }

    // Lookups

    /** The category with [id], or [Category.Unknown] when it is not loaded. */
    fun category(id: Int): Category = categoryLookup[id] ?: Category.Unknown

    fun clearError() {
        _error.value = null
    }

    /** Drops every dataset, e.g. on logout. */
    fun clear() {
        _categories.value = emptyList()
        _budgets.value = emptyList()
        _subBudgets.value = emptyList()
        _transactions.value = emptyList()
        _insights.value = emptyList()
        _monthlyTrends.value = emptyList()
        _error.value = null
        categoryLookup = emptyMap()
        subBudgetParent = null
        _selectedMonth.value = YearMonth.now()
        _hidePointed.value = false
    }

    private fun updateTransaction(id: Int, transform: (Transaction) -> Transaction) {
        _transactions.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private suspend fun load(what: String, block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        Log.e(TAG, "Failed to $what", failure)
        _error.value = failure
        false
    }

    companion object {
        private const val TAG = "CarbureRepository"

        /** Requests kept in flight at once while loading a trend. */
        const val TREND_CONCURRENCY = 4

        /** The [count] months ending with [endingAt], oldest first. */
        fun monthStarts(count: Int, endingAt: YearMonth): List<YearMonth> =
            (count - 1 downTo 0).map { endingAt.minusMonths(it.toLong()) }
    }
}
