package org.carbure.app.features.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.shared.components.EmptyState
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.theme.secondaryText

/**
 * Transactions of a category (and its sub-categories), or of every category with
 * [TransactionUiState.ALL_CATEGORIES]; with [ownOnly], not those of its sub-categories. Used by budget details, and by
 * the transactions tab, which can also show only the recurring ones.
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
    val isTab = categoryId == TransactionUiState.ALL_CATEGORIES
    val transactions = remember(state, categoryId, ownOnly) {
        if (isTab) state.ofMonth() else state.filtered(categoryId, ownOnly)
    }
    val listLabel = stringResource(R.string.transaction_list)

    // With recurring series, their bar stays, to leave the filter
    if (transactions.isEmpty() && !(isTab && state.recurring.isNotEmpty())) {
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
        if (isTab && state.recurring.isNotEmpty()) {
            item(key = "recurring") {
                RecurringBar(state, viewModel::setRecurringOnly, Modifier.readableWidth())
            }
            if (transactions.isEmpty()) item(key = "empty") { NoTransactionLine(state.showsRecurringOnly) }
        }
        items(transactions, key = { it.id }) { transaction ->
            TransactionRow(
                transaction = transaction,
                categories = state.categories,
                onClick = { onTransactionClick(transaction.id) },
                modifier = Modifier.readableWidth(),
                isRecurring = state.isRecurring(transaction),
            )
        }
        if (isTab && state.showsRecurringOnly) expectedSeries(state)
    }
}

/** The recurring series not seen in the month, after the received ones. */
private fun LazyListScope.expectedSeries(state: TransactionUiState) {
    if (state.expected.isEmpty()) return
    item(key = "expected") { ExpectedHeader(state.isPastMonth, Modifier.readableWidth()) }
    items(state.expected) { series -> ExpectedRow(series, state.categories, Modifier.readableWidth()) }
}

@Composable
private fun NoTransactionLine(recurringOnly: Boolean) {
    Text(
        stringResource(if (recurringOnly) R.string.recurring_none_received else R.string.no_transactions),
        style = MaterialTheme.typography.bodyMedium,
        color = secondaryText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
    )
}
