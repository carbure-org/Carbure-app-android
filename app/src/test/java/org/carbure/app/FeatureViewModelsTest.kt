package org.carbure.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.carbure.app.core.data.UserAccess
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.core.network.SessionManager
import org.carbure.app.features.budget.BudgetUiState
import org.carbure.app.features.budget.BudgetViewModel
import org.carbure.app.features.budget.amountColor
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.budget.progressColor
import org.carbure.app.features.budget.progressRatio
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.insight.CreditChart
import org.carbure.app.features.insight.InsightUiState
import org.carbure.app.features.insight.InsightViewModel
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.features.main.MainViewModel
import org.carbure.app.features.splash.SplashViewModel
import org.carbure.app.features.transaction.TransactionUiState
import org.carbure.app.features.transaction.TransactionViewModel
import org.carbure.app.features.transaction.model.RecurringSeries
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.features.trend.TrendSeries
import org.carbure.app.features.trend.TrendStats
import org.carbure.app.features.trend.TrendViewModel
import org.carbure.app.features.trend.axisPosition
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.features.trend.model.TrendRow
import org.carbure.app.shared.UiText
import org.carbure.app.shared.theme.CarbureColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.YearMonth

/** Collects [flow] for the rest of the test, as a screen does, so `WhileSubscribed` states update. */
@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.observe(flow: Flow<*>) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect {} }
}

class MainViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeCarbureApi()
    private val repository = testRepository(api)
    private val session = SessionManager()

    @Test
    fun `changing the month selects it for every tab and reloads it`() {
        val start = YearMonth.of(2026, 3)
        repository.selectMonth(start)
        val viewModel = MainViewModel(repository, session)

        viewModel.previousMonth()
        assertEquals(start.minusMonths(1), viewModel.selectedMonth.value)
        assertTrue("transactions 2 2026" in api.calls)

        viewModel.nextMonth()
        viewModel.nextMonth()
        assertEquals(start.plusMonths(1), viewModel.selectedMonth.value)
        assertTrue("transactions 4 2026" in api.calls)
    }

    @Test
    fun `the tab label counts the transactions the filter shows`() = runTest {
        api.transactions = listOf(Transaction(1, pointed = 1), Transaction(2), Transaction(3))
        repository.loadTransactions(YearMonth.now())
        session.useDemoServer(true)
        val viewModel = MainViewModel(repository, session)
        observe(viewModel.transactionCount)

        assertEquals(3, viewModel.transactionCount.value)
        assertTrue(viewModel.isDemo.value)

        viewModel.setHidePointed(true)

        assertTrue(viewModel.hidePointed.value)
        assertEquals(2, viewModel.transactionCount.value)
    }

    @Test
    fun `the data of a month is never shown under another one, even when its load fails`() = runTest {
        api.transactions = listOf(Transaction(1))
        repository.loadTransactions(YearMonth.now())
        api.failures["transactions"] = IOException()
        val viewModel = MainViewModel(repository, session)

        viewModel.nextMonth()

        assertEquals(emptyList<Transaction>(), repository.transactions.value)
    }

    @Test
    fun `pulling to refresh loads everything again, once at a time`() = runTest {
        val viewModel = MainViewModel(repository, session)
        val answer = CompletableDeferred<Unit>()
        api.answer = answer

        viewModel.refresh()
        viewModel.refresh()
        assertTrue(viewModel.isRefreshing.value)
        assertEquals(1, api.calls.count { it.startsWith("transactions") })
        answer.complete(Unit)

        assertFalse(viewModel.isRefreshing.value)
        assertTrue("categories" in api.calls)
    }

    @Test
    fun `a failed load is explained, and retried on demand`() = runTest {
        val viewModel = MainViewModel(repository, session)
        observe(viewModel.error)
        api.answer = CompletableDeferred()
        api.failures["insights"] = IOException()

        viewModel.nextMonth()
        assertTrue("loading until the server answers", viewModel.isLoading.value)
        api.answer!!.complete(Unit)

        assertFalse(viewModel.isLoading.value)
        assertEquals(UiText.Resource(R.string.error_unable_to_connect), viewModel.error.value)

        api.failures.clear()
        api.calls.clear()
        viewModel.retry()

        assertNull(viewModel.error.value)
        assertFalse(viewModel.isLoading.value)
        assertTrue("the categories, never loaded, are retried too", "categories" in api.calls)
        assertTrue(api.calls.any { it.startsWith("insights") })

        api.failures["budgets"] = httpError(500)
        viewModel.retry()
        assertEquals(UiText.Resource(R.string.error_server_code, listOf(500)), viewModel.error.value)
        viewModel.dismissError()
        assertNull(viewModel.error.value)
    }
}

class SplashViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeCarbureApi()
    private val repository = testRepository(api)

    @Test
    fun `the current month is loaded step by step, then the app opens`() {
        repository.selectMonth(YearMonth.of(2020, 1))

        val state = SplashViewModel(repository).uiState.value

        assertTrue(state.isReady)
        assertEquals(1f, state.progress)
        assertFalse(state.loadFailed)
        assertEquals(YearMonth.now(), repository.selectedMonth.value)
        assertEquals(
            listOf("categories", "health", "budgets", "transactions"),
            api.calls.map { it.substringBefore(' ') }.take(4),
        )
        assertTrue(api.calls.any { it.startsWith("insights") })
    }

    @Test
    fun `a failed step offers a retry, which starts over`() {
        api.failures["budgets"] = IOException()
        val viewModel = SplashViewModel(repository)

        with(viewModel.uiState.value) {
            assertTrue(loadFailed)
            assertFalse(isReady)
            assertNull(message)
            assertEquals("every step still runs", 1f, progress)
        }

        api.failures.clear()
        viewModel.load()

        assertTrue(viewModel.uiState.value.isReady)
        assertNull(repository.error.value)
    }
}

class TransactionViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeCarbureApi()
    private val repository = testRepository(api)
    private val access = UserAccess()

    @Test
    fun `the state follows the transactions, the categories and the filter`() = runTest {
        val viewModel = TransactionViewModel(repository, access)
        observe(viewModel.uiState)
        api.categories = listOf(Category(1, "Food"))
        api.transactions = listOf(Transaction(10, category = 1))

        repository.loadCategories()
        repository.loadTransactions(YearMonth.now())
        repository.setHidePointed(true)

        with(viewModel.uiState.value) {
            assertEquals(api.transactions, transactions)
            assertEquals("Food", categories.category(1).name)
            assertTrue(hidePointed)
        }
    }

    @Test
    fun `the recurring transactions are told apart, and can be the only ones listed`() = runTest {
        val viewModel = TransactionViewModel(repository, access)
        observe(viewModel.uiState)
        val salary = Transaction(10, label = "Salary")
        val shopping = Transaction(11, label = "Shopping")
        val netflix = RecurringSeries("Netflix", amount = -13.5, average = -12.0, status = "expected")
        api.transactions = listOf(salary, shopping)
        api.recurring = listOf(RecurringSeries("Salary", ids = listOf(10), status = "received"), netflix)
        repository.loadTransactions(YearMonth.now())

        with(viewModel.uiState.value) {
            assertTrue(isRecurring(salary))
            assertFalse(isRecurring(shopping))
            assertEquals(listOf(netflix), expected)
            assertEquals(listOf(salary, shopping), ofMonth())
            assertFalse(isPastMonth)
        }
        viewModel.setRecurringOnly(true)
        with(viewModel.uiState.value) {
            assertEquals(listOf(salary), ofMonth())
            assertEquals("a budget keeps all of its own", 2, filtered(TransactionUiState.ALL_CATEGORIES).size)
        }

        // Without any series, the filter is not offered: it must not hide everything
        repository.selectMonth(YearMonth.now().minusMonths(1))
        api.recurring = emptyList()
        repository.loadTransactions(YearMonth.now().minusMonths(1))
        assertEquals(listOf(salary, shopping), viewModel.uiState.value.ofMonth())
        assertTrue(viewModel.uiState.value.isPastMonth)
    }

    @Test
    fun `a server without the recurring series still lists the transactions`() = runTest {
        api.transactions = listOf(Transaction(10))
        api.recurring = listOf(RecurringSeries(ids = listOf(10)))
        api.failures["recurringTransactions"] = httpError(404)

        assertTrue(repository.loadTransactions(YearMonth.now()))

        assertEquals(api.transactions, repository.transactions.value)
        assertTrue(repository.recurring.value.isEmpty())
        assertNull(repository.error.value)
    }

    @Test
    fun `the usual amount of a series is its average when it varies`() {
        val series = RecurringSeries(amount = -84.5, average = -82.1)
        assertEquals(-84.5, series.usualAmount, 0.0)
        assertEquals(-82.1, series.copy(variable = true).usualAmount, 0.0)
    }

    @Test
    fun `pointing and recategorising go to the repository, unless read-only`() = runTest {
        api.transactions = listOf(Transaction(10, category = 1))
        repository.loadTransactions(YearMonth.now())
        val viewModel = TransactionViewModel(repository, access)

        assertTrue(viewModel.pointTransaction(Transaction(10)))
        assertTrue(viewModel.updateCategory(Transaction(10), 4))
        assertEquals(listOf("pointTransaction 10", "updateTransactionCategory 10 4"), api.calls.drop(1))

        assertFalse(viewModel.readOnly.value)
        access.update(UserAccess.ROLE_VIEWER)
        assertTrue(viewModel.readOnly.value)
    }

    @Test
    fun `a double tap sends a single change`() = runTest {
        val viewModel = TransactionViewModel(repository, access)
        api.answer = CompletableDeferred()

        val first = async(start = CoroutineStart.UNDISPATCHED) { viewModel.pointTransaction(Transaction(10)) }
        assertTrue(viewModel.isSaving.value)
        assertFalse("ignored while the first one runs", viewModel.updateCategory(Transaction(10), 4))
        api.answer!!.complete(Unit)

        assertTrue(first.await())
        assertFalse(viewModel.isSaving.value)
        assertEquals(listOf("pointTransaction 10"), api.calls)
    }
}

class BudgetViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeCarbureApi()
    private val repository = testRepository(api)
    private val month = YearMonth.of(2026, 3)

    @Test
    fun `the transactions put on a parent itself are listed with its sub-budgets`() {
        val own = Budget(1, consummed = 12.0, own = true)
        val state = BudgetUiState(
            budgets = listOf(Budget(1, budget = 100.0), Budget(2)),
            subBudgets = listOf(own, Budget(11, budget = 20.0), Budget(21, budget = 5.0)),
            categories = CategoryTree(listOf(Category(1), Category(2), Category(11, parentCategory = 1))),
        )

        assertEquals(listOf(11, 1), state.sortedSubBudgets(1).map { it.id })
        assertEquals(own, state.budget(1, own = true))
        assertFalse("the budget of the parent", state.budget(1, own = false)!!.own)
        assertEquals("nothing spent this month", Budget(2, own = true), state.ownBudget(2))

        assertEquals("the detail lists them", 1, state.subBudgetParent(1, own = false))
        assertEquals("one of them", 1, state.subBudgetParent(11, own = false))
        assertEquals(1, state.subBudgetParent(1, own = true))
        assertNull(state.subBudgetParent(2, own = false))
    }

    @Test
    fun `the budgets of the previous month are copied to the selected one`() = runTest {
        repository.selectMonth(month)
        api.budgets = listOf(Budget(1))
        api.canCopyBudgets = true
        repository.loadBudgets(month)
        val viewModel = BudgetViewModel(repository, UserAccess())
        observe(viewModel.uiState)
        assertTrue(viewModel.uiState.value.canCopyPreviousMonth)

        viewModel.copyPreviousMonth(overwrite = false)

        assertTrue("copyBudgets 3 2026 false" in api.calls)
    }

    @Test
    fun `the editor offers the note once the server is known to have it`() = runTest {
        val viewModel = BudgetViewModel(repository, UserAccess())
        observe(viewModel.hasNotes)
        assertFalse(viewModel.hasNotes.value)

        api.health = ServerHealth(version = "1.12.0")
        repository.loadCategories()
        assertFalse(viewModel.hasNotes.value)

        api.health = ServerHealth(version = "1.13.0")
        repository.loadCategories()
        assertTrue(viewModel.hasNotes.value)
    }

    @Test
    fun `the state follows the budgets of the selected month`() = runTest {
        repository.selectMonth(month)
        val viewModel = BudgetViewModel(repository, UserAccess())
        observe(viewModel.uiState)
        api.budgets = listOf(Budget(1, budget = 100.0))
        api.subBudgets = listOf(Budget(11, budget = 20.0))

        repository.loadBudgets(month)
        viewModel.loadSubBudgets(1)

        with(viewModel.uiState.value) {
            assertEquals(api.budgets, budgets)
            assertEquals(api.subBudgets, subBudgets)
            assertEquals(month, this.month)
        }
        assertEquals("budgets 3 2026 1", api.calls.last())
        assertFalse(viewModel.readOnly.value)
    }

    @Test
    fun `a budget is set for the selected month`() {
        repository.selectMonth(month)

        BudgetViewModel(repository, UserAccess()).setBudget(categoryId = 4, amount = 250.0)

        assertEquals(listOf("createBudget 3 2026 250.0 4", "budgets 3 2026 null"), api.calls)
    }

    @Test
    fun `budgets are found in the month or the sub-budgets, and totalled`() {
        val tree = CategoryTree(
            listOf(Category(1), Category(11, parentCategory = 1), Category(12, parentCategory = 1), Category(2)),
        )
        val state = BudgetUiState(
            budgets = listOf(
                Budget(1, budget = 100.0, consummed = 120.0, progress = 120.0),
                Budget(2, budget = 200.0, consummed = 170.0, progress = 85.0),
                Budget(3),
            ),
            subBudgets = listOf(Budget(12, budget = 10.0), Budget(11, budget = 40.0), Budget(99)),
            categories = tree,
        )

        assertEquals(listOf(2, 1, 3), state.sortedBudgets.map { it.id })
        assertEquals(2, state.budget(2)?.id)
        assertEquals(11, state.budget(11)?.id)
        assertNull(state.budget(42))
        assertTrue(state.hasSubcategories(1))
        assertFalse(state.hasSubcategories(2))
        assertFalse("0 is the total, not a category", state.hasSubcategories(0))
        assertEquals(listOf(11, 12), state.sortedSubBudgets(1).map { it.id })
        assertEquals(300.0, state.totalBudget, 0.0)
        assertEquals(290.0, state.totalConsumed, 0.0)
        assertEquals(1, state.exceededCount)
    }

    @Test
    fun `budget colours and progress follow the consumption`() {
        val category = CarbureColors.Blue
        val exceeded = Budget(1, budget = 100.0, consummed = 150.0, progress = 150.0)
        val slightlyOver = Budget(2, budget = 100.0, consummed = 104.0, progress = 104.0)
        val fine = Budget(3, budget = 100.0, consummed = 20.0, progress = 20.0)
        val unbudgeted = Budget(4, consummed = 20.0)

        assertEquals(CarbureColors.Red, exceeded.progressColor(category))
        assertEquals(CarbureColors.Orange, slightlyOver.progressColor(category))
        assertEquals(CarbureColors.Green, fine.progressColor(category))
        assertEquals(category, unbudgeted.progressColor(category))

        assertEquals(CarbureColors.RedText, exceeded.amountColor(category, darkTheme = false))
        assertEquals(CarbureColors.OrangeText, slightlyOver.amountColor(category, darkTheme = false))
        assertEquals(CarbureColors.GreenText, fine.amountColor(category, darkTheme = false))
        assertEquals(category, unbudgeted.amountColor(category, darkTheme = false))
        assertEquals(CarbureColors.Green, fine.amountColor(category, darkTheme = true))

        assertEquals(1f, exceeded.progressRatio())
        assertEquals(0.2f, fine.progressRatio())
        assertEquals(0f, Budget(4, consummed = 50.0).progressRatio())
    }
}

class InsightViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    @Test
    fun `the state follows the insights and the totals of the month`() = runTest {
        val api = FakeCarbureApi()
        val repository = testRepository(api)
        val viewModel = InsightViewModel(repository)
        observe(viewModel.uiState)
        val month = YearMonth.now().minusMonths(1)
        api.insights = listOf(Insight(1, amount = -40.0))
        api.trends = listOf(TrendRow("$month", debit = 400.0, credit = 1_000.0, planned = 600.0))

        repository.loadInsights(month)

        with(viewModel.uiState.value) {
            assertTrue(hasInsights)
            assertEquals(1_000.0, totalCredit, 0.0)
            assertEquals(600.0, totalPlannedBudget, 0.0)
            assertEquals(400.0, totalDebit, 0.0)
            assertEquals(CreditChart(100.0, creditSquares = 10, plannedSquares = 6, debitSquares = 4), chart)
        }
    }

    @Test
    fun `without totals the chart is empty, and squares are spent, then planned, then left`() {
        val empty = InsightUiState()
        assertFalse(empty.hasInsights)
        assertEquals(0.0, empty.totalCredit + empty.totalPlannedBudget + empty.totalDebit, 0.0)

        val chart = CreditChart(100.0, creditSquares = 10, plannedSquares = 6, debitSquares = 4)
        assertEquals(CreditChart.Kind.Debit, chart.kindAt(3))
        assertEquals(CreditChart.Kind.Planned, chart.kindAt(4))
        assertEquals(CreditChart.Kind.Credit, chart.kindAt(6))
    }
}

class TrendViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeCarbureApi()
    private val repository = testRepository(api)

    @Test
    fun `the period is loaded once, and reloaded on demand`() = runTest {
        api.trends = listOf(TrendRow("2026-01", debit = 10.0))

        val viewModel = TrendViewModel(repository)
        observe(viewModel.uiState)

        assertEquals(listOf("trends ${TrendViewModel.MONTH_COUNT} 0"), api.calls)
        with(viewModel.uiState.value) {
            assertTrue(stats.hasData)
            assertFalse(isLoading)
            assertFalse(failed)
            assertEquals(1f, progress)
        }

        TrendViewModel(repository)
        assertEquals("loaded data is reused", 1, api.calls.size)

        api.failures["trends"] = IOException()
        viewModel.refresh()
        assertTrue(viewModel.uiState.value.failed)
    }

    @Test
    fun `series can be hidden, but not the last one`() = runTest {
        val viewModel = TrendViewModel(repository)
        observe(viewModel.uiState)

        viewModel.toggle(TrendSeries.Credit)
        viewModel.toggle(TrendSeries.Debit)
        viewModel.toggle(TrendSeries.Balance)
        assertEquals(setOf(TrendSeries.Balance), viewModel.uiState.value.visibleSeries)

        viewModel.toggle(TrendSeries.Credit)
        assertEquals(setOf(TrendSeries.Balance, TrendSeries.Credit), viewModel.uiState.value.visibleSeries)
    }

    @Test
    fun `series read their figure, spending plotted below the axis`() {
        val trend = MonthlyTrend(YearMonth.of(2026, 1), credit = 1_000.0, plannedBudget = 800.0, debit = 1_200.0)

        assertEquals(listOf(1_000.0, 1_200.0, -200.0), TrendSeries.entries.map { it.value(trend) })
        assertEquals(listOf(1_000.0, -1_200.0, -200.0), TrendSeries.entries.map { it.plottedValue(trend) })
        assertEquals(CarbureColors.Blue, TrendSeries.GainColor)
        assertEquals(CarbureColors.Orange, TrendSeries.LossColor)
    }

    @Test
    fun `statistics summarise the populated months`() {
        val months = listOf(
            MonthlyTrend(YearMonth.of(2026, 1), credit = 1_000.0, plannedBudget = 500.0, debit = 600.0),
            MonthlyTrend(YearMonth.of(2026, 2), credit = 0.0, plannedBudget = 0.0, debit = 0.0),
            MonthlyTrend(YearMonth.of(2026, 3), credit = 1_000.0, plannedBudget = 900.0, debit = 800.0),
        )
        val stats = TrendStats(months)

        assertEquals(YearMonth.of(2026, 3), stats.latest?.month)
        assertEquals(700.0, stats.averageSpending, 0.0)
        assertEquals(1_000.0, stats.averageIncome, 0.0)
        assertEquals(600.0, stats.totalBalance, 0.0)
        assertEquals(1, stats.overBudgetCount)
        assertEquals(YearMonth.of(2026, 3), stats.highestSpendingMonth?.month)
        assertEquals(YearMonth.of(2026, 1), stats.lowestSpendingMonth?.month)
        assertNull("too short to tell a drift", stats.spendingDrift)
        assertEquals(YearMonth.of(2026, 3), stats.nearest(YearMonth.of(2026, 3).axisPosition() - 0.3)?.month)
        assertEquals(2, stats.balancePoints.size)

        val empty = TrendStats(emptyList())
        assertFalse(empty.hasData)
        assertEquals(0.0, empty.averageSpending, 0.0)
        assertEquals(-1.0..1.0, empty.valueRange(TrendSeries.entries.toSet()))
    }
}
