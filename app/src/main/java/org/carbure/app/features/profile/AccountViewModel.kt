package org.carbure.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.profile.model.ProfileUpdate
import org.carbure.app.shared.UiText
import org.carbure.app.shared.apiErrorMessage
import org.carbure.app.shared.errorMessage
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject

/** The fields of the profile being edited; empty passwords change nothing. */
data class AccountDraft(
    val email: String = "",
    val firstname: String = "",
    val lastname: String = "",
    val language: String = "",
    val password: String = "",
    val currentPassword: String = "",
)

data class AccountUiState(
    val profile: UserProfile? = null,
    val draft: AccountDraft = AccountDraft(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val loadError: UiText? = null,
    /** Result of the last save: saved, or why not. */
    val message: UiText? = null,
    val saved: Boolean = false,
) {
    private val emailChanged: Boolean get() = profile != null && draft.email != profile.email.orEmpty()

    /** The server asks the current password to change the password or the email. */
    val needsCurrentPassword: Boolean get() = draft.password.isNotEmpty() || emailChanged

    val isPasswordTooShort: Boolean get() = draft.password.isNotEmpty() && draft.password.length < MIN_PASSWORD

    val canSave: Boolean
        get() = update().copy(currentPassword = null) != ProfileUpdate() && !isSaving && !isPasswordTooShort &&
            (!needsCurrentPassword || draft.currentPassword.isNotEmpty())

    /** Only the changed fields, as the server keeps the others. */
    fun update(): ProfileUpdate {
        val profile = profile ?: return ProfileUpdate()
        return ProfileUpdate(
            email = draft.email.trim().takeIf { it != profile.email.orEmpty() },
            firstname = draft.firstname.trim().takeIf { it != profile.firstname.orEmpty() },
            lastname = draft.lastname.trim().takeIf { it != profile.lastname.orEmpty() },
            language = draft.language.takeIf { it.isNotEmpty() && it != profile.language.orEmpty() },
            password = draft.password.ifEmpty { null },
            currentPassword = draft.currentPassword.takeIf { needsCurrentPassword && it.isNotEmpty() },
        )
    }

    companion object {
        /** Shortest password the server accepts. */
        const val MIN_PASSWORD = 8

        /** Languages of the portal, of the notifications and of the emails. */
        val LANGUAGES = listOf("fr", "en", "de", "es", "it", "pt")
    }
}

/** The profile section of My profile: names, email, language and password. */
@HiltViewModel
class AccountViewModel @Inject constructor(private val profiles: ProfileRepository) : ViewModel() {

    private val _state = MutableStateFlow(
        profiles.profile.value.let { AccountUiState(profile = it, draft = it?.draft() ?: AccountDraft()) },
    )
    val state = _state.asStateFlow()

    init {
        load()
    }

    /** Reads the profile again; the fields being typed are kept. */
    fun load() {
        _state.update { it.copy(isLoading = it.profile == null, loadError = null) }
        viewModelScope.launch {
            runSuspendCatching { profiles.refresh() }
                .onSuccess { profile ->
                    _state.update { state ->
                        val untouched = state.profile == null || state.draft == state.profile.draft()
                        state.copy(
                            profile = profile,
                            draft = if (untouched) profile.draft() else state.draft,
                            isLoading = false,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            loadError = errorMessage(error).takeIf { _ -> it.profile == null },
                        )
                    }
                }
        }
    }

    /** Changes a field. */
    fun edit(change: (AccountDraft) -> AccountDraft) {
        _state.update { it.copy(draft = change(it.draft), message = null, saved = false) }
    }

    /** Saves the changed fields; the passwords are cleared once saved. */
    fun save() {
        val state = _state.value
        if (!state.canSave) return
        _state.update { it.copy(isSaving = true, message = null) }
        viewModelScope.launch {
            runSuspendCatching { profiles.save(state.update()) }
                .onSuccess { profile ->
                    _state.update {
                        it.copy(
                            profile = profile,
                            draft = profile.draft(),
                            isSaving = false,
                            saved = true,
                            message = UiText.Resource(R.string.profile_saved),
                        )
                    }
                }
                .onFailure { error -> _state.update { it.copy(isSaving = false, message = apiErrorMessage(error)) } }
        }
    }
}

private fun UserProfile.draft() = AccountDraft(
    email.orEmpty(),
    firstname.orEmpty(),
    lastname.orEmpty(),
    language.orEmpty(),
)
