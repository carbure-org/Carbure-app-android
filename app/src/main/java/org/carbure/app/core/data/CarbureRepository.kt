package org.carbure.app.core.data

import android.util.Log
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.PushDeviceResult
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.shared.runSuspendCatching
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Application-wide data store, the counterpart of the iOS `CarbureDataManager`:
 * exposes the loaded datasets as [StateFlow]s and applies mutations to both the server
 * and the local copy.
 *
 * Load methods never throw: failures land in [error], which the main screen shows, and
 * are reported through the returned flag, so callers can decide whether to show a retry.
 * Screens with their own error UI (trends, test push) keep their failures out of [error].
 */
@Singleton
@Suppress("TooManyFunctions") // The data of the account shared by the screens, as the repository of the iOS app
class CarbureRepository @Inject constructor(private val api: CarbureApi, private val currency: ServerCurrency) {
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

    /** Totals of the selected month (`budget/trends`); null for a month after the current one. */
    private val _monthSummary = MutableStateFlow<MonthlyTrend?>(null)
    val monthSummary: StateFlow<MonthlyTrend?> = _monthSummary.asStateFlow()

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

    /** Parent of the last sub-budgets asked, whose answer is the only one kept. */
    private var subBudgetRequest: Int? = null

    /** Incremented by [clear]: loads started before keep their answers to themselves. */
    @Volatile private var generation = 0

    /**
     * Shows [month] in every tab; the caller loads it. The datasets of the previous month
     * are dropped so that they are never shown under the new title, even if the load fails.
     */
    fun selectMonth(month: YearMonth) {
        if (_selectedMonth.value == month) return
        _selectedMonth.value = month
        _budgets.value = emptyList()
        _subBudgets.value = emptyList()
        _transactions.value = emptyList()
        _insights.value = emptyList()
        _monthSummary.value = null
    }

    /** Hides or shows the transactions already pointed. */
    fun setHidePointed(hide: Boolean) {
        _hidePointed.value = hide
    }

    // Loading

    /**
     * Loads every category, which [category] then looks up, and the currency of the server
     * with them: they are the first data loaded, before any amount is shown.
     */
    suspend fun loadCategories(): Boolean = load("categories") { store ->
        coroutineScope {
            val health = async { fetchHealth() }
            val fetched = api.categories()
            val answered = health.await()
            store {
                answered?.let { currency.update(it.currency) }
                categoryLookup = fetched.associateBy { it.id }
                _categories.value = fetched
            }
        }
    }

    /** Null when the check failed: the saved currency is then kept. */
    private suspend fun fetchHealth(): ServerHealth? = runSuspendCatching { api.health() }
        .onFailure { Log.w(TAG, "Server currency not loaded", it) }
        .getOrNull()

    /** Loads the budgets of the top-level categories for [month]. */
    suspend fun loadBudgets(month: YearMonth): Boolean = load("budgets") { store ->
        val fetched = api.budgets(month.monthValue, month.year)
        store { _budgets.value = fetched }
    }

    /**
     * Loads the budgets of the sub-categories of [parentCategory] into [subBudgets]. Only
     * the last parent asked is kept: an earlier answer arriving late is dropped.
     */
    suspend fun loadSubBudgets(month: YearMonth, parentCategory: Int): Boolean {
        subBudgetRequest = parentCategory
        return load("sub-budgets") { store ->
            val fetched = api.budgets(month.monthValue, month.year, parentCategory)
            store {
                if (subBudgetRequest == parentCategory) {
                    subBudgetParent = parentCategory
                    _subBudgets.value = fetched
                }
            }
        }
    }

    /** Loads the transactions of [month]. */
    suspend fun loadTransactions(month: YearMonth): Boolean = load("transactions") { store ->
        val fetched = api.transactions(month.monthValue, month.year)
        store { _transactions.value = fetched }
    }

    /** The insights of the month and its totals, which the insights chart shows. */
    suspend fun loadInsights(month: YearMonth): Boolean = load("insights") { store ->
        coroutineScope {
            val summary = async { loadMonthSummary(month) }
            val insights = api.insights(month.monthValue, month.year)
            val totals = summary.await()
            store {
                _insights.value = insights
                _monthSummary.value = totals
            }
        }
    }

    private suspend fun loadMonthSummary(month: YearMonth): MonthlyTrend? {
        val offset = monthsBeforeNow(month)
        if (offset < 0) return null
        return api.trends(months = 1, offset = offset).firstOrNull()?.let(MonthlyTrend::fromRow)
    }

