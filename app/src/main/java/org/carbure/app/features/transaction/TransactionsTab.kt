package org.carbure.app.features.transaction

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import org.carbure.app.features.category.CategoryPickerScreen
import kotlinx.serialization.Serializable

/** Route of the transaction list. */
@Serializable
data object TransactionListRoute

/** Route of the detail of a transaction. */
@Serializable
data class TransactionDetailRoute(val transactionId: Int)

/** Route of the category picker of a transaction. */
@Serializable
data class CategoryPickerRoute(val transactionId: Int)

/** The transactions tab, with its own back stack like the iOS `NavigationStack`. */
@Composable
fun TransactionsTab(contentBottomPadding: Dp) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = TransactionListRoute) {
        composable<TransactionListRoute> {
            TransactionList(
                categoryId = TransactionUiState.ALL_CATEGORIES,
                onTransactionClick = { navController.navigate(TransactionDetailRoute(it)) },
                contentBottomPadding = contentBottomPadding,
            )
        }
        transactionDestinations(navController, contentBottomPadding)
    }
}

/** Transaction detail and recategorisation, reachable from any tab listing transactions. */
fun NavGraphBuilder.transactionDestinations(navController: NavHostController, contentBottomPadding: Dp) {
    composable<TransactionDetailRoute> { entry ->
        TransactionDetailScreen(
            transactionId = entry.toRoute<TransactionDetailRoute>().transactionId,
            onBack = { navController.popBackStack() },
            onCategorize = { navController.navigate(CategoryPickerRoute(it)) },
            contentBottomPadding = contentBottomPadding,
        )
    }
    composable<CategoryPickerRoute> { entry ->
        CategoryPickerScreen(
            transactionId = entry.toRoute<CategoryPickerRoute>().transactionId,
            onBack = { navController.popBackStack() },
            onCompleted = { navController.popBackStack<TransactionDetailRoute>(inclusive = true) },
            contentBottomPadding = contentBottomPadding,
        )
    }
}
