package org.carbure.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.carbure.app.ScreenTestActivity
import org.carbure.app.shared.theme.CarbureTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import java.util.Locale

/**
 * Screen test, on a device or an emulator: a composable of the app in its theme, checked through
 * the semantics of the Compose tests (texts, content descriptions read by TalkBack, taps). The
 * texts and the formats are the English ones, whatever the language of the device.
 */
@RunWith(AndroidJUnit4::class)
abstract class ScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ScreenTestActivity>()

    private val deviceLocale = Locale.getDefault()

    @Before
    fun useEnglishFormats() = Locale.setDefault(Locale.US)

    @After
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    /** Shows [content] in the theme of the app. */
    protected fun setScreen(darkTheme: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            CarbureTheme(darkTheme = darkTheme) {
                Surface(color = MaterialTheme.colorScheme.background, content = content)
            }
        }
        compose.waitForIdle()
    }
}
