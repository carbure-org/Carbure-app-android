package org.carbure.app.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.carbure.app.R
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.features.login.InsecureServerWarning
import org.carbure.app.features.login.ServerCheck
import org.carbure.app.features.login.ServerCheckStatus
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.playSuccessFeedback
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

private const val TOAST_DURATION_MS = 2_000L

/** Settings: the server, the biometric login, the notifications and the display theme. */
@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val serverCheck by viewModel.serverCheck.collectAsStateWithLifecycle()
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    var showToast by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshBiometricAvailability() }
    LaunchedEffect(Unit) {
        viewModel.saved.collect {
            focusManager.clearFocus()
            view.playSuccessFeedback()
            showToast = true
        }
    }
    LaunchedEffect(showToast) {
        if (showToast) {
            delay(TOAST_DURATION_MS)
            showToast = false
        }
    }
    LaunchedEffect(state.pushTestResult) {
        if (state.pushTestResult == PushTestResult.Success) view.playSuccessFeedback()
    }

    ScreenScaffold(title = stringResource(R.string.settings), onBack = onBack, modifier = modifier) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .readableWidth()
                    .padding(16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                ServerSection(state, serverCheck, viewModel::onUrlChange, viewModel::testServer, viewModel::save)
                BiometricSection(state, viewModel::setBiometricEnabled)
                NotificationsSection(state, viewModel::sendTestPush)
                ResetSection(state, viewModel::resetToDefault)
            }
            state.pendingServerUrl?.let { url ->
                ServerChangeDialog(url, viewModel::confirmServerChange, viewModel::dismissServerChange)
            }
            AnimatedVisibility(
                visible = showToast,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
            ) {
                SavedToast()
            }
        }
    }
}

@Composable
private fun ServerSection(
    state: SettingsUiState,
    check: ServerCheck,
    onUrlChange: (String) -> Unit,
    onTest: () -> Unit,
    onSave: () -> Unit,
) {
    val isCurrentServer = state.editedUrl == state.serverUrl
    GroupedSection(
        header = stringResource(R.string.server_configuration),
        footer = stringResource(R.string.server_description),
    ) {
        GroupedRow {
            Icon(Icons.Filled.Dns, contentDescription = null, tint = CarbureColors.Blue)
            TextField(
                value = state.editedUrl,
                onValueChange = onUrlChange,
                placeholder = { Text(stringResource(R.string.server_url_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onDone = { onSave() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            // The address in the field is the one in use
            if (isCurrentServer) {
                val label = stringResource(R.string.current_server)
                Box(
                    Modifier
                        .size(10.dp)
                        .background(CarbureColors.Green, CircleShape)
                        .semantics { contentDescription = label },
                )
            }
        }
        // While another address is typed, the one in use stays in sight
        if (!isCurrentServer) CurrentServerLine(state.serverUrl)
        if (state.showInvalidUrl) InvalidUrlLine()
        val statusModifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
        InsecureServerWarning(state.editedUrl, statusModifier)
        ServerCheckStatus(check, statusModifier)
        if (state.isEditedUrlValid) {
            GroupedDivider()
            ServerTestRow(isChecking = check == ServerCheck.Checking, onTest)
        }
        if (state.canSave) {
            GroupedDivider()
            SaveRow(onSave)
        }
    }
}

@Composable
private fun InvalidUrlLine() {
    Row(
        Modifier.padding(start = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            tint = CarbureColors.Red,
            modifier = Modifier.size(14.dp),
        )
        Text(stringResource(R.string.invalid_url), style = CarbureText.detail, color = CarbureColors.Red)
    }
}

@Composable
private fun SaveRow(onSave: () -> Unit) {
    GroupedRow(onClick = onSave) {
        Spacer(Modifier.weight(1f))
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CarbureColors.Blue)
        Text(
            stringResource(R.string.save_changes),
            color = CarbureColors.Blue,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ServerTestRow(isChecking: Boolean, onTest: () -> Unit) {
    GroupedRow(onClick = onTest, enabled = !isChecking) {
        if (isChecking) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = CarbureColors.Blue)
        }
        Text(stringResource(if (isChecking) R.string.server_testing else R.string.server_test_connection))
    }
}

@Composable
private fun CurrentServerLine(serverUrl: String) {
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(R.string.current_server), style = CarbureText.label, color = secondaryText)
        Text(serverUrl, style = CarbureText.detail, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
    }
}

@Composable
private fun BiometricSection(state: SettingsUiState, onToggle: (Boolean) -> Unit) {
    GroupedSection(
        header = stringResource(R.string.security),
        footer = if (state.biometricAvailable) stringResource(R.string.biometric_description) else null,
    ) {
        if (state.biometricAvailable) {
            GroupedRow(onClick = { onToggle(!state.biometricEnabled) }) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = CarbureColors.Blue)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.biometrics))
                    Text(stringResource(R.string.biometric_auth), style = CarbureText.detail, color = secondaryText)
                }
                Switch(
                    checked = state.biometricEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = CarbureColors.Pink),
                )
            }
        } else {
            GroupedRow {
                Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = secondaryText)
                Text(stringResource(R.string.biometric_not_available), style = CarbureText.label, color = secondaryText)
            }
        }
    }
}

