package org.carbure.app

import org.carbure.app.core.data.ChangeTracker
import org.carbure.app.core.data.DataChangeReport
import org.carbure.app.core.data.DataKind
import org.carbure.app.core.data.DataKind.Budgets
import org.carbure.app.core.data.DataKind.Categories
import org.carbure.app.core.data.DataKind.Transactions
import org.carbure.app.core.data.Dataset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The change markers of the server: headers, known versions and data to reload. */
class DataChangesTest {

    private val tracker = ChangeTracker()

    private fun receive(vararg versions: Pair<DataKind, Int>, changed: Set<DataKind> = emptySet()) =
        tracker.receive(DataChangeReport(mapOf(*versions), changed))

    @Test
    fun `the headers give the versions and the kinds bumped by the request`() {
        assertEquals(
            DataChangeReport(mapOf(Budgets to 97, Transactions to 1835), setOf(Budgets, DataKind.Insights)),
            DataChangeReport.parse("budgets=97, transactions=1835", "budgets, insights"),
        )
    }

    @Test
    fun `unknown kinds and malformed items are skipped, and no version is no report`() {
        assertEquals(
            DataChangeReport(mapOf(Categories to 3)),
            DataChangeReport.parse("boats=4,categories=3,budgets,tags=x,=2,", "boats"),
        )
        assertNull(DataChangeReport.parse(null, null))
        assertNull(DataChangeReport.parse("", "budgets"))
    }

    @Test
    fun `the first versions seen are those of the loaded data, a later one is a change`() {
        receive(Budgets to 4, Transactions to 10)
        assertEquals(emptySet<DataKind>(), tracker.moved.value)

        receive(Budgets to 5, Transactions to 10)
        assertEquals(setOf(Budgets), tracker.moved.value)

        receive(Transactions to 11)
        assertEquals("kept until they are taken", setOf(Budgets, Transactions), tracker.takeMoved())
        assertEquals(emptySet<DataKind>(), tracker.moved.value)
    }

    @Test
    fun `an own write reloads nothing, unless someone else wrote too`() {
        receive(Budgets to 4)

        receive(Budgets to 5, changed = setOf(Budgets))
        assertEquals(emptySet<DataKind>(), tracker.moved.value)

        receive(Budgets to 7, changed = setOf(Budgets))
        assertEquals(setOf(Budgets), tracker.moved.value)
    }

    @Test
    fun `an older version, from a late response, is ignored`() {
        receive(Budgets to 5)
        receive(Budgets to 4)
        receive(Budgets to 5)

        assertEquals(emptySet<DataKind>(), tracker.moved.value)
    }

    @Test
    fun `the ended session leaves nothing, even by a late response`() {
        receive(Budgets to 5)
        receive(Budgets to 6)
        val ended = tracker.session

        tracker.reset()
        tracker.receive(DataChangeReport(mapOf(Budgets to 900)), ended)
        receive(Budgets to 1)

        assertEquals("the versions of the new session are the first seen", emptySet<DataKind>(), tracker.moved.value)
    }

    @Test
    fun `each kind reloads the data computed from it, the categories first`() {
        assertEquals(Dataset.Categories, Dataset.affectedBy(setOf(Categories)).first())
        assertEquals(
            listOf(Dataset.Budgets, Dataset.SubBudgets, Dataset.Insights, Dataset.Trends),
            Dataset.affectedBy(setOf(Budgets)),
        )
        assertEquals(listOf(Dataset.Insights), Dataset.affectedBy(setOf(DataKind.Insights)))
        assertEquals(
            emptyList<Dataset>(),
            Dataset.affectedBy(setOf(DataKind.Accounts, DataKind.Settings, DataKind.Tags)),
        )
    }
}
