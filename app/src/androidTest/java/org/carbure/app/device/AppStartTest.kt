package org.carbure.app.device

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.carbure.app.MainActivity
import org.carbure.app.R
import org.carbure.app.core.data.AppPreferences
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real app on the device, from a fresh install (the orchestrator clears its data before each
 * test): Hilt graph, theme, navigation, and the login links it is opened with.
 */
@RunWith(AndroidJUnit4::class)
class AppStartTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    /** The prompt for notifications (play builds with Firebase) would cover the screen. */
    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After
    fun close() {
        scenario?.close()
    }

    @Test
    fun aFreshInstallAsksForTheServer() {
        scenario = ActivityScenario.launch(MainActivity::class.java)

        waitForText(context.getString(R.string.server_test_connection))
        compose.onNodeWithText(context.getString(R.string.server_test_connection)).assertIsNotEnabled()
        compose.onNodeWithText(context.getString(R.string.server_url)).assertIsDisplayed()
    }

    @Test
    fun theLoginOpensOnceAServerIsSaved() {
        AppPreferences(context).setServerUrl("https://budget.example.org/api/")
        scenario = ActivityScenario.launch(MainActivity::class.java)

        waitForText(context.getString(R.string.login_sign_in))
        compose.onNodeWithText(context.getString(R.string.login_sign_in)).assertIsNotEnabled()
        compose.onNodeWithText(context.getString(R.string.login_username)).assertIsDisplayed()
    }

    @Test
    fun aLoginLinkAsksBeforeUsingItsServer() {
        val server = "https://budget.example.org/api/"
        val link = Uri.parse("https://carbure.org/app/?server=${Uri.encode(server)}&user=alice")
        scenario = ActivityScenario.launch(
            Intent(Intent.ACTION_VIEW, link).setClass(context, MainActivity::class.java),
        )

        waitForText(context.getString(R.string.server_link_title))
        compose.onNodeWithText("budget.example.org", substring = true).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.server_link_use)).performClick()

        waitForText("alice")
    }

    /** The app starts and loads asynchronously: waits for [text] up to 10 s. */
    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
