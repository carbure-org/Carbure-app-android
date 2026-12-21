package org.carbure.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.carbure.app.FakeAuthService
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.features.login.FirstLaunchScreen
import org.carbure.app.features.login.FirstLaunchViewModel
import org.carbure.app.testPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class FirstLaunchScreenTest : ScreenTest() {

    private val preferences = testPreferences()
    private val auth = FakeAuthService()
    private val viewModel = FirstLaunchViewModel(auth, preferences)
    private val warning = "Connection not secured"

    @Test
    fun theServerIsTestedThenSaved() {
        setScreen { FirstLaunchScreen(viewModel = viewModel) }
        val field = compose.onNode(hasSetTextAction())
        compose.onNodeWithText("Test the connection").assertIsNotEnabled()

        field.performTextInput("http://192.168.1.2/api/")
        compose.onNodeWithText(warning, substring = true).assertExists()
        field.performTextReplacement("https://carbure.example/api/")
        compose.onNodeWithText(warning, substring = true).assertDoesNotExist()

        // Something else than Carbure answers
        compose.onNodeWithText("Test the connection").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("No Carbure server", substring = true).assertExists()

        auth.onHealth = { ServerHealth(version = "1.14.0") }
        compose.onNodeWithText("Test the connection").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { preferences.serverConfigured.value }
        assertEquals("https://carbure.example/api/", preferences.serverUrl.value)
    }

    @Test
    fun theInstallationGuideAndTheDemoAreOffered() {
        setScreen(darkTheme = true) { FirstLaunchScreen(viewModel = viewModel) }

        compose.onNodeWithText("How to install a server").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Try the demo").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(1, auth.demos)
    }
}
