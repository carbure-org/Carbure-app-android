package org.carbure.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.carbure.app.features.budget.BudgetRow
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.category.model.Category
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetRowTest : ScreenTest() {

    private val categories = CategoryTree(
        listOf(
            Category(1, "Groceries", icon = "cart", color = "orange"),
            Category(2, "Leisure", icon = "star", color = "blue"),
            Category(3, "Shopping", icon = "bag", color = "pink"),
        ),
    )

    private fun showBudgets(darkTheme: Boolean = false, onClick: (Int) -> Unit = {}) = setScreen(darkTheme) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Budget(1, budget = 400.0, consummed = 250.0, progress = 62.5),
                Budget(2, budget = 100.0, consummed = 130.0, progress = 130.0),
                Budget(3, consummed = 80.0),
            ).forEach { budget -> BudgetRow(budget, categories, onClick = { onClick(budget.id) }) }
        }
    }

    @Test
    fun `a budget reads its use, and opens on tap`() {
        var opened: Int? = null
        showBudgets { opened = it }
        screenshot("budgets")

        compose.onNodeWithContentDescription("Groceries, 250 euros spent of 400 euros, 63 percent used")
            .assertIsDisplayed()
            .performClick()
        compose.onNodeWithContentDescription("Shopping", substring = true).assertIsDisplayed()

        assertEquals(1, opened)
    }

    @Test
    fun `the budgets in the dark theme`() {
        showBudgets(darkTheme = true)
        screenshot("budgets_dark")
    }
}
