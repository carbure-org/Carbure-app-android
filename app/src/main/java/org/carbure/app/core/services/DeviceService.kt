package org.carbure.app.core.services

import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import org.carbure.app.BuildConfig
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.network.DeviceInfo
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject
import javax.inject.Singleton

/** Device identity and push token, sent with the login request so the server can push. */
@Singleton
class DeviceService @Inject constructor(preferences: AppPreferences, private val pushProvider: PushProvider) :
    PushTokenSource {
    /** Kept in memory only: [refreshDeviceToken] asks the push service for it at each login. */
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

    override val isPushConfigured: Boolean
        get() = pushProvider.isConfigured

    override fun updateDeviceToken(token: String) {
        _deviceToken.value = token
    }

    override suspend fun refreshDeviceToken(): String? {
        if (!isPushConfigured) return _deviceToken.value
        val token = runSuspendCatching { withTimeoutOrNull(TOKEN_TIMEOUT_MS) { pushProvider.token() } }
            .onFailure { error -> Log.w(TAG, "Unable to fetch the push token", error) }
            .getOrNull()
        token?.let(::updateDeviceToken)
        return _deviceToken.value
    }

    private companion object {
        const val TAG = "DeviceService"
        const val TOKEN_TIMEOUT_MS = 3_000L
    }
}
