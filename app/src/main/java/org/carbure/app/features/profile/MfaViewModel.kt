package org.carbure.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.features.profile.model.MfaCode
import org.carbure.app.features.profile.model.MfaSetup
import org.carbure.app.features.profile.model.MfaStatus
import org.carbure.app.shared.UiText
import org.carbure.app.shared.apiErrorMessage
import org.carbure.app.shared.errorMessage
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject

/** What a code of the authenticator app confirms, once two-factor authentication is on. */
enum class MfaAction { RenewCodes, Disable }

data class MfaUiState(
    val status: MfaStatus? = null,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    /** The authenticator app being set up, until its first code. */
    val setup: MfaSetup? = null,
    val action: MfaAction? = null,
    val code: String = "",
    val isBusy: Boolean = false,
    val error: UiText? = null,
    /** New recovery codes, shown once. */
    val recoveryCodes: List<String> = emptyList(),
    val message: UiText? = null,
) {
    val canSubmit: Boolean get() = code.isNotBlank() && !isBusy
}

/** Two-factor authentication of the account: set up, recovery codes and disabling. */
@HiltViewModel
class MfaViewModel @Inject constructor(private val api: ProfileApi) : ViewModel() {

    private val _state = MutableStateFlow(MfaUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = it.status == null, loadError = null) }
        viewModelScope.launch {
            runSuspendCatching { api.mfa() }
                .onSuccess { status -> _state.update { it.copy(status = status, isLoading = false) } }
                .onFailure { error -> _state.update { it.copy(isLoading = false, loadError = errorMessage(error)) } }
        }
    }

    /** Asks the server for a new secret, to add to the authenticator app. */
    fun startSetup() = busy {
        val setup = api.setupMfa()
        _state.update { it.copy(setup = setup, code = "") }
    }

    /** Asks the code of the app for [action]. */
    fun ask(action: MfaAction) {
        _state.update { it.copy(action = action, code = "", error = null, message = null) }
    }

    fun onCodeChange(code: String) {
        _state.update { it.copy(code = code, error = null) }
    }

    /** Leaves the setup or the action asked. */
    fun cancel() {
        _state.update { it.copy(setup = null, action = null, code = "", error = null) }
    }

    /** Sends the code: enables the app being set up, or confirms the action asked. */
    fun submit() {
        val state = _state.value
        if (!state.canSubmit) return
        val code = MfaCode(state.code.filterNot(Char::isWhitespace))
        when {
            state.setup != null -> busy {
                val codes = api.enableMfa(code).codes
                done(UiText.Resource(R.string.mfa_enabled), codes)
            }

            state.action == MfaAction.RenewCodes -> busy { done(null, api.renewRecoveryCodes(code).codes) }

            state.action == MfaAction.Disable -> busy {
                api.disableMfa(code)
                done(UiText.Resource(R.string.mfa_disabled), emptyList())
            }
        }
    }

    /** The recovery codes were kept: they are no longer shown. */
    fun codesKept() {
        _state.update { it.copy(recoveryCodes = emptyList()) }
    }

    private suspend fun done(message: UiText?, codes: List<String>) {
        val status = runSuspendCatching { api.mfa() }.getOrNull()
        _state.update {
            it.copy(
                status = status ?: it.status,
                setup = null,
                action = null,
                code = "",
                recoveryCodes = codes,
                message = message,
            )
        }
    }

    private fun busy(block: suspend () -> Unit) {
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            runSuspendCatching { block() }.onFailure { error ->
                _state.update { it.copy(error = apiErrorMessage(error)) }
            }
            _state.update { it.copy(isBusy = false) }
        }
    }
}
