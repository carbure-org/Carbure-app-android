package org.carbure.app

import android.content.Context
import android.content.res.Configuration
import androidx.fragment.app.FragmentActivity
import java.util.Locale

/**
 * Host of the screen tests (debug builds only): a [FragmentActivity] as [MainActivity], for the
 * biometric prompt, without the Hilt graph, with the resources in English whatever the language
 * of the device.
 */
class ScreenTestActivity : FragmentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val english = Configuration(newBase.resources.configuration).apply { setLocale(Locale.US) }
        super.attachBaseContext(newBase.createConfigurationContext(english))
    }
}
