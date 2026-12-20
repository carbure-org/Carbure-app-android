package org.carbure.app.features.budget

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ExpandCircleDown
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import org.carbure.app.R
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.transaction.TransactionDetailRoute
import org.carbure.app.features.transaction.TransactionList
import org.carbure.app.features.transaction.transactionDestinations
import org.carbure.app.shared.components.EmptyState
import org.carbure.app.shared.components.glassPanel
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.forTheme
import org.carbure.app.shared.theme.groupedBackground

/** Route of the budget list. */
@Serializable
data object BudgetListRoute

/** Route of the budget of a category. */
@Serializable
data class BudgetDetailRoute(val budgetId: Int)

private object BudgetLayout {
    val listSpacing = 10.dp
    val listPadding = 12.dp
    val buttonContainer = 36.dp
    val buttonIcon = 18.dp
    val buttonRadius = 12.dp
    val chevronSize = 24.dp
    const val BACKGROUND_TINT = 0.15f
    const val CHEVRON_COLLAPSED_ROTATION = 180f
}

/** The budget tab, with its own back stack. */
@Composable
fun BudgetTab(contentBottomPadding: Dp) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = BudgetListRoute) {
        composable<BudgetListRoute> {
            BudgetListScreen(
                onBudgetClick = { navController.navigate(BudgetDetailRoute(it)) },
                contentBottomPadding = contentBottomPadding,
            )
        }
        composable<BudgetDetailRoute> { entry ->
            BudgetDetailScreen(
                budgetId = entry.toRoute<BudgetDetailRoute>().budgetId,
                onBack = { navController.popBackStack() },
                onSubBudgetClick = { navController.navigate(BudgetDetailRoute(it)) },
                onTransactionClick = { navController.navigate(TransactionDetailRoute(it)) },
                contentBottomPadding = contentBottomPadding,
            )
        }
        transactionDestinations(navController, contentBottomPadding)
    }
}

/** Budgets of the month, the budgeted ones first, with their totals. */
@Composable
fun BudgetListScreen(
    onBudgetClick: (Int) -> Unit,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
    viewModel: BudgetViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val budgets = state.sortedBudgets

    if (budgets.isEmpty()) {
        EmptyState(
            icon = Icons.Filled.PieChart,
            message = stringResource(R.string.select_budget_line),
            // Scrollable, to be pulled down to refresh
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        )
        return
    }
    BudgetColumn(budgets, state, onBudgetClick, contentBottomPadding, modifier)
}

@Composable
private fun BudgetColumn(
    budgets: List<Budget>,
    state: BudgetUiState,
    onBudgetClick: (Int) -> Unit,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = BudgetLayout.listPadding,
            end = BudgetLayout.listPadding,
            top = BudgetLayout.listSpacing,
            bottom = contentBottomPadding + bottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(BudgetLayout.listSpacing),
    ) {
        items(budgets, key = { it.id }) { budget ->
            BudgetRow(
                budget = budget,
                categories = state.categories,
                onClick = { onBudgetClick(budget.id) },
                modifier = Modifier.readableWidth(),
            )
        }
    }
}

