package org.carbure.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.carbure.app.features.budget.BudgetEditor
import org.carbure.app.features.budget.model.Budget
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetEditorTest : ScreenTest() {

    private var applied: Pair<Double, String?>? = null

    private fun edit(budget: Budget, showsNote: Boolean = true) = setScreen {
        BudgetEditor(budget, "Groceries", showsNote, onCancel = {}, onApply = { amount, note ->
            applied = amount to note
        })
    }

    private fun apply() = compose.onNodeWithText("Apply").performScrollTo().assertIsEnabled().performClick()

    @Test
    fun aParentCategoryChoosesBetweenTheSumAndItsOwnAmount() {
        edit(Budget(1, budget = 500.0, mode = "children", children = 2, childrenBudget = 500.0))
        compose.onNodeWithText("Sum of the sub-categories (€500)").assertIsSelected()
        compose.onNodeWithText("Budget amount").assertDoesNotExist()

        compose.onNodeWithText("Set amount").performClick()
        compose.onNodeWithText("Apply").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Budget amount").performScrollTo().performTextInput("450")
        apply()
        assertEquals(450.0 to null, applied)

        compose.onNodeWithText("Sum of the sub-categories (€500)").performScrollTo().performClick()
        apply()
        assertEquals(0.0 to null, applied)
    }

    @Test
    fun anOlderServerHasNoNote() {
        edit(Budget(1, budget = 80.0), showsNote = false)
        compose.onNodeWithText("Note").assertDoesNotExist()
        apply()
        assertEquals(80.0 to null, applied)
    }

    @Test
    fun aBudgetCanBeRemovedAndGetANote() {
        edit(Budget(1, budget = 80.0))
        compose.onNodeWithText("Sum of the sub-categories", substring = true).assertDoesNotExist()

        compose.onNodeWithText("No budget for this category").assertIsDisplayed().assertIsOff().performClick()
        compose.onNodeWithText("Note").performScrollTo().performTextInput("School canteen")
        apply()

        assertEquals(0.0 to "School canteen", applied)
    }
}
