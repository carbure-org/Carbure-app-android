package org.carbure.app.features.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.network.AuthService
import org.carbure.app.shared.UiText
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject

/** What the first launch shows: the server being typed and the result of its test. */
data class FirstLaunchUiState(
    val serverUrl: String = "",
    val serverCheck: ServerCheck = ServerCheck.Idle,
    val isOpeningDemo: Boolean = false,
    val errorMessage: UiText? = null,
) {
    val canTest: Boolean
        get() = ServerConfiguration.isValidUrl(serverUrl) && !isOpeningDemo &&
            serverCheck != ServerCheck.Checking && serverCheck !is ServerCheck.Reachable
}

/** First launch: the server of the user, saved once its test succeeds, or the demo. */
@HiltViewModel
class FirstLaunchViewModel @Inject constructor(
    private val authService: AuthService,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FirstLaunchUiState())
    val uiState: StateFlow<FirstLaunchUiState> = _uiState.asStateFlow()

    private var checkJob: Job? = null

    /** Updates the server typed, whose previous test no longer applies. */
    fun onServerUrlChange(value: String) {
        checkJob?.cancel()
        _uiState.update { it.copy(serverUrl = value, serverCheck = ServerCheck.Idle) }
    }

    /**
     * Tests the typed server. Once it works with the app, it is saved after the time to read the
     * result: the login then replaces this screen.
     */
    fun testServer() {
        if (!_uiState.value.canTest) return
        val url = _uiState.value.serverUrl.trim()
        checkJob = viewModelScope.launch {
            _uiState.update { it.copy(serverCheck = ServerCheck.Checking) }
            val check = authService.checkServer(url)
            _uiState.update { it.copy(serverCheck = check) }
            if (check is ServerCheck.Reachable) {
                delay(RESULT_DISPLAY_MS)
                preferences.setServerUrl(url)
            }
        }
    }

    /** Explores the app on the public demo server, without saving any server. */
    fun startDemo() {
        if (_uiState.value.isOpeningDemo) return
        checkJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(serverCheck = ServerCheck.Idle, isOpeningDemo = true, errorMessage = null) }
            val failed = runSuspendCatching { authService.startDemo() }.isFailure
            val message = if (failed) UiText.Resource(R.string.error_demo_unavailable) else null
            _uiState.update { it.copy(isOpeningDemo = false, errorMessage = message) }
        }
    }

    /** Hides the error shown. */
    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    companion object {
        /** Time to read that the server works before the login shows. */
        const val RESULT_DISPLAY_MS = 1_200L
    }
}
