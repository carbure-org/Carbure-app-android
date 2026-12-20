package org.carbure.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.features.profile.model.NotificationSettings
import org.carbure.app.features.profile.model.NotificationSettings.Companion.BUDGET
import org.carbure.app.features.profile.model.NotificationSettings.Companion.EXPENSE
import org.carbure.app.features.profile.model.NotificationSettings.Companion.INSIGHT
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.components.FailureState
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.components.LoadingState
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText
import java.math.BigDecimal

/** Notifications of the account: the channels of each kind, and the alert thresholds. */
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ThresholdEdit?>(null) }
    val title = stringResource(R.string.profile_notifications)
    ScreenScaffold(title = title, onBack = onBack, modifier = modifier) { padding ->
        val settings = state.settings
        when {
            settings == null && state.isLoading -> Box(Modifier.padding(padding)) {
                LoadingState(
                    stringResource(R.string.loading_data),
                )
            }

            settings == null -> Box(Modifier.padding(padding)) {
                FailureState(
                    Icons.Filled.Notifications,
                    state.loadError?.asString().orEmpty(),
                    stringResource(R.string.retry),
                    viewModel::load,
                )
            }

            else -> ProfileColumn(padding) {
                ChannelsNotice(settings)
                ResultText(state.error, failed = true)
                KindsSection(settings, onChannelChange = viewModel::setChannel)
                if (EXPENSE in settings.kinds) {
                    GroupedSection(header = stringResource(kindName(EXPENSE))) {
                        ExpenseThreshold(settings) { editing = ThresholdEdit.Expense }
                    }
                }
                if (BUDGET in settings.kinds) {
                    GroupedSection(header = stringResource(kindName(BUDGET))) {
                        BudgetThresholds(settings, viewModel::setBudgetAll) { editing = it }
                    }
                }
            }
        }
    }
    val settings = state.settings
    val edit = editing
    if (settings != null && edit != null) {
        ThresholdDialog(settings, edit, onSave = viewModel::saveThreshold, onDismiss = { editing = null })
    }
}

@Composable
private fun ExpenseThreshold(settings: NotificationSettings, onEdit: () -> Unit) {
    val amount = settings.alertThreshold?.let(AmountFormatter::currency) ?: stringResource(R.string.alert_threshold_off)
    ValueRow(stringResource(R.string.alert_threshold), amount, onClick = onEdit)
}

@Composable
private fun BudgetThresholds(
    settings: NotificationSettings,
    onAllChange: (Boolean) -> Unit,
    onEdit: (ThresholdEdit) -> Unit,
) {
    val all = settings.budgetAll
    if (all != null) {
        val title = stringResource(R.string.budget_threshold_all)
        SwitchRow(title, all, enabled = true, description = title, onCheckedChange = onAllChange)
        GroupedDivider()
    }
    ValueRow(
        stringResource(R.string.budget_threshold),
        stringResource(R.string.percent_format, settings.budgetThreshold),
        enabled = all != false,
    ) { onEdit(ThresholdEdit.Budget) }
    settings.budgetThresholds?.let { thresholds ->
        thresholds.forEach { threshold ->
            GroupedDivider()
            ValueRow(
                settings.budgetName(threshold.category),
                stringResource(R.string.percent_format, threshold.threshold),
            ) {
                onEdit(ThresholdEdit.Category(threshold.category))
            }
        }
        if (settings.budgetsWithoutThreshold.isNotEmpty()) {
            GroupedDivider()
            ValueRow(stringResource(R.string.budget_threshold_add), "+") { onEdit(ThresholdEdit.Category(null)) }
        }
    }
}

internal fun kindName(kind: String): Int = when (kind) {
    "sync" -> R.string.notifications_kind_sync
    "rule" -> R.string.notifications_kind_rule
    EXPENSE -> R.string.notifications_kind_expense
    BUDGET -> R.string.notifications_kind_budget
    INSIGHT -> R.string.notifications_kind_insight
    "scam" -> R.string.notifications_kind_scam
    else -> R.string.notifications_kind_balance
}

/** Typing a threshold; a new one of a category also chooses its budget, an existing one can be removed. */
@Composable
private fun ThresholdDialog(
    settings: NotificationSettings,
    edit: ThresholdEdit,
    onSave: (ThresholdEdit, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initialThreshold(settings, edit)) }
    var category by remember {
        mutableStateOf((edit as? ThresholdEdit.Category)?.id ?: settings.budgetsWithoutThreshold.firstOrNull()?.id)
    }
    val isExpense = edit == ThresholdEdit.Expense
    val chosen = if (edit is ThresholdEdit.Category) ThresholdEdit.Category(category) else edit
    val canSave = (if (isExpense) alertThresholdOf(text) != null else budgetThresholdOf(text) != null) &&
        chosen != ThresholdEdit.Category(null)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(if (isExpense) R.string.notifications_kind_expense else R.string.budget_threshold),
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (edit == ThresholdEdit.Category(null)) CategoryChoice(settings, category) { category = it }
                ThresholdField(text, isExpense) { text = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(chosen, if (isExpense) alertThresholdOf(text) else text)
                onDismiss()
            }, enabled = canSave) { Text(stringResource(R.string.profile_save)) }
        },
        dismissButton = {
            Row {
                if (edit is ThresholdEdit.Category && edit.id != null) {
                    TextButton(onClick = {
                        onSave(edit, null)
                        onDismiss()
                    }) { Text(stringResource(R.string.delete), color = CarbureColors.Red) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

/** The amount of a large expense, or the percentage of a budget, with its help or its error. */
@Composable
private fun ThresholdField(text: String, isExpense: Boolean, onTextChange: (String) -> Unit) {
    val valid = if (isExpense) alertThresholdOf(text) != null else budgetThresholdOf(text) != null
    val help = when {
        isExpense -> if (valid) R.string.alert_threshold_help else R.string.alert_threshold_invalid
        else -> if (valid) R.string.budget_threshold_help else R.string.budget_threshold_invalid
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text(stringResource(if (isExpense) R.string.alert_threshold else R.string.budget_threshold)) },
            placeholder = if (isExpense) ({ Text(stringResource(R.string.alert_threshold_off)) }) else null,
            suffix = { Text(if (isExpense) AmountFormatter.currencySymbol else "%") },
            singleLine = true,
            isError = !valid,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isExpense) KeyboardType.Decimal else KeyboardType.Number,
            ),
        )
        Text(stringResource(help), style = CarbureText.detail, color = if (valid) secondaryText else CarbureColors.Red)
    }
}

/** The budgets without a threshold of their own, one to choose. */
@Composable
private fun CategoryChoice(settings: NotificationSettings, selected: Int?, onSelect: (Int) -> Unit) {
    Text(stringResource(R.string.budget_threshold_category), style = CarbureText.label)
    settings.budgetsWithoutThreshold.forEach { budget ->
        Row(
            Modifier.fillMaxWidth().selectable(selected = budget.id == selected, role = Role.RadioButton) {
                onSelect(
                    budget.id,
                )
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = budget.id == selected, onClick = null)
            Text(budget.name, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

private fun initialThreshold(settings: NotificationSettings, edit: ThresholdEdit): String = when (edit) {
    ThresholdEdit.Expense -> settings.alertThreshold?.let {
        BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()
    }.orEmpty()

    ThresholdEdit.Budget -> settings.budgetThreshold.toString()

    is ThresholdEdit.Category -> {
        val own = settings.budgetThresholds?.firstOrNull { it.category == edit.id }?.threshold
        (own ?: settings.budgetThreshold).toString()
    }
}
