package org.carbure.app.core.services

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.DeviceInfo
import org.carbure.app.core.network.SessionManager
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gives the FCM token to the server once signed in, when it was not sent with the login
 * (Firebase too slow on a first start) or when Firebase renews it: without it, the device
 * is listed without notifications until the next login.
 *
 * The demo account is shared by every visitor: this device's token is never given to it,
 * or the notifications of the demo would reach the device after the demo.
 */
@Singleton
class PushRegistrar internal constructor(
    private val send: suspend (DeviceInfo) -> Unit,
    private val isSignedIn: () -> Boolean,
    private val tokens: PushTokenSource,
    private val scope: CoroutineScope,
    private val retryDelaysMs: List<Long>,
) {
    @Inject constructor(api: CarbureApi, session: SessionManager, tokens: PushTokenSource) : this(
        send = { api.registerDevice(it) },
        isSignedIn = { session.isAuthenticated && !session.isDemo },
        tokens = tokens,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        retryDelaysMs = RETRY_DELAYS_MS,
    )

    private val mutex = Mutex()
    private var retry: Job? = null

    /** Token the server has for this session (null: none yet). */
    @Volatile var registeredToken: String? = null
        private set

    /** A session was opened with [sentToken] (empty: sent without token, asked again later). */
    fun loggedIn(sentToken: String) {
        retry?.cancel()
        registeredToken = sentToken.ifEmpty { null }
        if (sentToken.isEmpty() && tokens.isPushConfigured && isSignedIn()) {
            retry = scope.launch { retryLater() }
        }
    }

    /** Firebase gave a new token (`onNewToken`). */
    fun tokenChanged(token: String) {
        tokens.updateDeviceToken(token)
        scope.launch { register(token) }
    }

    private suspend fun retryLater() {
        for (wait in retryDelaysMs) {
            delay(wait)
            if (!isSignedIn() || registeredToken != null) return
            val token = tokens.refreshDeviceToken()
            if (!token.isNullOrEmpty() && register(token)) return
        }
    }

    /** Sends [token] once signed in, unless the server has it; true when it has it. */
    internal suspend fun register(token: String): Boolean = mutex.withLock {
        if (!isSignedIn()) return false
        if (token == registeredToken) return true
        return try {
            send(tokens.deviceInfo(token))
            registeredToken = token
            true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: HttpException) {
            // 404: a server older than 1.11.0, the token is sent at the next login
            Log.w(TAG, "The server did not register the push token (HTTP ${error.code()})")
            false
        } catch (error: Exception) {
            Log.w(TAG, "Unable to register the push token", error)
            false
        }
    }

    internal companion object {
        const val TAG = "PushRegistrar"
        val RETRY_DELAYS_MS = listOf(5_000L, 15_000L, 60_000L, 300_000L)
    }
}

/**
 * The device and its push token, as the login and [PushRegistrar] send them to the server.
 * Implemented by [DeviceService] with Firebase, and by a fake in the tests.
 */
interface PushTokenSource {
    /** Last FCM token known, null until Firebase gives one. */
    val deviceToken: StateFlow<String?>

    /** False when the build has no Firebase configuration: no push token at all. */
    val isPushConfigured: Boolean

    /** Keeps [token], given by Firebase when it renews it. */
    fun updateDeviceToken(token: String)

    /** Asks Firebase for the current token; returns the one known if it does not answer. */
    suspend fun refreshDeviceToken(): String?

    /** The device as registered on the server, with [token] (empty: no push token). */
    fun deviceInfo(token: String): DeviceInfo
}
