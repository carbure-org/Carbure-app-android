package org.carbure.app.features.profile

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.services.CredentialStore
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.profile.model.ProfileUpdate
import javax.inject.Inject
import javax.inject.Singleton

/** Profile of the signed-in user: shown in the menu, changed in My profile. */
@Singleton
class ProfileRepository @Inject constructor(
    private val api: CarbureApi,
    private val profileApi: ProfileApi,
    private val session: SessionManager,
    private val credentials: CredentialStore,
    private val json: Json,
) {
    private val _profile = MutableStateFlow<UserProfile?>(null)

    /** Null until it is read, and once the session ended. */
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    /** The profile read at the start of the session. */
    fun loaded(profile: UserProfile?) {
        _profile.value = profile
    }

    /** Reads the profile again, as it may have changed in the portal. */
    suspend fun refresh(): UserProfile = api.profile().also { _profile.value = it }

    /**
     * Saves [update] in the profile. A new password closes the other sessions: the session
     * goes on with the token the server gives, and a biometric login with the new password.
     */
    suspend fun save(update: ProfileUpdate): UserProfile {
        val id = _profile.value?.id ?: refresh().id
        val body = profileApi.updateProfile(id, update)
        newToken(body)?.let(session::start)
        val saved = json.decodeFromJsonElement(UserProfile.serializer(), body)
        update.password?.takeIf { it.isNotEmpty() }?.let { password -> keepBiometricLogin(saved, password) }
        _profile.value = saved
        return saved
    }

    /** Forgets the user of the ended session. */
    fun sessionEnded() {
        _profile.value = null
    }

    private fun newToken(body: JsonObject): String? =
        (body["session"] as? JsonObject)?.get("token")?.jsonPrimitive?.contentOrNull

    /** The saved credentials of the biometric login, when they are the ones of this user, take the new password. */
    private fun keepBiometricLogin(profile: UserProfile, password: String) {
        val saved = credentials.lockedCredentials() ?: return
        if (saved.username == profile.username) credentials.saveCredentials(saved.username, password, saved.server)
    }
}
