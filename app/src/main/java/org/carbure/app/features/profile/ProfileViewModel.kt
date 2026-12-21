package org.carbure.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.profile.model.MfaStatus
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject

/**
 * My profile: the user and the sections the server has. Two-factor authentication and the
 * notifications are hidden on a server without them; a failure of another kind keeps them.
 */
data class ProfileUiState(
    val profile: UserProfile? = null,
    /** Null on a server without two-factor authentication, or until read. */
    val mfa: MfaStatus? = null,
    val hasMfa: Boolean = false,
    val hasNotifications: Boolean = false,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(private val profiles: ProfileRepository, private val api: ProfileApi) :
    ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState(profile = profiles.profile.value))
    val state = _state.asStateFlow()

    /** Reads the profile and the sections again, when the screen shows. */
    fun load() {
        viewModelScope.launch {
            val mfa = async { runSuspendCatching { api.mfa() } }
            val notifications = async { runSuspendCatching { api.notifications() } }
            val profile = runSuspendCatching { profiles.refresh() }.getOrNull()
            val mfaResult = mfa.await()
            val notificationsResult = notifications.await()
            _state.update { state ->
                state.copy(
                    profile = profile ?: state.profile,
                    mfa = mfaResult.getOrNull(),
                    hasMfa = mfaResult.fold({ it.available }, { !isMissingRoute(it) }),
                    hasNotifications = notificationsResult.exceptionOrNull()?.let { !isMissingRoute(it) } ?: true,
                )
            }
        }
    }
}
