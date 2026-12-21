package org.carbure.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.carbure.app.core.data.ServerCurrency
import org.carbure.app.core.network.PushDeviceResult
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.features.trend.model.TrendRow
import org.carbure.app.shared.AmountFormatter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.time.YearMonth

class CarbureRepositoryTest {

    private val api = FakeCarbureApi()
    private val preferences = testPreferences()
    private val repository = testRepository(api, preferences)
    private val now = YearMonth.now()
    private val month = YearMonth.of(2026, 3)

    @Test
    fun `categories are loaded and looked up by id, unknown ones fall back`() = runTest {
        api.categories = listOf(Category(1, "Food"), Category(2, "Car"))

        assertTrue(repository.loadCategories())

        assertEquals(api.categories, repository.categories.value)
        assertEquals("Car", repository.category(2).name)
        assertSame(Category.Unknown, repository.category(99))
    }

    @After
    fun resetCurrency() = AmountFormatter.setCurrency(null)

    @Test
    fun `the currency of the server comes with the categories`() = runTest {
        api.health = ServerHealth(currency = "CHF")

        repository.loadCategories()

        assertEquals("CHF", AmountFormatter.currencyCode)
        assertEquals("CHF", preferences.currency)
    }

    @Test
    fun `a failed health check keeps the saved currency and the categories`() = runTest {
        ServerCurrency(preferences).update("CHF")
        api.failures["health"] = IOException()

        assertTrue(repository.loadCategories())

        assertEquals("CHF", AmountFormatter.currencyCode)
    }

    @Test
    fun `no currency or an unknown one means the euro`() {
        val currency = ServerCurrency(preferences)
        listOf(null, "", "chf", "CH", "EURO", "€").forEach { code ->
            currency.update("USD")
            currency.update(code)
            assertEquals("EUR", AmountFormatter.currencyCode)
        }
    }

    @Test
    fun `the saved currency is applied at launch`() {
        preferences.currency = "CHF"

        ServerCurrency(preferences)

        assertEquals("CHF", AmountFormatter.currencyCode)
    }

    @Test
    fun `month datasets are requested for their month`() = runTest {
        api.budgets = listOf(Budget(1, budget = 100.0))
        api.transactions = listOf(Transaction(5))

        assertTrue(repository.loadBudgets(month))
        assertTrue(repository.loadTransactions(month))

        assertEquals(listOf("budgets 3 2026 null", "transactions 3 2026"), api.calls)
        assertEquals(api.budgets, repository.budgets.value)
        assertEquals(api.transactions, repository.transactions.value)
    }

    @Test
    fun `insights come with the totals of their month, none for a future month`() = runTest {
        api.insights = listOf(Insight(1, amount = -20.0))
        api.trends = listOf(TrendRow("${now.minusMonths(2)}", debit = 30.0, credit = 90.0, planned = 50.0))

        assertTrue(repository.loadInsights(now.minusMonths(2)))
        assertEquals(api.insights, repository.insights.value)
        assertEquals(MonthlyTrend(now.minusMonths(2), 90.0, 50.0, 30.0), repository.monthSummary.value)
        assertTrue("trends 1 2" in api.calls)

        api.calls.clear()
        assertTrue(repository.loadInsights(now.plusMonths(1)))
        assertNull(repository.monthSummary.value)
        assertFalse(api.calls.any { it.startsWith("trends") })
    }

    @Test
    fun `a month loads its transactions, budgets and insights, and reports a failure`() = runTest {
        assertTrue(repository.loadMonth(month))
        assertEquals(
            setOf("transactions", "budgets", "insights", "trends"),
            api.calls.map { it.substringBefore(' ') }.toSet(),
        )

        val failure = IOException("offline")
        api.failures["budgets"] = failure
        assertFalse(repository.loadMonth(month))
        assertSame(failure, repository.error.value)

        repository.clearError()
        assertNull(repository.error.value)
    }

    @Test
    fun `another month drops the data of the previous one, which stays for the same month`() = runTest {
        api.categories = listOf(Category(1))
        api.budgets = listOf(Budget(1))
        api.subBudgets = listOf(Budget(11))
        api.transactions = listOf(Transaction(1))
        api.insights = listOf(Insight(1))
        api.trends = listOf(TrendRow("$now", debit = 1.0))
        repository.loadCategories()
        repository.loadMonth(now)
        repository.loadSubBudgets(now, 1)

        repository.selectMonth(now)
        assertEquals(api.transactions, repository.transactions.value)

        repository.selectMonth(month)
        assertTrue(repository.budgets.value.isEmpty())
        assertTrue(repository.subBudgets.value.isEmpty())
        assertTrue(repository.transactions.value.isEmpty())
        assertTrue(repository.insights.value.isEmpty())
        assertNull(repository.monthSummary.value)
        assertEquals("the categories do not depend on the month", api.categories, repository.categories.value)
    }

