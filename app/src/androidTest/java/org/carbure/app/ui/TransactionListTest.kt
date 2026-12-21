package org.carbure.app.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.carbure.app.FakeCarbureApi
import org.carbure.app.core.data.UserAccess
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.transaction.TransactionList
import org.carbure.app.features.transaction.TransactionUiState.Companion.ALL_CATEGORIES
import org.carbure.app.features.transaction.TransactionViewModel
import org.carbure.app.features.transaction.model.RecurringSeries
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.testRepository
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
    private val repository = testRepository(api)

    private fun viewModel(): TransactionViewModel {
        runBlocking {
            repository.loadCategories()
            repository.loadTransactions(YearMonth.of(2026, 3))
        }
        return TransactionViewModel(repository, UserAccess())
    }

    @Test
    fun theTransactionsOfTheMonthAreListedAndOpenOnTap() {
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

        compose.onNodeWithContentDescription("Transaction list").assertIsDisplayed()
        compose.onNodeWithContentDescription("Salary March", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Supermarket", substring = true).performClick()

        assertEquals(1, opened)
    }

    @Test
    fun aCategoryShowsOnlyItsTransactionsInTheDarkThemeToo() {
        val viewModel = viewModel()
        setScreen(darkTheme = true) {
            TransactionList(categoryId = 1, onTransactionClick = {}, contentBottomPadding = 0.dp, viewModel = viewModel)
        }

        compose.onNodeWithContentDescription("Supermarket", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Salary March", substring = true).assertDoesNotExist()
    }

    @Test
    fun onlyTheRecurringTransactionsThenTheMissingOnes() {
        api.recurring = listOf(
            RecurringSeries("Salary March", category = 2, amount = 2150.0, ids = listOf(2), status = "received"),
            RecurringSeries("Power", 1, amount = -84.5, average = -82.1, variable = true, day = 5, status = "expected"),
        )
        repository.selectMonth(YearMonth.of(2026, 3))
        val viewModel = viewModel()
        setScreen {
            TransactionList(ALL_CATEGORIES, onTransactionClick = {}, contentBottomPadding = 0.dp, viewModel = viewModel)
        }

        compose.onNodeWithText("2 recurring transactions").assertIsDisplayed()
        compose.onNodeWithText("1 received · 1 missing").assertIsDisplayed()
        compose.onNodeWithContentDescription("Recurring transaction", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Missing this month").assertDoesNotExist()

        compose.onNodeWithText("Only these").performClick()

        compose.onNodeWithContentDescription("Supermarket", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Salary March", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Missing this month").assertIsDisplayed()
        compose.onNodeWithText("around the 5").assertIsDisplayed()
        compose.onNodeWithText("≈", substring = true).assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun anEmptyMonthCanBePulledDownToRefresh() {
        api.transactions = emptyList()
        val viewModel = viewModel()
        var refreshes = 0
        setScreen {
            PullToRefreshBox(isRefreshing = false, onRefresh = { refreshes++ }) {
                TransactionList(
                    categoryId = ALL_CATEGORIES,
                    onTransactionClick = {},
                    contentBottomPadding = 0.dp,
                    viewModel = viewModel,
                )
            }
        }

        compose.onRoot().performTouchInput { swipeDown() }
        compose.waitForIdle()

        assertEquals(1, refreshes)
    }

    @Test
    fun anEmptyMonthSaysSo() {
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
