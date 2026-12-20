package org.carbure.app.features.login

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.os.PersistableBundle
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.network.MfaChallenge
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

private object MfaLayout {
    val spacing = 12.dp
    val progressSize = 18.dp
    val progressStroke = 2.dp
}

/** Second step of a two-factor login: the code of the authenticator app, registered first if needed. */
@Composable
fun MfaDialog(
    state: LoginUiState,
    challenge: MfaChallenge,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.mfa_title)) },
        text = { MfaContent(state, challenge, onCodeChange, onSubmit) },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = state.isMfaCodeValid && !state.isLoading) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        Modifier.size(MfaLayout.progressSize),
                        strokeWidth = MfaLayout.progressStroke,
                    )
                } else {
                    Text(stringResource(R.string.mfa_verify))
                }
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MfaContent(
    state: LoginUiState,
    challenge: MfaChallenge,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(MfaLayout.spacing),
    ) {
        if (challenge.kind == MfaChallenge.Kind.Enroll) {
            EnrollmentSection(stringResource(R.string.mfa_enroll_message), challenge.secret, challenge.otpauth)
        } else {
            Text(stringResource(R.string.mfa_code_prompt), style = CarbureText.detail, color = secondaryText)
        }
        OutlinedTextField(
            value = state.mfaCode,
            onValueChange = onCodeChange,
            label = { Text(stringResource(R.string.mfa_code)) },
            singleLine = true,
            enabled = !state.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            modifier = Modifier.fillMaxWidth(),
        )
        state.errorMessage?.let { Text(it.asString(), style = CarbureText.detail, color = CarbureColors.Red) }
    }
}

/** [message], then the secret to add to the authenticator app, typed or opened through its `otpauth://` link. */
@Composable
fun EnrollmentSection(message: String, secret: String?, otpauth: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MfaLayout.spacing)) {
        Text(message)
        secret?.let { secret ->
            SelectionContainer { Text(secret, fontFamily = FontFamily.Monospace) }
            CopyButton(secret, R.string.mfa_copy_key)
        }
        otpauth?.let { uri ->
            TextButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()))
                } catch (_: ActivityNotFoundException) {
                    // No authenticator app: the secret stays available to type
                }
            }) { Text(stringResource(R.string.mfa_open_authenticator)) }
        }
    }
}

/**
 * Copies a secret (two-factor key, recovery codes), marked sensitive: Android 13 and later
 * do not show it in the clipboard preview, nor in the keyboard suggestions.
 */
@Composable
private fun CopyButton(text: String, @StringRes label: Int) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    TextButton(onClick = {
        val clip = ClipData.newPlainText("Carbure", text).apply {
            description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, true) }
        }
        scope.launch { clipboard.setClipEntry(ClipEntry(clip)) }
    }) { Text(stringResource(label)) }
}

/** `ClipDescription.EXTRA_IS_SENSITIVE` of API 33, ignored by the older versions. */
private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

/** Recovery codes, shown once after the registration of the authenticator app. */
@Composable
fun RecoveryCodesDialog(codes: List<String>, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false),
        title = { Text(stringResource(R.string.mfa_recovery_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MfaLayout.spacing),
            ) {
                Text(stringResource(R.string.mfa_recovery_message))
                SelectionContainer {
                    Text(codes.joinToString("\n"), fontFamily = FontFamily.Monospace)
                }
                CopyButton(codes.joinToString("\n"), R.string.mfa_copy_codes)
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.mfa_recovery_done)) } },
    )
}
