package org.carbure.app

import kotlinx.serialization.json.Json
import org.carbure.app.core.network.NetworkModule
import org.carbure.app.features.budget.BudgetDraft
import org.carbure.app.features.budget.displayedAmount
import org.carbure.app.features.budget.model.Budget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the budget editor shows and saves. */
class BudgetDraftTest {

    private val sum = Budget(1, budget = 500.0, mode = "children", children = 2, childrenBudget = 500.0)
    private val json: Json = NetworkModule.provideJson()

    @Test
    fun `the server tells how the budget is computed, and its note`() {
        val budget = json.decodeFromString<Budget>(
            """{"id": 1, "budget": "500.00", "budget_mode": "children", "children": 2,
                "children_budget": 500, "note": null}""",
        )
        assertEquals(sum, budget)
        assertTrue(budget.isSumOfChildren)

        val own = json.decodeFromString<Budget>("""{"id": 2, "budget_mode": "own", "note": "canteen"}""")
        assertFalse(own.isSumOfChildren)
        assertEquals("canteen", own.note)
    }

    @Test
    fun `a sum is marked`() {
        assertEquals("Σ 500", sum.displayedAmount { it.toInt().toString() })
        assertEquals("80", Budget(2, budget = 80.0).displayedAmount { it.toInt().toString() })
    }

    @Test
    fun `the sum of the sub-categories is preselected, and saved as no amount`() {
        val draft = BudgetDraft(sum)
        assertTrue(draft.withoutAmount)
        assertEquals(0.0, draft.amount)

        val overridden = draft.copy(withoutAmount = false)
        assertNull("no amount typed yet", overridden.amount)
        assertFalse(overridden.isAmountInvalid)
        assertEquals(450.0, overridden.copy(amountText = "450").amount)
    }

    @Test
    fun `an amount of its own is preselected, and can go back to the sum or to none`() {
        val draft = BudgetDraft(Budget(1, budget = 300.0, children = 2, childrenBudget = 500.0))
        assertFalse(draft.withoutAmount)
        assertEquals("300", draft.amountText)
        assertEquals(0.0, draft.copy(withoutAmount = true).amount)
    }

    @Test
    fun `an amount left as it is keeps its cents`() {
        val draft = BudgetDraft(Budget(1, budget = 12.5))
        assertEquals("13", draft.amountText)
        assertEquals(12.5, draft.copy(note = "new").amount)
        assertEquals(14.0, draft.copy(amountText = "14").amount)
    }

    @Test
    fun `zero is refused as an amount`() {
        val draft = BudgetDraft(Budget(1)).copy(amountText = "0")
        assertNull(draft.amount)
        assertTrue(draft.isAmountInvalid)
    }

    @Test
    fun `the note is saved only when it changed, empty to remove it`() {
        val draft = BudgetDraft(Budget(1, note = "canteen"))
        assertNull(draft.changedNote)
        assertNull(draft.copy(note = " canteen ").changedNote)
        assertEquals("", draft.copy(note = " ").changedNote)
        assertEquals("holiday club", draft.copy(note = "holiday club").changedNote)
        assertNull(BudgetDraft(Budget(1)).changedNote)
    }
}
