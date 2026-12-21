package org.carbure.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.features.login.EnrollmentSection
import org.carbure.app.features.login.RecoveryCodesDialog
import org.carbure.app.features.profile.model.MfaStatus
import org.carbure.app.shared.components.FailureState
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.components.LoadingState
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** Two-factor authentication of the account: its status, its setup, recovery codes and disabling. */
@Composable
fun MfaScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: MfaViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ScreenScaffold(title = stringResource(R.string.profile_mfa), onBack = onBack, modifier = modifier) { padding ->
        val status = state.status
        when {
            status == null && state.isLoading -> Box(Modifier.padding(padding)) {
                LoadingState(
                    stringResource(R.string.loading_data),
                )
            }

            status == null -> Box(Modifier.padding(padding)) {
                FailureState(
                    Icons.Filled.Lock,
                    state.loadError?.asString().orEmpty(),
                    stringResource(R.string.retry),
                    viewModel::load,
                )
            }

            else -> ProfileColumn(padding) {
                MfaStatusSection(
                    status,
                    onSetup = viewModel::startSetup,
                    onAsk = viewModel::ask,
                    enabled = !state.isBusy,
                )
                ResultText(
                    state.message ?: state.error.takeIf { state.setup == null && state.action == null },
                    failed = state.message == null,
                )
            }
        }
    }
    MfaCodeDialog(state, viewModel::onCodeChange, viewModel::submit, viewModel::cancel)
    if (state.recoveryCodes.isNotEmpty()) RecoveryCodesDialog(state.recoveryCodes, onDone = viewModel::codesKept)
}

@Composable
private fun MfaStatusSection(status: MfaStatus, onSetup: () -> Unit, onAsk: (MfaAction) -> Unit, enabled: Boolean) {
    val help = stringResource(if (status.required) R.string.mfa_required_help else R.string.mfa_optional_help)
    GroupedSection(footer = help) {
        ValueRow(
            stringResource(R.string.profile_mfa),
            stringResource(if (status.enabled) R.string.mfa_on else R.string.mfa_off),
            enabled = false,
        ) {}
        GroupedDivider()
        if (status.enabled) {
            GroupedRow {
                Text(
                    pluralStringResource(
                        R.plurals.mfa_recovery_left,
                        status.recoveryCodesLeft,
                        status.recoveryCodesLeft,
                    ),
                    color = secondaryText,
                )
            }
            GroupedDivider()
            ActionRow(stringResource(R.string.mfa_renew_codes), enabled) { onAsk(MfaAction.RenewCodes) }
            GroupedDivider()
            ActionRow(stringResource(R.string.mfa_disable), enabled, destructive = true) { onAsk(MfaAction.Disable) }
        } else {
            ActionRow(stringResource(R.string.mfa_setup), enabled, onClick = onSetup)
        }
    }
}

@Composable
private fun ActionRow(title: String, enabled: Boolean, destructive: Boolean = false, onClick: () -> Unit) {
    GroupedRow(onClick = onClick, enabled = enabled) {
        Text(
            title,
            color = if (destructive) CarbureColors.Red else MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The code of the authenticator app: to finish its setup, or to confirm an action. */
@Composable
private fun MfaCodeDialog(
    state: MfaUiState,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    val setup = state.setup
    val action = state.action
    if (setup == null && action == null) return
    val title = when {
        setup != null -> R.string.mfa_enroll_title
        action == MfaAction.Disable -> R.string.mfa_disable_title
        else -> R.string.mfa_renew_codes
    }
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(title)) },
        text = { MfaCodeContent(state, onCodeChange) },
        confirmButton = {
            val confirm = when {
                setup != null -> R.string.mfa_enable
                action == MfaAction.Disable -> R.string.mfa_disable
                else -> R.string.mfa_verify
            }
            TextButton(onClick = onSubmit, enabled = state.canSubmit) {
                Text(
                    stringResource(confirm),
                    color = if (action == MfaAction.Disable) CarbureColors.Red else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

/** What the code confirms, then the code itself and why it was refused. */
@Composable
private fun MfaCodeContent(state: MfaUiState, onCodeChange: (String) -> Unit) {
    val setup = state.setup
    val disabling = state.action == MfaAction.Disable
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            setup != null -> EnrollmentSection(stringResource(R.string.mfa_enroll_profile), setup.secret, setup.otpauth)

            disabling -> Text(stringResource(R.string.mfa_disable_warning))

            else -> Text(
                stringResource(R.string.mfa_profile_code_help),
                style = CarbureText.detail,
                color = secondaryText,
            )
        }
        val label = if (disabling) R.string.mfa_code_or_recovery else R.string.profile_mfa_code
        OutlinedTextField(
            value = state.code,
            onValueChange = onCodeChange,
            label = { Text(stringResource(label)) },
            singleLine = true,
            enabled = !state.isBusy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )
        ResultText(state.error, failed = true)
    }
}
