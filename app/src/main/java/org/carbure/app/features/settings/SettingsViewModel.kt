package org.carbure.app.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.data.ServerSwitcher
import org.carbure.app.core.network.AuthService
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.core.network.PushDeviceResult
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.services.BiometricAuthService
import org.carbure.app.core.services.CredentialStore
import org.carbure.app.core.services.PushTokenSource
import org.carbure.app.features.login.ServerCheck
import org.carbure.app.features.login.checkServer
import org.carbure.app.shared.UiText
import org.carbure.app.shared.WhileUiSubscribed
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject

/** Outcome of the test notification sent from the settings. */
sealed interface PushTestResult {
    data object Success : PushTestResult
    data class Failure(val message: UiText) : PushTestResult

    companion object {
        /** Outcome of the test notification from the result of each device. */
        fun of(results: List<PushDeviceResult>?): PushTestResult = when {
            results == null -> Failure(UiText.Resource(R.string.push_failed))

            results.isEmpty() -> Failure(UiText.Resource(R.string.push_no_device))

            results.any { it.success } -> Success

            else -> {
                val reason = results.firstNotNullOfOrNull { it.error ?: it.status }
                Failure(
                    reason?.let { UiText.Resource(R.string.push_refused, listOf(it)) }
                        ?: UiText.Resource(R.string.push_failed),
                )
            }
        }
    }
}

/** What the settings screen shows; [editedUrl] is the server being typed. */
data class SettingsUiState(
    val serverUrl: String = ServerConfiguration.DEFAULT_BASE_URL,
    val editedUrl: String = serverUrl,
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = false,
    val hasDeviceToken: Boolean = false,
    /** False when the build has no Firebase configuration: no notification at all. */
    val pushConfigured: Boolean = true,
    val isSendingPush: Boolean = false,
    val pushTestResult: PushTestResult? = null,
    /** Server waiting for the user to confirm the change. */
    val pendingServerUrl: String? = null,
    /** False when the administrator of the server has not configured push; null while unknown. */
    val serverPushAvailable: Boolean? = null,
) {
    /** The test is offered unless the server is known not to send push notifications. */
    val serverSendsPush: Boolean get() = serverPushAvailable != false

    val isEditedUrlValid: Boolean get() = ServerConfiguration.isValidUrl(editedUrl)
    val hasChanges: Boolean get() = editedUrl != serverUrl
    val canSave: Boolean get() = hasChanges && isEditedUrlValid
    val showInvalidUrl: Boolean get() = editedUrl.isNotEmpty() && !isEditedUrlValid
    val isDefaultServer: Boolean get() = serverUrl == ServerConfiguration.DEFAULT_BASE_URL
}

