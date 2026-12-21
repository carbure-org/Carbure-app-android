package org.carbure.app.features.login

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowCircleRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import org.carbure.app.R
import org.carbure.app.shared.components.ContentWidth
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.secondaryText

/** Sign-in with a password or biometrics, on the server of the user or the demo one; asks the second factor when needed. */
@Composable
fun LoginScreen(modifier: Modifier = Modifier, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current as FragmentActivity
    val promptTitle = stringResource(R.string.biometric_prompt_reason)
    val promptCancel = stringResource(R.string.cancel)
    val loginWithBiometrics = { viewModel.loginWithBiometrics(activity, promptTitle, promptCancel) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshBiometricAvailability() }
    BiometricAutoPrompt(viewModel.uiState, onPrompt = loginWithBiometrics)

    /** The gear button replaces the credentials with the server URL, also shown while the URL needs fixing. */
    var showsServerSettings by rememberSaveable { mutableStateOf(false) }
    val serverSettingsVisible = showsServerSettings || !state.isServerUrlValid
    val closeServerSettings = { if (state.isServerUrlValid) showsServerSettings = false }

    Box(modifier.fillMaxSize()) {
        LoginLayoutColumn(
            subtitle = stringResource(R.string.login_subtitle),
            demoEnabled = !state.isLoading,
            onDemo = viewModel::startDemo,
            belowForm = {
                if (state.canUseBiometricLogin && !serverSettingsVisible) {
                    Spacer(Modifier.height(24.dp))
                    BiometricSection(enabled = !state.isLoading, onClick = loginWithBiometrics)
                }
            },
        ) {
            if (serverSettingsVisible) {
                ServerSettingsForm(
                    state = state,
                    onServerUrlChange = viewModel::onServerUrlChange,
                    onTest = viewModel::testServer,
                    onDone = closeServerSettings,
                    focusOnShow = showsServerSettings,
                )
            } else {
                LoginForm(
                    state = state,
                    onUsernameChange = viewModel::onUsernameChange,
                    onPasswordChange = viewModel::onPasswordChange,
                    onLogin = viewModel::login,
                )
            }
        }
        ServerSettingsButton(
            checked = serverSettingsVisible,
            onCheckedChange = { checked -> if (checked) showsServerSettings = true else closeServerSettings() },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(LoginLayout.settingsButtonPadding),
        )
    }

    LoginDialogs(
        state = state,
        onMfaCodeChange = viewModel::onMfaCodeChange,
        onMfaSubmit = viewModel::submitMfaCode,
        onMfaCancel = viewModel::cancelMfa,
        onKeepRecoveryCodes = viewModel::acknowledgeRecoveryCodes,
        onErrorDismiss = viewModel::clearError,
    )
}

/** The second factor, the recovery codes given with it, and the errors. */
@Composable
private fun LoginDialogs(
    state: LoginUiState,
    onMfaCodeChange: (String) -> Unit,
    onMfaSubmit: () -> Unit,
    onMfaCancel: () -> Unit,
    onKeepRecoveryCodes: () -> Unit,
    onErrorDismiss: () -> Unit,
) {
    state.mfaChallenge?.let { challenge ->
        MfaDialog(
            state = state,
            challenge = challenge,
            onCodeChange = onMfaCodeChange,
            onSubmit = onMfaSubmit,
            onCancel = onMfaCancel,
        )
    }
    if (state.recoveryCodes.isNotEmpty()) {
        RecoveryCodesDialog(state.recoveryCodes, onDone = onKeepRecoveryCodes)
    }
    state.errorMessage?.takeIf { state.mfaChallenge == null }?.let { message ->
        ErrorDialog(message.asString(), onDismiss = onErrorDismiss)
    }
}

/** Opens the biometric prompt once, shortly after the screen shows, when the saved login can be used. */
@Composable
private fun BiometricAutoPrompt(uiState: StateFlow<LoginUiState>, onPrompt: () -> Unit) {
    val state by uiState.collectAsStateWithLifecycle()
    var autoPromptShown by rememberSaveable { mutableStateOf(false) }
    val currentOnPrompt by rememberUpdatedState(onPrompt)
    LaunchedEffect(state.canUseBiometricLogin, state.hasPendingServerLink) {
        if (state.canUseBiometricLogin && !state.hasPendingServerLink && !autoPromptShown) {
            delay(LoginLayout.BIOMETRIC_AUTO_PROMPT_DELAY_MS)
            // Still possible after the delay: no server link to confirm in the meantime
            val current = uiState.value
            if (!current.canUseBiometricLogin || current.hasPendingServerLink) return@LaunchedEffect
            autoPromptShown = true
            currentOnPrompt()
        }
    }
}

