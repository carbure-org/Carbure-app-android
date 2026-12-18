package org.carbure.app.core.data

import org.carbure.app.core.network.AuthService
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.services.CredentialStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Moves the app to another server, from a server link or the settings: the session and the
 * saved password belong to the previous server, so the session ends and the password is
 * forgotten, as it must never be sent to that server.
 */
@Singleton
class ServerSwitcher @Inject constructor(
    private val preferences: AppPreferences,
    private val session: SessionManager,
    private val authService: AuthService,
    private val credentialStore: CredentialStore,
) {
    /** The configured server, normalized like the links and the saved credentials. */
    val currentServer: String get() = ServerConfiguration.normalize(preferences.serverUrl.value.trim())

    /** Whether [url] names another server than the configured one, spaces and trailing slash aside. */
    fun isOtherServer(url: String): Boolean = ServerConfiguration.normalize(url.trim()) != currentServer

    /** Uses [url]; [endSession] also ends the session on the same server (other account, demo). */
    fun switchTo(url: String, endSession: Boolean = false) {
        val serverChanged = isOtherServer(url)
        if (session.isAuthenticated && (serverChanged || endSession)) authService.logout()
        if (serverChanged) credentialStore.deleteCredentials()
        preferences.setServerUrl(url.trim())
    }
}
