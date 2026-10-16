package io.carbure.app.features.login

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.carbure.app.R
import io.carbure.app.core.data.AppPreferences
import io.carbure.app.core.data.ServerConfiguration
import io.carbure.app.core.network.AuthService
import io.carbure.app.core.services.BiometricAuthService
import io.carbure.app.core.services.BiometricException
import io.carbure.app.core.services.CredentialStore
import io.carbure.app.shared.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val serverUrl: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
    val canUseBiometricLogin: Boolean = false,
) {
    val isFormValid: Boolean
        get() = username.isNotBlank() && password.isNotEmpty() && ServerConfiguration.isValidUrl(serverUrl)
}

/**
 * Login form state and authentication: password login, and biometric login replaying the
 * credentials saved in [CredentialStore] when the user enabled it.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authService: AuthService,
    private val preferences: AppPreferences,
    private val credentialStore: CredentialStore,
    private val biometricService: BiometricAuthService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(
            username = preferences.savedUsername,
            serverUrl = preferences.serverUrl.value,
        )
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        refreshBiometricAvailability()
    }

    fun onUsernameChange(value: String) = _uiState.update { it.copy(username = value) }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value) }

    fun onServerUrlChange(value: String) = _uiState.update { it.copy(serverUrl = value) }

    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    fun login() {
        val state = _uiState.value
        if (!state.isFormValid) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_fill_fields)) }
            return
        }
        val username = state.username.trim()
        preferences.setServerUrl(state.serverUrl.trim())

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                authService.login(username, state.password)
                preferences.savedUsername = username
                if (preferences.biometricEnabled.value) {
                    credentialStore.saveCredentials(username, state.password)
                }
                _uiState.update { it.copy(password = "", isLoading = false) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                handleLoginError(error)
            }
        }
    }

    fun loginWithBiometrics(activity: FragmentActivity, promptTitle: String, promptCancel: String) {
        if (!_uiState.value.canUseBiometricLogin) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_biometric_login_unavailable)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                biometricService.authenticate(activity, promptTitle, promptCancel)
                val credentials = credentialStore.getCredentials()
                if (credentials == null) {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = UiText.Resource(R.string.error_no_saved_credentials))
                    }
                    return@launch
                }
                authService.login(credentials.username, credentials.password)
                _uiState.update { it.copy(username = credentials.username, isLoading = false) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: BiometricException) {
                _uiState.update { it.copy(isLoading = false, errorMessage = biometricErrorMessage(error)) }
            } catch (error: Exception) {
                handleLoginError(error)
            }
        }
    }

    /** Re-evaluated on resume: the user may have enrolled a fingerprint in the meantime. */
    fun refreshBiometricAvailability() {
        _uiState.update {
            it.copy(
                canUseBiometricLogin = preferences.biometricEnabled.value &&
                    biometricService.isBiometricAvailable &&
                    credentialStore.hasStoredCredentials
            )
        }
    }

    private fun handleLoginError(error: Exception) {
        if (isUnauthorized(error) && preferences.biometricEnabled.value) {
            credentialStore.deleteCredentials()
        }
        _uiState.update { it.copy(isLoading = false, errorMessage = loginErrorMessage(error)) }
        refreshBiometricAvailability()
    }

    private fun biometricErrorMessage(error: BiometricException): UiText? = when (error) {
        BiometricException.Cancelled -> null
        BiometricException.NotAvailable -> UiText.Resource(R.string.error_biometric_not_available)
        BiometricException.NotEnrolled -> UiText.Resource(R.string.error_biometric_not_enrolled)
        is BiometricException.Failed -> UiText.Resource(R.string.error_biometric_failed)
    }
}
