package org.carbure.app.core.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.data.ChangeTracker
import org.carbure.app.core.data.DataChangeReport
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.data.UserAccess
import java.io.IOException
import javax.inject.Inject

/** Thrown when the configured server URL cannot be turned into a request URL. */
class InvalidServerUrlException : IOException("Invalid server URL")

/**
 * Resolves the API's relative paths against the server URL currently configured, or the
 * demo server during a demo session, which leaves the configured one untouched.
 */
class BaseUrlInterceptor @Inject constructor(
    private val preferences: AppPreferences,
    private val session: SessionManager,
) : Interceptor {

    private val placeholderHost = CarbureApi.PLACEHOLDER_BASE_URL.toHttpUrl().host

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != placeholderHost) return chain.proceed(request)

        val server = if (session.isDemo) ServerConfiguration.DEMO_BASE_URL else preferences.serverUrl.value
        val base = ServerConfiguration.httpUrl(server)
            ?: throw InvalidServerUrlException()
        val relative = request.url.encodedPath.removePrefix("/") +
            (request.url.encodedQuery?.let { "?$it" } ?: "")
        val resolved = base.resolve(relative) ?: throw InvalidServerUrlException()

        return chain.proceed(request.newBuilder().url(resolved).build())
    }
}

/**
 * Moves the configured server to HTTPS when its plain HTTP URL redirects there, as a reverse
 * proxy forcing HTTPS (SWAG, Traefik, Caddy...) does (issue #98). OkHttp follows a 301 or 302
 * with a GET without the body: the health check passes, but the login would reach the server
 * as `GET user/login` (404, "server not found"), after sending the password in clear text. The
 * health check made before each login moves the server first, so the login goes to HTTPS.
 * Only the same host, port and path are followed: a redirect elsewhere is left to the user.
 */
class HttpsUpgradeInterceptor @Inject constructor(
    private val preferences: AppPreferences,
    private val session: SessionManager,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val redirectedToHttps = response.priorResponse != null && !request.isHttps &&
            response.request.url == request.url.toHttps()
        val server = ServerConfiguration.httpUrl(preferences.serverUrl.value)
            ?.takeIf { !session.isDemo && request.url.toString().startsWith(it.toString()) }
        if (redirectedToHttps && server != null) preferences.setServerUrl(server.toHttps().toString())
        return response
    }

    /** The same URL over HTTPS, on the same port when it is not the default one of HTTP. */
    private fun HttpUrl.toHttps(): HttpUrl = newBuilder().scheme("https").build()
}

/** Adds the session's bearer token to every request once logged in. */
class AuthInterceptor @Inject constructor(private val session: SessionManager) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = session.token
        val request = if (token.isNullOrEmpty()) {
            chain.request()
        } else {
            chain.request().newBuilder().header("Authorization", "Bearer $token").build()
        }
        return chain.proceed(request)
    }
}

/**
 * Turns the app read-only when the server refuses a request with `403 read_only`: the
 * role of the user changed to viewer since the profile was read, or was not read.
 */
class ReadOnlyInterceptor @Inject constructor(private val access: UserAccess) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code == HTTP_FORBIDDEN &&
            UserAccess.isReadOnlyError(response.peekBody(MAX_ERROR_BYTES).string())
        ) {
            access.markReadOnly()
        }
        return response
    }

    private companion object {
        const val HTTP_FORBIDDEN = 403
        const val MAX_ERROR_BYTES = 4_096L
    }
}

/**
 * Passes the change markers of every response of the API (`X-Carbure-Changes`) to the
 * [ChangeTracker]. Added before [BaseUrlInterceptor]: a request to another server, e.g. one typed
 * on the login screen, does not have the placeholder host and is left out.
 */
class ChangeInterceptor @Inject constructor(private val tracker: ChangeTracker) : Interceptor {

    private val placeholderHost = CarbureApi.PLACEHOLDER_BASE_URL.toHttpUrl().host

    override fun intercept(chain: Interceptor.Chain): Response {
        val session = tracker.session
        val response = chain.proceed(chain.request())
        if (chain.request().url.host == placeholderHost) {
            DataChangeReport.parse(
                response.header(DataChangeReport.VERSIONS_HEADER),
                response.header(DataChangeReport.CHANGED_HEADER),
            )?.let { tracker.receive(it, session) }
        }
        return response
    }
}
