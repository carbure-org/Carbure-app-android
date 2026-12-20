package org.carbure.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.carbure.app.core.data.ServerLinks
import org.carbure.app.core.data.ServerSwitcher
import org.carbure.app.core.network.LoginResult
import org.carbure.app.core.network.MfaChallenge
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.network.VerifiedLogin
import org.carbure.app.core.services.BiometricException
import org.carbure.app.core.services.CredentialStore
import org.carbure.app.features.login.LoginViewModel
import org.carbure.app.features.login.ServerCheck
import org.carbure.app.shared.UiText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val server = "https://carbure.example/api"
    private val serverKey = "$server/"
    private val challenge = MfaChallenge(MfaChallenge.Kind.Verify, "mfa-token")

    private val preferences = testPreferences()
    private val session = SessionManager()
    private val auth = FakeAuthService()
    private val credentials = FakeCredentialStore()
    private val biometrics = FakeBiometricAuthService()
    private val serverLinks = ServerLinks(preferences, session, ServerSwitcher(preferences, session, auth, credentials))

    /** The biometric prompt: recognises the user unless told otherwise. */
    private var prompt: suspend (Cipher) -> Cipher = { it }
    private var promptShown = false

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        preferences.setServerUrl(server)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LoginViewModel(auth, preferences, credentials, biometrics, serverLinks)

    /** The server refuses the code of the second factor with [code]. */
    private fun failMfaWith(code: Int) {
        auth.onVerifyMfa = { throw httpError(code) }
    }

    private fun LoginViewModel.fill(
        username: String = "alice",
        password: String = "secret",
        serverUrl: String = server,
    ) {
        onUsernameChange(username)
        onPasswordChange(password)
        onServerUrlChange(serverUrl)
    }

    private fun LoginViewModel.biometricLogin() = loginWithBiometrics { cipher ->
        promptShown = true
        prompt(cipher)
    }

    private fun enableBiometricLogin(storedServer: String = serverKey) {
        preferences.setBiometricEnabled(true)
        credentials.stored = CredentialStore.Credentials("alice", "secret", storedServer)
    }

    private val LoginViewModel.error get() = uiState.value.errorMessage

    // Password login

    @Test
    fun `an incomplete form is not sent`() {
        val viewModel = viewModel()
        viewModel.fill(password = "")
        viewModel.login()

        assertEquals(UiText.Resource(R.string.error_fill_fields), viewModel.error)
        assertTrue(auth.logins.isEmpty())
    }

    @Test
    fun `a login saves the server and the username, and clears the password`() {
        val viewModel = viewModel()
        viewModel.fill(username = " alice ", serverUrl = " https://other.example/api ")
        viewModel.login()

        assertEquals(listOf("alice" to "secret"), auth.logins)
        assertEquals("https://other.example/api", preferences.serverUrl.value)
        assertEquals("alice", preferences.savedUsername)
        with(viewModel.uiState.value) {
            assertEquals("", password)
            assertFalse(isLoading)
            assertNull(errorMessage)
        }
    }

    @Test
    fun `the password is kept for biometric login only when it is enabled, bound to its server`() {
        viewModel().run {
            fill()
            login()
        }
        assertNull(credentials.stored)

        preferences.setBiometricEnabled(true)
        viewModel().run {
            fill()
            login()
        }
        assertEquals(CredentialStore.Credentials("alice", "secret", serverKey), credentials.stored)
    }

    @Test
    fun `wrong credentials forget the password saved for biometric login`() {
        enableBiometricLogin()
        auth.onLogin = { _, _ -> throw httpError(401) }
        val viewModel = viewModel()
        viewModel.fill(password = "wrong")
        viewModel.login()

        assertEquals(UiText.Resource(R.string.error_invalid_credentials), viewModel.error)
        assertNull(credentials.stored)
        assertFalse(viewModel.uiState.value.canUseBiometricLogin)
    }

    @Test
    fun `a network failure keeps the saved password`() {
        enableBiometricLogin()
        auth.onLogin = { _, _ -> throw IOException("down") }
        val viewModel = viewModel()
        viewModel.fill()
        viewModel.login()

        assertEquals(UiText.Resource(R.string.error_unable_to_connect), viewModel.error)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("secret", credentials.stored?.password)
    }

    @Test
    fun `a login running ignores another submit, by the keyboard or the biometric prompt`() {
        enableBiometricLogin()
        val answer = CompletableDeferred<LoginResult>()
        auth.onLogin = { _, _ -> answer.await() }
        val viewModel = viewModel()
        viewModel.fill()

        viewModel.login()
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.login()
        viewModel.biometricLogin()
        answer.complete(LoginResult.Session)

        assertEquals(listOf("alice" to "secret"), auth.logins)
        assertFalse(promptShown)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    // Two-factor login

    @Test
    fun `a second factor is asked before the session opens`() {
        preferences.setBiometricEnabled(true)
        auth.onLogin = { _, _ -> LoginResult.Challenge(challenge) }
        val viewModel = viewModel()
        viewModel.fill()
        viewModel.login()

        assertEquals(challenge, viewModel.uiState.value.mfaChallenge)
        assertNull(credentials.stored)

        // Too short for an authenticator code: not sent
        viewModel.onMfaCodeChange("12345")
        viewModel.submitMfaCode()
        assertTrue(auth.mfaCodes.isEmpty())

        viewModel.onMfaCodeChange("123456")
        viewModel.submitMfaCode()
        assertEquals(listOf("123456"), auth.mfaCodes)
        assertEquals(listOf(VerifiedLogin("session", emptyList())), auth.opened)
        assertNull(viewModel.uiState.value.mfaChallenge)
        assertEquals("alice", preferences.savedUsername)
        assertEquals("secret", credentials.stored?.password)
    }

    @Test
    fun `the session waits until the recovery codes are acknowledged`() {
        auth.onLogin = { _, _ -> LoginResult.Challenge(challenge) }
        auth.onVerifyMfa = { VerifiedLogin("session", listOf("code-1", "code-2")) }
        val viewModel = viewModel()
        viewModel.fill()
        viewModel.login()
        viewModel.onMfaCodeChange("123456")
        viewModel.submitMfaCode()

        assertEquals(listOf("code-1", "code-2"), viewModel.uiState.value.recoveryCodes)
        assertTrue(auth.opened.isEmpty())

        viewModel.acknowledgeRecoveryCodes()
        assertTrue(viewModel.uiState.value.recoveryCodes.isEmpty())
        assertEquals(1, auth.opened.size)
    }

    @Test
    fun `a wrong code can be typed again, an expired or locked login starts over`() {
        auth.onLogin = { _, _ -> LoginResult.Challenge(challenge) }
        val viewModel = viewModel()
        viewModel.fill()

        viewModel.login()
        failMfaWith(401)
        viewModel.onMfaCodeChange("123456")
        viewModel.submitMfaCode()
        with(viewModel.uiState.value) {
            assertEquals(challenge, mfaChallenge)
            assertEquals("", mfaCode)
            assertEquals(UiText.Resource(R.string.error_mfa_invalid_code), errorMessage)
        }

        failMfaWith(403)
        viewModel.onMfaCodeChange("123456")
        viewModel.submitMfaCode()
        assertNull(viewModel.uiState.value.mfaChallenge)
        assertEquals(UiText.Resource(R.string.error_mfa_expired), viewModel.error)

        viewModel.login()
        failMfaWith(423)
        viewModel.onMfaCodeChange("123456")
        viewModel.submitMfaCode()
        assertNull(viewModel.uiState.value.mfaChallenge)
        assertEquals(UiText.Resource(R.string.error_account_locked), viewModel.error)
        assertTrue(auth.opened.isEmpty())
    }

    @Test
    fun `a cancelled second factor saves nothing`() {
        preferences.setBiometricEnabled(true)
        auth.onLogin = { _, _ -> LoginResult.Challenge(challenge) }
        val viewModel = viewModel()
        viewModel.fill(username = "bob")
        viewModel.login()
        viewModel.cancelMfa()

        with(viewModel.uiState.value) {
            assertNull(mfaChallenge)
            assertFalse(isLoading)
        }
        assertEquals("", preferences.savedUsername)
        assertNull(credentials.stored)
    }

    @Test
    fun `cancelling while the code is checked opens no session`() {
        auth.onLogin = { _, _ -> LoginResult.Challenge(challenge) }
        val answer = CompletableDeferred<VerifiedLogin>()
        auth.onVerifyMfa = { answer.await() }
        val viewModel = viewModel()
        viewModel.fill(username = "bob")
        viewModel.login()
        viewModel.onMfaCodeChange("123456")
        viewModel.submitMfaCode()

        viewModel.cancelMfa()
        answer.complete(VerifiedLogin("session", emptyList()))

        assertEquals(listOf("123456"), auth.mfaCodes)
        assertTrue("the late answer is ignored", auth.opened.isEmpty())
        assertEquals("", preferences.savedUsername)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    // Biometric login

    @Test
    fun `biometric login needs the setting, the hardware and a saved password`() {
        assertFalse(viewModel().uiState.value.canUseBiometricLogin)

        enableBiometricLogin()
        assertTrue(viewModel().uiState.value.canUseBiometricLogin)

        biometrics.isBiometricAvailable = false
        val viewModel = viewModel()
        assertFalse(viewModel.uiState.value.canUseBiometricLogin)
        viewModel.biometricLogin()
        assertEquals(UiText.Resource(R.string.error_biometric_login_unavailable), viewModel.error)
        assertFalse(promptShown)
    }

    @Test
    fun `biometric login replays the saved credentials without saving them again`() {
        enableBiometricLogin()
        val viewModel = viewModel()
        credentials.saves = 0
        viewModel.biometricLogin()

        assertTrue(promptShown)
        assertEquals(listOf("alice" to "secret"), auth.logins)
        assertEquals("alice", viewModel.uiState.value.username)
        assertEquals(serverKey, preferences.serverUrl.value)
        assertEquals(0, credentials.saves)
        assertNull(viewModel.error)
    }

    @Test
    fun `the saved password is never sent to another server`() {
        enableBiometricLogin(storedServer = "https://carbure.example/api/")
        val viewModel = viewModel()
        viewModel.onServerUrlChange("https://evil.example/api")
        viewModel.biometricLogin()

        assertEquals(UiText.Resource(R.string.error_credentials_other_server), viewModel.error)
        assertFalse(promptShown)
        assertTrue(auth.logins.isEmpty())
    }

    @Test
    fun `a dismissed prompt shows nothing, a failed one an error`() {
        enableBiometricLogin()
        val viewModel = viewModel()

        prompt = { throw BiometricException.Cancelled }
        viewModel.biometricLogin()
        assertNull(viewModel.error)
        assertFalse(viewModel.uiState.value.isLoading)

        prompt = { throw BiometricException.Failed("sensor") }
        viewModel.biometricLogin()
        assertEquals(UiText.Resource(R.string.error_biometric_failed), viewModel.error)
        assertTrue(auth.logins.isEmpty())
    }

    @Test
    fun `credentials that can no longer be read are reported`() {
        enableBiometricLogin()
        val viewModel = viewModel()
        credentials.unlockable = false
        viewModel.biometricLogin()

        assertEquals(UiText.Resource(R.string.error_no_saved_credentials), viewModel.error)
        assertTrue(auth.logins.isEmpty())
    }

    // Server check, demo and server changes

    @Test
    fun `the server test reports its version, an update to make, or no answer`() {
        val viewModel = viewModel()

        auth.onHealth = { ServerHealth(version = "2.4.0") }
        viewModel.testServer()
        assertEquals(ServerCheck.Reachable("2.4.0"), viewModel.uiState.value.serverCheck)

        auth.onHealth = { ServerHealth(minMobileVersion = "99.0") }
        viewModel.testServer()
        assertEquals(ServerCheck.UpdateRequired, viewModel.uiState.value.serverCheck)

        auth.onHealth = { throw IOException("down") }
        viewModel.testServer()
        assertEquals(ServerCheck.Unreachable, viewModel.uiState.value.serverCheck)

        // Not saved: only the login saves the server
        assertEquals(listOf(server, server, server), auth.healthChecks)
    }

    @Test
    fun `an answer for a URL edited meanwhile is ignored`() {
        val answer = CompletableDeferred<ServerHealth>()
        auth.onHealth = { answer.await() }
        val viewModel = viewModel()
        viewModel.testServer()
        assertEquals(ServerCheck.Checking, viewModel.uiState.value.serverCheck)

        viewModel.onServerUrlChange("https://other.example/api")
        answer.complete(ServerHealth(version = "2.4.0"))
        assertEquals(ServerCheck.Idle, viewModel.uiState.value.serverCheck)
    }

    @Test
    fun `an invalid URL is not tested`() {
        val viewModel = viewModel()
        viewModel.onServerUrlChange("ftp://carbure.example")
        viewModel.testServer()

        assertEquals(ServerCheck.Idle, viewModel.uiState.value.serverCheck)
        assertTrue(auth.healthChecks.isEmpty())
    }

    @Test
    fun `an unavailable demo shows an error`() {
        val viewModel = viewModel()
        viewModel.startDemo()
        assertNull(viewModel.error)
        assertEquals(1, auth.demos)

        auth.onStartDemo = { throw IOException("down") }
        viewModel.startDemo()
        assertEquals(UiText.Resource(R.string.error_demo_unavailable), viewModel.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `a confirmed server link fills the form`() {
        val viewModel = viewModel()
        viewModel.fill(password = "typed")

        // Another server: waits for the confirmation of the user
        assertTrue(serverLinks.receive("https://carbure.org/app/?server=https://family.example/api&user=bob"))
        assertTrue(viewModel.uiState.value.hasPendingServerLink)
        assertEquals(server, viewModel.uiState.value.serverUrl)

        serverLinks.apply()
        with(viewModel.uiState.value) {
            assertFalse(hasPendingServerLink)
            assertEquals("https://family.example/api/", serverUrl)
            assertEquals("bob", username)
            assertEquals("", password)
        }
    }

    @Test
    fun `a server changed in the settings resets the server test`() {
        auth.onHealth = { ServerHealth(version = "2.4.0") }
        val viewModel = viewModel()
        viewModel.testServer()

        preferences.setServerUrl("https://other.example/api")
        with(viewModel.uiState.value) {
            assertEquals("https://other.example/api", serverUrl)
            assertEquals(ServerCheck.Idle, serverCheck)
        }
    }
}
