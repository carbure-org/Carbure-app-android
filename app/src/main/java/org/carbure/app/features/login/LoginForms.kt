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
import androidx.compose.material3.SecureTextField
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
import androidx.compose.ui.autofill.ContentType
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
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import org.carbure.app.shared.components.rememberSyncedTextFieldState
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.secondaryText

/** Username and password, then the sign-in button. */
@Composable
internal fun LoginForm(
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

    Column(verticalArrangement = Arrangement.spacedBy(LoginLayout.fieldSpacing)) {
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
                    textFieldModifier = Modifier.semantics { contentType = ContentType.Username },
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                LabeledPasswordField(
                    label = stringResource(R.string.login_password),
                    value = state.password,
                    placeholder = stringResource(R.string.login_password_placeholder),
                    onValueChange = onPasswordChange,
                    onGo = { if (state.isFormValid) submit() },
                    textFieldModifier = Modifier.focusRequester(passwordFocus),
                )
            }
        }

        LoginButton(state = state, onClick = submit)
    }
}

/** Server URL shown by the gear in place of the credentials: Test checks it answers, OK goes back. */
@Composable
internal fun ServerSettingsForm(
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

    Column(verticalArrangement = Arrangement.spacedBy(LoginLayout.fieldSpacing)) {
        ServerUrlField(
            state.serverUrl,
            onServerUrlChange,
            onDone = test,
            textFieldModifier = Modifier.focusRequester(focus),
        )

        ServerCheckStatus(state.serverCheck)

        ServerActions(state, onTest = test, onDone = onDone)

        InstallationHelp()
    }
}

/** The address of a server, with a warning when it is not secured. [onDone] is the action of the keyboard. */
@Composable
internal fun ServerUrlField(
    url: String,
    onUrlChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    textFieldModifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LoginLayout.fieldSpacing)) {
        Surface(shape = RoundedCornerShape(LoginLayout.cornerRadius), color = MaterialTheme.colorScheme.surface) {
            LabeledField(
                label = stringResource(R.string.server_url),
                icon = Icons.Filled.Dns,
                value = url,
                placeholder = stringResource(R.string.server_url_placeholder),
                onValueChange = onUrlChange,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                textFieldModifier = textFieldModifier,
            )
        }
        InsecureServerWarning(url)
    }
}

/** Test the server (while it answers, a progress), and OK to go back to the credentials. */
@Composable
private fun ServerActions(state: LoginUiState, onTest: () -> Unit, onDone: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(LoginLayout.serverButtonSpacing)) {
        val checking = state.serverCheck == ServerCheck.Checking
        OutlinedButton(
            onClick = onTest,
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
private fun LabeledField(
    label: String,
    icon: ImageVector,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    // Of the text field itself, e.g. to move the focus to it
    textFieldModifier: Modifier = Modifier,
) {
    Column(modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp)) {
        FieldLabel(label, icon)
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            singleLine = true,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            colors = transparentFieldColors(),
            modifier = textFieldModifier.fillMaxWidth(),
        )
    }
}

/** The password, hidden as it is typed and offered to the password managers; Go signs in. */
@Composable
private fun LabeledPasswordField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
    // Of the text field itself, e.g. to move the focus to it
    textFieldModifier: Modifier = Modifier,
) {
    val fieldState = rememberSyncedTextFieldState(value, onValueChange)
    Column(modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp)) {
        FieldLabel(label, Icons.Filled.Lock)
        SecureTextField(
            state = fieldState,
            placeholder = { Text(placeholder) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
            onKeyboardAction = { onGo() },
            colors = transparentFieldColors(),
            modifier = textFieldModifier.fillMaxWidth().semantics { contentType = ContentType.Password },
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
