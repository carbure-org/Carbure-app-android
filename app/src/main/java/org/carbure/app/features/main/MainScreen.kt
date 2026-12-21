package org.carbure.app.features.main

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.features.budget.BudgetTab
import org.carbure.app.features.insight.InsightScreen
import org.carbure.app.features.transaction.TransactionsTab
import org.carbure.app.shared.components.ContentWidth
import org.carbure.app.shared.components.glassPanel
import org.carbure.app.shared.monthName
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.groupedBackground

private object MainLayout {
    val headerPadding = 12.dp
    val tabBarHeight = 70.dp
    val tabBarRadius = 25.dp
    val tabBarPadding = 16.dp
    val tabBarBottomPadding = 8.dp

    /** Keeps the end of every list reachable above the floating tab bar. */
    val contentBottomPadding = tabBarHeight + tabBarBottomPadding * 2
    val tabIconSize = 24.dp
    val progressHeight = 3.dp
    const val ARROW_OPACITY = 0.4f
    const val TAB_SELECTED_SCALE = 1.05f
}

private enum class MainTab { Transactions, Budget, Insights }

/** Main screen, pulled down to refresh: the month header and the transactions, budgets and insights tabs. */
@OptIn(ExperimentalMaterial3Api::class) // PullToRefreshBox
@Composable
fun MainScreen(onOpenMenu: () -> Unit, modifier: Modifier = Modifier, viewModel: MainViewModel = hiltViewModel()) {
    val month by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val hidePointed by viewModel.hidePointed.collectAsStateWithLifecycle()
    val transactionCount by viewModel.transactionCount.collectAsStateWithLifecycle()
    val isDemo by viewModel.isDemo.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(MainTab.Transactions.ordinal) }
    val tabStates = rememberSaveableStateHolder()

    val snackbarHostState = remember { SnackbarHostState() }
    val errorText = error?.asString()
    val retryLabel = stringResource(R.string.retry)
    LaunchedEffect(errorText) {
        if (errorText == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = errorText,
            actionLabel = retryLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.retry() else viewModel.dismissError()
    }

    Box(modifier.fillMaxSize().background(groupedBackground)) {
        Column(Modifier.fillMaxSize()) {
            Header(
                monthLabel = month.monthName(),
                isDemo = isDemo,
                hidePointed = hidePointed,
                onMenu = onOpenMenu,
                onPrevious = viewModel::previousMonth,
                onNext = viewModel::nextMonth,
                onHidePointedChange = viewModel::setHidePointed,
            )
            LoadingBar(isLoading)
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                TabContent(MainTab.entries[selectedTab], tabStates, Modifier.fillMaxSize())
            }
        }

        TabBar(
            selected = MainTab.entries[selectedTab],
            transactionCount = transactionCount,
            onSelect = { selectedTab = it.ordinal },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = MainLayout.contentBottomPadding)
                .widthIn(max = ContentWidth.content),
        )
    }
}

@Composable
private fun Header(
    monthLabel: String,
    isDemo: Boolean,
    hidePointed: Boolean,
    onMenu: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onHidePointedChange: (Boolean) -> Unit,
) {
    val on = stringResource(R.string.on)
    val off = stringResource(R.string.off)
    val filterLabel = stringResource(R.string.filter_pointed)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CarbureColors.Pink)
            .statusBarsPadding()
            .padding(MainLayout.headerPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMenu) {
            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.menu), tint = Color.White)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onPrevious, modifier = Modifier.alpha(MainLayout.ARROW_OPACITY)) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowLeft,
                contentDescription = stringResource(R.string.previous_month),
                tint = Color.White,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                monthLabel,
                style = CarbureText.monthName,
                color = Color.White,
                modifier = Modifier.semantics { heading() },
            )
            if (isDemo) DemoBadge()
        }
        IconButton(onClick = onNext, modifier = Modifier.alpha(MainLayout.ARROW_OPACITY)) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowRight,
                contentDescription = stringResource(R.string.next_month),
                tint = Color.White,
            )
        }
        Spacer(Modifier.weight(1f))
        Switch(
            checked = hidePointed,
            onCheckedChange = onHidePointedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = CarbureColors.Orange,
                checkedThumbColor = Color.White,
                checkedBorderColor = Color.Transparent,
            ),
            modifier = Modifier.semantics {
                contentDescription = filterLabel
                stateDescription = if (hidePointed) on else off
            },
        )
    }
}

@Composable
private fun TabBar(
    selected: MainTab,
    transactionCount: Int,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(MainLayout.tabBarRadius)
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .widthIn(max = ContentWidth.content)
            .padding(horizontal = MainLayout.tabBarPadding, vertical = MainLayout.tabBarBottomPadding)
            .shadow(10.dp, shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), shape)
            .glassPanel(
                tint = CarbureColors.Pink,
                cornerRadius = MainLayout.tabBarRadius,
                baseOpacity = 0.03f,
                trailingBaseOpacity = 0.01f,
            )
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        TabItem(
            icon = Icons.Filled.LibraryAddCheck,
            title = pluralStringResource(R.plurals.transactions_tab, transactionCount, transactionCount),
            isSelected = selected == MainTab.Transactions,
            onClick = { onSelect(MainTab.Transactions) },
            modifier = Modifier.weight(1f),
        )
        TabItem(
            icon = Icons.Filled.Speed,
            title = stringResource(R.string.budget),
            isSelected = selected == MainTab.Budget,
            onClick = { onSelect(MainTab.Budget) },
            modifier = Modifier.weight(1f),
        )
        TabItem(
            icon = Icons.Filled.AutoAwesome,
            title = stringResource(R.string.insights),
            isSelected = selected == MainTab.Insights,
            onClick = { onSelect(MainTab.Insights) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TabItem(
    icon: ImageVector,
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (isSelected) CarbureColors.Pink else CarbureColors.Gray
    val scale by animateFloatAsState(
        if (isSelected) MainLayout.TAB_SELECTED_SCALE else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "tabScale",
    )

    Column(
        // Selectable: TalkBack says which tab is the selected one
        modifier = modifier.selectable(
            selected = isSelected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Tab,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(30.dp)) {
            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(MainLayout.tabIconSize).scale(scale),
            )
        }
        Text(
            title,
            style = CarbureText.detail,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Reminds that the figures on screen are sample data. */
@Composable
private fun DemoBadge() {
    Text(
        stringResource(R.string.demo_badge),
        style = CarbureText.caption2.copy(fontWeight = FontWeight.Bold),
        color = CarbureColors.Pink,
        modifier = Modifier
            .padding(top = 2.dp)
            .background(Color.White, CircleShape)
            .padding(horizontal = 8.dp, vertical = 1.dp),
    )
}

/** A thin progress bar while the month loads; its room is kept so the screen does not jump. */
@Composable
private fun LoadingBar(isLoading: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(MainLayout.progressHeight)) {
        if (isLoading) {
            LinearProgressIndicator(color = CarbureColors.Orange, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The screen of [tab]; each tab keeps its back stack and its scroll while another one is shown. */
@Composable
private fun TabContent(tab: MainTab, tabStates: SaveableStateHolder, modifier: Modifier = Modifier) {
    Box(modifier) {
        tabStates.SaveableStateProvider(tab.name) {
            when (tab) {
                MainTab.Transactions -> TransactionsTab(contentBottomPadding = MainLayout.contentBottomPadding)
                MainTab.Budget -> BudgetTab(contentBottomPadding = MainLayout.contentBottomPadding)
                MainTab.Insights -> InsightScreen(contentBottomPadding = MainLayout.contentBottomPadding)
            }
        }
    }
}
