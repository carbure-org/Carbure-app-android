package org.carbure.app

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.data.ServerSwitcher
import org.carbure.app.core.network.PushDeviceResult
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.services.CredentialStore
import org.carbure.app.features.login.ServerCheck
import org.carbure.app.features.settings.PushTestResult
import org.carbure.app.features.settings.SettingsViewModel
import org.carbure.app.shared.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val server = "https://carbure.example/api"
    private val api = FakeCarbureApi()
    private val preferences = testPreferences().apply { setServerUrl(server) }
    private val session = SessionManager()
    private val auth = FakeAuthService()
    private val credentials = FakeCredentialStore()
    private val biometrics = FakeBiometricAuthService()
    private val tokens = FakePushTokens()
    private val repository = testRepository(api)
    private val profileApi = FakeProfileApi()

    /** The settings screen, observing the state as it does. */
    private fun TestScope.viewModel() = SettingsViewModel(
        preferences,
        biometrics,
        credentials,
        ServerSwitcher(preferences, session, auth, credentials),
        repository,
        tokens,
        auth,
        profileApi,
        session,
    )
        .also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        }

    private val SettingsViewModel.state get() = uiState.value

    @Test
    fun `the typed server is tested without being saved, until it changes`() = runTest {
        val viewModel = viewModel()
        auth.onHealth = { ServerHealth(version = "1.14.0") }

        viewModel.onUrlChange("https://other.example/api")
        viewModel.testServer()
        assertEquals(ServerCheck.Reachable("1.14.0"), viewModel.serverCheck.value)
        assertEquals(listOf("https://other.example/api"), auth.healthChecks)
        assertEquals(server, preferences.serverUrl.value)

        viewModel.onUrlChange("not a url")
        assertEquals(ServerCheck.Idle, viewModel.serverCheck.value)
        viewModel.testServer()
        assertEquals(1, auth.healthChecks.size)
    }

    @Test
    fun `the state shows the server, the biometric login and the notifications`() = runTest {
        biometrics.isBiometricAvailable = false
        val viewModel = viewModel()

        with(viewModel.state) {
            assertEquals(server, serverUrl)
            assertEquals(server, editedUrl)
            assertFalse(hasChanges)
            assertFalse(isDefaultServer)
            assertFalse(biometricAvailable)
            assertFalse(hasDeviceToken)
            assertTrue(pushConfigured)
        }

        biometrics.isBiometricAvailable = true
        viewModel.refreshBiometricAvailability()
        tokens.updateDeviceToken("fcm-token")

        assertTrue(viewModel.state.biometricAvailable)
        assertTrue(viewModel.state.hasDeviceToken)
    }

    @Test
    fun `an invalid URL is shown as such and cannot be saved`() = runTest {
        val viewModel = viewModel()

        viewModel.onUrlChange("carbure.example")
        viewModel.save()

        assertTrue(viewModel.state.showInvalidUrl)
        assertFalse(viewModel.state.canSave)
        assertEquals(server, preferences.serverUrl.value)

        viewModel.onUrlChange("")
        assertFalse("an empty field is not an error yet", viewModel.state.showInvalidUrl)
    }

    @Test
    fun `the same server written differently is saved at once`() = runTest {
        val viewModel = viewModel()

        viewModel.onUrlChange(" $server/ ")
        viewModel.save()

        viewModel.saved.first()
        assertEquals("$server/", preferences.serverUrl.value)
        assertNull(viewModel.state.pendingServerUrl)
        assertFalse(viewModel.state.hasChanges)
    }

    @Test
    fun `another server is confirmed first, then ends the session and forgets the password`() = runTest {
        session.start("jwt")
        credentials.stored = CredentialStore.Credentials("alice", "secret", "$server/")
        val viewModel = viewModel()

        viewModel.onUrlChange("https://other.example/api")
        viewModel.save()

        assertEquals("https://other.example/api", viewModel.state.pendingServerUrl)
        assertEquals(server, preferences.serverUrl.value)

        viewModel.confirmServerChange()
        viewModel.confirmServerChange()

        viewModel.saved.first()
        assertEquals("https://other.example/api", preferences.serverUrl.value)
        assertNull(viewModel.state.pendingServerUrl)
        assertEquals(1, auth.logouts)
        assertNull(credentials.stored)
    }

    @Test
    fun `a dismissed change restores the field, the default server is asked the same way`() = runTest {
        val viewModel = viewModel()
        viewModel.onUrlChange("https://other.example/api")
        viewModel.save()

        viewModel.dismissServerChange()

        assertNull(viewModel.state.pendingServerUrl)
        assertEquals(server, viewModel.state.editedUrl)

        viewModel.resetToDefault()
        assertEquals(ServerConfiguration.DEFAULT_BASE_URL, viewModel.state.pendingServerUrl)
        viewModel.confirmServerChange()
        assertTrue(viewModel.state.isDefaultServer)
    }

    @Test
    fun `turning the biometric login off forgets the saved password`() = runTest {
        credentials.stored = CredentialStore.Credentials("alice", "secret", "$server/")
        val viewModel = viewModel()

        viewModel.setBiometricEnabled(true)
        assertTrue(viewModel.state.biometricEnabled)
        assertTrue(credentials.hasStoredCredentials)

        viewModel.setBiometricEnabled(false)
        assertFalse(viewModel.state.biometricEnabled)
        assertFalse(credentials.hasStoredCredentials)
    }

    @Test
    fun `the test notification reports its result, and a server change clears it`() = runTest {
        val viewModel = viewModel()
        api.testPush = Json.parseToJsonElement("""{"token-1": {"success": true}}""")

        viewModel.sendTestPush()

        assertEquals(PushTestResult.Success, viewModel.state.pushTestResult)
        assertFalse(viewModel.state.isSendingPush)

        api.failures["sendTestPush"] = IOException()
        viewModel.sendTestPush()
        assertEquals(PushTestResult.Failure(UiText.Resource(R.string.push_failed)), viewModel.state.pushTestResult)
        assertNull("the failure is shown here, not as a load error", repository.error.value)

        viewModel.onUrlChange("$server/")
        viewModel.save()
        assertNull(viewModel.state.pushTestResult)
    }

    @Test
    fun `the test notification is offered unless the server is known not to send push`() = runTest {
        profileApi.notifications = profileApi.notifications.copy(pushAvailable = false)
        val signedOut = viewModel()
        assertNull(signedOut.state.serverPushAvailable)
        assertTrue(signedOut.state.serverSendsPush)
        assertTrue(profileApi.calls.isEmpty())

        session.start("jwt")
        val viewModel = viewModel()
        assertEquals(false, viewModel.state.serverPushAvailable)
        assertFalse(viewModel.state.serverSendsPush)

        profileApi.failures["notifications"] = IOException("offline")
        val unreadable = viewModel()
        assertNull(unreadable.state.serverPushAvailable)
    }

    @Test
    fun `the result of each device gives the outcome of the test`() {
        assertEquals(PushTestResult.Failure(UiText.Resource(R.string.push_failed)), PushTestResult.of(null))
        assertEquals(PushTestResult.Failure(UiText.Resource(R.string.push_no_device)), PushTestResult.of(emptyList()))
        assertEquals(
            PushTestResult.Success,
            PushTestResult.of(listOf(PushDeviceResult(error = "expired"), PushDeviceResult(success = true))),
        )
        assertEquals(
            PushTestResult.Failure(UiText.Resource(R.string.push_refused, listOf("expired"))),
            PushTestResult.of(listOf(PushDeviceResult(status = "expired"))),
        )
        assertEquals(
            PushTestResult.Failure(UiText.Resource(R.string.push_failed)),
            PushTestResult.of(listOf(PushDeviceResult())),
        )
    }
}
