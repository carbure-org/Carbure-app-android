package org.carbure.app.features.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.shared.monthOnlyName
import java.time.YearMonth

/** Offers to copy the budgets of [source], the previous month, to the one shown, once confirmed. */
@Composable
fun BudgetCopyButton(source: YearMonth, onCopy: (overwrite: Boolean) -> Unit, modifier: Modifier = Modifier) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { isChoosing = true }, modifier = modifier.fillMaxWidth()) {
        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.budget_copy_button, source.monthOnlyName()))
    }
    if (isChoosing) {
        CopyDialog(
            source,
            onConfirm = { overwrite ->
                isChoosing = false
                onCopy(overwrite)
            },
            onDismiss = { isChoosing = false },
        )
    }
}

@Composable
private fun CopyDialog(source: YearMonth, onConfirm: (overwrite: Boolean) -> Unit, onDismiss: () -> Unit) {
    var overwrite by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.budget_copy_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.budget_copy_help, source.monthOnlyName()))
                Column(Modifier.selectableGroup()) {
                    ChoiceRow(stringResource(R.string.budget_copy_missing), !overwrite) { overwrite = false }
                    ChoiceRow(stringResource(R.string.budget_copy_overwrite), overwrite) { overwrite = true }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(overwrite) }) { Text(stringResource(R.string.budget_copy_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