/** The pink gradient behind the login, fading into the [themeBackground]. */
private fun Modifier.loginBackground(themeBackground: Color): Modifier = background(
    Brush.verticalGradient(listOf(CarbureColors.Pink, CarbureColors.Pink.copy(alpha = 0.8f), themeBackground)),
)

/**
 * The login and the first launch: the header with its [subtitle], the [form] card, [belowForm] and, at
 * the bottom, the demo; scrolled with the keyboard.
 */
@Composable
internal fun LoginLayoutColumn(
    subtitle: String,
    demoEnabled: Boolean,
    onDemo: () -> Unit,
    modifier: Modifier = Modifier,
    belowForm: @Composable () -> Unit = {},
    form: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .loginBackground(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // At least the height of the screen: the demo button goes to its bottom
                .heightIn(min = maxHeight)
                .readableWidth(ContentWidth.form)
                .padding(horizontal = LoginLayout.horizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(LoginLayout.topPadding))
            Header(subtitle)
            Spacer(Modifier.height(40.dp))
            FormCard(form)
            belowForm()
            // Kept at the bottom and small, as on iOS: the sign-in form is the main path
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
            DemoButton(enabled = demoEnabled, onClick = onDemo)
            Spacer(Modifier.height(LoginLayout.demoBottomPadding))
        }
    }
}

@Composable
internal fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_name)) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

@Composable
private fun Header(subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier
                .size(LoginLayout.appIconSize)
                .shadow(10.dp, RoundedCornerShape(LoginLayout.appIconRadius))
                .clip(RoundedCornerShape(LoginLayout.appIconRadius)),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.login_welcome),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FormCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(LoginLayout.formRadius),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(24.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(LoginLayout.fieldSpacing),
            content = content,
        )
    }
}

/** Gear showing or hiding the server URL field of the form. */
@Composable
private fun ServerSettingsButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    IconToggleButton(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier) {
        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.server_settings), tint = Color.White)
    }
}

@Composable
private fun BiometricSection(enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(Modifier.weight(1f), color = Color.White.copy(alpha = 0.3f))
            Text(
                stringResource(R.string.login_or_use),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            HorizontalDivider(Modifier.weight(1f), color = Color.White.copy(alpha = 0.3f))
        }
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(LoginLayout.biometricButtonSize)
                .shadow(5.dp, CircleShape)
                .background(CarbureColors.Pink.copy(alpha = 0.8f), CircleShape),
        ) {
            Icon(
                Icons.Filled.Fingerprint,
                contentDescription = stringResource(R.string.biometrics),
                tint = Color.White,
                modifier = Modifier.size(LoginLayout.biometricIconSize),
            )
        }
        Text(stringResource(R.string.biometrics), style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

/**
 * A small tinted capsule at the bottom of the screen, as on iOS: there the gradient has reached the
 * background, so the pink text stays readable. TalkBack reads the description as the action.
 */
@Composable
private fun DemoButton(enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else LoginLayout.DEMO_DISABLED_ALPHA)
            .clip(CircleShape)
            .background(CarbureColors.Pink.copy(alpha = LoginLayout.DEMO_BACKGROUND_ALPHA))
            .clickable(
                enabled = enabled,
                onClickLabel = stringResource(R.string.demo_try_description),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = LoginLayout.demoHorizontalPadding, vertical = LoginLayout.demoVerticalPadding),
    ) {
        Icon(
            Icons.Filled.PlayCircle,
            contentDescription = null,
            tint = CarbureColors.Pink,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(LoginLayout.demoIconSpacing))
        // Bold: pink on its light tint reaches the 3:1 contrast of large text
        Text(
            stringResource(R.string.demo_try),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = CarbureColors.Pink,
        )
    }
}
