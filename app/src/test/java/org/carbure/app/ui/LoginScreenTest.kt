package org.carbure.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.carbure.app.FakeAuthService
import org.carbure.app.FakeBiometricAuthService
import org.carbure.app.FakeCredentialStore
import org.carbure.app.core.data.ServerLinks
import org.carbure.app.core.data.ServerSwitcher
import org.carbure.app.core.network.SessionManager
import org.carbure.app.features.login.LoginScreen
import org.carbure.app.features.login.LoginViewModel
import org.carbure.app.testPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class LoginScreenTest : ScreenTest() {

    private val preferences = testPreferences().apply { setServerUrl("https://carbure.example/api") }
    private val session = SessionManager()
    private val auth = FakeAuthService()
    private val credentials = FakeCredentialStore()
    private val serverLinks = ServerLinks(preferences, session, ServerSwitcher(preferences, session, auth, credentials))
    private val viewModel = LoginViewModel(auth, preferences, credentials, FakeBiometricAuthService(), serverLinks)

    @Test
    fun `signing in needs both credentials, then sends them`() {
        setScreen { LoginScreen(viewModel = viewModel) }
        screenshot("login")
        compose.onNodeWithText("Sign In").assertIsNotEnabled()

        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("alice")
        compose.onNodeWithText("Sign In").assertIsNotEnabled()
        fields[1].performTextInput("secret")
        compose.onNodeWithText("Sign In").assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(listOf("alice" to "secret"), auth.logins)
    }

    @Test
    fun `the gear shows the server URL in place of the credentials`() {
        setScreen { LoginScreen(viewModel = viewModel) }

        compose.onNodeWithContentDescription("Server settings").performClick()

        compose.onNodeWithText("Server URL").assertIsDisplayed()
        compose.onNodeWithText("Username").assertDoesNotExist()
        screenshot("login_server_settings")
    }

    @Test
    fun `the demo is one tap away`() {
        setScreen(darkTheme = true) { LoginScreen(viewModel = viewModel) }
        screenshot("login_dark")

        compose.onNodeWithText("Try the demo", substring = true, ignoreCase = true).performClick()
        compose.waitForIdle()

        assertEquals(1, auth.demos)
    }
}
