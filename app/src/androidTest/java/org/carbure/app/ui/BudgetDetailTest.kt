package org.carbure.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.carbure.app.FakeCarbureApi
import org.carbure.app.core.data.UserAccess
import org.carbure.app.features.budget.BudgetDetailScreen
import org.carbure.app.features.budget.BudgetViewModel
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.model.Category
import org.carbure.app.testRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetDetailTest : ScreenTest() {

    private val own = Budget(1, consummed = 12.0, net = -12.0, own = true)
    private val repository = testRepository(
        FakeCarbureApi().apply {
            categories = listOf(
                Category(1, "Food", icon = "cart", color = "green"),
                Category(2, "Bakery", icon = "cart", parentCategory = 1),
            )
            budgets = listOf(Budget(1, budget = 60.0, consummed = 52.0, net = -52.0))
            subBudgets = listOf(own, Budget(2, budget = 60.0, consummed = 40.0, net = -40.0))
        },
    )

    @Test
    fun theTransactionsPutOnTheParentItselfAreListedWithItsSubBudgets() {
        runBlocking {
            repository.loadCategories()
            repository.loadBudgets(repository.selectedMonth.value)
        }
        var opened: Budget? = null
        val viewModel = BudgetViewModel(repository, UserAccess())
        setScreen {
            BudgetDetailScreen(
                budgetId = 1,
                onBack = {},
                onSubBudgetClick = { opened = it },
                onTransactionClick = {},
                contentBottomPadding = 0.dp,
                viewModel = viewModel,
            )
        }

        compose.onNodeWithContentDescription("Bakery", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Food (no sub-category)", substring = true).performClick()

        assertEquals(own, opened)
    }
}