    /** Reloads everything month-scoped, in parallel. */
    suspend fun loadMonth(month: YearMonth): Boolean = coroutineScope {
        listOf(
            async { loadTransactions(month) },
            async { loadBudgets(month) },
            async { loadInsights(month) },
        ).awaitAll().all { it }
    }

    /** Loads [monthCount] months of aggregates ending with [endingAt], in one request. */
    suspend fun loadMonthlyTrends(monthCount: Int, endingAt: YearMonth = YearMonth.now()): Boolean {
        if (monthCount <= 0) return true
        _trendProgress.value = 0f
        val loaded = load("trends", report = false) { store ->
            val rows = api.trends(months = monthCount, offset = monthsBeforeNow(endingAt).coerceAtLeast(0))
            store { _monthlyTrends.value = rows.mapNotNull(MonthlyTrend::fromRow) }
        }
        if (!loaded) _monthlyTrends.value = emptyList()
        _trendProgress.value = 1f
        return loaded
    }

    // Mutations

    /** Marks [transaction] as pointed on the server, then in the local list. */
    suspend fun pointTransaction(transaction: Transaction): Boolean = load("point transaction") { store ->
        api.pointTransaction(transaction.id)
        store { updateTransaction(transaction.id) { it.copy(pointed = 1) } }
    }

    /** Recategorises a transaction; the server points it at the same time. */
    suspend fun updateTransactionCategory(transaction: Transaction, categoryId: Int): Boolean =
        load("update category") { store ->
            api.updateTransactionCategory(transaction.id, categoryId)
            store { updateTransaction(transaction.id) { it.copy(category = categoryId, pointed = 1) } }
        }

    /** Sets the budget of a category for a month, then refreshes the affected lists. */
    suspend fun createBudget(categoryId: Int, amount: Double, month: YearMonth): Boolean {
        val created = load("create budget") {
            api.createBudget(month.monthValue, month.year, amount, categoryId)
        }
        // The reloads below drop their answers if the session ended meanwhile
        if (!created) return false
        val reloaded = loadBudgets(month)
        val parent = subBudgetParent
        if (parent != null && _subBudgets.value.any { it.id == categoryId }) {
            loadSubBudgets(month, parent)
        }
        return reloaded
    }

    /** Result of each registered device, or null when the request failed. */
    suspend fun sendTestPush(): List<PushDeviceResult>? {
        var results: List<PushDeviceResult>? = null
        load("test push", report = false) { results = PushDeviceResult.parse(api.sendTestPush()) }
        return results
    }

    // Lookups

    /** The category with [id], or [Category.Unknown] when it is not loaded. */
    fun category(id: Int): Category = categoryLookup[id] ?: Category.Unknown

    /** Forgets the last failure once it has been shown. */
    fun clearError() {
        _error.value = null
    }

    /** Drops every dataset, e.g. on logout. */
    fun clear() {
        generation++
        _categories.value = emptyList()
        _budgets.value = emptyList()
        _subBudgets.value = emptyList()
        _transactions.value = emptyList()
        _insights.value = emptyList()
        _monthSummary.value = null
        _monthlyTrends.value = emptyList()
        _error.value = null
        categoryLookup = emptyMap()
        subBudgetParent = null
        subBudgetRequest = null
        _selectedMonth.value = YearMonth.now()
        _hidePointed.value = false
    }

    private fun updateTransaction(id: Int, transform: (Transaction) -> Transaction) {
        _transactions.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    /**
     * Runs [block], recording a failure in [error] when [report] is true. The block stores
     * what it fetched through the function it is given, which drops it when the session
     * has ended meanwhile ([clear]): an answer for the previous account or server is never
     * shown in the new session, nor its failure.
     */
    private suspend fun load(
        what: String,
        report: Boolean = true,
        block: suspend (store: (write: () -> Unit) -> Unit) -> Unit,
    ): Boolean {
        val session = generation
        return runSuspendCatching { block { write -> if (session == generation) write() } }
            .onFailure { failure ->
                Log.e(TAG, "Failed to $what", failure)
                if (report && session == generation) _error.value = failure
            }
            .isSuccess
    }

    companion object {
        private const val TAG = "CarbureRepository"

        /** Months between [month] and the current one, negative in the future. */
        fun monthsBeforeNow(month: YearMonth, now: YearMonth = YearMonth.now()): Int =
            ChronoUnit.MONTHS.between(month, now).toInt()
    }
}
