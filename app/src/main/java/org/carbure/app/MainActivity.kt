package org.carbure.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import org.carbure.app.core.data.ServerLinks
import org.carbure.app.core.services.PushProvider
import org.carbure.app.core.theme.ThemeRepository
import org.carbure.app.shared.theme.CarbureTheme
import javax.inject.Inject

/** A [FragmentActivity] because the biometric prompt is hosted by one. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var serverLinks: ServerLinks

    @Inject lateinit var themeRepository: ThemeRepository

    @Inject lateinit var pushProvider: PushProvider

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        // A recreated activity has already read the link it was opened with
        if (savedInstanceState == null) serverLinks.receive(intent?.dataString)
        setContent {
            val theme by themeRepository.theme.collectAsStateWithLifecycle()
            val dark = theme.isDark(isSystemInDarkTheme())
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            CarbureTheme(darkTheme = dark) {
                CarbureApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        serverLinks.receive(intent.dataString)
    }

    /** Only when the build can receive push: never in the `foss` flavor. */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !pushProvider.isConfigured) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
