package org.carbure.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.shared.UiText
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.components.rememberSyncedTextFieldState
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** The scrolling content of a screen of My profile, as the settings. */
@Composable
internal fun ProfileColumn(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .readableWidth()
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        content = content,
    )
}

/** A field of a form of My profile; a [KeyboardType.Password] field hides what is typed. */
@Composable
internal fun ProfileField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    supportingText: String? = null,
) {
    val modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    if (keyboardType == KeyboardType.Password) {
        OutlinedSecureTextField(
            state = rememberSyncedTextFieldState(value, onValueChange),
            label = { Text(label) },
            supportingText = supportingText?.let { { Text(it) } },
            modifier = modifier,
        )
        return
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            autoCorrectEnabled = keyboardType == KeyboardType.Text,
        ),
        modifier = modifier,
    )
}

/** A row turning a setting on or off, read by TalkBack as a switch named [description]. */
@Composable
internal fun SwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    description: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val state = stringResource(if (checked) R.string.on else R.string.off)
    GroupedRow(
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        modifier = Modifier.semantics(mergeDescendants = true) {
            role = Role.Switch
            contentDescription = description
            stateDescription = state
        },
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = CarbureColors.Pink),
        )
    }
}

/** A row showing a value, which a tap changes. */
@Composable
internal fun ValueRow(title: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    GroupedRow(onClick = onClick, enabled = enabled, onClickLabel = stringResource(R.string.edit)) {
        Text(title, modifier = Modifier.weight(1f))
        Text(value, color = secondaryText)
    }
}

/** Result of the last change of a screen: in red when it failed. */
@Composable
internal fun ResultText(message: UiText?, failed: Boolean) {
    message ?: return
    Text(
        message.asString(),
        style = CarbureText.detail,
        color = if (failed) CarbureColors.Red else secondaryText,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** Asks to confirm an action that cannot be undone, such as a removal. */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(confirm, color = CarbureColors.Red) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