    @Test
    fun `trends cover the months asked, ending with the given one, unreadable months skipped`() = runTest {
        api.trends = listOf(
            TrendRow("2026-01", debit = 10.0),
            TrendRow("not a month"),
            TrendRow("2026-02", credit = 5.0),
        )

        assertTrue(repository.loadMonthlyTrends(12, endingAt = now.minusMonths(3)))

        assertEquals(listOf("trends 12 3"), api.calls)
        assertEquals(
            listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 2)),
            repository.monthlyTrends.value.map { it.month },
        )
        assertEquals(1f, repository.trendProgress.value)
    }

    @Test
    fun `no trend is asked for no month, a failure empties them`() = runTest {
        assertTrue(repository.loadMonthlyTrends(0))
        assertEquals(emptyList<String>(), api.calls)

        api.trends = listOf(TrendRow("2026-01", debit = 10.0))
        repository.loadMonthlyTrends(6, endingAt = now.plusMonths(2))
        assertEquals("future months start from the current one", "trends 6 0", api.calls.last())

        api.failures["trends"] = IOException()
        assertFalse(repository.loadMonthlyTrends(6))
        assertEquals(emptyList<MonthlyTrend>(), repository.monthlyTrends.value)
        assertEquals(1f, repository.trendProgress.value)
        assertNull("the trend screen shows its own failure", repository.error.value)
    }

    @Test
    fun `pointing and recategorising update the local copy once the server accepts`() = runTest {
        api.transactions = listOf(Transaction(1, category = 3), Transaction(2, category = 3))
        repository.loadTransactions(month)

        assertTrue(repository.pointTransaction(Transaction(1)))
        assertTrue(repository.updateTransactionCategory(Transaction(2), categoryId = 8))

        assertEquals(listOf(1 to 3, 1 to 8), repository.transactions.value.map { it.pointed to it.category })
        assertEquals(listOf("pointTransaction 1", "updateTransactionCategory 2 8"), api.calls.drop(1))

        api.failures["pointTransaction"] = IOException()
        api.transactions = listOf(Transaction(4))
        repository.loadTransactions(month)
        assertFalse(repository.pointTransaction(Transaction(4)))
        assertFalse(repository.transactions.value.single().isPointed)
    }

    @Test
    fun `a new budget reloads the month, and the sub-budgets that list it`() = runTest {
        api.subBudgets = listOf(Budget(21), Budget(22))
        repository.loadSubBudgets(month, parentCategory = 2)
        api.calls.clear()

        assertTrue(repository.createBudget(22, 150.0, month))
        assertEquals(listOf("createBudget 3 2026 150.0 22", "budgets 3 2026 null", "budgets 3 2026 2"), api.calls)

        api.calls.clear()
        assertTrue(repository.createBudget(5, 80.0, month))
        assertEquals(
            "a top-level budget leaves the sub-budgets",
            listOf("createBudget 3 2026 80.0 5", "budgets 3 2026 null"),
            api.calls,
        )

        api.calls.clear()
        assertTrue(repository.createBudget(5, 0.0, month, note = "canteen"))
        assertEquals("createBudget 3 2026 0.0 5 canteen", api.calls.first())

        api.calls.clear()
        api.failures["createBudget"] = IOException()
        assertFalse(repository.createBudget(5, 80.0, month))
        assertEquals(listOf("createBudget 3 2026 80.0 5"), api.calls)
    }

    @Test
    fun `the copy of the previous month is offered only for a month without any budget`() = runTest {
        api.canCopyBudgets = true
        api.budgets = listOf(Budget(1, budget = 100.0), Budget(2))
        repository.loadBudgets(month)
        assertFalse(repository.canCopyBudgets.value)
        assertFalse("nothing to ask", "budgetCopyStatus 3 2026" in api.calls)

        api.budgets = listOf(Budget(1), Budget(2))
        repository.loadBudgets(month)
        assertTrue(repository.canCopyBudgets.value)

        api.failures["budgetCopyStatus"] = httpError(404)
        assertTrue("an older server", repository.loadBudgets(month))
        assertFalse(repository.canCopyBudgets.value)
        assertNull(repository.error.value)
    }

    @Test
    fun `the copied budgets are loaded`() = runTest {
        api.canCopyBudgets = true
        api.budgets = listOf(Budget(1))
        repository.loadBudgets(month)
        api.budgets = listOf(Budget(1, budget = 80.0))
        api.calls.clear()

        assertTrue(repository.copyBudgets(month, overwrite = true))

        assertEquals(listOf("copyBudgets 3 2026 true", "budgets 3 2026 null"), api.calls)
        assertEquals(api.budgets, repository.budgets.value)
        assertFalse(repository.canCopyBudgets.value)

        api.calls.clear()
        api.failures["copyBudgets"] = IOException()
        assertFalse(repository.copyBudgets(month, overwrite = false))
        assertEquals(listOf("copyBudgets 3 2026 false"), api.calls)
    }

    @Test
    fun `the transactions put on a parent itself are asked to a server that has them`() = runTest {
        api.health = ServerHealth(version = "1.12.0")
        repository.loadCategories()
        repository.loadSubBudgets(month, 2)
        assertEquals("budgets 3 2026 2", api.calls.last())

        api.health = ServerHealth(version = "1.13.0")
        repository.loadCategories()
        repository.loadSubBudgets(month, 2)
        assertEquals("budgets 3 2026 2 own", api.calls.last())
    }

    @Test
    fun `the test notification gives the result of each device, null when the request failed`() = runTest {
        api.testPush = Json.parseToJsonElement("""{"token-1": {"success": true}}""")
        assertEquals(listOf(PushDeviceResult(success = true)), repository.sendTestPush())

        api.failures["sendTestPush"] = IOException()
        assertNull(repository.sendTestPush())
        assertNull("the settings show their own failure", repository.error.value)
    }

    @Test
    fun `an answer arriving after a logout is dropped, its failure too`() = runTest {
        api.transactions = listOf(Transaction(1))
        api.answer = CompletableDeferred()
        val loaded = async(start = CoroutineStart.UNDISPATCHED) { repository.loadTransactions(now) }
        api.failures["categories"] = IOException()
        val failed = async(start = CoroutineStart.UNDISPATCHED) { repository.loadCategories() }

        repository.clear()
        api.answer!!.complete(Unit)

        assertTrue(loaded.await())
        assertFalse(failed.await())
        assertTrue("nothing of the previous session is shown", repository.transactions.value.isEmpty())
        assertNull(repository.error.value)

        api.answer = null
        assertTrue("a load of the new session is stored", repository.loadTransactions(now))
        assertEquals(api.transactions, repository.transactions.value)
    }

    @Test
    fun `only the sub-budgets of the last parent asked are kept`() = runTest {
        api.subBudgetsOf = mapOf(1 to listOf(Budget(11)), 2 to listOf(Budget(21)))
        val firstAnswer = CompletableDeferred<Unit>().also { api.answer = it }
        val first = async(start = CoroutineStart.UNDISPATCHED) { repository.loadSubBudgets(month, 1) }
        val secondAnswer = CompletableDeferred<Unit>().also { api.answer = it }
        val second = async(start = CoroutineStart.UNDISPATCHED) { repository.loadSubBudgets(month, 2) }

        secondAnswer.complete(Unit)
        second.await()
        firstAnswer.complete(Unit)
        first.await()

        assertEquals("the late answer for the first parent is dropped", listOf(Budget(21)), repository.subBudgets.value)
    }

    @Test
    fun `a cancelled load is not reported as an error`() = runTest {
        api.failures["categories"] = CancellationException("left the screen")

        try {
            repository.loadCategories()
            fail("The cancellation must propagate")
        } catch (_: CancellationException) {
            assertNull(repository.error.value)
        }
    }

    @Test
    fun `the month, the filter and every dataset are reset on logout`() = runTest {
        api.categories = listOf(Category(1))
        api.budgets = listOf(Budget(1))
        api.subBudgets = listOf(Budget(11))
        api.transactions = listOf(Transaction(1))
        api.insights = listOf(Insight(1))
        api.trends = listOf(TrendRow("$now", debit = 1.0))
        repository.selectMonth(month)
        repository.loadCategories()
        repository.loadMonth(now)
        repository.loadSubBudgets(now, 1)
        repository.loadMonthlyTrends(3)
        repository.setHidePointed(true)
        api.failures["budgets"] = IOException()
        repository.loadBudgets(now)

        assertEquals(month, repository.selectedMonth.value)
        assertTrue(repository.hidePointed.value)

        repository.clear()

        assertEquals(now, repository.selectedMonth.value)
        assertFalse(repository.hidePointed.value)
        assertTrue(repository.categories.value.isEmpty())
        assertTrue(repository.budgets.value.isEmpty())
        assertTrue(repository.subBudgets.value.isEmpty())
        assertTrue(repository.transactions.value.isEmpty())
        assertTrue(repository.insights.value.isEmpty())
        assertTrue(repository.monthlyTrends.value.isEmpty())
        assertNull(repository.monthSummary.value)
        assertNull(repository.error.value)
        assertSame(Category.Unknown, repository.category(1))
    }
}
