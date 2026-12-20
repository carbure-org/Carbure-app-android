package org.carbure.app.features.login

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.BuildConfig
import org.carbure.app.R
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.data.ServerLinks
import org.carbure.app.core.network.AuthService
import org.carbure.app.core.network.LoginResult
import org.carbure.app.core.network.MfaChallenge
import org.carbure.app.core.network.VerifiedLogin
import org.carbure.app.core.network.requiresUpdate
import org.carbure.app.core.services.BiometricAuthService
import org.carbure.app.core.services.BiometricException
import org.carbure.app.core.services.CredentialStore
import org.carbure.app.shared.UiText
import javax.crypto.Cipher
import javax.inject.Inject

/** What the login screen shows: the form, the progress and the second factor being asked. */
data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val serverUrl: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
    val canUseBiometricLogin: Boolean = false,
    /** Second step of a two-factor login, while the code is asked. */
    val mfaChallenge: MfaChallenge? = null,
    val mfaCode: String = "",
    /** Recovery codes given once when the authenticator was registered at login. */
    val recoveryCodes: List<String> = emptyList(),
    /** A server link waits for confirmation: no automatic biometric login meanwhile. */
    val hasPendingServerLink: Boolean = false,
    /** Result of the last test of [serverUrl], reset when the URL changes. */
    val serverCheck: ServerCheck = ServerCheck.Idle,
) {
    val isFormValid: Boolean
        get() = username.isNotBlank() && password.isNotEmpty() && ServerConfiguration.isValidUrl(serverUrl)

    val isServerUrlValid: Boolean get() = ServerConfiguration.isValidUrl(serverUrl)

    val isMfaCodeValid: Boolean get() = mfaCode.trim().length >= MIN_MFA_CODE_LENGTH

    private companion object {
        /** The 6 digits of an authenticator app; a recovery code is longer. */
        const val MIN_MFA_CODE_LENGTH = 6
    }
}

/** Result of the test of a server URL from the login screen. */
sealed interface ServerCheck {
    data object Idle : ServerCheck
    data object Checking : ServerCheck
    data class Reachable(val version: String) : ServerCheck

    /** The server answers but needs a newer version of the app. */
    data object UpdateRequired : ServerCheck
    data object Unreachable : ServerCheck
}