/** Budget of a category: its chart, its editor and the budgets of its sub-categories. */
@Composable
fun BudgetDetailScreen(
    budgetId: Int,
    onBack: () -> Unit,
    onSubBudgetClick: (Int) -> Unit,
    onTransactionClick: (Int) -> Unit,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
    viewModel: BudgetViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var lastKnown by remember { mutableStateOf<Budget?>(null) }
    val budget = state.budget(budgetId)?.also { lastKnown = it } ?: lastKnown
    val readOnly by viewModel.readOnly.collectAsStateWithLifecycle()
    val hasNotes by viewModel.hasNotes.collectAsStateWithLifecycle()
    var isEditing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(readOnly) { if (readOnly) isEditing = false }
    var graphExpanded by rememberSaveable { mutableStateOf(true) }
    val hasSubcategories = state.hasSubcategories(budgetId)

    LaunchedEffect(budgetId, hasSubcategories, state.month) {
        if (hasSubcategories) viewModel.loadSubBudgets(budgetId)
    }

    // The latest onBack, without restarting the effect when it changes
    val currentOnBack by rememberUpdatedState(onBack)
    if (budget == null) {
        LaunchedEffect(Unit) { currentOnBack() }
        return
    }

    val category = state.categories.category(budget.id)
    val categoryColor = state.categories.color(category).forTheme()

    Column(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(categoryColor.copy(alpha = BudgetLayout.BACKGROUND_TINT), groupedBackground),
                ),
            )
            .readableWidth(),
    ) {
        BudgetDetailBar(
            showsGraphToggle = !graphExpanded && !isEditing,
            readOnly = readOnly,
            onBack = onBack,
            onShowGraph = { graphExpanded = true },
            onEdit = { isEditing = !isEditing },
        )

        Column(Modifier.animateContentSize()) {
            when {
                isEditing -> BudgetEditor(
                    budget = budget,
                    categoryName = category.name,
                    showsNote = hasNotes,
                    onCancel = { isEditing = false },
                    onApply = { amount, note ->
                        viewModel.setBudget(budget.id, amount, note)
                        isEditing = false
                    },
                )

                graphExpanded -> ExpandedGraph(budget, state.categories, onCollapse = { graphExpanded = false })
            }
        }

        if (hasSubcategories) {
            val subBudgets = state.sortedSubBudgets(budgetId)
            BudgetColumn(subBudgets, state, onSubBudgetClick, contentBottomPadding, Modifier.weight(1f))
        } else {
            TransactionList(budget.id, onTransactionClick, contentBottomPadding, Modifier.weight(1f))
        }
    }
}

/** Back, the toggle bringing the graph back when it is folded, and the edition of the budget unless read-only. */
@Composable
private fun BudgetDetailBar(
    showsGraphToggle: Boolean,
    readOnly: Boolean,
    onBack: () -> Unit,
    onShowGraph: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(BudgetLayout.listPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(Icons.Filled.ChevronLeft, stringResource(R.string.back), onBack)
        Spacer(Modifier.weight(1f))
        if (showsGraphToggle) GraphToggle(expanded = false, onToggle = onShowGraph)
        Spacer(Modifier.weight(1f))
        if (readOnly) {
            Spacer(Modifier.size(BudgetLayout.buttonContainer))
        } else {
            GlassIconButton(Icons.Filled.Settings, stringResource(R.string.edit_budget), onEdit)
        }
    }
}

/** The graph of the budget, and the toggle folding it. */
@Composable
private fun ExpandedGraph(
    budget: Budget,
    categories: CategoryTree,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.fillMaxWidth()) {
        BudgetGraph(budget = budget, categories = categories)
        GraphToggle(expanded = true, onToggle = onCollapse)
    }
}

@Composable
private fun GraphToggle(expanded: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(
        if (expanded) 0f else BudgetLayout.CHEVRON_COLLAPSED_ROTATION,
        label = "chevron",
    )
    IconButton(onClick = onToggle) {
        Icon(
            Icons.Filled.ExpandCircleDown,
            contentDescription = stringResource(
                if (expanded) R.string.hide_budget_graph else R.string.show_budget_graph,
            ),
            tint = CarbureColors.Gray,
            modifier = Modifier.size(BudgetLayout.chevronSize).rotate(rotation),
        )
    }
}

@Composable
private fun GlassIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(BudgetLayout.buttonRadius)
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(BudgetLayout.buttonContainer)
            .shadow(4.dp, shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), shape)
            .glassPanel(CarbureColors.Gray, BudgetLayout.buttonRadius, 0.02f, 0.01f, borderWidth = 0.5.dp),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(BudgetLayout.buttonIcon))
    }
}
