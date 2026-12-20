package org.carbure.app.core.network

import org.carbure.app.BuildConfig
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.services.PushRegistrar
import org.carbure.app.core.services.PushTokenSource
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject
import javax.inject.Singleton

/** Login and logout against the Carbure server. */
interface AuthService {
    /**
     * Authenticates and starts the session, unless the server asks for a second factor:
     * its challenge is then answered with [verifyMfa]. The device name and push token are
     * sent along so the server can target this device with notifications.
     */
    suspend fun login(username: String, password: String): LoginResult

    /**
     * Second step of a two-factor login: the code of the authenticator app, or a recovery
     * code. The session is opened by [open], once the recovery codes (given when the
     * authenticator was just registered) have been shown.
     */
    suspend fun verifyMfa(challenge: MfaChallenge, code: String): VerifiedLogin

    /** Opens the session of a two-factor login checked by [verifyMfa]. */
    fun open(login: VerifiedLogin)

    /** Health of [serverUrl], checked from the login screen without saving it. */
    suspend fun health(serverUrl: String): ServerHealth

    /**
     * Signs in to the public demo server with its shared account. On failure the app stays
     * signed out, on the configured server.
     */
    suspend fun startDemo()

    /** Ends the session and drops the data loaded with it. */
    fun logout()
}

/** [AuthService] of the Carbure API. */
@Singleton
class ApiAuthService @Inject constructor(
    private val api: CarbureApi,
    private val session: SessionManager,
    private val pushTokens: PushTokenSource,
    private val repository: CarbureRepository,
    private val pushRegistrar: PushRegistrar,
) : AuthService {
    override suspend fun login(username: String, password: String): LoginResult {
        session.useDemoServer(false)
        return authenticate(username, password)
    }

    private suspend fun authenticate(username: String, password: String): LoginResult {
        checkServerVersion()
        val device = device()
        val response = api.login(LoginRequest(username, password, device, mfa = true))
        response.token?.takeIf { it.isNotEmpty() }?.let {
            session.start(it)
            pushRegistrar.loggedIn(device.token)
            return LoginResult.Session
        }
        return MfaChallenge.from(response)?.let(LoginResult::Challenge)
            ?: throw IllegalStateException("Unexpected login response")
    }

    override suspend fun verifyMfa(challenge: MfaChallenge, code: String): VerifiedLogin {
        val device = device()
        val response = api.loginMfa(MfaLoginRequest(challenge.token, code.trim(), device))
        val token = response.token?.takeIf { it.isNotEmpty() } ?: throw IllegalStateException(
            "Unexpected login response",
        )
        return VerifiedLogin(token, response.recoveryCodes, device.token)
    }

    override fun open(login: VerifiedLogin) {
        session.start(login.token)
        pushRegistrar.loggedIn(login.deviceToken)
    }

    /** This device; without its push token on the demo account, shared by every visitor. */
    private suspend fun device(): DeviceInfo {
        val token = if (session.isDemo) "" else pushTokens.refreshDeviceToken().orEmpty()
        return pushTokens.deviceInfo(token)
    }

    override suspend fun health(serverUrl: String): ServerHealth {
        val url = ServerConfiguration.httpUrl(serverUrl)?.resolve("health") ?: throw InvalidServerUrlException()
        return api.healthAt(url.toString())
    }

    /** A server that does not answer the health check is left to the login request. */
    private suspend fun checkServerVersion() {
        val health = runSuspendCatching { api.health() }.getOrNull()
        if (health?.requiresUpdate(BuildConfig.VERSION_NAME) == true) throw AppUpdateRequiredException()
    }

    override suspend fun startDemo() {
        repository.clear()
        session.useDemoServer(true)
        // Signed out again when the demo does not open, whatever stopped it (cancellation included)
        var opened = false
        try {
            check(
                authenticate(ServerConfiguration.DEMO_USERNAME, ServerConfiguration.DEMO_PASSWORD) ==
                    LoginResult.Session,
            ) {
                "Unexpected demo login response"
            }
            opened = true
        } finally {
            if (!opened) logout()
        }
    }

    override fun logout() {
        session.clear()
        repository.clear()
    }
}