@Composable
private fun NotificationsSection(state: SettingsUiState, onTestPush: () -> Unit) {
    GroupedSection(
        header = stringResource(R.string.notifications),
        footer = stringResource(
            when {
                state.hasDeviceToken && !state.serverSendsPush -> R.string.notifications_push_unavailable
                state.hasDeviceToken -> R.string.test_push_description
                state.pushConfigured -> R.string.push_not_available_description
                else -> R.string.push_not_configured_description
            },
        ),
    ) {
        if (state.hasDeviceToken) {
            val sendsPush = state.serverSendsPush
            GroupedRow(onClick = onTestPush, enabled = !state.isSendingPush && sendsPush) {
                Icon(
                    Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = if (sendsPush) CarbureColors.Orange else secondaryText,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.test_push),
                        color = if (sendsPush) Color.Unspecified else secondaryText,
                    )
                    when {
                        state.isSendingPush -> Text(
                            stringResource(R.string.sending),
                            style = CarbureText.detail,
                            color = secondaryText,
                        )

                        state.pushTestResult == PushTestResult.Success ->
                            Text(
                                stringResource(R.string.push_sent),
                                style = CarbureText.detail,
                                color = CarbureColors.Green,
                            )

                        state.pushTestResult is PushTestResult.Failure ->
                            Text(
                                state.pushTestResult.message.asString(),
                                style = CarbureText.detail,
                                color = CarbureColors.Red,
                            )
                    }
                }
                if (state.isSendingPush) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        } else {
            GroupedRow {
                Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = secondaryText)
                Text(stringResource(R.string.push_not_available), color = secondaryText)
            }
        }
    }
}

@Composable
private fun ResetSection(state: SettingsUiState, onReset: () -> Unit) {
    val color = if (state.isDefaultServer) secondaryText else CarbureColors.Red
    GroupedSection(footer = stringResource(R.string.reset_description)) {
        GroupedRow(onClick = onReset, enabled = !state.isDefaultServer) {
            Icon(Icons.Filled.Restore, contentDescription = null, tint = color)
            Text(stringResource(R.string.reset_to_default), color = color)
        }
    }
}

@Composable
private fun SavedToast() {
    Surface(shape = CircleShape, shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CarbureColors.Green)
            Text(stringResource(R.string.settings_saved), style = CarbureText.label, fontWeight = FontWeight.Medium)
        }
    }
}

/** Confirms a change of server: the user is signed out and the saved password forgotten. */
@Composable
private fun ServerChangeDialog(url: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val host = ServerConfiguration.httpUrl(url)?.host ?: url
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.server_change_title)) },
        text = { Text(stringResource(R.string.server_change_message, host)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.server_change_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
