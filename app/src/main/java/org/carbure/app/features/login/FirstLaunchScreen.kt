package org.carbure.app.features.login

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.shared.theme.CarbureColors

/** Welcomes a new user, until a server is saved: Carbure needs their own server, or the demo. */
@Composable
fun FirstLaunchScreen(modifier: Modifier = Modifier, viewModel: FirstLaunchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val test = {
        focusManager.clearFocus()
        viewModel.testServer()
    }

    LoginLayoutColumn(
        subtitle = stringResource(R.string.first_launch_message),
        demoEnabled = !state.isOpeningDemo,
        onDemo = viewModel::startDemo,
        modifier = modifier,
    ) {
        ServerUrlField(state.serverUrl, viewModel::onServerUrlChange, onDone = test)
        ServerCheckStatus(state.serverCheck)
        TestButton(isChecking = state.serverCheck == ServerCheck.Checking, enabled = state.canTest, onClick = test)
        InstallationHelp()
    }
    state.errorMessage?.let { ErrorDialog(it.asString(), onDismiss = viewModel::clearError) }
}

@Composable
private fun TestButton(isChecking: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(LoginLayout.cornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = CarbureColors.Pink,
            disabledContainerColor = CarbureColors.Gray,
            contentColor = Color.White,
            disabledContentColor = Color.White,
        ),
        modifier = Modifier.fillMaxWidth().height(LoginLayout.buttonHeight),
    ) {
        if (isChecking) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            Icon(Icons.Filled.NetworkCheck, contentDescription = null)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(if (isChecking) R.string.server_testing else R.string.server_test_connection),
            fontWeight = FontWeight.SemiBold,
        )
    }
}