/** Settings of the app: the server, confirmed before a change, the biometric login and the test notification. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val biometricService: BiometricAuthService,
    private val credentialStore: CredentialStore,
    private val serverSwitcher: ServerSwitcher,
    private val repository: CarbureRepository,
    private val pushTokens: PushTokenSource,
    private val authService: AuthService,
    private val profileApi: ProfileApi,
    private val session: SessionManager,
) : ViewModel() {

    private val editedUrl = MutableStateFlow(preferences.serverUrl.value)
    private val pushState = MutableStateFlow<Pair<Boolean, PushTestResult?>>(false to null)
    private val biometricAvailable = MutableStateFlow(biometricService.isBiometricAvailable)
    private val pendingServerUrl = MutableStateFlow<String?>(null)
    private val serverPushAvailable = MutableStateFlow<Boolean?>(null)

    init {
        // Whether the server can send push notifications, to offer the test only then
        if (session.isAuthenticated) {
            viewModelScope.launch {
                runSuspendCatching { profileApi.notifications() }
                    .onSuccess { serverPushAvailable.value = it.pushAvailable }
            }
        }
    }

    private val _serverCheck = MutableStateFlow<ServerCheck>(ServerCheck.Idle)

    /** Result of the last test of the typed server, reset when it changes. */
    val serverCheck: StateFlow<ServerCheck> = _serverCheck.asStateFlow()
    private var serverCheckJob: Job? = null

    private val _saved = Channel<Unit>(Channel.CONFLATED)

    /** Fires each time a setting is saved, to show the confirmation toast. */
    val saved = _saved.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.serverUrl,
        editedUrl,
        combine(biometricAvailable, preferences.biometricEnabled, ::Pair),
        pushTokens.deviceToken,
        combine(pushState, pendingServerUrl, serverPushAvailable, ::Triple),
    ) { server, edited, (available, enabled), token, (push, pending, serverPush) ->
        val (sending, result) = push
        SettingsUiState(
            server,
            edited,
            available,
            enabled,
            token != null,
            pushTokens.isPushConfigured,
            sending,
            result,
            pending,
            serverPush,
        )
    }.stateIn(
        viewModelScope,
        WhileUiSubscribed,
        SettingsUiState(
            serverUrl = preferences.serverUrl.value,
            editedUrl = preferences.serverUrl.value,
            biometricAvailable = biometricAvailable.value,
            biometricEnabled = preferences.biometricEnabled.value,
            hasDeviceToken = pushTokens.deviceToken.value != null,
            pushConfigured = pushTokens.isPushConfigured,
        ),
    )

    /** Reads again whether biometrics can be used, e.g. back from the system settings. */
    fun refreshBiometricAvailability() {
        biometricAvailable.value = biometricService.isBiometricAvailable
    }

    /** Updates the server being typed. */
    fun onUrlChange(value: String) {
        if (value == editedUrl.value) return
        serverCheckJob?.cancel()
        _serverCheck.value = ServerCheck.Idle
        editedUrl.value = value
    }

    /** Tests the typed server, without saving it. */
    fun testServer() {
        val url = editedUrl.value
        if (!ServerConfiguration.isValidUrl(url) || _serverCheck.value == ServerCheck.Checking) return
        _serverCheck.value = ServerCheck.Checking
        serverCheckJob = viewModelScope.launch { _serverCheck.value = authService.checkServer(url) }
    }

    /** Uses the typed server once valid and changed; another server is confirmed first. */
    fun save() {
        if (!uiState.value.canSave) return
        requestServer(editedUrl.value.trim())
    }

    /** Goes back to the default server, confirmed first like any other one. */
    fun resetToDefault() = requestServer(ServerConfiguration.DEFAULT_BASE_URL)

    /** Uses the server the user confirmed: the session ends and the saved password is forgotten. */
    fun confirmServerChange() {
        val url = pendingServerUrl.value ?: return
        pendingServerUrl.value = null
        applyServer(url)
    }

    /** Keeps the current server and restores the field. */
    fun dismissServerChange() {
        pendingServerUrl.value = null
        onUrlChange(preferences.serverUrl.value)
    }

    /** Asks before using another server: the session and the saved password belong to this one. */
    private fun requestServer(url: String) {
        if (serverSwitcher.isOtherServer(url)) pendingServerUrl.value = url else applyServer(url)
    }

    private fun applyServer(url: String) {
        serverSwitcher.switchTo(url)
        onUrlChange(preferences.serverUrl.value)
        // The previous result was about the previous server.
        pushState.value = false to null
        _saved.trySend(Unit)
    }

    /** Credentials are only stored at the next sign-in; turning it off forgets them now. */
    fun setBiometricEnabled(enabled: Boolean) {
        preferences.setBiometricEnabled(enabled)
        if (!enabled) credentialStore.deleteCredentials()
    }

    /** Asks the server to notify every device of the user, unless a test is running. */
    fun sendTestPush() {
        if (pushState.value.first) return
        pushState.value = true to null
        viewModelScope.launch {
            val result = PushTestResult.of(repository.sendTestPush())
            pushState.update { false to result }
        }
    }
}
