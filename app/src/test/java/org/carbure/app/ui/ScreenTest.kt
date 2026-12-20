package org.carbure.app.ui

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.fragment.app.FragmentActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.carbure.app.shared.theme.CarbureTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screen test: a composable of the app rendered on Robolectric (a phone, in English), with the
 * semantics of the Compose tests and a screenshot compared by Roborazzi with the reference in
 * app/src/test/screenshots (`./gradlew verifyRoborazziPlayDebug`, `recordRoborazziPlayDebug`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h891dp-xhdpi")
abstract class ScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    /** Shows [content] in the theme of the app, in a FragmentActivity as MainActivity (biometric prompt). */
    protected fun setScreen(darkTheme: Boolean = false, content: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        activity.setContent {
            CarbureTheme(darkTheme = darkTheme) {
                Surface(color = MaterialTheme.colorScheme.background, content = content)
            }
        }
        compose.waitForIdle()
    }

    /** Captures the whole screen as `<name>.png`, compared with its reference when verifying. */
    protected fun screenshot(name: String) {
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }
}
