package io.carbure.app.core.network

import io.carbure.app.core.data.AppPreferences
import io.carbure.app.core.data.ServerConfiguration
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject

/** Thrown when the configured server URL cannot be turned into a request URL. */
class InvalidServerUrlException : IOException("Invalid server URL")

/** Resolves the API's relative paths against the server URL currently configured. */
class BaseUrlInterceptor @Inject constructor(
    private val preferences: AppPreferences,
) : Interceptor {

    private val placeholderHost = CarbureApi.PLACEHOLDER_BASE_URL.toHttpUrl().host

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != placeholderHost) return chain.proceed(request)

        val base = ServerConfiguration.httpUrl(preferences.serverUrl.value)
            ?: throw InvalidServerUrlException()
        val relative = request.url.encodedPath.removePrefix("/") +
            (request.url.encodedQuery?.let { "?$it" } ?: "")
        val resolved = base.resolve(relative) ?: throw InvalidServerUrlException()

        return chain.proceed(request.newBuilder().url(resolved).build())
    }
}

/** Adds the session's bearer token to every request once logged in. */
class AuthInterceptor @Inject constructor(
    private val session: SessionManager,
) : Interceptor {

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
