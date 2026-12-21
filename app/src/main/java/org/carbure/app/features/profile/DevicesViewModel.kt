package org.carbure.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.network.DeviceInfo
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.core.services.PushTokenSource
import org.carbure.app.features.profile.model.MobileDevice
import org.carbure.app.features.profile.model.WebBrowser
import org.carbure.app.shared.UiText
import org.carbure.app.shared.apiErrorMessage
import org.carbure.app.shared.errorMessage
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject

data class DevicesUiState(
    val devices: List<MobileDevice> = emptyList(),
    /** Null on a server without the list of the browsers. */
    val browsers: List<WebBrowser>? = null,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    /** Result of the last removal. */
    val message: UiText? = null,
    val failed: Boolean = false,
    /** Push token of this app, null without one. */
    val currentToken: String? = null,
    val currentName: String = "",
) {
    /** This device, which is not removed from here: by its token, or by its name without one. */
    fun isCurrent(device: MobileDevice): Boolean = if (currentToken != null) {
        device.token == currentToken
    } else {
        device.token == null && device.name == currentName && device.platform == DeviceInfo.PLATFORM
    }
}

/** My devices: the mobile apps and the web browsers signed in with the account. */
@HiltViewModel
class DevicesViewModel @Inject constructor(private val api: ProfileApi, private val tokens: PushTokenSource) :
    ViewModel() {

    private val _state = MutableStateFlow(DevicesUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = it.devices.isEmpty(), loadError = null) }
        viewModelScope.launch {
            val browsers = async { runSuspendCatching { api.browsers() } }
            runSuspendCatching { api.devices() }
                .onSuccess { devices ->
                    val listed = browsers.await()
                    _state.update {
                        it.copy(
                            devices = devices,
                            browsers = listed.fold(
                                { found -> found },
                                { error -> if (isMissingRoute(error)) null else it.browsers.orEmpty() },
                            ),
                            isLoading = false,
                            currentToken = tokens.deviceToken.value,
                            currentName = tokens.deviceInfo("").name,
                        )
                    }
                }
                .onFailure { error -> _state.update { it.copy(isLoading = false, loadError = errorMessage(error)) } }
        }
    }

    /** Removes [device]: it no longer receives the notifications. */
    fun deleteDevice(device: MobileDevice) = remove(R.string.device_deleted) {
        api.deleteDevice(device.id)
        _state.update { state -> state.copy(devices = state.devices.filterNot { it.id == device.id }) }
    }

    /** Forgets [browser], listed again at its next login. */
    fun deleteBrowser(browser: WebBrowser) = remove(R.string.browser_deleted) {
        api.deleteBrowser(browser.id)
        _state.update { state -> state.copy(browsers = state.browsers?.filterNot { it.id == browser.id }) }
    }

    private fun remove(done: Int, block: suspend () -> Unit) {
        _state.update { it.copy(message = null) }
        viewModelScope.launch {
            runSuspendCatching { block() }
                .onSuccess { _state.update { it.copy(message = UiText.Resource(done), failed = false) } }
                .onFailure { error -> _state.update { it.copy(message = apiErrorMessage(error), failed = true) } }
        }
    }
}
