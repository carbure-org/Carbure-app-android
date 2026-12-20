package org.carbure.app.features.login

import kotlinx.serialization.SerializationException
import org.carbure.app.BuildConfig
import org.carbure.app.core.network.AuthService
import org.carbure.app.core.network.requiresUpdate
import org.carbure.app.shared.runSuspendCatching
import retrofit2.HttpException
import javax.net.ssl.SSLException

/** Result of the test of a server URL, from the first launch, the login screen or the settings. */
sealed interface ServerCheck {
    data object Idle : ServerCheck
    data object Checking : ServerCheck

    /** A Carbure server the app works with. */
    data class Reachable(val version: String) : ServerCheck

    /** The server answers but needs a newer version of the app. */
    data object UpdateRequired : ServerCheck

    /** The server answers but is older than the app supports. */
    data object ServerTooOld : ServerCheck

    /** Something else than Carbure answers at this address. */
    data object NotCarbure : ServerCheck

    /** The identity of the server cannot be verified (expired, self-signed, other host). */
    data object InvalidCertificate : ServerCheck

    /** Carbure answers with an error of its own, e.g. without its database. */
    data object ServerError : ServerCheck
    data object Unreachable : ServerCheck
}

private const val FIRST_SERVER_ERROR = 500

/** Asks its health to the server at [url], without saving it, and tells whether the app works with it. */
suspend fun AuthService.checkServer(url: String): ServerCheck = runSuspendCatching {
    val health = health(url.trim())
    when {
        health.requiresUpdate(BuildConfig.VERSION_NAME) -> ServerCheck.UpdateRequired
        health.version.isNullOrBlank() -> ServerCheck.NotCarbure
        health.isTooOld -> ServerCheck.ServerTooOld
        else -> ServerCheck.Reachable(health.version)
    }
}.getOrElse(::failedCheck)

private fun failedCheck(error: Throwable): ServerCheck = when (error) {
    is HttpException -> if (error.code() >= FIRST_SERVER_ERROR) ServerCheck.ServerError else ServerCheck.NotCarbure

    // A web page, or JSON of something else
    is SerializationException -> ServerCheck.NotCarbure

    is SSLException -> ServerCheck.InvalidCertificate

    else -> ServerCheck.Unreachable
}
