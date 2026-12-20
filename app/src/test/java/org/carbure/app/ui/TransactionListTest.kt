package org.carbure.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.carbure.app.FakeCarbureApi
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.UserAccess
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.transaction.TransactionList
import org.carbure.app.features.transaction.TransactionUiState.Companion.ALL_CATEGORIES
import org.carbure.app.features.transaction.TransactionViewModel
import org.carbure.app.features.transaction.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class TransactionListTest : ScreenTest() {

    private val api = FakeCarbureApi().apply {
        categories = listOf(
            Category(1, "Groceries", icon = "cart", color = "orange"),
            Category(2, "Salary", type = "CREDIT", icon = "star", color = "green"),
        )
        transactions = listOf(
            Transaction(1, rdate = "2026-03-02", label = "Supermarket", category = 1, amount = -42.5),
            Transaction(2, rdate = "2026-03-01", label = "Salary March", category = 2, amount = 2150.0, pointed = 1),
        )
    }
    private val repository = CarbureRepository(api)

    private fun viewModel(): TransactionViewModel {
        runBlocking {
            repository.loadCategories()
            repository.loadTransactions(YearMonth.of(2026, 3))
        }
        return TransactionViewModel(repository, UserAccess())
    }

    @Test
    fun `the transactions of the month are listed, and open on tap`() {
        var opened: Int? = null
        val viewModel = viewModel()
        setScreen {
            TransactionList(
                categoryId = ALL_CATEGORIES,
                onTransactionClick = { opened = it },
                contentBottomPadding = 0.dp,
                viewModel = viewModel,
            )
        }
        screenshot("transactions")

        compose.onNodeWithContentDescription("Transaction list").assertIsDisplayed()
        compose.onNodeWithContentDescription("Salary March", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Supermarket", substring = true).performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `a category shows only its transactions, in the dark theme too`() {
        val viewModel = viewModel()
        setScreen(darkTheme = true) {
            TransactionList(categoryId = 1, onTransactionClick = {}, contentBottomPadding = 0.dp, viewModel = viewModel)
        }
        screenshot("transactions_category_dark")

        compose.onNodeWithContentDescription("Supermarket", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Salary March", substring = true).assertDoesNotExist()
    }

    @Test
    fun `an empty month says so`() {
        api.transactions = emptyList()
        val viewModel = viewModel()
        setScreen {
            TransactionList(
                categoryId = ALL_CATEGORIES,
                onTransactionClick = {},
                contentBottomPadding = 0.dp,
                viewModel = viewModel,
            )
        }

        compose.onNodeWithText("No transactions").assertIsDisplayed()
    }
}
