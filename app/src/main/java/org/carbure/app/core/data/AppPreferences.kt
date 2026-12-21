package org.carbure.app.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.carbure.app.core.theme.AppTheme
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Non-sensitive settings persisted across launches: the Android counterpart of the
 * `UserDefaults` keys used by the iOS app. Credentials live in [CredentialStore] instead.
 */
@Singleton
class AppPreferences @Inject constructor(@ApplicationContext context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private val _serverUrl = MutableStateFlow(
        prefs.getString(Keys.SERVER_URL, null) ?: ServerConfiguration.DEFAULT_BASE_URL,
    )

    /** Server URL as typed by the user; see [ServerConfiguration.normalize] for the request form. */
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _serverConfigured = MutableStateFlow(prefs.contains(Keys.SERVER_URL))

    /** Whether a server was ever saved: until then, the app welcomes a new user. */
    val serverConfigured: StateFlow<Boolean> = _serverConfigured.asStateFlow()

    private val _theme = MutableStateFlow(AppTheme.fromApi(prefs.getString(Keys.THEME, null)) ?: AppTheme.System)

    /** Last display theme, applied at launch before the profile loads. */
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean(Keys.BIOMETRIC_ENABLED, false))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    /** Saves the server URL as typed by the user. */
    fun setServerUrl(url: String) {
        prefs.edit { putString(Keys.SERVER_URL, url) }
        _serverUrl.value = url
        _serverConfigured.value = true
    }

    /** Saves the display theme, applied at the next launch before the profile loads. */
    fun setTheme(theme: AppTheme) {
        prefs.edit { putString(Keys.THEME, theme.apiValue) }
        _theme.value = theme
    }

    /** Saves whether the user signs in with biometrics. */
    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(Keys.BIOMETRIC_ENABLED, enabled) }
        _biometricEnabled.value = enabled
    }

    var savedUsername: String
        get() = prefs.getString(Keys.SAVED_USERNAME, null).orEmpty()
        set(value) = prefs.edit { putString(Keys.SAVED_USERNAME, value) }

    /** ISO 4217 code of the amounts of the server, null until it has answered; see [ServerCurrency]. */
    var currency: String?
        get() = prefs.getString(Keys.CURRENCY, null)
        set(value) = prefs.edit { putString(Keys.CURRENCY, value) }

    /** The push token was stored here in clear by earlier versions; it now stays in memory. */
    fun forgetLegacyDevicePushToken() {
        if (prefs.contains(Keys.LEGACY_DEVICE_TOKEN)) prefs.edit { remove(Keys.LEGACY_DEVICE_TOKEN) }
    }

    private object Keys {
        const val SERVER_URL = "serverURL"
        const val SAVED_USERNAME = "savedUsername"
        const val BIOMETRIC_ENABLED = "biometricAuthEnabled"
        const val LEGACY_DEVICE_TOKEN = "devicePushToken"
        const val THEME = "appTheme"
        const val CURRENCY = "serverCurrency"
    }

    private companion object {
        const val FILE_NAME = "carbure_preferences"
    }
}
