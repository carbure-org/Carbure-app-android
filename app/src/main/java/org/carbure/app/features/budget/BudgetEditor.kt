package org.carbure.app.features.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** Inline editor replacing the donut while the budget is being changed, with its note when the server has it. */
@Composable
fun BudgetEditor(
    budget: Budget,
    categoryName: String,
    showsNote: Boolean,
    onCancel: () -> Unit,
    onApply: (amount: Double, note: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The budget the editor opened on: a reload meanwhile does not change what is being typed
    val initial = remember { BudgetDraft(budget) }
    var withoutAmount by rememberSaveable { mutableStateOf(initial.withoutAmount) }
    var amountText by rememberSaveable { mutableStateOf(initial.amountText) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    val draft = initial.copy(withoutAmount = withoutAmount, amountText = amountText, note = note)
    val editorLabel = stringResource(R.string.budget_editor_for, categoryName)
    val apply = { draft.amount?.let { onApply(it, draft.changedNote) } }

    Surface(
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 2.dp,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 16.dp)
            .semantics { contentDescription = editorLabel },
    ) {
        Column(
            // Scrolls when the keyboard leaves too little room
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.edit_budget_title),
                style = CarbureText.headline,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.current_format, budget.displayedAmount(AmountFormatter::wholeCurrency)),
                style = CarbureText.detail,
                color = secondaryText,
            )
            AmountChoice(budget, withoutAmount, onChange = { withoutAmount = it })
            if (!withoutAmount) {
                AmountField(
                    text = amountText,
                    isInvalid = draft.isAmountInvalid,
                    onTextChange = { amountText = it.filter(Char::isDigit) },
                )
            }
            if (showsNote) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(BudgetDraft.NOTE_LENGTH) },
                    label = { Text(stringResource(R.string.budget_note)) },
                    placeholder = { Text(stringResource(R.string.budget_note_placeholder)) },
                    minLines = NOTE_MIN_LINES,
                    maxLines = NOTE_MAX_LINES,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            EditorButtons(canApply = draft.amount != null, onCancel = onCancel, onApply = { apply() })
        }
    }
}

/** A text area, as in the portal: 3 lines shown, growing up to 6 (200 characters at most). */
private const val NOTE_MIN_LINES = 3
private const val NOTE_MAX_LINES = 6

/**
 * For a category with sub-categories, the sum of their budgets or an amount of its own;
 * for another one, a budget or none.
 */
@Composable
private fun AmountChoice(
    budget: Budget,
    withoutAmount: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (budget.children == 0) {
        Row(
            modifier.fillMaxWidth().toggleable(withoutAmount, role = Role.Checkbox, onValueChange = onChange)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = withoutAmount, onCheckedChange = null)
            Text(stringResource(R.string.budget_none), style = CarbureText.label)
        }
        return
    }
    Column(modifier.selectableGroup()) {
        val sum = AmountFormatter.wholeCurrency(budget.childrenBudget)
        ChoiceRow(stringResource(R.string.budget_use_children, sum), withoutAmount) { onChange(true) }
        ChoiceRow(stringResource(R.string.budget_set_amount), !withoutAmount) { onChange(false) }
        Text(
            stringResource(R.string.budget_children_help),
            style = CarbureText.caption2,
            color = secondaryText,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** One of the choices of a group, only one of which is selected. */
@Composable
internal fun ChoiceRow(text: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text, style = CarbureText.label)
    }
}

/** The amount, focused as soon as it is shown. */
@Composable
private fun AmountField(
    text: String,
    isInvalid: Boolean,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        placeholder = { Text("0") },
        label = { Text(stringResource(R.string.budget_amount)) },
        singleLine = true,
        isError = isInvalid,
        supportingText = if (isInvalid) {
            { Text(stringResource(R.string.invalid_whole_number), color = CarbureColors.Red) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
    )
}

@Composable
private fun EditorButtons(canApply: Boolean, onCancel: () -> Unit, onApply: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier) {
        TextButton(onClick = onCancel) {
            Text(stringResource(R.string.cancel), color = secondaryText)
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onApply,
            enabled = canApply,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CarbureColors.Blue),
        ) {
            Text(stringResource(R.string.apply))
        }
    }
}