/** Credentials of a login waiting for its second factor, saved once it succeeds. */
private data class PendingLogin(val username: String, val password: String, val remember: Boolean)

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
    serverLinks: ServerLinks,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(
            username = preferences.savedUsername,
            serverUrl = preferences.serverUrl.value,
        ),
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var pendingLogin: PendingLogin? = null
    private var verifiedLogin: VerifiedLogin? = null
    private var serverCheckJob: Job? = null
    private var mfaJob: Job? = null

    init {
        refreshBiometricAvailability()
        viewModelScope.launch {
            // The settings may move the app to another server while this form lives
            preferences.serverUrl.drop(1).collect { url ->
                _uiState.update { it.withServerUrl(url) }
                refreshBiometricAvailability()
            }
        }
        viewModelScope.launch {
            serverLinks.pending.collect { link -> _uiState.update { it.copy(hasPendingServerLink = link != null) } }
        }
        viewModelScope.launch {
            serverLinks.applied.filterNotNull().collect { link ->
                _uiState.update {
                    it.withServerUrl(link.serverUrl).copy(username = link.username ?: it.username, password = "")
                }
                refreshBiometricAvailability()
            }
        }
    }

    /** Updates the username typed. */
    fun onUsernameChange(value: String) = _uiState.update { it.copy(username = value) }

    /** Updates the password typed. */
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value) }

    /** Updates the server typed, whose previous test no longer applies. */
    fun onServerUrlChange(value: String) = _uiState.update { it.withServerUrl(value) }

    /** Checks that the typed server URL answers `GET health`, without saving it. */
    fun testServer() {
        val serverUrl = _uiState.value.serverUrl
        if (!ServerConfiguration.isValidUrl(serverUrl)) return
        serverCheckJob?.cancel()
        _uiState.update { it.copy(serverCheck = ServerCheck.Checking) }
        serverCheckJob = viewModelScope.launch {
            val result = try {
                val health = authService.health(serverUrl.trim())
                if (health.requiresUpdate(BuildConfig.VERSION_NAME)) {
                    ServerCheck.UpdateRequired
                } else {
                    ServerCheck.Reachable(health.version.orEmpty())
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                ServerCheck.Unreachable
            }
            // The URL may have been edited while the server was answering
            _uiState.update { if (it.serverUrl == serverUrl) it.copy(serverCheck = result) else it }
        }
    }

    private fun LoginUiState.withServerUrl(url: String): LoginUiState {
        if (url == serverUrl) return this
        serverCheckJob?.cancel()
        return copy(serverUrl = url, serverCheck = ServerCheck.Idle)
    }

    /** Hides the error shown. */
    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    /**
     * Explores the app on the public demo server, whose sample data is shared by every
     * visitor. The configured server and the saved credentials are untouched.
     */
    fun startDemo() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, password = "") }
            val message = try {
                authService.startDemo()
                null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                UiText.Resource(R.string.error_demo_unavailable)
            }
            _uiState.update { it.copy(isLoading = false, errorMessage = message) }
        }
    }

    /** Signs in with the form; the password is kept for the biometric login when it is enabled. */
    fun login() {
        val state = _uiState.value
        // The keyboard action can submit again while a login is running
        if (state.isLoading) return
        if (!state.isFormValid) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_fill_fields)) }
            return
        }
        val username = state.username.trim()
        preferences.setServerUrl(state.serverUrl.trim())

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                handle(
                    authService.login(username, state.password),
                    PendingLogin(username, state.password, remember = true),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                handleLoginError(error)
            }
        }
    }

    /** Signs in with the saved credentials once the system prompt has recognised the user. */
    fun loginWithBiometrics(activity: FragmentActivity, promptTitle: String, promptCancel: String) =
        loginWithBiometrics { cipher -> biometricService.authenticate(activity, promptTitle, promptCancel, cipher) }

    /** [authenticate] shows the biometric prompt and returns the cipher it authorized. */
    internal fun loginWithBiometrics(authenticate: suspend (Cipher) -> Cipher) {
        if (_uiState.value.isLoading) return
        if (!_uiState.value.canUseBiometricLogin) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_biometric_login_unavailable)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val locked = credentialStore.lockedCredentials()
                if (locked == null) {
                    refreshBiometricAvailability()
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = UiText.Resource(R.string.error_no_saved_credentials))
                    }
                    return@launch
                }
                // The password is only sent to the server it was typed for, whatever the form shows
                if (ServerConfiguration.normalize(_uiState.value.serverUrl.trim()) != locked.server) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = UiText.Resource(R.string.error_credentials_other_server),
                        )
                    }
                    return@launch
                }
                val cipher = authenticate(locked.cipher)
                val credentials = credentialStore.unlock(locked, cipher)
                if (credentials == null) {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = UiText.Resource(R.string.error_no_saved_credentials))
                    }
                    return@launch
                }
                preferences.setServerUrl(credentials.server)
                _uiState.update { it.copy(username = credentials.username) }
                handle(
                    authService.login(credentials.username, credentials.password),
                    PendingLogin(credentials.username, credentials.password, remember = false),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: BiometricException) {
                _uiState.update { it.copy(isLoading = false, errorMessage = biometricErrorMessage(error)) }
            } catch (error: Exception) {
                handleLoginError(error)
            }
        }
    }

    /** Updates the code of the second factor and hides the previous error. */
    fun onMfaCodeChange(value: String) = _uiState.update { it.copy(mfaCode = value, errorMessage = null) }

    /** Sends the code of the second factor of the login in progress. */
    fun submitMfaCode() {
        val state = _uiState.value
        val challenge = state.mfaChallenge ?: return
        if (!state.isMfaCodeValid || state.isLoading) return

        mfaJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val verified = authService.verifyMfa(challenge, state.mfaCode)
                verifiedLogin = verified
                _uiState.update { it.copy(mfaChallenge = null, mfaCode = "", isLoading = false) }
                // The session opens once the user has kept his recovery codes
                if (verified.recoveryCodes.isEmpty()) {
                    completeLogin()
                } else {
                    _uiState.update { it.copy(recoveryCodes = verified.recoveryCodes) }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                handleMfaError(error)
            }
        }
    }

    /** Gives up the second factor and goes back to the login form. */
    fun cancelMfa() {
        // A code being checked would otherwise open the session once the server answers
        mfaJob?.cancel()
        mfaJob = null
        pendingLogin = null
        _uiState.update { it.copy(mfaChallenge = null, mfaCode = "", isLoading = false) }
    }

    /** The user has kept his recovery codes: open the session. */
    fun acknowledgeRecoveryCodes() {
        _uiState.update { it.copy(recoveryCodes = emptyList()) }
        completeLogin()
    }

    /** Re-evaluated on resume: the user may have enrolled a fingerprint in the meantime. */
    fun refreshBiometricAvailability() {
        _uiState.update {
            it.copy(
                canUseBiometricLogin = preferences.biometricEnabled.value &&
                    biometricService.isBiometricAvailable &&
                    credentialStore.hasStoredCredentials,
            )
        }
    }

    private fun handle(result: LoginResult, login: PendingLogin) {
        pendingLogin = login
        when (result) {
            LoginResult.Session -> completeLogin()

            is LoginResult.Challenge -> _uiState.update {
                it.copy(mfaChallenge = result.challenge, mfaCode = "", isLoading = false)
            }
        }
    }

    /** Saves what the login needs to remember; the open session shows the app. */
    private fun completeLogin() {
        val login = pendingLogin
        if (login != null && login.remember) {
            preferences.savedUsername = login.username
            if (preferences.biometricEnabled.value) {
                credentialStore.saveCredentials(
                    login.username,
                    login.password,
                    preferences.serverUrl.value.let(ServerConfiguration::normalize),
                )
            }
        }
        pendingLogin = null
        verifiedLogin?.let(authService::open)
        verifiedLogin = null
        _uiState.update { it.copy(password = "", isLoading = false) }
    }

    private fun handleMfaError(error: Exception) {
        when (httpCode(error)) {
            HTTP_UNAUTHORIZED -> _uiState.update {
                it.copy(
                    isLoading = false,
                    mfaCode = "",
                    errorMessage = UiText.Resource(R.string.error_mfa_invalid_code),
                )
            }

            HTTP_FORBIDDEN -> {
                cancelMfa()
                _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_mfa_expired)) }
            }

            HTTP_LOCKED -> {
                cancelMfa()
                _uiState.update { it.copy(errorMessage = loginErrorMessage(error)) }
            }

            else -> _uiState.update { it.copy(isLoading = false, errorMessage = loginErrorMessage(error)) }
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
