package org.carbure.app.features.category

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.transaction.TransactionViewModel
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.components.EmptyState
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.playSuccessFeedback
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.forTheme

/**
 * Category tree used to recategorise a transaction. Picking a parent shows its children
 * in place; picking a leaf applies it and calls [onCompleted].
 */
@Composable
fun CategoryPickerScreen(
    transactionId: Int,
    onBack: () -> Unit,
    onCompleted: () -> Unit,
    contentBottomPadding: Dp,
    viewModel: TransactionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var parentCategory by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val tree = state.categories
    val categories = tree.children(parentCategory)
    val goUp = { parentCategory = tree.category(parentCategory).parentCategory }

    BackHandler(enabled = parentCategory != 0, onBack = goUp)

    val onSelect: (Category) -> Unit = { category ->
        if (tree.hasChildren(category)) {
            parentCategory = category.id
        } else {
            val transaction = state.transactions.firstOrNull { it.id == transactionId }
            if (transaction != null) {
                scope.launch {
                    if (viewModel.updateCategory(transaction, category.id)) {
                        view.playSuccessFeedback()
                        onCompleted()
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().readableWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (parentCategory != 0) goUp() else onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                if (parentCategory ==
                    0
                ) {
                    stringResource(R.string.select_category)
                } else {
                    tree.category(parentCategory).name
                },
                style = CarbureText.headline,
            )
        }

        if (categories.isEmpty()) {
            EmptyState(icon = Icons.Filled.Category, message = stringResource(R.string.no_categories))
            return@Column
        }

        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            contentPadding = PaddingValues(bottom = contentBottomPadding + bottomInset),
        ) {
            items(categories, key = { it.id }) { category ->
                Column(Modifier.readableWidth()) {
                    CategoryRow(category = category, tree = tree, onClick = { onSelect(category) })
                    HorizontalDivider(Modifier.padding(start = 56.dp))
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(category: Category, tree: CategoryTree, onClick: () -> Unit) {
    val color = tree.color(category).forTheme()
    val hint = stringResource(
        if (tree.hasChildren(category)) R.string.shows_subcategories else R.string.selects_category,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics {
                onClick(label = hint) {
                    onClick()
                    true
                }
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            CategoryIcons.forSymbol(category.displayIcon),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(24.dp),
        )
        Text(category.name, style = CarbureText.categoryLabel, color = color)
    }
}
