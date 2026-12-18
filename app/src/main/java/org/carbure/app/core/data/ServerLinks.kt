package org.carbure.app.core.data

import org.carbure.app.core.network.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Server links the app is opened with. A link to another server or account is kept in
 * [pending] until the user confirms it, as it could point to a server pretending to be theirs.
 */
@Singleton
class ServerLinks @Inject constructor(
    private val preferences: AppPreferences,
    private val session: SessionManager,
    private val serverSwitcher: ServerSwitcher,
) {
    private val _pending = MutableStateFlow<ServerLink?>(null)
    val pending: StateFlow<ServerLink?> = _pending.asStateFlow()

    /** Last link applied, for the login form to show its server and username. */
    private val _applied = MutableStateFlow<ServerLink?>(null)
    val applied: StateFlow<ServerLink?> = _applied.asStateFlow()

    /** Reads the URL the app was opened with; returns whether it was a server link. */
    fun receive(url: String?): Boolean {
        val link = ServerLink.parse(url) ?: return false
        _pending.value = link
        if (!requiresNewSession(link)) apply()
        return true
    }

    /**
     * Uses the server of the confirmed link: the current session ends when it was on another
     * server or account, and the login form is filled with the link.
     */
    fun apply() {
        val link = _pending.value ?: return
        _pending.value = null
        serverSwitcher.switchTo(link.serverUrl, endSession = requiresNewSession(link))
        link.username?.let { preferences.savedUsername = it }
        _applied.value = link
    }

    /** Ignores the pending link: the app stays on its server. */
    fun dismiss() {
        _pending.value = null
    }

    private fun requiresNewSession(link: ServerLink): Boolean {
        val otherUser = link.username != null && link.username != preferences.savedUsername
        val inDemo = session.isAuthenticated && session.isDemo
        return inDemo || serverSwitcher.isOtherServer(link.serverUrl) || otherUser
    }
}
