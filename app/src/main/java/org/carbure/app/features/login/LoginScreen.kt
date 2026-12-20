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
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.carbure.app.R
import org.carbure.app.shared.components.ContentWidth
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.secondaryText

private object LoginLayout {
    val appIconSize = 80.dp
    val appIconRadius = 18.dp
    val fieldSpacing = 16.dp
    val cornerRadius = 12.dp
    val formRadius = 24.dp
    val buttonHeight = 50.dp
    val biometricButtonSize = 60.dp
    val biometricIconSize = 32.dp
    val settingsButtonPadding = 4.dp
    val serverButtonSpacing = 12.dp
    val topPadding = 80.dp
    val horizontalPadding = 24.dp
    val demoHorizontalPadding = 14.dp
    val demoVerticalPadding = 8.dp
    val demoIconSpacing = 6.dp
    val demoBottomPadding = 48.dp
    const val DEMO_BACKGROUND_ALPHA = 0.12f
    const val DEMO_DISABLED_ALPHA = 0.5f
    const val BIOMETRIC_AUTO_PROMPT_DELAY_MS = 500L
}

/** Sign-in with a password or biometrics, on the server of the user or the demo one; asks the second factor when needed. */
@Composable
fun LoginScreen(viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current as FragmentActivity
    val promptTitle = stringResource(R.string.biometric_prompt_reason)
    val promptCancel = stringResource(R.string.cancel)
    var autoPromptShown by rememberSaveable { mutableStateOf(false) }

    /** The gear button replaces the credentials with the server URL, also shown while the URL needs fixing. */
    var showsServerSettings by rememberSaveable { mutableStateOf(false) }
    val serverSettingsVisible = showsServerSettings || !state.isServerUrlValid
    val closeServerSettings = { if (state.isServerUrlValid) showsServerSettings = false }

    val loginWithBiometrics = { viewModel.loginWithBiometrics(activity, promptTitle, promptCancel) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshBiometricAvailability() }

    LaunchedEffect(state.canUseBiometricLogin, state.hasPendingServerLink) {
        if (state.canUseBiometricLogin && !state.hasPendingServerLink && !autoPromptShown) {
            delay(LoginLayout.BIOMETRIC_AUTO_PROMPT_DELAY_MS)
            val current = viewModel.uiState.value
            if (!current.canUseBiometricLogin || current.hasPendingServerLink) return@LaunchedEffect
            autoPromptShown = true
            loginWithBiometrics()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        CarbureColors.Pink,
                        CarbureColors.Pink.copy(alpha = 0.8f),
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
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
                Header()
                Spacer(Modifier.height(40.dp))
                FormCard {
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
                if (state.canUseBiometricLogin && !serverSettingsVisible) {
                    Spacer(Modifier.height(24.dp))
                    BiometricSection(enabled = !state.isLoading, onClick = loginWithBiometrics)
                }
                // Kept at the bottom and small, as on iOS: the sign-in form is the main path
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.height(24.dp))
                DemoButton(enabled = !state.isLoading, onClick = viewModel::startDemo)
                Spacer(Modifier.height(LoginLayout.demoBottomPadding))
            }
        }
        ServerSettingsButton(
            checked = serverSettingsVisible,
            onCheckedChange = { checked -> if (checked) showsServerSettings = true else closeServerSettings() },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(LoginLayout.settingsButtonPadding),
        )
    }

    state.mfaChallenge?.let { challenge ->
        MfaDialog(
            state = state,
            challenge = challenge,
            onCodeChange = viewModel::onMfaCodeChange,
            onSubmit = viewModel::submitMfaCode,
            onCancel = viewModel::cancelMfa,
        )
    }

    if (state.recoveryCodes.isNotEmpty()) {
        RecoveryCodesDialog(state.recoveryCodes, onDone = viewModel::acknowledgeRecoveryCodes)
    }

    state.errorMessage?.takeIf { state.mfaChallenge == null }?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text(stringResource(R.string.app_name)) },
            text = { Text(message.asString()) },
            confirmButton = { TextButton(onClick = viewModel::clearError) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun Header() {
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
                stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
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

@Composable
private fun LoginForm(
    state: LoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val passwordFocus = remember { FocusRequester() }
    val submit = {
        focusManager.clearFocus()
        onLogin()
    }

    Surface(shape = RoundedCornerShape(LoginLayout.cornerRadius), color = MaterialTheme.colorScheme.surface) {
        Column {
            LabeledField(
                label = stringResource(R.string.login_username),
                icon = Icons.Filled.Person,
                value = state.username,
                placeholder = stringResource(R.string.login_username_placeholder),
                onValueChange = onUsernameChange,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            LabeledField(
                label = stringResource(R.string.login_password),
                icon = Icons.Filled.Lock,
                value = state.password,
                placeholder = stringResource(R.string.login_password_placeholder),
                onValueChange = onPasswordChange,
                isPassword = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (state.isFormValid) submit() }),
                modifier = Modifier.focusRequester(passwordFocus),
            )
        }
    }

    LoginButton(state = state, onClick = submit)
}

/** Server URL shown by the gear in place of the credentials: Test checks it answers, OK goes back. */
@Composable
private fun ServerSettingsForm(
    state: LoginUiState,
    onServerUrlChange: (String) -> Unit,
    onTest: () -> Unit,
    onDone: () -> Unit,
    focusOnShow: Boolean,
) {
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focusOnShow) focus.requestFocus() }
    val test = {
        focusManager.clearFocus()
        onTest()
    }

    Surface(shape = RoundedCornerShape(LoginLayout.cornerRadius), color = MaterialTheme.colorScheme.surface) {
        LabeledField(
            label = stringResource(R.string.server_url),
            icon = Icons.Filled.Dns,
            value = state.serverUrl,
            placeholder = stringResource(R.string.server_url_placeholder),
            onValueChange = onServerUrlChange,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onDone = { test() }),
            modifier = Modifier.focusRequester(focus),
        )
    }

    ServerCheckStatus(state.serverCheck)

    Row(horizontalArrangement = Arrangement.spacedBy(LoginLayout.serverButtonSpacing)) {
        val checking = state.serverCheck == ServerCheck.Checking
        OutlinedButton(
            onClick = test,
            enabled = state.isServerUrlValid && !checking,
            shape = RoundedCornerShape(LoginLayout.cornerRadius),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = CarbureColors.Pink,
            ),
            modifier = Modifier.weight(1f).height(LoginLayout.buttonHeight),
        ) {
            if (checking) {
                CircularProgressIndicator(
                    color = CarbureColors.Pink,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.server_testing), fontWeight = FontWeight.SemiBold)
            } else {
                Icon(Icons.Filled.NetworkCheck, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.server_test), fontWeight = FontWeight.SemiBold)
            }
        }
        Button(
            onClick = onDone,
            enabled = state.isServerUrlValid,
            shape = RoundedCornerShape(LoginLayout.cornerRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = CarbureColors.Pink,
                disabledContainerColor = CarbureColors.Gray,
                contentColor = Color.White,
                disabledContentColor = Color.White,
            ),
            modifier = Modifier.weight(1f).height(LoginLayout.buttonHeight),
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.ok), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ServerCheckStatus(check: ServerCheck) {
    val (text, icon, tint) = when (check) {
        ServerCheck.Idle, ServerCheck.Checking -> return

        is ServerCheck.Reachable -> Triple(
            if (check.version.isEmpty()) {
                stringResource(R.string.server_reachable)
            } else {
                stringResource(R.string.server_reachable_version, check.version)
            },
            Icons.Filled.CheckCircle,
            CarbureColors.Green,
        )

        ServerCheck.UpdateRequired -> Triple(
            stringResource(R.string.error_update_required),
            Icons.Filled.Warning,
            CarbureColors.Orange,
        )

        ServerCheck.Unreachable -> Triple(
            stringResource(R.string.server_unreachable),
            Icons.Filled.Error,
            CarbureColors.Red,
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun LabeledField(
    label: String,
    icon: ImageVector,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
) {
    Column(Modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp)) {
        FieldLabel(label, icon)
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            singleLine = true,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            colors = transparentFieldColors(),
            modifier = modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FieldLabel(text: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = secondaryText, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = secondaryText)
    }
}

@Composable
private fun transparentFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
)

@Composable
private fun LoginButton(state: LoginUiState, onClick: () -> Unit) {
    val container by animateColorAsState(
        if (state.isFormValid) CarbureColors.Pink else CarbureColors.Gray,
        label = "loginButtonColor",
    )
    Button(
        onClick = onClick,
        enabled = state.isFormValid && !state.isLoading,
        shape = RoundedCornerShape(LoginLayout.cornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            disabledContainerColor = container,
            contentColor = Color.White,
            disabledContentColor = Color.White,
        ),
        modifier = Modifier.fillMaxWidth().height(LoginLayout.buttonHeight),
    ) {
        if (state.isLoading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.login_signing_in), fontWeight = FontWeight.SemiBold)
        } else {
            Icon(Icons.Filled.ArrowCircleRight, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.login_sign_in), fontWeight = FontWeight.SemiBold)
        }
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
