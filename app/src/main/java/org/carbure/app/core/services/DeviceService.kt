package org.carbure.app.core.services

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import org.carbure.app.BuildConfig
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.network.DeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Device identity and FCM token, sent with the login request so the server can push. */
@Singleton
class DeviceService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: AppPreferences,
) : PushTokenSource {
    /** Kept in memory only: [refreshDeviceToken] asks Firebase for it at each login. */
    private val _deviceToken = MutableStateFlow<String?>(null)
    override val deviceToken: StateFlow<String?> = _deviceToken.asStateFlow()

    init {
        preferences.forgetLegacyDevicePushToken()
    }

    /** Device model, e.g. "Pixel 8": the counterpart of the iOS model identifier. */
    val deviceName: String
        get() = if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) {
            Build.MODEL
        } else {
            "${Build.MANUFACTURER} ${Build.MODEL}"
        }

    override fun deviceInfo(token: String): DeviceInfo = DeviceInfo(
        name = deviceName,
        token = token,
        platform = DeviceInfo.PLATFORM,
        model = deviceName,
        osVersion = "Android ${Build.VERSION.RELEASE}",
        appVersion = BuildConfig.VERSION_NAME,
    )

    /** True once a `google-services.json` is bundled with the build. */
    override val isPushConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    override fun updateDeviceToken(token: String) {
        _deviceToken.value = token
    }

    override suspend fun refreshDeviceToken(): String? {
        if (!isPushConfigured) return _deviceToken.value
        val token = try {
            withTimeoutOrNull(TOKEN_TIMEOUT_MS) { FirebaseMessaging.getInstance().token.await() }
        } catch (error: Exception) {
            Log.w(TAG, "Unable to fetch the FCM token", error)
            null
        }
        token?.let(::updateDeviceToken)
        return _deviceToken.value
    }

    private companion object {
        const val TAG = "DeviceService"
        const val TOKEN_TIMEOUT_MS = 3_000L
    }
}
