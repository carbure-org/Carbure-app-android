package org.carbure.app

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.features.login.FirstLaunchViewModel
import org.carbure.app.features.login.ServerCheck
import org.carbure.app.shared.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class FirstLaunchViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val server = "https://carbure.example/api/"
    private val preferences = testPreferences()
    private val auth = FakeAuthService().apply { onHealth = { ServerHealth(version = "1.14.0") } }
    private val viewModel = FirstLaunchViewModel(auth, preferences)
    private val state get() = viewModel.uiState.value

    @Test
    fun `a server that works is saved once its result was read`() = runTest(mainDispatcher.dispatcher) {
        assertFalse("a fresh install", preferences.serverConfigured.value)
        assertEquals("", state.serverUrl)

        viewModel.onServerUrlChange(" $server ")
        viewModel.testServer()
        runCurrent()
        assertEquals(ServerCheck.Reachable("1.14.0"), state.serverCheck)
        assertFalse(state.canTest)
        assertFalse(preferences.serverConfigured.value)

        advanceTimeBy(FirstLaunchViewModel.RESULT_DISPLAY_MS + 1)
        assertTrue(preferences.serverConfigured.value)
        assertEquals(server, preferences.serverUrl.value)
    }

    @Test
    fun `an address edited meanwhile is not saved`() = runTest(mainDispatcher.dispatcher) {
        viewModel.onServerUrlChange(server)
        viewModel.testServer()
        runCurrent()

        viewModel.onServerUrlChange("https://other.example/api/")
        advanceTimeBy(FirstLaunchViewModel.RESULT_DISPLAY_MS + 1)

        assertEquals(ServerCheck.Idle, state.serverCheck)
        assertFalse(preferences.serverConfigured.value)
    }

    @Test
    fun `a server that fails can be tested again, and an invalid address cannot`() =
        runTest(mainDispatcher.dispatcher) {
            auth.onHealth = { throw IOException("down") }
            viewModel.onServerUrlChange(server)
            viewModel.testServer()
            advanceTimeBy(FirstLaunchViewModel.RESULT_DISPLAY_MS + 1)
            assertEquals(ServerCheck.Unreachable, state.serverCheck)
            assertFalse(preferences.serverConfigured.value)
            assertTrue(state.canTest)

            viewModel.onServerUrlChange("carbure.example")
            viewModel.testServer()
            runCurrent()
            assertEquals(1, auth.healthChecks.size)
        }

    @Test
    fun `the demo saves no server, and says when it is not available`() = runTest(mainDispatcher.dispatcher) {
        viewModel.startDemo()
        runCurrent()
        assertEquals(1, auth.demos)
        assertNull(state.errorMessage)

        auth.onStartDemo = { throw IOException("down") }
        viewModel.startDemo()
        runCurrent()
        assertEquals(UiText.Resource(R.string.error_demo_unavailable), state.errorMessage)
        viewModel.clearError()
        assertNull(state.errorMessage)

        assertFalse(preferences.serverConfigured.value)
        assertEquals(ServerConfiguration.DEFAULT_BASE_URL, preferences.serverUrl.value)
    }
}
