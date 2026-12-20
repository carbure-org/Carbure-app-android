package org.carbure.app.features.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.shared.components.EmptyState
import org.carbure.app.shared.components.readableWidth

/**
 * Transactions of a category (and its sub-categories), or of every category with
 * [TransactionUiState.ALL_CATEGORIES]; with [ownOnly], not those of its sub-categories. Used by the transactions tab and budget details.
 */
@Composable
fun TransactionList(
    categoryId: Int,
    onTransactionClick: (Int) -> Unit,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
    ownOnly: Boolean = false,
    viewModel: TransactionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val transactions = remember(state, categoryId, ownOnly) { state.filtered(categoryId, ownOnly) }
    val listLabel = stringResource(R.string.transaction_list)

    if (transactions.isEmpty()) {
        EmptyState(
            icon = Icons.Filled.Inbox,
            message = stringResource(R.string.no_transactions),
            // Scrollable, to be pulled down to refresh
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        )
        return
    }

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = modifier.fillMaxSize().semantics { contentDescription = listLabel },
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
            bottom = contentBottomPadding + bottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(transactions, key = { it.id }) { transaction ->
            TransactionRow(
                transaction = transaction,
                categories = state.categories,
                onClick = { onTransactionClick(transaction.id) },
                modifier = Modifier.readableWidth(),
            )
        }
    }
}
