package org.carbure.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.ChangeTracker
import org.carbure.app.core.data.DataChangeReport
import org.carbure.app.core.data.DataKind
import org.carbure.app.core.network.ChangeMarker
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.transaction.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.YearMonth
import kotlin.time.Duration.Companion.milliseconds

/** The reload of the data someone else changed on the server. */
@OptIn(ExperimentalCoroutinesApi::class)
class DataReloadTest {

    private val api = FakeCarbureApi()
    private val tracker = ChangeTracker()
    private val repository = testRepository(api, changes = tracker)
    private val month = YearMonth.now()

    private fun receive(vararg versions: Pair<DataKind, Int>) = tracker.receive(DataChangeReport(mapOf(*versions)))

    /** Follows the changes during the test, once the month is loaded with every kind at version 1. */
    private suspend fun TestScope.loadAndFollow() {
        repository.loadCategories()
        repository.loadMonth(month)
        receive(*DataKind.entries.map { it to 1 }.toTypedArray())
        backgroundScope.launch { repository.followChanges() }
        runCurrent()
        api.calls.clear()
    }

    private fun TestScope.waitForReload() {
        advanceTimeBy(CarbureRepository.RELOAD_DELAY + 1.milliseconds)
        runCurrent()
    }

    private fun calledData() = api.calls.map { it.substringBefore(' ') }.toSet()

    @Test
    fun `only the data computed from what changed is reloaded, a moment later`() = runTest {
        loadAndFollow()
        api.transactions = listOf(Transaction(9))

        receive(DataKind.Transactions to 2)
        runCurrent()
        assertTrue("the responses in progress first", api.calls.isEmpty())
        waitForReload()

        assertEquals(setOf("transactions", "budgets", "insights", "trends"), calledData())
        assertEquals(listOf(Transaction(9)), repository.transactions.value)
    }

    @Test
    fun `the same data changed again is reloaded again`() = runTest {
        loadAndFollow()

        repeat(2) { change ->
            api.calls.clear()
            receive(DataKind.Insights to change + 2)
            waitForReload()
            assertEquals(setOf("insights", "trends"), calledData())
        }
    }

    @Test
    fun `a change during a reload is not lost`() = runTest {
        loadAndFollow()
        val answer = CompletableDeferred<Unit>()
        api.answer = answer
        receive(DataKind.Insights to 2)
        waitForReload()
        api.calls.clear()

        receive(DataKind.Insights to 3)
        answer.complete(Unit)
        waitForReload()

        assertEquals(setOf("insights", "trends"), calledData())
    }

    @Test
    fun `a failed reload keeps the data and says nothing`() = runTest {
        api.transactions = listOf(Transaction(1))
        loadAndFollow()
        api.failures["transactions"] = IOException()

        receive(DataKind.Transactions to 2)
        waitForReload()

        assertEquals(listOf(Transaction(1)), repository.transactions.value)
        assertNull(repository.error.value)
    }

    @Test
    fun `back in the foreground, only what changed meanwhile is reloaded`() = runTest {
        loadAndFollow()
        api.changes = mapOf("categories" to ChangeMarker(1), "insights" to ChangeMarker(2), "boats" to ChangeMarker(5))

        repository.checkChanges()
        waitForReload()

        assertEquals(setOf("changes", "insights", "trends"), calledData())
    }

    @Test
    fun `an older server has everything loaded reloaded, a failure nothing`() = runTest {
        loadAndFollow()
        api.failures["changes"] = IOException()
        repository.checkChanges()
        waitForReload()
        assertEquals(listOf("changes"), api.calls)
        assertNull(repository.error.value)

        api.failures["changes"] = httpError(404)
        repository.checkChanges()

        assertEquals(
            setOf("changes", "categories", "health", "transactions", "budgets", "insights", "trends"),
            calledData(),
        )
        assertTrue("the sub-budgets were not loaded", api.calls.count { it.startsWith("budgets") } == 1)
    }

    @Test
    fun `nothing is asked before a first load nor after the end of the session`() = runTest {
        repository.checkChanges()
        loadAndFollow()
        repository.clear()

        repository.checkChanges()

        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun `a load of the previous month is never shown under the new one`() = runTest {
        val answer = CompletableDeferred<Unit>()
        api.answer = answer
        api.budgets = listOf(Budget(id = 1))
        val late = backgroundScope.launch { repository.loadBudgets(month) }
        runCurrent()

        repository.selectMonth(month.minusMonths(1))
        answer.complete(Unit)
        late.join()

        assertEquals(emptyList<Budget>(), repository.budgets.value)
    }

    @Test
    fun `a refresh loads everything shown again, with the sub-budgets of the open budget`() = runTest {
        loadAndFollow()
        repository.loadSubBudgets(month, 4)
        api.calls.clear()

        assertTrue(repository.refresh())

        assertEquals(
            setOf("categories", "health", "transactions", "budgets", "insights", "trends"),
            calledData(),
        )
        assertTrue("budgets ${month.monthValue} ${month.year} 4 own" in api.calls)

        api.failures["transactions"] = IOException()
        repository.refresh()
        assertTrue("asked by the user: the failure is shown", repository.error.value is IOException)
    }
}
