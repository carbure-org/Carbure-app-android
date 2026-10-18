package org.carbure.app.features.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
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
import kotlin.math.roundToInt

/** Parses the editor field: a strictly positive whole number of euros, else null. */
fun parseBudgetAmount(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it > 0 }

/** Inline editor replacing the donut while the budget amount is being changed. */
@Composable
fun BudgetEditor(
    budget: Budget,
    categoryName: String,
    onCancel: () -> Unit,
    onApply: (Int) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(budget.budget.roundToInt().toString()) }
    val value = parseBudgetAmount(text)
    val focusRequester = remember { FocusRequester() }
    val editorLabel = stringResource(R.string.budget_editor_for, categoryName)
    val apply = { value?.let(onApply) }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Surface(
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 2.dp,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 16.dp)
            .semantics { contentDescription = editorLabel },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.edit_budget_title), style = CarbureText.headline, modifier = Modifier.semantics { heading() })
            Text(
                stringResource(R.string.current_format, AmountFormatter.wholeCurrency(budget.budget)),
                style = CarbureText.detail,
                color = secondaryText,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit) },
                placeholder = { Text("0") },
                label = { Text(stringResource(R.string.budget_amount)) },
                singleLine = true,
                isError = text.isNotEmpty() && value == null,
                supportingText = if (text.isNotEmpty() && value == null) {
                    { Text(stringResource(R.string.invalid_whole_number), color = CarbureColors.Red) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { apply() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            Row {
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.cancel), color = secondaryText)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { apply() },
                    enabled = value != null,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CarbureColors.Blue),
                ) {
                    Text(stringResource(R.string.apply))
                }
            }
        }
    }
}
