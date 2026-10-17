package io.carbure.app.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.carbure.app.core.data.AppPreferences
import io.carbure.app.core.data.CarbureRepository
import io.carbure.app.core.data.ServerConfiguration
import io.carbure.app.core.services.BiometricAuthService
import io.carbure.app.core.services.CredentialStore
import io.carbure.app.core.services.DeviceService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PushTestResult { Success, Failure }

data class SettingsUiState(
    val serverUrl: String = ServerConfiguration.DEFAULT_BASE_URL,
    val editedUrl: String = serverUrl,
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = false,
    val hasDeviceToken: Boolean = false,
    val isSendingPush: Boolean = false,
    val pushTestResult: PushTestResult? = null,
) {
    val isEditedUrlValid: Boolean get() = ServerConfiguration.isValidUrl(editedUrl)
    val hasChanges: Boolean get() = editedUrl != serverUrl
    val canSave: Boolean get() = hasChanges && isEditedUrlValid
    val showInvalidUrl: Boolean get() = editedUrl.isNotEmpty() && !isEditedUrlValid
    val isDefaultServer: Boolean get() = serverUrl == ServerConfiguration.DEFAULT_BASE_URL
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val biometricService: BiometricAuthService,
    private val credentialStore: CredentialStore,
    private val repository: CarbureRepository,
    deviceService: DeviceService,
) : ViewModel() {

    private val editedUrl = MutableStateFlow(preferences.serverUrl.value)
    private val pushState = MutableStateFlow<Pair<Boolean, PushTestResult?>>(false to null)
    private val biometricAvailable = MutableStateFlow(biometricService.isBiometricAvailable)

    private val _saved = Channel<Unit>(Channel.CONFLATED)
    /** Fires each time a setting is saved, to show the confirmation toast. */
    val saved = _saved.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.serverUrl,
        editedUrl,
        combine(biometricAvailable, preferences.biometricEnabled, ::Pair),
        deviceService.deviceToken,
        pushState,
    ) { server, edited, (available, enabled), token, (sending, result) ->
        SettingsUiState(server, edited, available, enabled, token != null, sending, result)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        SettingsUiState(
            serverUrl = preferences.serverUrl.value,
            editedUrl = preferences.serverUrl.value,
            biometricAvailable = biometricAvailable.value,
            biometricEnabled = preferences.biometricEnabled.value,
            hasDeviceToken = deviceService.deviceToken.value != null,
        ),
    )

    fun refreshBiometricAvailability() {
        biometricAvailable.value = biometricService.isBiometricAvailable
    }

    fun onUrlChange(value: String) {
        editedUrl.value = value
    }

    fun save() {
        if (!uiState.value.canSave) return
        preferences.setServerUrl(editedUrl.value.trim())
        editedUrl.value = preferences.serverUrl.value
        // The previous result was about the previous server.
        pushState.value = false to null
        _saved.trySend(Unit)
    }

    fun resetToDefault() {
        preferences.setServerUrl(ServerConfiguration.DEFAULT_BASE_URL)
        editedUrl.value = ServerConfiguration.DEFAULT_BASE_URL
        _saved.trySend(Unit)
    }

    /** Credentials are only stored at the next sign-in; turning it off forgets them now. */
    fun setBiometricEnabled(enabled: Boolean) {
        preferences.setBiometricEnabled(enabled)
        if (!enabled) credentialStore.deleteCredentials()
    }

    fun sendTestPush() {
        if (pushState.value.first) return
        pushState.value = true to null
        viewModelScope.launch {
            val sent = repository.sendTestPush()
            pushState.update { false to if (sent) PushTestResult.Success else PushTestResult.Failure }
            repository.clearError()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
