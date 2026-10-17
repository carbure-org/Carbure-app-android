package io.carbure.app.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Non-sensitive settings persisted across launches: the Android counterpart of the
 * `UserDefaults` keys used by the iOS app. Credentials live in [CredentialStore] instead.
 */
@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private val _serverUrl = MutableStateFlow(prefs.getString(Keys.SERVER_URL, null) ?: ServerConfiguration.DEFAULT_BASE_URL)
    /** Server URL as typed by the user; see [ServerConfiguration.normalize] for the request form. */
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean(Keys.BIOMETRIC_ENABLED, false))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    fun setServerUrl(url: String) {
        prefs.edit { putString(Keys.SERVER_URL, url) }
        _serverUrl.value = url
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(Keys.BIOMETRIC_ENABLED, enabled) }
        _biometricEnabled.value = enabled
    }

    var savedUsername: String
        get() = prefs.getString(Keys.SAVED_USERNAME, null).orEmpty()
        set(value) = prefs.edit { putString(Keys.SAVED_USERNAME, value) }

    var devicePushToken: String?
        get() = prefs.getString(Keys.DEVICE_TOKEN, null)
        set(value) = prefs.edit { putString(Keys.DEVICE_TOKEN, value) }

    private object Keys {
        const val SERVER_URL = "serverURL"
        const val SAVED_USERNAME = "savedUsername"
        const val BIOMETRIC_ENABLED = "biometricAuthEnabled"
        const val DEVICE_TOKEN = "devicePushToken"
    }

    private companion object {
        const val FILE_NAME = "carbure_preferences"
    }
}
